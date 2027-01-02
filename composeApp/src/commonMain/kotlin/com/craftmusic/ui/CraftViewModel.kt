package com.craftmusic.ui

import com.craftmusic.core.database.CraftLocalRepository
import com.craftmusic.core.model.AppScreen
import com.craftmusic.core.model.CraftSettings
import com.craftmusic.core.model.DownloadPresetOption
import com.craftmusic.core.model.DownloadStatus
import com.craftmusic.core.model.DownloadTask
import com.craftmusic.core.model.LocalMediaTab
import com.craftmusic.core.model.LocalPlaylist
import com.craftmusic.core.model.LocalSortOrder
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.StorageDestination
import com.craftmusic.core.model.StreamCandidate
import com.craftmusic.core.model.StreamingSource
import com.craftmusic.core.model.TrackStreamsBundle
import com.craftmusic.core.model.VideoAspectMode
import com.craftmusic.data.extractor.StreamExtractorRepository
import com.craftmusic.platform.CraftPlatformBundle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class CraftUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val previousNonOverlayScreen: AppScreen = AppScreen.HOME,
    val settings: CraftSettings = CraftSettings(),
    val tracks: List<MediaTrack> = emptyList(),
    val playlists: List<LocalPlaylist> = emptyList(),
    val downloads: List<DownloadTask> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val searchQuery: String = "",
    val searchFilter: SearchFilterTab = SearchFilterTab.ALL,
    val searchResults: List<MediaTrack> = emptyList(),
    val isSearching: Boolean = false,
    val localTab: LocalMediaTab = LocalMediaTab.AUDIO,
    val localSort: LocalSortOrder = LocalSortOrder.NAME,
    val localFilterQuery: String = "",
    val isScanningLocal: Boolean = false,
    val selectedPlaylistId: String? = null,
    val queue: List<MediaTrack> = emptyList(),
    val currentTrack: MediaTrack? = null,
    val activeStreamBundle: TrackStreamsBundle? = null,
    val selectedQualityLabel: String = "Auto",
    val isMiniPlayerVisible: Boolean = true,
    val isVideoFullscreen: Boolean = false,
    val isDockFullVideo: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 180,
    val playbackMode: PlaybackMode = PlaybackMode.AUDIO,
    val playbackSpeed: Float = 1.0f,
    val videoAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val isShuffle: Boolean = false,
    val isLyricsVisible: Boolean = false,
    val isWakeLockActive: Boolean = true,
    val statusMessage: String? = null,
    val downloadModalTrack: MediaTrack? = null,
    val showImportModal: Boolean = false,
    val showCreatePlaylistModal: Boolean = false,
    val playlistTargetTrack: MediaTrack? = null,
)

class CraftViewModel(
    private val repository: CraftLocalRepository,
    private val extractor: StreamExtractorRepository,
    private val platform: CraftPlatformBundle,
    mainDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val _uiState = MutableStateFlow(CraftUiState())
    val uiState: StateFlow<CraftUiState> = _uiState.asStateFlow()

    private val initialLoaded = CompletableDeferred<Unit>()
    private val activeDownloadJobs = mutableMapOf<String, Job>()
    private var playResolutionJob: Job? = null
    private var prefetchJob: Job? = null
    private var radioJob: Job? = null

    init {
        scope.launch(Dispatchers.IO) { extractor.prewarm() }
        observeDatabase()
        observeMediaEngine()
        scanLocalMedia()
    }

    private fun observeDatabase() {
        scope.launch {
            repository.observeSettings().collect { savedSettings ->
                _uiState.update { st ->
                    if (st.currentScreen == AppScreen.DESK_DOCK) {
                        platform.systemHooks.setKeepScreenAwake(savedSettings.wakeLockInDock)
                    }
                    st.copy(
                        settings = savedSettings,
                        isWakeLockActive = savedSettings.wakeLockInDock,
                    )
                }
            }
        }
        scope.launch {
            repository.observeTracks().collect { trackList ->
                val ensured = ensureSeededOfflineDemoPaths(trackList)
                _uiState.update { st ->
                    val currentId = st.currentTrack?.id
                    val updatedCurrent = ensured.firstOrNull { it.id == currentId } ?: st.currentTrack ?: ensured.firstOrNull()
                    st.copy(
                        tracks = ensured,
                        currentTrack = updatedCurrent,
                        durationSeconds = updatedCurrent?.durationSeconds?.coerceAtLeast(18) ?: st.durationSeconds,
                        queue = st.queue.ifEmpty { ensured },
                    )
                }
                if (!initialLoaded.isCompleted) {
                    initialLoaded.complete(Unit)
                }
            }
        }
        scope.launch {
            repository.observePlaylists().collect { lists ->
                _uiState.update { st ->
                    st.copy(
                        playlists = lists,
                        selectedPlaylistId = st.selectedPlaylistId ?: lists.firstOrNull()?.id,
                    )
                }
            }
        }
        scope.launch {
            repository.observeDownloads().collect { list ->
                _uiState.update { it.copy(downloads = list) }
            }
        }
        scope.launch {
            repository.observeSearchHistory().collect { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }
    }

    private fun observeMediaEngine() {
        scope.launch {
            platform.mediaController.state.collect { engineState ->
                _uiState.update { st ->
                    st.copy(
                        isPlaying = engineState.isPlaying,
                        isBuffering = engineState.isBuffering,
                        positionSeconds = engineState.positionSeconds,
                        durationSeconds = if (engineState.durationSeconds > 0) engineState.durationSeconds else st.durationSeconds,
                        playbackMode = engineState.playbackMode,
                        playbackSpeed = engineState.playbackSpeed,
                        videoAspectMode = engineState.aspectMode,
                        statusMessage = engineState.errorMessage ?: st.statusMessage,
                    )
                }
                _uiState.value.currentTrack?.let { tr ->
                    platform.systemHooks.updateSystemMediaSession(
                        track = tr,
                        isPlaying = engineState.isPlaying,
                        positionSeconds = engineState.positionSeconds,
                        durationSeconds = engineState.durationSeconds,
                    )
                }
            }
        }
    }

    private suspend fun ensureSeededOfflineDemoPaths(tracks: List<MediaTrack>): List<MediaTrack> {
        var changed = false
        val out = tracks.map { t ->
            if (t.isOfflineAvailable && t.offlineFilePath.isNullOrBlank()) {
                val path = platform.downloadManager.ensureSeededOfflineDemoFile(t)
                if (!path.isNullOrBlank()) {
                    changed = true
                    repository.markTrackOffline(t.id, path)
                    t.copy(offlineFilePath = path)
                } else {
                    t
                }
            } else {
                t
            }
        }
        return if (changed) out else tracks
    }

    suspend fun awaitInitialLoad() {
        initialLoaded.await()
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun navigate(screen: AppScreen) {
        if (screen != AppScreen.NOW_PLAYING && _uiState.value.isVideoFullscreen) {
            setVideoFullscreen(false)
        }
        _uiState.update { st ->
            val prev = if (st.currentScreen != AppScreen.NOW_PLAYING && st.currentScreen != AppScreen.DESK_DOCK) {
                st.currentScreen
            } else {
                st.previousNonOverlayScreen
            }
            platform.systemHooks.setKeepScreenAwake(screen == AppScreen.DESK_DOCK && st.isWakeLockActive)
            st.copy(
                currentScreen = screen,
                previousNonOverlayScreen = prev,
                isDockFullVideo = if (screen == AppScreen.DESK_DOCK) st.isDockFullVideo else false,
            )
        }
    }

    fun minimizeOverlayPlayer() {
        if (_uiState.value.isVideoFullscreen) {
            setVideoFullscreen(false)
        }
        _uiState.update { st ->
            platform.systemHooks.setKeepScreenAwake(false)
            st.copy(
                currentScreen = st.previousNonOverlayScreen,
                isDockFullVideo = false,
            )
        }
    }

    fun dismissAndStopMiniPlayer() {
        setVideoFullscreen(false)
        platform.mediaController.stop()
        platform.systemHooks.setKeepScreenAwake(false)
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                positionSeconds = 0,
                isMiniPlayerVisible = false,
                isDockFullVideo = false,
            )
        }
    }

    fun setVideoFullscreen(enabled: Boolean) {
        platform.systemHooks.setVideoFullscreen(enabled)
        _uiState.update { it.copy(isVideoFullscreen = enabled) }
    }

    fun toggleDockFullVideo() {
        val next = !_uiState.value.isDockFullVideo
        setDockFullVideo(next)
    }

    fun setDockFullVideo(enabled: Boolean) {
        val needsModeSwitch = enabled && _uiState.value.playbackMode != PlaybackMode.VIDEO
        _uiState.update { st ->
            if (enabled && st.playbackMode != PlaybackMode.VIDEO) {
                st.copy(isDockFullVideo = true, playbackMode = PlaybackMode.VIDEO)
            } else {
                st.copy(isDockFullVideo = enabled)
            }
        }
        if (needsModeSwitch) {
            val cur = _uiState.value.currentTrack ?: return
            val pos = platform.mediaController.currentPositionMs()
            playTrack(cur, _uiState.value.queue, PlaybackMode.VIDEO, preservePositionMs = pos)
        }
    }

    fun updateSettings(updated: CraftSettings) {
        _uiState.update { it.copy(settings = updated) }
        scope.launch {
            repository.saveSettings(updated)
        }
    }

    fun toggleWakeLockInDock() {
        val next = !_uiState.value.isWakeLockActive
        _uiState.update { it.copy(isWakeLockActive = next) }
        platform.systemHooks.setKeepScreenAwake(_uiState.value.currentScreen == AppScreen.DESK_DOCK && next)
        updateSettings(_uiState.value.settings.copy(wakeLockInDock = next))
    }

    fun toggleOfflineOnly(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(offlineOnlyMode = enabled)
        _uiState.update {
            it.copy(
                settings = updated,
                statusMessage = if (enabled) {
                    "Offline Mode active — showing downloaded & local files"
                } else {
                    "Online Mode — showing live streams"
                },
            )
        }
        scope.launch {
            repository.saveSettings(updated)
        }
    }

    fun selectStreamingSource(source: StreamingSource) {
        val current = _uiState.value.settings
        if (current.streamingSource == source) return
        val updated = current.copy(streamingSource = source)
        _uiState.update {
            it.copy(
                settings = updated,
                statusMessage = "Source switched to ${source.displayName}",
            )
        }
        scope.launch {
            repository.saveSettings(updated)
        }
        if (!updated.offlineOnlyMode) {
            refreshHomeFeed()
            val q = _uiState.value.searchQuery
            if (q.isNotBlank()) submitSearch(q)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        platform.mediaController.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun cycleVideoAspectMode() {
        val all = VideoAspectMode.entries
        val current = _uiState.value.videoAspectMode
        val next = all[(all.indexOf(current) + 1) % all.size]
        platform.mediaController.setVideoAspectMode(next)
        _uiState.update { it.copy(videoAspectMode = next) }
    }

    fun enterPictureInPicture() {
        platform.systemHooks.enterPictureInPicture()
    }

    fun playTrack(
        track: MediaTrack,
        newQueue: List<MediaTrack>? = null,
        requestedMode: PlaybackMode? = null,
        preservePositionMs: Long = 0L,
    ) {
        val st = _uiState.value
        if (st.settings.offlineOnlyMode && !track.isPlayableOffline) {
            _uiState.update {
                it.copy(statusMessage = "Offline Only active — download \"${track.title}\" first or disable Offline Only")
            }
            return
        }

        val targetMode = requestedMode ?: if (track.kind == MediaKind.VIDEO) PlaybackMode.VIDEO else PlaybackMode.AUDIO
        val cameFromSearch = newQueue != null && newQueue === st.searchResults
        val baseQueue = if (!newQueue.isNullOrEmpty()) newQueue else st.queue
        val cleanedQueue = deduplicateQueueKeepingSeed(track, baseQueue)
        val shouldReplaceWithRadio = !track.isPlayableOffline &&
            !track.isLocal &&
            (cameFromSearch || newQueue == null || cleanedQueue.size <= 3)

        val preserveSec = (preservePositionMs / 1000L).toInt().coerceAtLeast(0)
        val activeSource = st.settings.streamingSource

        _uiState.update {
            it.copy(
                currentTrack = track,
                queue = cleanedQueue,
                playbackMode = targetMode,
                isMiniPlayerVisible = true,
                durationSeconds = track.durationSeconds.coerceAtLeast(18),
                positionSeconds = if (preservePositionMs > 0L) preserveSec else 0,
                selectedQualityLabel = if (targetMode == PlaybackMode.VIDEO) "Auto HD" else track.codecLabel.ifBlank { "OPUS" },
                statusMessage = null,
            )
        }

        playResolutionJob?.cancel()
        playResolutionJob = scope.launch {
            if (track.isPlayableOffline) {
                val filePath = track.offlineFilePath
                    ?: track.localFilePath
                    ?: platform.downloadManager.ensureSeededOfflineDemoFile(track)
                if (!filePath.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            selectedQualityLabel = if (track.isLocal) "Local" else "Offline",
                        )
                    }
                    platform.mediaController.playLocalOrOffline(track, filePath, targetMode, preservePositionMs)
                    return@launch
                }
            }

            // Fast zero-network-delay path when switching modes/qualities on the already-resolved track
            val existingBundle = _uiState.value.activeStreamBundle?.takeIf {
                it.track.id == track.id || track.sourceUrl.contains(it.track.id)
            }
            if (existingBundle != null) {
                dispatchBundleStream(existingBundle, track, targetMode, preservePositionMs)
                if (!track.isLocal) {
                    loadRadioQueueForTrack(track, activeSource, replaceQueueWithRadio = shouldReplaceWithRadio)
                }
                return@launch
            }

            _uiState.update { it.copy(isBuffering = true) }
            val result = extractor.resolveTrackStreams(track, activeSource)
            result.fold(
                onSuccess = { bundle ->
                    val hydrated = bundle.track.copy(
                        isLiked = track.isLiked,
                        isOfflineAvailable = track.isOfflineAvailable,
                        offlineFilePath = track.offlineFilePath,
                    )
                    dispatchBundleStream(bundle, hydrated, targetMode, preservePositionMs)
                    repository.upsertTrack(hydrated)
                    if (bundle.relatedTracks.isNotEmpty()) {
                        repository.upsertTracks(bundle.relatedTracks.take(6))
                    }
                    loadRadioQueueForTrack(hydrated, activeSource, replaceQueueWithRadio = shouldReplaceWithRadio)
                    prefetchNextInQueue(hydrated, activeSource)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            statusMessage = "Stream error (${err.message ?: "unavailable"}) — try another track or offline file",
                        )
                    }
                },
            )
        }
    }

    private fun loadRadioQueueForTrack(
        seed: MediaTrack,
        source: StreamingSource,
        replaceQueueWithRadio: Boolean,
    ) {
        if (seed.isLocal || _uiState.value.settings.offlineOnlyMode) return
        radioJob?.cancel()
        radioJob = scope.launch {
            val radioResult = runCatching { extractor.getRadioQueue(seed, source) }.getOrNull()
            val radioTracks = radioResult?.getOrNull().orEmpty()
            if (radioTracks.isEmpty()) return@launch

            _uiState.update { st ->
                val cur = st.currentTrack
                if (cur?.id != seed.id) {
                    st
                } else {
                    val updatedQueue = if (replaceQueueWithRadio) {
                        deduplicateQueueKeepingSeed(seed, listOf(seed) + radioTracks)
                    } else {
                        deduplicateQueueKeepingSeed(seed, st.queue + radioTracks)
                    }
                    val updatedBundle = st.activeStreamBundle?.let { b ->
                        if (b.track.id == seed.id && b.relatedTracks.isEmpty()) {
                            b.copy(relatedTracks = radioTracks)
                        } else {
                            b
                        }
                    }
                    st.copy(
                        queue = updatedQueue,
                        activeStreamBundle = updatedBundle ?: st.activeStreamBundle,
                    )
                }
            }
            prefetchNextInQueue(seed, source)
        }
    }

    private fun prefetchNextInQueue(
        currentTrack: MediaTrack,
        source: StreamingSource = _uiState.value.settings.streamingSource,
    ) {
        val q = _uiState.value.queue
        if (q.size <= 1) return
        val idx = q.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0)
        val targets = listOf(1, 2)
            .mapNotNull { offset -> q.getOrNull((idx + offset).mod(q.size)) }
            .distinctBy { it.id }
            .filter { !it.isPlayableOffline && it.id != currentTrack.id }
        if (targets.isEmpty()) return

        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            for (nextCandidate in targets) {
                runCatching { extractor.resolveTrackStreams(nextCandidate, source) }
            }
        }
    }

    private fun deduplicateQueueKeepingSeed(
        seed: MediaTrack,
        rawQueue: List<MediaTrack>,
    ): List<MediaTrack> {
        val seedCore = normalizeCoreTitle(seed.title)
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()
        val out = ArrayList<MediaTrack>(rawQueue.size + 1)

        // Ensure seed stays intact once
        var seedAdded = false
        for (item in rawQueue) {
            if (item.id == seed.id) {
                if (seenIds.add(item.id)) {
                    if (seedCore.isNotBlank()) seenTitles.add(seedCore)
                    out.add(item)
                    seedAdded = true
                }
                continue
            }
            val itemCore = normalizeCoreTitle(item.title)
            if (seedCore.isNotBlank() && itemCore == seedCore) continue
            if (!seenIds.add(item.id)) continue
            if (itemCore.isNotBlank() && !seenTitles.add(itemCore)) continue
            out.add(item)
        }
        if (!seedAdded) {
            out.add(0, seed)
        }
        return out
    }

    private fun normalizeCoreTitle(title: String): String = title
        .lowercase()
        .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
        .replace(Regex("\\b(official|video|audio|lyrics|lyrical|full song|hd|4k|remix)\\b"), " ")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun dispatchBundleStream(
        bundle: TrackStreamsBundle,
        track: MediaTrack,
        targetMode: PlaybackMode,
        startPositionMs: Long,
    ) {
        val streamUrl = if (targetMode == PlaybackMode.VIDEO) {
            bundle.bestVideoUrl ?: bundle.bestAudioUrl
        } else {
            bundle.bestAudioUrl ?: bundle.bestVideoUrl
        }
        val paired = if (targetMode == PlaybackMode.VIDEO) bundle.pairedAudioForVideoUrl else null
        val fallbackUrl = if (targetMode == PlaybackMode.VIDEO) bundle.fallbackVideoUrl else bundle.fallbackAudioUrl
        val qLabel = if (targetMode == PlaybackMode.VIDEO) {
            bundle.videoOptions.firstOrNull { it.url == streamUrl }?.formatLabel ?: "Auto HD"
        } else {
            bundle.audioOptions.firstOrNull { it.url == streamUrl }?.formatLabel ?: "OPUS"
        }
        if (!streamUrl.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    currentTrack = track,
                    activeStreamBundle = bundle,
                    selectedQualityLabel = qLabel,
                    isBuffering = false,
                )
            }
            platform.mediaController.playStream(
                track = track,
                streamUrl = streamUrl,
                pairedAudioUrl = paired,
                mode = targetMode,
                startPositionMs = startPositionMs,
                fallbackStreamUrl = fallbackUrl,
            )
        } else {
            _uiState.update { it.copy(isBuffering = false, statusMessage = "No playable stream URL extracted") }
        }
    }

    fun togglePlayPause() {
        val st = _uiState.value
        val active = st.currentTrack ?: return
        if (st.isPlaying) {
            platform.mediaController.pause()
        } else {
            val engineSource = platform.mediaController.state.value.activeSourceDescription
            if (engineSource.isBlank()) {
                playTrack(active, st.queue, st.playbackMode)
            } else {
                platform.mediaController.resume()
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        val dur = _uiState.value.durationSeconds.coerceAtLeast(1)
        val sec = (fraction.coerceIn(0f, 1f) * dur).toInt()
        platform.mediaController.seekTo(sec)
    }

    fun seekByDeltaSeconds(delta: Int) {
        val st = _uiState.value
        val dur = st.durationSeconds.coerceAtLeast(1)
        val nextSec = (st.positionSeconds + delta).coerceIn(0, dur)
        platform.mediaController.seekTo(nextSec)
    }

    fun switchPlaybackMode(mode: PlaybackMode) {
        val current = _uiState.value.currentTrack ?: return
        if (mode == _uiState.value.playbackMode) return
        if (mode == PlaybackMode.AUDIO) {
            if (_uiState.value.isVideoFullscreen) setVideoFullscreen(false)
            if (_uiState.value.isDockFullVideo) _uiState.update { it.copy(isDockFullVideo = false) }
        }
        val currentPosMs = platform.mediaController.currentPositionMs()
            .coerceAtLeast(_uiState.value.positionSeconds * 1000L)

        if (current.isLocal || current.isOfflineAvailable) {
            _uiState.update { it.copy(playbackMode = mode) }
            platform.mediaController.switchPlaybackMode(mode)
        } else {
            playTrack(current, _uiState.value.queue, mode, preservePositionMs = currentPosMs)
        }
    }

    fun selectStreamQuality(candidate: StreamCandidate) {
        val st = _uiState.value
        val track = st.currentTrack ?: return
        val bundle = st.activeStreamBundle
        val currentPosMs = platform.mediaController.currentPositionMs()
            .coerceAtLeast(st.positionSeconds * 1000L)
        val mode = if (candidate.isVideo) PlaybackMode.VIDEO else PlaybackMode.AUDIO
        val pairedAudio = if (candidate.isVideo && candidate.isAdaptiveOnly) bundle?.bestAudioUrl else null
        val fallbackUrl = if (candidate.isVideo) bundle?.fallbackVideoUrl else bundle?.fallbackAudioUrl

        _uiState.update {
            it.copy(
                playbackMode = mode,
                selectedQualityLabel = candidate.formatLabel,
                statusMessage = null,
            )
        }
        platform.mediaController.playStream(
            track = track,
            streamUrl = candidate.url,
            pairedAudioUrl = pairedAudio,
            mode = mode,
            startPositionMs = currentPosMs,
            fallbackStreamUrl = fallbackUrl,
        )
    }

    fun skipNext() {
        val st = _uiState.value
        val eligible = if (st.settings.offlineOnlyMode) st.queue.filter { it.isPlayableOffline } else st.queue
        if (eligible.isEmpty()) return

        val curCore = normalizeCoreTitle(st.currentTrack?.title.orEmpty())
        val distinctCandidates = eligible.filter { tr ->
            tr.id != st.currentTrack?.id && (curCore.isBlank() || normalizeCoreTitle(tr.title) != curCore)
        }

        if (distinctCandidates.isEmpty() && !st.settings.offlineOnlyMode && st.currentTrack != null) {
            val seed = st.currentTrack
            scope.launch {
                val radio = runCatching { extractor.getRadioQueue(seed, st.settings.streamingSource) }
                    .getOrNull()?.getOrNull().orEmpty()
                val nextRadio = radio.firstOrNull { tr ->
                    tr.id != seed.id && normalizeCoreTitle(tr.title) != curCore
                }
                if (nextRadio != null) {
                    playTrack(nextRadio, listOf(seed) + radio)
                }
            }
            return
        }

        val nextTrack = if (st.isShuffle && distinctCandidates.isNotEmpty()) {
            distinctCandidates.random()
        } else {
            val idx = eligible.indexOfFirst { it.id == st.currentTrack?.id }
            val orderedForward = if (idx >= 0) {
                eligible.drop(idx + 1) + eligible.take(idx)
            } else {
                eligible
            }
            orderedForward.firstOrNull { tr ->
                tr.id != st.currentTrack?.id && (curCore.isBlank() || normalizeCoreTitle(tr.title) != curCore)
            } ?: orderedForward.firstOrNull() ?: eligible.first()
        }
        playTrack(nextTrack, st.queue)
    }

    fun skipPrevious() {
        val st = _uiState.value
        val eligible = if (st.settings.offlineOnlyMode) st.queue.filter { it.isPlayableOffline } else st.queue
        if (eligible.isEmpty()) return
        val idx = eligible.indexOfFirst { it.id == st.currentTrack?.id }
        val prevIdx = if (idx <= 0) eligible.lastIndex else idx - 1
        playTrack(eligible[prevIdx], st.queue)
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun toggleLyrics() {
        _uiState.update { it.copy(isLyricsVisible = !it.isLyricsVisible) }
    }

    fun toggleLike(track: MediaTrack) {
        scope.launch {
            repository.toggleLiked(track.id)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectSearchFilter(filter: SearchFilterTab) {
        _uiState.update { it.copy(searchFilter = filter) }
        val q = _uiState.value.searchQuery
        if (q.isNotBlank()) submitSearch(q)
    }

    fun submitSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        val filter = _uiState.value.searchFilter
        scope.launch {
            repository.recordSearch(cleaned)
            _uiState.update { it.copy(isSearching = true, searchQuery = cleaned) }
            if (_uiState.value.settings.offlineOnlyMode) {
                val offlineMatches = _uiState.value.tracks.filter { tr ->
                    (tr.isPlayableOffline || tr.isLocal) && (
                        tr.title.contains(cleaned, ignoreCase = true) ||
                            tr.artist.contains(cleaned, ignoreCase = true) ||
                            tr.mood.contains(cleaned, ignoreCase = true)
                        )
                }
                _uiState.update { it.copy(searchResults = offlineMatches, isSearching = false) }
                return@launch
            }
            val result = extractor.search(cleaned, filter, _uiState.value.settings.streamingSource)
            result.fold(
                onSuccess = { remoteTracks ->
                    if (remoteTracks.isNotEmpty()) {
                        repository.upsertTracks(remoteTracks)
                    }
                    val fallbackOnline = _uiState.value.tracks.filter {
                        !it.isLocal && (
                            it.title.contains(cleaned, ignoreCase = true) ||
                                it.artist.contains(cleaned, ignoreCase = true)
                            )
                    }
                    val combined = remoteTracks.ifEmpty { fallbackOnline }
                    _uiState.update { it.copy(searchResults = combined, isSearching = false) }
                },
                onFailure = {
                    val onlineMatches = _uiState.value.tracks.filter {
                        !it.isLocal && (
                            it.title.contains(cleaned, ignoreCase = true) ||
                                it.artist.contains(cleaned, ignoreCase = true) ||
                                it.mood.contains(cleaned, ignoreCase = true)
                            )
                    }
                    _uiState.update {
                        it.copy(
                            searchResults = onlineMatches,
                            isSearching = false,
                            statusMessage = "Showing cached streams for \"$cleaned\"",
                        )
                    }
                },
            )
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        scope.launch { repository.deleteSearchQuery(query) }
    }

    fun refreshHomeFeed() {
        if (_uiState.value.settings.offlineOnlyMode) {
            scanLocalMedia()
            _uiState.update { it.copy(statusMessage = "Scanned offline downloads & device media") }
            return
        }
        val activeSource = _uiState.value.settings.streamingSource
        scope.launch {
            extractor.getHomeFeed(activeSource).fold(
                onSuccess = { fetched ->
                    if (fetched.isNotEmpty()) {
                        repository.upsertTracks(fetched)
                        _uiState.update {
                            it.copy(statusMessage = "Refreshed ${fetched.size} trending tracks (${activeSource.displayName})")
                        }
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(statusMessage = "Using cached online catalog feed") }
                },
            )
        }
    }

    fun selectLocalTab(tab: LocalMediaTab) {
        _uiState.update { it.copy(localTab = tab) }
    }

    fun selectLocalSort(order: LocalSortOrder) {
        _uiState.update { it.copy(localSort = order) }
    }

    fun updateLocalFilter(query: String) {
        _uiState.update { it.copy(localFilterQuery = query) }
    }

    fun scanLocalMedia() {
        scope.launch {
            _uiState.update { it.copy(isScanningLocal = true) }
            val scanned = runCatching { platform.localScanner.scanDeviceMedia() }.getOrDefault(emptyList())
            if (scanned.isNotEmpty()) {
                repository.upsertTracks(scanned)
            }
            _uiState.update { it.copy(isScanningLocal = false) }
        }
    }

    fun pickFolderAndScan() {
        scope.launch {
            val folder = platform.systemHooks.pickLocalMediaFolder()
            if (!folder.isNullOrBlank()) {
                scanLocalMedia()
                _uiState.update { it.copy(statusMessage = "Scanned folder: $folder") }
            }
        }
    }

    fun openDownloadModal(track: MediaTrack) {
        _uiState.update { it.copy(downloadModalTrack = track) }
    }

    fun dismissDownloadModal() {
        _uiState.update { it.copy(downloadModalTrack = null) }
    }

    fun startDownload(track: MediaTrack, preset: DownloadPresetOption, destination: StorageDestination) {
        dismissDownloadModal()
        updateSettings(_uiState.value.settings.copy(storageDestination = destination))

        val taskId = "dl_${track.id}_${UUID.randomUUID().toString().take(6)}"
        val initialTask = DownloadTask(
            id = taskId,
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            thumbnailUrl = track.thumbnailUrl,
            formatLabel = preset.title,
            isVideo = preset.isVideo,
            expectedSizeLabel = preset.sizeEstimate,
            progressPercent = 2,
            status = DownloadStatus.QUEUED,
            storageDestination = destination,
        )

        val job = scope.launch {
            repository.upsertDownload(initialTask)
            val bundle = extractor.resolveStreams(track.sourceUrl.ifBlank { track.id }).getOrNull()
            val chosenPrimary = if (preset.isVideo) {
                bundle?.videoOptions?.firstOrNull {
                    it.containerExtension.equals(preset.container, ignoreCase = true)
                }?.url ?: bundle?.bestVideoUrl ?: ""
            } else {
                bundle?.audioOptions?.firstOrNull {
                    it.containerExtension.equals(preset.container, ignoreCase = true)
                }?.url ?: bundle?.bestAudioUrl ?: ""
            }
            val secondaryAudio = if (preset.isVideo && chosenPrimary.isNotBlank()) {
                bundle?.pairedAudioForVideoUrl
            } else {
                null
            }

            platform.downloadManager.enqueueDownload(
                task = initialTask,
                primaryStreamUrl = chosenPrimary,
                secondaryAudioStreamUrl = secondaryAudio,
                destination = destination,
            ).collect { event ->
                val pct = (event.progress * 100).toInt().coerceIn(0, 100)
                repository.updateDownloadState(
                    id = event.taskId,
                    progress = pct,
                    status = event.status,
                    savedPath = event.savedPath,
                    trackId = track.id,
                )
            }
        }
        activeDownloadJobs[taskId] = job
    }

    fun pauseOrResumeDownload(task: DownloadTask) {
        if (task.status == DownloadStatus.FAILED) {
            val track = _uiState.value.tracks.firstOrNull { it.id == task.trackId } ?: return
            startDownload(
                track = track,
                preset = DownloadPresetOption(
                    id = "retry",
                    title = task.formatLabel,
                    subtitle = "Retry",
                    sizeEstimate = task.expectedSizeLabel,
                    isVideo = task.isVideo,
                    container = if (task.isVideo) "webm" else "opus",
                ),
                destination = task.storageDestination,
            )
            return
        }
        platform.downloadManager.pauseDownload(task.id)
    }

    fun cancelDownload(task: DownloadTask) {
        platform.downloadManager.cancelDownload(task.id)
        activeDownloadJobs[task.id]?.cancel()
        scope.launch { repository.deleteDownload(task.id) }
    }

    fun deleteDownload(task: DownloadTask) {
        activeDownloadJobs[task.id]?.cancel()
        task.savedFilePath?.let { platform.downloadManager.deleteOfflineFile(it) }
        scope.launch {
            repository.deleteDownload(task.id)
            repository.markTrackOffline(task.trackId, null)
        }
    }

    fun getStorageDescription(): String =
        platform.downloadManager.getDefaultDownloadRootDescription(_uiState.value.settings.storageDestination)

    fun selectPlaylist(playlistId: String) {
        _uiState.update { it.copy(selectedPlaylistId = playlistId) }
    }

    fun openImportModal(open: Boolean) {
        _uiState.update { it.copy(showImportModal = open) }
    }

    fun openCreatePlaylistModal(trackToAdd: MediaTrack? = null) {
        _uiState.update { it.copy(showCreatePlaylistModal = true, playlistTargetTrack = trackToAdd) }
    }

    fun dismissCreatePlaylistModal() {
        _uiState.update { it.copy(showCreatePlaylistModal = false, playlistTargetTrack = null) }
    }

    fun createPlaylist(name: String) {
        val trackToAdd = _uiState.value.playlistTargetTrack
        dismissCreatePlaylistModal()
        scope.launch {
            val id = repository.createPlaylist(
                name = name,
                sourceLabel = "Local Playlist",
                initialTrackIds = listOfNotNull(trackToAdd?.id),
            )
            _uiState.update {
                it.copy(
                    selectedPlaylistId = id,
                    statusMessage = "Created playlist \"$name\"",
                )
            }
        }
    }

    fun addTrackToPlaylist(playlistId: String) {
        val target = _uiState.value.playlistTargetTrack ?: return
        dismissCreatePlaylistModal()
        scope.launch {
            repository.upsertTrack(target)
            repository.addTrackToPlaylist(playlistId, target.id)
            _uiState.update { it.copy(statusMessage = "Added \"${target.title}\" to playlist") }
        }
    }

    fun renamePlaylist(playlist: LocalPlaylist, newName: String) {
        scope.launch { repository.renamePlaylist(playlist.id, newName) }
    }

    fun deletePlaylist(playlist: LocalPlaylist) {
        scope.launch { repository.deletePlaylist(playlist.id) }
    }

    fun importPlaylistFromUrl(url: String) {
        openImportModal(false)
        scope.launch {
            _uiState.update { it.copy(statusMessage = "Extracting playlist...") }
            extractor.extractPlaylist(url).fold(
                onSuccess = { pl ->
                    repository.upsertTracks(pl.tracks)
                    val id = repository.createPlaylist(
                        name = pl.title,
                        sourceLabel = "Imported • ${pl.curator}",
                        initialTrackIds = pl.tracks.map { it.id },
                    )
                    _uiState.update {
                        it.copy(
                            selectedPlaylistId = id,
                            currentScreen = AppScreen.LIBRARY,
                            statusMessage = "Imported \"${pl.title}\" (${pl.tracks.size} tracks)",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusMessage = "Playlist import failed: ${err.message}") }
                },
            )
        }
    }

    fun pickAndImportTakeoutCsv() {
        scope.launch {
            val csv = platform.systemHooks.pickCsvFileContent()
            if (!csv.isNullOrBlank()) {
                importTakeoutCsvText(csv)
            }
        }
    }

    fun importTakeoutCsvText(csvText: String) {
        openImportModal(false)
        scope.launch {
            val ids = extractor.parseGoogleTakeoutCsv(csvText)
            if (ids.isEmpty()) {
                _uiState.update { it.copy(statusMessage = "No valid Video IDs found in CSV") }
                return@launch
            }
            repository.importTakeoutVideoIds(
                targetPlaylistId = CraftLocalRepository.LIKED_PLAYLIST_ID,
                videoIds = ids,
            )
            _uiState.update {
                it.copy(
                    selectedPlaylistId = CraftLocalRepository.LIKED_PLAYLIST_ID,
                    currentScreen = AppScreen.LIBRARY,
                    statusMessage = "Imported ${ids.size} Liked Songs from Takeout CSV",
                )
            }
            hydrateMissingMetadataInBackground()
        }
    }

    private fun hydrateMissingMetadataInBackground() {
        scope.launch {
            val needing = repository.getTracksNeedingHydration().take(15)
            for (stub in needing) {
                extractor.hydrateVideoId(stub.id).getOrNull()?.let { hydrated ->
                    repository.upsertTrack(hydrated.copy(isLiked = stub.isLiked))
                }
            }
        }
    }

    fun openExternalUrl(url: String) {
        platform.systemHooks.openExternalUrl(url)
        _uiState.update { it.copy(statusMessage = "Opening $url") }
    }

    fun close() {
        platform.mediaController.release()
        scope.cancel()
    }
}

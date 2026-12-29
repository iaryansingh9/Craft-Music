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
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 180,
    val playbackMode: PlaybackMode = PlaybackMode.AUDIO,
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

    init {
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
            )
        }
    }

    fun minimizeOverlayPlayer() {
        _uiState.update { st ->
            platform.systemHooks.setKeepScreenAwake(false)
            st.copy(currentScreen = st.previousNonOverlayScreen)
        }
    }

    fun updateSettings(updated: CraftSettings) {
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
        updateSettings(_uiState.value.settings.copy(offlineOnlyMode = enabled))
        _uiState.update {
            it.copy(
                statusMessage = if (enabled) "Offline Only mode enabled — playing saved & local files only" else "Online streaming re-enabled",
            )
        }
    }

    fun playTrack(track: MediaTrack, newQueue: List<MediaTrack>? = null, requestedMode: PlaybackMode? = null) {
        val st = _uiState.value
        if (st.settings.offlineOnlyMode && !track.isPlayableOffline) {
            _uiState.update {
                it.copy(statusMessage = "Offline Only active — download \"${track.title}\" first or disable Offline Only")
            }
            return
        }

        val targetMode = requestedMode ?: if (track.kind == MediaKind.VIDEO) PlaybackMode.VIDEO else PlaybackMode.AUDIO
        val updatedQueue = if (!newQueue.isNullOrEmpty()) newQueue else st.queue

        _uiState.update {
            it.copy(
                currentTrack = track,
                queue = updatedQueue,
                playbackMode = targetMode,
                durationSeconds = track.durationSeconds.coerceAtLeast(18),
                positionSeconds = 0,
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
                    platform.mediaController.playLocalOrOffline(track, filePath, targetMode)
                    return@launch
                }
            }

            _uiState.update { it.copy(isBuffering = true) }
            val result = extractor.resolveStreams(track.sourceUrl.ifBlank { track.id })
            result.fold(
                onSuccess = { bundle ->
                    val hydrated = bundle.track.copy(
                        isLiked = track.isLiked,
                        isOfflineAvailable = track.isOfflineAvailable,
                        offlineFilePath = track.offlineFilePath,
                    )
                    repository.upsertTrack(hydrated)
                    val streamUrl = if (targetMode == PlaybackMode.VIDEO) {
                        bundle.bestVideoUrl ?: bundle.bestAudioUrl
                    } else {
                        bundle.bestAudioUrl ?: bundle.bestVideoUrl
                    }
                    val paired = if (targetMode == PlaybackMode.VIDEO) bundle.pairedAudioForVideoUrl else null
                    if (!streamUrl.isNullOrBlank()) {
                        _uiState.update { it.copy(currentTrack = hydrated, isBuffering = false) }
                        platform.mediaController.playStream(hydrated, streamUrl, paired, targetMode)
                    } else {
                        _uiState.update { it.copy(isBuffering = false, statusMessage = "No playable stream URL extracted") }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            statusMessage = "Stream error (${err.message ?: "network restricted"}) — play a saved offline/local track",
                        )
                    }
                },
            )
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

    fun switchPlaybackMode(mode: PlaybackMode) {
        val current = _uiState.value.currentTrack ?: return
        if (mode == _uiState.value.playbackMode) return
        if (current.isLocal || current.isOfflineAvailable) {
            _uiState.update { it.copy(playbackMode = mode) }
            platform.mediaController.switchPlaybackMode(mode)
        } else {
            playTrack(current, _uiState.value.queue, mode)
        }
    }

    fun skipNext() {
        val st = _uiState.value
        val eligible = if (st.settings.offlineOnlyMode) st.queue.filter { it.isPlayableOffline } else st.queue
        if (eligible.isEmpty()) return
        val nextTrack = if (st.isShuffle && eligible.size > 1) {
            eligible.filter { it.id != st.currentTrack?.id }.random()
        } else {
            val idx = eligible.indexOfFirst { it.id == st.currentTrack?.id }
            eligible[(idx + 1).mod(eligible.size)]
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
            val result = extractor.search(cleaned, filter)
            result.fold(
                onSuccess = { remoteTracks ->
                    if (remoteTracks.isNotEmpty()) {
                        repository.upsertTracks(remoteTracks)
                    }
                    val fallbackLocal = _uiState.value.tracks.filter {
                        it.title.contains(cleaned, ignoreCase = true) ||
                            it.artist.contains(cleaned, ignoreCase = true)
                    }
                    val combined = remoteTracks.ifEmpty { fallbackLocal }
                    _uiState.update { it.copy(searchResults = combined, isSearching = false) }
                },
                onFailure = {
                    val offlineMatches = _uiState.value.tracks.filter {
                        it.title.contains(cleaned, ignoreCase = true) ||
                            it.artist.contains(cleaned, ignoreCase = true) ||
                            it.mood.contains(cleaned, ignoreCase = true)
                    }
                    _uiState.update {
                        it.copy(
                            searchResults = offlineMatches,
                            isSearching = false,
                            statusMessage = "Showing local & cached matches for \"$cleaned\"",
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
        scope.launch {
            extractor.getHomeFeed().fold(
                onSuccess = { fetched ->
                    if (fetched.isNotEmpty()) {
                        repository.upsertTracks(fetched)
                        _uiState.update { it.copy(statusMessage = "Refreshed ${fetched.size} trending tracks") }
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(statusMessage = "Using cached & local library feed") }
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
            _uiState.update { it.copy(statusMessage = "Extracting YouTube playlist...") }
            extractor.extractPlaylist(url).fold(
                onSuccess = { pl ->
                    repository.upsertTracks(pl.tracks)
                    val id = repository.createPlaylist(
                        name = pl.title,
                        sourceLabel = "YT Import • ${pl.curator}",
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
                _uiState.update { it.copy(statusMessage = "No valid YouTube Video IDs found in CSV") }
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

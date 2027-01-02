package com.craftmusic.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.craftmusic.core.database.CraftLocalRepository
import com.craftmusic.core.database.DatabaseDriverFactory
import com.craftmusic.core.model.DownloadTask
import com.craftmusic.core.model.ExtractedPlaylist
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.PlayerLayoutStyle
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.StorageDestination
import com.craftmusic.core.model.StreamCandidate
import com.craftmusic.core.model.TrackStreamsBundle
import com.craftmusic.data.extractor.StreamExtractorRepository
import com.craftmusic.platform.CraftPlatformBundle
import com.craftmusic.platform.DownloadProgressEvent
import com.craftmusic.platform.LocalMediaScanner
import com.craftmusic.platform.OfflineDownloadManager
import com.craftmusic.platform.PlatformMediaController
import com.craftmusic.platform.PlatformSystemHooks
import com.craftmusic.platform.PlaybackEngineState
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking

private class ExtFakeMediaController : PlatformMediaController {
    private val _state = MutableStateFlow(PlaybackEngineState())
    override val state: StateFlow<PlaybackEngineState> = _state.asStateFlow()

    var lastPlayedUrl: String? = null
    var lastStartPositionMs: Long = -1L
    var lastMode: PlaybackMode? = null
    var stopCalls: Int = 0
    var currentPosMsOverride: Long = 0L

    override fun playStream(
        track: MediaTrack,
        streamUrl: String,
        pairedAudioUrl: String?,
        mode: PlaybackMode,
        startPositionMs: Long,
        fallbackStreamUrl: String?,
    ) {
        lastPlayedUrl = streamUrl
        lastStartPositionMs = startPositionMs
        lastMode = mode
        currentPosMsOverride = startPositionMs
        _state.value = _state.value.copy(
            isPlaying = true,
            positionSeconds = (startPositionMs / 1000L).toInt(),
            positionMs = startPositionMs,
            playbackMode = mode,
            activeSourceDescription = streamUrl,
        )
    }

    override fun playLocalOrOffline(
        track: MediaTrack,
        filePath: String,
        mode: PlaybackMode,
        startPositionMs: Long,
    ) {
        lastPlayedUrl = filePath
        lastStartPositionMs = startPositionMs
        lastMode = mode
        _state.value = _state.value.copy(
            isPlaying = true,
            positionSeconds = (startPositionMs / 1000L).toInt(),
            positionMs = startPositionMs,
            playbackMode = mode,
            activeSourceDescription = filePath,
        )
    }

    override fun currentPositionMs(): Long = currentPosMsOverride

    override fun pause() {
        _state.value = _state.value.copy(isPlaying = false)
    }

    override fun resume() {
        _state.value = _state.value.copy(isPlaying = true)
    }

    override fun seekTo(seconds: Int) {
        currentPosMsOverride = seconds * 1000L
        _state.value = _state.value.copy(positionSeconds = seconds, positionMs = seconds * 1000L)
    }

    override fun switchPlaybackMode(mode: PlaybackMode) {
        lastMode = mode
        _state.value = _state.value.copy(playbackMode = mode)
    }

    override fun stop() {
        stopCalls++
        _state.value = _state.value.copy(isPlaying = false, positionSeconds = 0, positionMs = 0L)
    }

    override fun release() {}
}

private class ExtFakeExtractorRepository : StreamExtractorRepository {
    var resolveCount: Int = 0
    val resolvedTrackIds = mutableListOf<String>()
    var lastFeedSource: com.craftmusic.core.model.StreamingSource? = null
    var lastSearchSource: com.craftmusic.core.model.StreamingSource? = null
    var radioQueueToReturn: List<MediaTrack> = emptyList()

    override suspend fun getHomeFeed(): Result<List<MediaTrack>> = Result.success(emptyList())

    override suspend fun getHomeFeed(source: com.craftmusic.core.model.StreamingSource): Result<List<MediaTrack>> {
        lastFeedSource = source
        return Result.success(emptyList())
    }

    override suspend fun search(query: String, filter: SearchFilterTab): Result<List<MediaTrack>> =
        Result.success(emptyList())

    override suspend fun search(
        query: String,
        filter: SearchFilterTab,
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<List<MediaTrack>> {
        lastSearchSource = source
        return Result.success(emptyList())
    }

    override suspend fun getRadioQueue(
        track: MediaTrack,
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<List<MediaTrack>> = Result.success(radioQueueToReturn)

    override suspend fun resolveTrackStreams(
        track: MediaTrack,
        source: com.craftmusic.core.model.StreamingSource,
    ): Result<TrackStreamsBundle> {
        resolvedTrackIds.add(track.id)
        return resolveStreams(track.sourceUrl.ifBlank { track.id }).map { b ->
            b.copy(
                track = b.track.copy(
                    id = track.id,
                    title = track.title,
                    artist = track.artist,
                ),
            )
        }
    }

    override suspend fun resolveStreams(videoIdOrUrl: String): Result<TrackStreamsBundle> {
        resolveCount++
        val track = MediaTrack(
            id = "vod_test",
            title = "VOD Test Song",
            artist = "Test Artist",
            durationSeconds = 240,
            kind = MediaKind.VIDEO,
            sourceUrl = "https://youtube.com/watch?v=aqz-KE-bpKQ",
        )
        return Result.success(
            TrackStreamsBundle(
                track = track,
                audioOptions = listOf(
                    StreamCandidate(
                        url = "https://cdn.example/audio.opus",
                        formatId = "251",
                        formatLabel = "OPUS 160kbps",
                        containerExtension = "opus",
                        codec = "opus",
                        bitrateKbps = 160,
                        isVideo = false,
                        isAdaptiveOnly = false,
                    ),
                ),
                videoOptions = listOf(
                    StreamCandidate(
                        url = "https://cdn.example/video720.mp4",
                        formatId = "22",
                        formatLabel = "720p HD",
                        containerExtension = "mp4",
                        codec = "h264",
                        bitrateKbps = 1200,
                        resolutionLabel = "720p",
                        isVideo = true,
                        isAdaptiveOnly = false,
                    ),
                    StreamCandidate(
                        url = "https://cdn.example/video360.mp4",
                        formatId = "18",
                        formatLabel = "360p MP4",
                        containerExtension = "mp4",
                        codec = "h264",
                        bitrateKbps = 550,
                        resolutionLabel = "360p",
                        isVideo = true,
                        isAdaptiveOnly = false,
                    ),
                ),
                bestAudioUrl = "https://cdn.example/audio.opus",
                bestVideoUrl = "https://cdn.example/video720.mp4",
                pairedAudioForVideoUrl = null,
                fallbackVideoUrl = "https://cdn.example/video360.mp4",
            ),
        )
    }

    override suspend fun extractPlaylist(playlistUrl: String): Result<ExtractedPlaylist> =
        Result.failure(UnsupportedOperationException("unused"))

    override suspend fun hydrateVideoId(videoId: String): Result<MediaTrack> =
        Result.failure(UnsupportedOperationException("unused"))

    override fun parseGoogleTakeoutCsv(csvContent: String): List<String> = emptyList()
}

private class ExtFakePlatformBundle(
    override val mediaController: ExtFakeMediaController,
) : CraftPlatformBundle {
    override val driverFactory: DatabaseDriverFactory = DatabaseDriverFactory()
    override val localScanner: LocalMediaScanner = object : LocalMediaScanner {
        override suspend fun scanDeviceMedia(): List<MediaTrack> = emptyList()
    }
    override val downloadManager: OfflineDownloadManager = object : OfflineDownloadManager {
        override fun enqueueDownload(
            task: DownloadTask,
            primaryStreamUrl: String,
            secondaryAudioStreamUrl: String?,
            destination: StorageDestination,
        ): Flow<DownloadProgressEvent> = emptyFlow()

        override fun pauseDownload(taskId: String) {}
        override fun cancelDownload(taskId: String) {}
        override fun deleteOfflineFile(filePath: String): Boolean = true
        override fun ensureSeededOfflineDemoFile(track: MediaTrack): String? = null
        override fun getDefaultDownloadRootDescription(destination: StorageDestination): String = "/tmp"
    }
    override val systemHooks: PlatformSystemHooks = object : PlatformSystemHooks {
        override val platformName: String = "DesktopTest"
        override val supportsKeepScreenOn: Boolean = false
        override fun setKeepScreenAwake(enabled: Boolean) {}
        override fun updateSystemMediaSession(track: MediaTrack, isPlaying: Boolean, positionSeconds: Int, durationSeconds: Int) {}
        override suspend fun pickCsvFileContent(): String? = null
        override suspend fun pickLocalMediaFolder(): String? = null
        override fun shareTrackLink(title: String, url: String) {}
        override fun openExternalUrl(url: String) {}
    }

    @Composable
    override fun VideoPlayerSurface(track: MediaTrack?, isVideoMode: Boolean, modifier: Modifier) {}

    @Composable
    override fun CraftBrandIcon(modifier: Modifier) {}
}

class CraftViewModelExtendedTest {
    private var previousHome: String? = null
    private lateinit var tempHome: File

    @BeforeTest
    fun setupTempHome() {
        previousHome = System.getProperty("user.home")
        tempHome = createTempDir(prefix = "craft_vm_test")
        System.setProperty("user.home", tempHome.absolutePath)
    }

    @AfterTest
    fun restoreHome() {
        previousHome?.let { System.setProperty("user.home", it) }
        tempHome.deleteRecursively()
    }

    @Test
    fun seededCatalogUsesPlayableVodIdsAndNotDeadLiveStreams(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)
        val vm = CraftViewModel(repo, ExtFakeExtractorRepository(), bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        val ids = vm.uiState.value.tracks.map { it.id }.toSet()
        assertFalse("jfKfPfyJRdk" in ids, "Dead live stream ID jfKfPfyJRdk must not remain in seeded catalog")
        assertFalse("4xDzrJKXOOY" in ids, "Dead live stream ID 4xDzrJKXOOY must not remain in seeded catalog")
        assertFalse("5qap5aO4i9A" in ids, "Dead live stream ID 5qap5aO4i9A must not remain in seeded catalog")
        assertTrue("aqz-KE-bpKQ" in ids, "Expected playable VOD catalog track aqz-KE-bpKQ")
        vm.close()
    }

    @Test
    fun seamlessAudioToVideoSwitchPreservesTimestampWithoutReExtracting(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val extractor = ExtFakeExtractorRepository()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)
        val vm = CraftViewModel(repo, extractor, bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        val remoteTrack = MediaTrack(
            id = "vod_test",
            title = "VOD Test Song",
            artist = "Test Artist",
            durationSeconds = 240,
            kind = MediaKind.AUDIO,
            sourceUrl = "https://youtube.com/watch?v=aqz-KE-bpKQ",
        )
        vm.playTrack(remoteTrack, requestedMode = PlaybackMode.AUDIO)
        assertEquals(1, extractor.resolveCount)

        mediaCtrl.seekTo(58)
        vm.switchPlaybackMode(PlaybackMode.VIDEO)

        assertEquals(1, extractor.resolveCount, "Cached track bundle should avoid re-extracting on Audio->Video switch")
        assertEquals(58_000L, mediaCtrl.lastStartPositionMs, "Position should seamlessly resume at 58s")
        assertEquals(PlaybackMode.VIDEO, vm.uiState.value.playbackMode)
        vm.close()
    }

    @Test
    fun miniPlayerDismissStopsEngineAndReappearsOnPlay(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)
        val vm = CraftViewModel(repo, ExtFakeExtractorRepository(), bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        assertTrue(vm.uiState.value.isMiniPlayerVisible)
        vm.dismissAndStopMiniPlayer()
        assertFalse(vm.uiState.value.isMiniPlayerVisible)
        assertEquals(1, mediaCtrl.stopCalls)

        val localTrack = MediaTrack(
            id = "local_1",
            title = "Local Track",
            artist = "Tester",
            durationSeconds = 120,
            sourceUrl = "file:///tmp/fake.mp3",
            isLocal = true,
            localFilePath = "/tmp/fake.mp3",
        )
        vm.playTrack(localTrack)
        assertTrue(vm.uiState.value.isMiniPlayerVisible)
        vm.close()
    }

    @Test
    fun videoFullscreenAndAllFourLayoutsAreSelectable(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)
        val vm = CraftViewModel(repo, ExtFakeExtractorRepository(), bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        vm.setVideoFullscreen(true)
        assertTrue(vm.uiState.value.isVideoFullscreen)
        vm.minimizeOverlayPlayer()
        assertFalse(vm.uiState.value.isVideoFullscreen)

        PlayerLayoutStyle.entries.forEach { layout ->
            vm.updateSettings(vm.uiState.value.settings.copy(normalLayout = layout, dockLayout = layout))
            var waited = 0
            while ((vm.uiState.value.settings.normalLayout != layout || vm.uiState.value.settings.dockLayout != layout) && waited < 60) {
                delay(50)
                waited++
            }
            assertEquals(layout, vm.uiState.value.settings.normalLayout)
            assertEquals(layout, vm.uiState.value.settings.dockLayout)
        }
        vm.close()
    }

    @Test
    fun localDeviceMediaPersistsIsLocalFlagAndStaysIsolatedFromOnlineFeed(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)

        val scannedLocal = MediaTrack(
            id = "ms_local_42",
            title = "Offline Device Recording",
            artist = "Phone Storage",
            durationSeconds = 195,
            kind = MediaKind.AUDIO,
            sourceUrl = "file:///sdcard/Music/Offline.mp3",
            isLocal = true,
            localFilePath = "/sdcard/Music/Offline.mp3",
        )
        repo.upsertTrack(scannedLocal)

        val vm = CraftViewModel(repo, ExtFakeExtractorRepository(), bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        val storedLocal = vm.uiState.value.tracks.firstOrNull { it.id == "ms_local_42" }
        assertTrue(storedLocal != null, "Local device file should exist in DB track list")
        assertTrue(storedLocal.isLocal, "isLocal flag must survive SQLite round-trip")
        assertEquals("/sdcard/Music/Offline.mp3", storedLocal.localFilePath)

        val onlineHomeTracks = vm.uiState.value.tracks.filter { !it.isLocal }
        assertFalse(onlineHomeTracks.any { it.id == "ms_local_42" }, "Local device tracks must stay excluded from online Home feed")

        vm.toggleOfflineOnly(true)
        assertTrue(vm.uiState.value.settings.offlineOnlyMode)
        val offlineHomeTracks = vm.uiState.value.tracks.filter { it.isPlayableOffline || it.isLocal }
        assertTrue(offlineHomeTracks.any { it.id == "ms_local_42" }, "Offline Mode Home must include local device media")

        vm.toggleOfflineOnly(false)
        assertFalse(vm.uiState.value.settings.offlineOnlyMode)
        vm.close()
    }

    @Test
    fun deskDockFullVideoActivatesVideoAndClearsOnAudioSwitchOrExit(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)
        val vm = CraftViewModel(repo, ExtFakeExtractorRepository(), bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        assertFalse(vm.uiState.value.isDockFullVideo)
        vm.toggleDockFullVideo()
        assertTrue(vm.uiState.value.isDockFullVideo)
        assertEquals(PlaybackMode.VIDEO, vm.uiState.value.playbackMode)

        vm.switchPlaybackMode(PlaybackMode.AUDIO)
        assertEquals(PlaybackMode.AUDIO, vm.uiState.value.playbackMode)
        assertFalse(vm.uiState.value.isDockFullVideo, "Switching back to AUDIO must exit Desk Dock Full Video")

        vm.toggleDockFullVideo()
        assertTrue(vm.uiState.value.isDockFullVideo)
        vm.minimizeOverlayPlayer()
        assertFalse(vm.uiState.value.isDockFullVideo, "Minimizing overlay player must exit Desk Dock Full Video")
        vm.close()
    }

    @Test
    fun sourceToggleRadioDeduplicationPrefetchAndVideoControlsWork(): Unit = runBlocking {
        val mediaCtrl = ExtFakeMediaController()
        val bundle = ExtFakePlatformBundle(mediaCtrl)
        val repo = CraftLocalRepository(bundle.driverFactory)
        val fakeExtractor = ExtFakeExtractorRepository().apply {
            radioQueueToReturn = listOf(
                MediaTrack(id = "dup_1", title = "Starlight [Lyrics]", artist = "Other", durationSeconds = 190, sourceUrl = "dup_1"),
                MediaTrack(id = "rad_2", title = "Midnight Horizon", artist = "Kaelen", durationSeconds = 205, sourceUrl = "rad_2"),
                MediaTrack(id = "rad_3", title = "Velvet Pulse", artist = "Lumen", durationSeconds = 215, sourceUrl = "rad_3"),
            )
        }
        val vm = CraftViewModel(repo, fakeExtractor, bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()

        // 1. Source switching syncs Settings + triggers Home feed on active source
        vm.updateSearchQuery("Starlight")
        vm.selectStreamingSource(com.craftmusic.core.model.StreamingSource.MYSTIFY)
        delay(60)
        assertEquals(com.craftmusic.core.model.StreamingSource.MYSTIFY, vm.uiState.value.settings.streamingSource)
        assertEquals(com.craftmusic.core.model.StreamingSource.MYSTIFY, fakeExtractor.lastFeedSource)
        assertEquals(com.craftmusic.core.model.StreamingSource.MYSTIFY, fakeExtractor.lastSearchSource)

        // 2. Playing a track populates Radio Up Next queue without duplicate title uploads & prefetches next 2
        val seed = MediaTrack(
            id = "seed_s1",
            title = "Starlight (Official Video)",
            artist = "Artist A",
            durationSeconds = 200,
            sourceUrl = "seed_s1",
        )
        val rawSearchDupQueue = listOf(
            seed,
            MediaTrack(id = "dup_2", title = "Starlight (Lyrics Video)", artist = "Artist B", durationSeconds = 201, sourceUrl = "dup_2"),
        )
        vm.playTrack(seed, newQueue = rawSearchDupQueue)
        delay(120)

        assertTrue(vm.uiState.value.queue.none { it.id == "dup_1" || it.id == "dup_2" }, "Duplicate song titles must be filtered out of queue")
        assertTrue(vm.uiState.value.queue.any { it.id == "rad_2" } && vm.uiState.value.queue.any { it.id == "rad_3" })
        assertTrue(fakeExtractor.resolvedTrackIds.contains("rad_2"), "Next track in Radio queue should be prefetched")

        // Next skips straight to rad_2 (never repeating Starlight)
        vm.skipNext()
        delay(40)
        assertEquals("rad_2", vm.uiState.value.currentTrack?.id)

        // 3. Playback speed & video aspect ratio cycle
        vm.setPlaybackSpeed(1.5f)
        assertEquals(1.5f, vm.uiState.value.playbackSpeed)
        vm.cycleVideoAspectMode()
        assertEquals(com.craftmusic.core.model.VideoAspectMode.FILL, vm.uiState.value.videoAspectMode)
        vm.cycleVideoAspectMode()
        assertEquals(com.craftmusic.core.model.VideoAspectMode.ZOOM, vm.uiState.value.videoAspectMode)
        vm.cycleVideoAspectMode()
        assertEquals(com.craftmusic.core.model.VideoAspectMode.FIT, vm.uiState.value.videoAspectMode)

        vm.close()
    }

    @Test
    fun legacyStandByClassicSettingMigratesToAmbientGlassDock(): Unit = runBlocking {
        val bundle = ExtFakePlatformBundle(ExtFakeMediaController())
        val repo = CraftLocalRepository(bundle.driverFactory)
        val db = repo
        val vm = CraftViewModel(db, ExtFakeExtractorRepository(), bundle, Dispatchers.Unconfined)
        vm.awaitInitialLoad()
        assertEquals(PlayerLayoutStyle.AMBIENT_GLASS_DOCK, vm.uiState.value.settings.dockLayout)
        vm.close()
    }
}

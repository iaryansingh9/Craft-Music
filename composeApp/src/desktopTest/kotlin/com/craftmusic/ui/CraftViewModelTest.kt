package com.craftmusic.ui

import com.craftmusic.core.database.CraftLocalRepository
import com.craftmusic.core.model.AppScreen
import com.craftmusic.core.model.CraftThemeId
import com.craftmusic.core.model.ExtractedPlaylist
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.PlayerLayoutStyle
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.core.model.SurfaceStyle
import com.craftmusic.core.model.TrackStreamsBundle
import com.craftmusic.data.extractor.StreamExtractorRepository
import com.craftmusic.platform.DesktopPlatformBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class FakeExtractorRepository : StreamExtractorRepository {
    override suspend fun getHomeFeed(): Result<List<MediaTrack>> = Result.success(emptyList())
    override suspend fun search(query: String, filter: SearchFilterTab): Result<List<MediaTrack>> = Result.success(emptyList())
    override suspend fun resolveStreams(videoIdOrUrl: String): Result<TrackStreamsBundle> =
        Result.failure(IllegalStateException("Offline test environment"))
    override suspend fun extractPlaylist(playlistUrl: String): Result<ExtractedPlaylist> =
        Result.failure(IllegalStateException("Offline test environment"))
    override suspend fun hydrateVideoId(videoId: String): Result<MediaTrack> =
        Result.failure(IllegalStateException("Offline test environment"))
    override fun parseGoogleTakeoutCsv(csvContent: String): List<String> = listOf("dQw4w9WgXcQ")
}

class CraftViewModelTest {

    @Test
    fun settingsDefaultsNavigationAndOfflinePlaybackWork() = runBlocking {
        val bundle = DesktopPlatformBundle()
        val repo = CraftLocalRepository(bundle.driverFactory)
        val vm = CraftViewModel(
            repository = repo,
            extractor = FakeExtractorRepository(),
            platform = bundle,
            mainDispatcher = Dispatchers.Unconfined,
        )

        vm.awaitInitialLoad()
        val initial = vm.uiState.value
        assertTrue(initial.tracks.isNotEmpty(), "Expected seeded tracks")
        assertEquals(65, initial.settings.blurIntensityPercent)
        assertEquals(PlayerLayoutStyle.YT_CLEAN, initial.settings.normalLayout)
        assertEquals(PlayerLayoutStyle.AMBIENT_GLASS_DOCK, initial.settings.dockLayout)
        assertEquals(SurfaceStyle.LIQUID_BLUR, initial.settings.surfaceStyle)

        // Theme persistence check (including Pure Native Black)
        vm.updateSettings(initial.settings.copy(themeId = CraftThemeId.PURE_NATIVE_BLACK))
        delay(50)
        assertEquals(CraftThemeId.PURE_NATIVE_BLACK, vm.uiState.value.settings.themeId)

        // Navigation + Minimize restoration check (Home -> Now Playing -> Minimize -> Home)
        vm.navigate(AppScreen.LIBRARY)
        vm.navigate(AppScreen.NOW_PLAYING)
        assertEquals(AppScreen.NOW_PLAYING, vm.uiState.value.currentScreen)
        vm.minimizeOverlayPlayer()
        assertEquals(AppScreen.LIBRARY, vm.uiState.value.currentScreen)

        // Offline Only enforcement check
        vm.toggleOfflineOnly(true)
        val onlineOnlyTrack = MediaTrack(
            id = "online_test_1",
            sourceUrl = "https://youtube.com/watch?v=dQw4w9WgXcQ",
            title = "Remote Track",
            artist = "Test",
            durationSeconds = 180,
            kind = MediaKind.AUDIO,
            isOfflineAvailable = false,
            isLocal = false,
        )
        vm.playTrack(onlineOnlyTrack)
        assertNotNull(vm.uiState.value.statusMessage)

        // Offline saved track plays immediately
        val offlineTrack = initial.tracks.firstOrNull { it.isPlayableOffline }
            ?: initial.tracks.first().copy(isOfflineAvailable = true)
        vm.playTrack(offlineTrack, requestedMode = PlaybackMode.AUDIO)
        delay(60)
        assertTrue(vm.uiState.value.isPlaying, "Offline track should begin playing cleanly")

        // Settings -> About page & developer metadata verification
        vm.navigate(AppScreen.SETTINGS)
        vm.navigate(AppScreen.ABOUT)
        assertEquals(AppScreen.ABOUT, vm.uiState.value.currentScreen)
        assertEquals("AryanCraft", com.craftmusic.ui.screens.CraftAboutInfo.DEVELOPER_NAME)
        assertEquals("iaryansingh9", com.craftmusic.ui.screens.CraftAboutInfo.GITHUB_USERNAME)
        assertTrue(com.craftmusic.ui.screens.CraftAboutInfo.WEBSITE_URL != com.craftmusic.ui.screens.CraftAboutInfo.GITHUB_PROFILE_URL)

        vm.close()
    }
}

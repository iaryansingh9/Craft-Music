package com.craftmusic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.AmbientColors
import com.craftmusic.core.model.AppScreen
import com.craftmusic.platform.CraftPlatformBundle
import com.craftmusic.ui.components.DesktopSidebar
import com.craftmusic.ui.components.MobileBottomNavBar
import com.craftmusic.ui.components.PersistentPlayerBar
import com.craftmusic.ui.modals.CreateOrPickPlaylistModal
import com.craftmusic.ui.modals.DownloadFormatModal
import com.craftmusic.ui.modals.ImportYouTubeModal
import com.craftmusic.ui.screens.AboutScreen
import com.craftmusic.ui.screens.DeskDockScreen
import com.craftmusic.ui.screens.DownloadsScreen
import com.craftmusic.ui.screens.HomeScreen
import com.craftmusic.ui.screens.LibraryScreen
import com.craftmusic.ui.screens.LocalMediaScreen
import com.craftmusic.ui.screens.NowPlayingScreen
import com.craftmusic.ui.screens.SearchScreen
import com.craftmusic.ui.screens.SettingsScreen
import com.craftmusic.ui.theme.AmbientLightingBackdrop
import com.craftmusic.ui.theme.AmbientPaletteExtractor
import com.craftmusic.ui.theme.CraftMusicTheme
import com.craftmusic.ui.theme.LocalCraftPalette

@Composable
fun CraftMusicApp(
    viewModel: CraftViewModel,
    platformBundle: CraftPlatformBundle,
    isDesktop: Boolean,
) {
    val state by viewModel.uiState.collectAsState()
    val activeAmbient = state.currentTrack?.let { AmbientPaletteExtractor.extractForTrack(it) }
        ?: AmbientColors(0xFF4F6DF5, 0xFF2ED3B7, 0xFF0A1432)

    CraftMusicTheme(
        themeId = state.settings.themeId,
        surfaceStyle = state.settings.surfaceStyle,
        blurPercent = state.settings.blurIntensityPercent,
        dynamicAmbient = state.currentScreen == AppScreen.NOW_PLAYING || state.currentScreen == AppScreen.DESK_DOCK,
        ambientColors = activeAmbient,
    ) {
        val palette = LocalCraftPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgPrimary)
                .then(if (!isDesktop) Modifier.safeDrawingPadding() else Modifier),
        ) {
            AmbientLightingBackdrop(
                intensityMultiplier = if (state.currentScreen == AppScreen.NOW_PLAYING || state.currentScreen == AppScreen.DESK_DOCK) 1.0f else 0.16f,
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useDesktopChrome = maxWidth >= 820.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useDesktopChrome && state.currentScreen != AppScreen.NOW_PLAYING && state.currentScreen != AppScreen.DESK_DOCK) {
                        DesktopSidebar(
                            currentScreen = state.currentScreen,
                            offlineOnly = state.settings.offlineOnlyMode,
                            onNavigate = { viewModel.navigate(it) },
                            onOpenNowPlaying = { viewModel.navigate(AppScreen.NOW_PLAYING) },
                            onOpenDeskDock = { viewModel.navigate(AppScreen.DESK_DOCK) },
                            brandIcon = { mod -> platformBundle.CraftBrandIcon(mod) },
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (state.currentScreen) {
                                AppScreen.HOME -> {
                                    val homeTracks = if (state.settings.offlineOnlyMode) {
                                        state.tracks.filter { it.isPlayableOffline || it.isLocal }
                                    } else {
                                        state.tracks.filter { !it.isLocal }
                                    }
                                    HomeScreen(
                                        tracks = homeTracks,
                                        playlists = state.playlists,
                                        activeTrackId = state.currentTrack?.id,
                                        isOfflineOnly = state.settings.offlineOnlyMode,
                                        streamingSource = state.settings.streamingSource,
                                        onPlayTrack = { track, q -> viewModel.playTrack(track, q) },
                                        onOpenSearch = { viewModel.navigate(AppScreen.SEARCH) },
                                        onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) },
                                        onOpenDeskDock = { viewModel.navigate(AppScreen.DESK_DOCK) },
                                        onOpenLocalMedia = { viewModel.navigate(AppScreen.LOCAL) },
                                        onSelectStreamingSource = { viewModel.selectStreamingSource(it) },
                                        onToggleOfflineOnly = { enabled -> viewModel.toggleOfflineOnly(enabled) },
                                        onRefreshFeed = { viewModel.refreshHomeFeed() },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onDownloadClick = { viewModel.openDownloadModal(it) },
                                        onOpenPlaylist = { pl ->
                                            viewModel.selectPlaylist(pl.id)
                                            viewModel.navigate(AppScreen.LIBRARY)
                                        },
                                        onAddToPlaylist = { viewModel.openCreatePlaylistModal(it) },
                                        brandIcon = { mod -> platformBundle.CraftBrandIcon(mod) },
                                    )
                                }

                                AppScreen.SEARCH -> {
                                    SearchScreen(
                                        query = state.searchQuery,
                                        selectedFilter = state.searchFilter,
                                        results = state.searchResults,
                                        searchHistory = state.searchHistory,
                                        isSearching = state.isSearching,
                                        isOfflineOnly = state.settings.offlineOnlyMode,
                                        activeTrackId = state.currentTrack?.id,
                                        onQueryChange = { viewModel.updateSearchQuery(it) },
                                        onSubmitSearch = { viewModel.submitSearch(it) },
                                        onSelectFilter = { viewModel.selectSearchFilter(it) },
                                        onDeleteHistoryItem = { viewModel.deleteSearchHistoryItem(it) },
                                        onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                                        onDownloadClick = { viewModel.openDownloadModal(it) },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onAddToPlaylist = { viewModel.openCreatePlaylistModal(it) },
                                    )
                                }

                                AppScreen.LOCAL -> {
                                    LocalMediaScreen(
                                        localTracks = state.tracks.filter { it.isLocal || it.isPlayableOffline },
                                        selectedTab = state.localTab,
                                        sortOrder = state.localSort,
                                        filterQuery = state.localFilterQuery,
                                        isScanning = state.isScanningLocal,
                                        supportsFolderPicker = isDesktop,
                                        activeTrackId = state.currentTrack?.id,
                                        onSelectTab = { viewModel.selectLocalTab(it) },
                                        onSelectSort = { viewModel.selectLocalSort(it) },
                                        onFilterQueryChange = { viewModel.updateLocalFilter(it) },
                                        onRescan = { viewModel.scanLocalMedia() },
                                        onPickFolder = { viewModel.pickFolderAndScan() },
                                        onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onAddToPlaylist = { viewModel.openCreatePlaylistModal(it) },
                                    )
                                }

                                AppScreen.LIBRARY -> {
                                    LibraryScreen(
                                        playlists = state.playlists,
                                        allTracks = state.tracks,
                                        selectedPlaylistId = state.selectedPlaylistId,
                                        activeTrackId = state.currentTrack?.id,
                                        isOfflineOnly = state.settings.offlineOnlyMode,
                                        onSelectPlaylist = { viewModel.selectPlaylist(it) },
                                        onOpenCreatePlaylist = { viewModel.openCreatePlaylistModal(null) },
                                        onOpenImportModal = { viewModel.openImportModal(true) },
                                        onRenamePlaylist = { pl, name -> viewModel.renamePlaylist(pl, name) },
                                        onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                        onPlayTrack = { t, q -> viewModel.playTrack(t, q) },
                                        onDownloadClick = { viewModel.openDownloadModal(it) },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                    )
                                }

                                AppScreen.DOWNLOADS -> {
                                    DownloadsScreen(
                                        downloads = state.downloads,
                                        offlineTracks = state.tracks.filter { it.isPlayableOffline },
                                        isOfflineOnly = state.settings.offlineOnlyMode,
                                        storageSummary = viewModel.getStorageDescription(),
                                        activeTrackId = state.currentTrack?.id,
                                        onToggleOfflineOnly = { viewModel.toggleOfflineOnly(it) },
                                        onPauseOrResume = { viewModel.pauseOrResumeDownload(it) },
                                        onCancelTask = { viewModel.cancelDownload(it) },
                                        onDeleteTask = { viewModel.deleteDownload(it) },
                                        onPlayOfflineTrack = { viewModel.playTrack(it) },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                    )
                                }

                                AppScreen.SETTINGS -> {
                                    SettingsScreen(
                                        settings = state.settings,
                                        onUpdateSettings = { viewModel.updateSettings(it) },
                                        onSelectStreamingSource = { viewModel.selectStreamingSource(it) },
                                        onOpenImportModal = { viewModel.openImportModal(true) },
                                        onOpenAbout = { viewModel.navigate(AppScreen.ABOUT) },
                                    )
                                }

                                AppScreen.ABOUT -> {
                                    AboutScreen(
                                        onBackToSettings = { viewModel.navigate(AppScreen.SETTINGS) },
                                        onOpenUrl = { url -> viewModel.openExternalUrl(url) },
                                        brandIcon = { mod -> platformBundle.CraftBrandIcon(mod) },
                                    )
                                }

                                AppScreen.NOW_PLAYING, AppScreen.DESK_DOCK -> {
                                    // Handled cleanly as full-screen animated overlay below
                                }
                            }
                        }

                        if (state.isMiniPlayerVisible && state.currentScreen != AppScreen.NOW_PLAYING && state.currentScreen != AppScreen.DESK_DOCK) {
                            PersistentPlayerBar(
                                track = state.currentTrack,
                                isPlaying = state.isPlaying,
                                positionSeconds = state.positionSeconds,
                                durationSeconds = state.durationSeconds,
                                playbackMode = state.playbackMode,
                                waveStyle = state.settings.normalWaveStyle,
                                isCompactMobile = !useDesktopChrome,
                                onTogglePlay = { viewModel.togglePlayPause() },
                                onPrevious = { viewModel.skipPrevious() },
                                onNext = { viewModel.skipNext() },
                                onSeekFraction = { viewModel.seekToFraction(it) },
                                onMaximize = { viewModel.navigate(AppScreen.NOW_PLAYING) },
                                onOpenDeskDock = { viewModel.navigate(AppScreen.DESK_DOCK) },
                                onDismissMiniPlayer = { viewModel.dismissAndStopMiniPlayer() },
                            )
                        }
                        if (!useDesktopChrome) {
                            MobileBottomNavBar(
                                currentScreen = state.currentScreen,
                                onNavigate = { viewModel.navigate(it) },
                            )
                        }
                    }
                }
            }

            // Full-Screen Now Playing Overlay (Maximize/Minimize animated)
            AnimatedVisibility(
                visible = state.currentScreen == AppScreen.NOW_PLAYING,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                val activeAudioOpts = state.activeStreamBundle?.audioOptions.orEmpty()
                val activeVideoOpts = state.activeStreamBundle?.videoOptions.orEmpty()
                val relatedList = state.activeStreamBundle?.relatedTracks
                    ?.takeIf { it.isNotEmpty() }
                    ?: state.tracks.filter {
                        it.id != state.currentTrack?.id &&
                            (state.settings.offlineOnlyMode || !it.isLocal)
                    }

                NowPlayingScreen(
                    track = state.currentTrack,
                    isPlaying = state.isPlaying,
                    isBuffering = state.isBuffering,
                    positionSeconds = state.positionSeconds,
                    durationSeconds = state.durationSeconds,
                    playbackMode = state.playbackMode,
                    layoutStyle = state.settings.normalLayout,
                    waveStyle = state.settings.normalWaveStyle,
                    isShuffle = state.isShuffle,
                    isLyricsVisible = state.isLyricsVisible,
                    queue = state.queue,
                    relatedTracks = relatedList,
                    audioOptions = activeAudioOpts,
                    videoOptions = activeVideoOpts,
                    selectedQualityLabel = state.selectedQualityLabel,
                    onTogglePlay = { viewModel.togglePlayPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onSeekFraction = { viewModel.seekToFraction(it) },
                    onSeekByDelta = { viewModel.seekByDeltaSeconds(it) },
                    onSwitchMode = { viewModel.switchPlaybackMode(it) },
                    onSelectQuality = { viewModel.selectStreamQuality(it) },
                    onPlayTrack = { selected -> viewModel.playTrack(selected, state.queue) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onToggleLike = { state.currentTrack?.let { viewModel.toggleLike(it) } },
                    onToggleLyrics = { viewModel.toggleLyrics() },
                    onDownloadClick = { state.currentTrack?.let { viewModel.openDownloadModal(it) } },
                    onAddToPlaylist = { state.currentTrack?.let { viewModel.openCreatePlaylistModal(it) } },
                    onOpenDeskDock = { viewModel.navigate(AppScreen.DESK_DOCK) },
                    onEnterFullscreenVideo = { viewModel.setVideoFullscreen(true) },
                    onMinimize = { viewModel.minimizeOverlayPlayer() },
                    videoStageContent = { tr, mod ->
                        platformBundle.VideoPlayerSurface(track = tr, isVideoMode = true, modifier = mod)
                    },
                )
            }

            // Full-Screen StandBy Desk Dock Overlay
            AnimatedVisibility(
                visible = state.currentScreen == AppScreen.DESK_DOCK,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                DeskDockScreen(
                    track = state.currentTrack,
                    isPlaying = state.isPlaying,
                    positionSeconds = state.positionSeconds,
                    durationSeconds = state.durationSeconds,
                    playbackMode = state.playbackMode,
                    dockLayoutStyle = state.settings.dockLayout,
                    dockWaveStyle = state.settings.dockWaveStyle,
                    isWakeLockActive = state.isWakeLockActive,
                    isFullVideoInDock = state.isDockFullVideo,
                    onSwitchMode = { viewModel.switchPlaybackMode(it) },
                    onToggleFullVideo = { viewModel.toggleDockFullVideo() },
                    onTogglePlay = { viewModel.togglePlayPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onSeekFraction = { viewModel.seekToFraction(it) },
                    onToggleWakeLock = { viewModel.toggleWakeLockInDock() },
                    onExitDock = { viewModel.minimizeOverlayPlayer() },
                    videoStageContent = { tr, mod ->
                        platformBundle.VideoPlayerSurface(track = tr, isVideoMode = true, modifier = mod)
                    },
                )
            }

            // Dedicated Full-Screen Video Player Overlay (online & local/offline videos)
            AnimatedVisibility(
                visible = state.isVideoFullscreen && state.currentTrack != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                state.currentTrack?.let { fsTrack ->
                    com.craftmusic.ui.screens.VideoFullscreenOverlay(
                        track = fsTrack,
                        isPlaying = state.isPlaying,
                        positionSeconds = state.positionSeconds,
                        durationSeconds = state.durationSeconds,
                        waveStyle = state.settings.normalWaveStyle,
                        qualityOptions = state.activeStreamBundle?.videoOptions.orEmpty(),
                        selectedQualityLabel = state.selectedQualityLabel,
                        aspectMode = state.videoAspectMode,
                        playbackSpeed = state.playbackSpeed,
                        supportsPiP = platformBundle.systemHooks.supportsPictureInPicture,
                        onTogglePlay = { viewModel.togglePlayPause() },
                        onPrevious = { viewModel.skipPrevious() },
                        onNext = { viewModel.skipNext() },
                        onSeekFraction = { viewModel.seekToFraction(it) },
                        onSeekByDelta = { viewModel.seekByDeltaSeconds(it) },
                        onSelectQuality = { viewModel.selectStreamQuality(it) },
                        onCycleAspectMode = { viewModel.cycleVideoAspectMode() },
                        onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
                        onEnterPiP = { viewModel.enterPictureInPicture() },
                        onAdjustBrightness = { platformBundle.systemHooks.adjustScreenBrightness(it) },
                        onAdjustVolume = { platformBundle.systemHooks.adjustMediaVolume(it) },
                        onExitFullscreen = { viewModel.setVideoFullscreen(false) },
                        videoStageContent = { tr, mod ->
                            platformBundle.VideoPlayerSurface(track = tr, isVideoMode = true, modifier = mod)
                        },
                    )
                }
            }

            // Floating Status Toast Banner
            state.statusMessage?.let { msg ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accent)
                        .clickable { viewModel.clearStatusBanner() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = msg,
                        color = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                    )
                }
            }

            // Modals
            state.downloadModalTrack?.let { tr ->
                DownloadFormatModal(
                    track = tr,
                    activeDestination = state.settings.storageDestination,
                    onDismiss = { viewModel.dismissDownloadModal() },
                    onConfirm = { option, dest -> viewModel.startDownload(tr, option, dest) },
                )
            }

            if (state.showImportModal) {
                ImportYouTubeModal(
                    onDismiss = { viewModel.openImportModal(false) },
                    onImportPlaylistUrl = { viewModel.importPlaylistFromUrl(it) },
                    onPickTakeoutCsvFile = { viewModel.pickAndImportTakeoutCsv() },
                    onImportRawCsvText = { viewModel.importTakeoutCsvText(it) },
                )
            }

            if (state.showCreatePlaylistModal) {
                CreateOrPickPlaylistModal(
                    playlists = state.playlists,
                    trackToAdd = state.playlistTargetTrack,
                    onDismiss = { viewModel.dismissCreatePlaylistModal() },
                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                    onSelectPlaylistForTrack = { viewModel.addTrackToPlaylist(it) },
                )
            }
        }
    }
}

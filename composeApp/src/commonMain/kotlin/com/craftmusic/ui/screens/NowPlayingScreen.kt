package com.craftmusic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.LyricLine
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.PlayerLayoutStyle
import com.craftmusic.core.model.StreamCandidate
import com.craftmusic.core.model.VideoAspectMode
import com.craftmusic.core.model.WaveProgressStyle
import com.craftmusic.ui.components.CraftArtwork
import com.craftmusic.ui.components.WaveScrubber
import com.craftmusic.ui.components.craftGlobalSwipeGestures
import com.craftmusic.ui.components.formatDuration
import com.craftmusic.ui.theme.AmbientLightingBackdrop
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette
import com.craftmusic.ui.theme.craftChipBorder
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private enum class NowPlayingFooterPanel {
    NONE,
    UP_NEXT,
    LYRICS,
    RELATED,
}

@Composable
fun NowPlayingScreen(
    track: MediaTrack?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    playbackMode: PlaybackMode,
    layoutStyle: PlayerLayoutStyle,
    waveStyle: WaveProgressStyle,
    isShuffle: Boolean,
    isLyricsVisible: Boolean,
    queue: List<MediaTrack> = emptyList(),
    relatedTracks: List<MediaTrack> = emptyList(),
    audioOptions: List<StreamCandidate> = emptyList(),
    videoOptions: List<StreamCandidate> = emptyList(),
    selectedQualityLabel: String = "Auto",
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekByDelta: (Int) -> Unit = {},
    onSwitchMode: (PlaybackMode) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit = {},
    onPlayTrack: (MediaTrack) -> Unit = {},
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onEnterFullscreenVideo: () -> Unit = {},
    onMinimize: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val activeTrack = track ?: return
    val progress = if (durationSeconds > 0) positionSeconds.toFloat() / durationSeconds.toFloat() else 0f

    val lyricsListState = rememberLazyListState()
    val sheetListState = rememberLazyListState()
    val lyrics = activeTrack.lyrics.ifEmpty {
        listOf(
            LyricLine(0, activeTrack.title),
            LyricLine(10, activeTrack.artist),
        )
    }
    val activeLyricIndex = lyrics.indexOfLast { it.timeSeconds <= positionSeconds }.coerceAtLeast(0)

    var extraDrawer by remember { mutableStateOf(NowPlayingFooterPanel.NONE) }
    val activeFooterTab = when {
        isLyricsVisible -> NowPlayingFooterPanel.LYRICS
        extraDrawer == NowPlayingFooterPanel.UP_NEXT -> NowPlayingFooterPanel.UP_NEXT
        extraDrawer == NowPlayingFooterPanel.RELATED -> NowPlayingFooterPanel.RELATED
        else -> NowPlayingFooterPanel.NONE
    }

    val upNextTracks = remember(queue, activeTrack.id) {
        val idx = queue.indexOfFirst { it.id == activeTrack.id }
        if (idx >= 0 && queue.size > 1) {
            queue.drop(idx + 1) + queue.take(idx)
        } else {
            queue.filter { it.id != activeTrack.id }
        }
    }
    val effectiveRelated = remember(relatedTracks, queue, activeTrack.id) {
        val base = relatedTracks.filter { it.id != activeTrack.id }
        base.ifEmpty { queue.filter { it.id != activeTrack.id }.reversed() }
    }

    val activeQualityList = if (playbackMode == PlaybackMode.VIDEO) videoOptions else audioOptions

    val selectFooterTab: (NowPlayingFooterPanel) -> Unit = { tab ->
        when (tab) {
            NowPlayingFooterPanel.LYRICS -> {
                extraDrawer = NowPlayingFooterPanel.NONE
                onToggleLyrics()
            }
            NowPlayingFooterPanel.UP_NEXT -> {
                if (isLyricsVisible) onToggleLyrics()
                extraDrawer = if (extraDrawer == NowPlayingFooterPanel.UP_NEXT) {
                    NowPlayingFooterPanel.NONE
                } else {
                    NowPlayingFooterPanel.UP_NEXT
                }
            }
            NowPlayingFooterPanel.RELATED -> {
                if (isLyricsVisible) onToggleLyrics()
                extraDrawer = if (extraDrawer == NowPlayingFooterPanel.RELATED) {
                    NowPlayingFooterPanel.NONE
                } else {
                    NowPlayingFooterPanel.RELATED
                }
            }
            NowPlayingFooterPanel.NONE -> {
                extraDrawer = NowPlayingFooterPanel.NONE
                if (isLyricsVisible) onToggleLyrics()
            }
        }
    }

    LaunchedEffect(activeLyricIndex, isLyricsVisible) {
        if (isLyricsVisible && activeLyricIndex in lyrics.indices) {
            lyricsListState.animateScrollToItem(activeLyricIndex.coerceAtLeast(0))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .craftGlobalSwipeGestures(
                allowVerticalDown = { activeFooterTab == NowPlayingFooterPanel.NONE },
                onSwipeDown = onMinimize,
            ),
    ) {
        val isWideLandscape = maxWidth >= 720.dp

        when (layoutStyle) {
            PlayerLayoutStyle.SPLIT_FADE -> {
                EdgeFadeSplitNowPlaying(
                    track = activeTrack,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds,
                    progress = progress,
                    playbackMode = playbackMode,
                    waveStyle = waveStyle,
                    isShuffle = isShuffle,
                    isLyricsVisible = isLyricsVisible,
                    upNextFirst = upNextTracks.firstOrNull(),
                    activeFooterTab = activeFooterTab,
                    qualityOptions = activeQualityList,
                    selectedQualityLabel = selectedQualityLabel,
                    isWideLandscape = isWideLandscape,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    onSeekByDelta = onSeekByDelta,
                    onSwitchMode = onSwitchMode,
                    onSelectQuality = onSelectQuality,
                    onPlayTrack = onPlayTrack,
                    onToggleShuffle = onToggleShuffle,
                    onToggleLike = onToggleLike,
                    onToggleLyrics = { selectFooterTab(NowPlayingFooterPanel.LYRICS) },
                    onSelectFooterTab = selectFooterTab,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenDeskDock = onOpenDeskDock,
                    onEnterFullscreenVideo = onEnterFullscreenVideo,
                    onMinimize = onMinimize,
                    videoStageContent = videoStageContent,
                )
            }

            PlayerLayoutStyle.NEBULA_HERO -> {
                NebulaHeroNowPlaying(
                    track = activeTrack,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds,
                    progress = progress,
                    playbackMode = playbackMode,
                    waveStyle = waveStyle,
                    isLyricsVisible = isLyricsVisible,
                    activeFooterTab = activeFooterTab,
                    qualityOptions = activeQualityList,
                    selectedQualityLabel = selectedQualityLabel,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    onSeekByDelta = onSeekByDelta,
                    onSwitchMode = onSwitchMode,
                    onSelectQuality = onSelectQuality,
                    onToggleLike = onToggleLike,
                    onToggleLyrics = { selectFooterTab(NowPlayingFooterPanel.LYRICS) },
                    onSelectFooterTab = selectFooterTab,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenDeskDock = onOpenDeskDock,
                    onEnterFullscreenVideo = onEnterFullscreenVideo,
                    onMinimize = onMinimize,
                    videoStageContent = videoStageContent,
                )
            }

            PlayerLayoutStyle.AMBIENT_GLASS_DOCK -> {
                AmbientGlassDockNowPlaying(
                    track = activeTrack,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds,
                    progress = progress,
                    playbackMode = playbackMode,
                    waveStyle = waveStyle,
                    isShuffle = isShuffle,
                    isLyricsVisible = isLyricsVisible,
                    lyrics = lyrics,
                    activeLyricIndex = activeLyricIndex,
                    isWideLandscape = isWideLandscape,
                    activeFooterTab = activeFooterTab,
                    qualityOptions = activeQualityList,
                    selectedQualityLabel = selectedQualityLabel,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    onSeekByDelta = onSeekByDelta,
                    onSwitchMode = onSwitchMode,
                    onSelectQuality = onSelectQuality,
                    onToggleShuffle = onToggleShuffle,
                    onToggleLike = onToggleLike,
                    onToggleLyrics = { selectFooterTab(NowPlayingFooterPanel.LYRICS) },
                    onSelectFooterTab = selectFooterTab,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenDeskDock = onOpenDeskDock,
                    onEnterFullscreenVideo = onEnterFullscreenVideo,
                    videoStageContent = videoStageContent,
                )
            }

            PlayerLayoutStyle.YT_CLEAN -> {
                YtCleanNowPlaying(
                    track = activeTrack,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds,
                    progress = progress,
                    playbackMode = playbackMode,
                    waveStyle = waveStyle,
                    isShuffle = isShuffle,
                    isLyricsVisible = isLyricsVisible,
                    isWideLandscape = isWideLandscape,
                    activeFooterTab = activeFooterTab,
                    qualityOptions = activeQualityList,
                    selectedQualityLabel = selectedQualityLabel,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    onSeekByDelta = onSeekByDelta,
                    onSwitchMode = onSwitchMode,
                    onSelectQuality = onSelectQuality,
                    onToggleShuffle = onToggleShuffle,
                    onToggleLike = onToggleLike,
                    onToggleLyrics = { selectFooterTab(NowPlayingFooterPanel.LYRICS) },
                    onSelectFooterTab = selectFooterTab,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenDeskDock = onOpenDeskDock,
                    onEnterFullscreenVideo = onEnterFullscreenVideo,
                    videoStageContent = videoStageContent,
                )
            }
        }

        // Anchored Bottom Slide-Up Popup Sheet for UP NEXT | LYRICS | RELATED
        AnimatedVisibility(
            visible = activeFooterTab != NowPlayingFooterPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { selectFooterTab(NowPlayingFooterPanel.NONE) },
            )
        }

        AnimatedVisibility(
            visible = activeFooterTab != NowPlayingFooterPanel.NONE,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            NowPlayingSlideUpBottomSheet(
                activeTab = activeFooterTab,
                upNextTracks = upNextTracks,
                relatedTracks = effectiveRelated,
                lyrics = lyrics,
                activeLyricIndex = activeLyricIndex,
                lyricsListState = lyricsListState,
                sheetListState = sheetListState,
                onSelectTab = { tab ->
                    if (tab == activeFooterTab) {
                        selectFooterTab(NowPlayingFooterPanel.NONE)
                    } else {
                        selectFooterTab(tab)
                    }
                },
                onPlayTrack = { selected ->
                    selectFooterTab(NowPlayingFooterPanel.NONE)
                    onPlayTrack(selected)
                },
                onClose = { selectFooterTab(NowPlayingFooterPanel.NONE) },
            )
        }
    }
}

@Composable
private fun YtCleanNowPlaying(
    track: MediaTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    playbackMode: PlaybackMode,
    waveStyle: WaveProgressStyle,
    isShuffle: Boolean,
    isLyricsVisible: Boolean,
    isWideLandscape: Boolean,
    activeFooterTab: NowPlayingFooterPanel,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSelectFooterTab: (NowPlayingFooterPanel) -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onEnterFullscreenVideo: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AmbientLightingBackdrop(intensityMultiplier = 1.15f)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWideLandscape) 32.dp else 18.dp, vertical = 14.dp),
        ) {
            NowPlayingTopStrip(
                playbackMode = playbackMode,
                onSwitchMode = onSwitchMode,
                onOpenDeskDock = onOpenDeskDock,
            )

            Spacer(Modifier.height(if (isWideLandscape) 18.dp else 12.dp))

            if (isWideLandscape) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        ArtworkOrVideoStage(
                            track = track,
                            isPlaying = isPlaying,
                            positionSeconds = positionSeconds,
                            durationSeconds = durationSeconds,
                            playbackMode = playbackMode,
                            qualityOptions = qualityOptions,
                            selectedQualityLabel = selectedQualityLabel,
                            onTogglePlay = onTogglePlay,
                            onSeekByDelta = onSeekByDelta,
                            onSelectQuality = onSelectQuality,
                            onEnterFullscreenVideo = onEnterFullscreenVideo,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            videoStageContent = videoStageContent,
                            modifier = Modifier
                                .widthIn(max = 410.dp)
                                .aspectRatio(if (playbackMode == PlaybackMode.VIDEO) 16f / 10f else 1f),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1.1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        TrackHeaderWithQuickActions(
                            track = track,
                            isBuffering = isBuffering,
                            isLyricsVisible = isLyricsVisible,
                            qualityOptions = qualityOptions,
                            selectedQualityLabel = selectedQualityLabel,
                            onToggleLike = onToggleLike,
                            onDownloadClick = onDownloadClick,
                            onToggleLyrics = onToggleLyrics,
                            onSelectQuality = onSelectQuality,
                        )
                        Spacer(Modifier.height(14.dp))
                        WaveAndTimestamps(
                            progress = progress,
                            positionSeconds = positionSeconds,
                            durationSeconds = durationSeconds,
                            isPlaying = isPlaying,
                            waveStyle = waveStyle,
                            onSeekFraction = onSeekFraction,
                        )
                        Spacer(Modifier.height(16.dp))
                        PlayerTransportAndFooterRow(
                            isPlaying = isPlaying,
                            isShuffle = isShuffle,
                            activeFooterTab = activeFooterTab,
                            onTogglePlay = onTogglePlay,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onToggleShuffle = onToggleShuffle,
                            onAddToPlaylist = onAddToPlaylist,
                            onSelectFooterTab = onSelectFooterTab,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    ArtworkOrVideoStage(
                        track = track,
                        isPlaying = isPlaying,
                        positionSeconds = positionSeconds,
                        durationSeconds = durationSeconds,
                        playbackMode = playbackMode,
                        qualityOptions = qualityOptions,
                        selectedQualityLabel = selectedQualityLabel,
                        onTogglePlay = onTogglePlay,
                        onSeekByDelta = onSeekByDelta,
                        onSelectQuality = onSelectQuality,
                        onEnterFullscreenVideo = onEnterFullscreenVideo,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        videoStageContent = videoStageContent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (playbackMode == PlaybackMode.VIDEO) 16f / 10f else 1f),
                    )
                }

                Spacer(Modifier.height(14.dp))
                TrackHeaderWithQuickActions(
                    track = track,
                    isBuffering = isBuffering,
                    isLyricsVisible = isLyricsVisible,
                    qualityOptions = qualityOptions,
                    selectedQualityLabel = selectedQualityLabel,
                    onToggleLike = onToggleLike,
                    onDownloadClick = onDownloadClick,
                    onToggleLyrics = onToggleLyrics,
                    onSelectQuality = onSelectQuality,
                )
                Spacer(Modifier.height(12.dp))
                WaveAndTimestamps(
                    progress = progress,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds,
                    isPlaying = isPlaying,
                    waveStyle = waveStyle,
                    onSeekFraction = onSeekFraction,
                )
                Spacer(Modifier.height(12.dp))
                PlayerTransportAndFooterRow(
                    isPlaying = isPlaying,
                    isShuffle = isShuffle,
                    activeFooterTab = activeFooterTab,
                    onTogglePlay = onTogglePlay,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onAddToPlaylist = onAddToPlaylist,
                    onSelectFooterTab = onSelectFooterTab,
                )
            }
        }
    }
}

@Composable
private fun AmbientGlassDockNowPlaying(
    track: MediaTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    playbackMode: PlaybackMode,
    waveStyle: WaveProgressStyle,
    isShuffle: Boolean,
    isLyricsVisible: Boolean,
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    isWideLandscape: Boolean,
    activeFooterTab: NowPlayingFooterPanel,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSelectFooterTab: (NowPlayingFooterPanel) -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onEnterFullscreenVideo: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val ambient = Color(track.ambientColors.vibrantArgb)
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }
    val clockStr = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    var showClockPill by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Subtle Spatial OLED ambient halo adaptive to artwork
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ambient.copy(alpha = 0.24f),
                            Color(track.ambientColors.darkArgb).copy(alpha = 0.14f),
                            Color.Black,
                        ),
                    ),
                ),
        )
        AmbientLightingBackdrop(intensityMultiplier = 0.85f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWideLandscape) 32.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, ambient.copy(alpha = 0.42f), CircleShape)
                        .clickable { showClockPill = !showClockPill }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (showClockPill) "$clockStr • AMBIENT GLASS" else "AMBIENT GLASS",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    NowPlayingTopStrip(
                        playbackMode = playbackMode,
                        onSwitchMode = onSwitchMode,
                        onOpenDeskDock = onOpenDeskDock,
                    )
                }
            }

            if (isWideLandscape) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playbackMode == PlaybackMode.VIDEO) {
                            VideoStageWithControls(
                                track = track,
                                isPlaying = isPlaying,
                                positionSeconds = positionSeconds,
                                durationSeconds = durationSeconds,
                                qualityOptions = qualityOptions,
                                selectedQualityLabel = selectedQualityLabel,
                                onTogglePlay = onTogglePlay,
                                onSeekByDelta = onSeekByDelta,
                                onSelectQuality = onSelectQuality,
                                onEnterFullscreenVideo = onEnterFullscreenVideo,
                                videoStageContent = videoStageContent,
                                modifier = Modifier
                                    .widthIn(max = 420.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(276.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .border(1.5.dp, ambient.copy(alpha = 0.55f), RoundedCornerShape(28.dp)),
                            ) {
                                CraftArtwork(
                                    track = track,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(28.dp),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.08f)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(26.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (showClockPill) {
                            Text(
                                text = clockStr,
                                color = Color.White,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-1).sp,
                            )
                        }
                        lyrics.getOrNull(activeLyricIndex)?.text?.takeIf { it.isNotBlank() }?.let { line ->
                            Text(
                                text = line,
                                color = ambient.copy(alpha = 0.96f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TrackHeaderWithQuickActions(
                            track = track,
                            isBuffering = isBuffering,
                            isLyricsVisible = isLyricsVisible,
                            qualityOptions = qualityOptions,
                            selectedQualityLabel = selectedQualityLabel,
                            onToggleLike = onToggleLike,
                            onDownloadClick = onDownloadClick,
                            onToggleLyrics = onToggleLyrics,
                            onSelectQuality = onSelectQuality,
                        )
                        WaveAndTimestamps(
                            progress = progress,
                            positionSeconds = positionSeconds,
                            durationSeconds = durationSeconds,
                            isPlaying = isPlaying,
                            waveStyle = waveStyle,
                            onSeekFraction = onSeekFraction,
                        )
                        PlayerTransportAndFooterRow(
                            isPlaying = isPlaying,
                            isShuffle = isShuffle,
                            activeFooterTab = activeFooterTab,
                            onTogglePlay = onTogglePlay,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onToggleShuffle = onToggleShuffle,
                            onAddToPlaylist = onAddToPlaylist,
                            onSelectFooterTab = onSelectFooterTab,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playbackMode == PlaybackMode.VIDEO) {
                            VideoStageWithControls(
                                track = track,
                                isPlaying = isPlaying,
                                positionSeconds = positionSeconds,
                                durationSeconds = durationSeconds,
                                qualityOptions = qualityOptions,
                                selectedQualityLabel = selectedQualityLabel,
                                onTogglePlay = onTogglePlay,
                                onSeekByDelta = onSeekByDelta,
                                onSelectQuality = onSelectQuality,
                                onEnterFullscreenVideo = onEnterFullscreenVideo,
                                videoStageContent = videoStageContent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(248.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .border(1.5.dp, ambient.copy(alpha = 0.55f), RoundedCornerShape(26.dp)),
                            ) {
                                CraftArtwork(
                                    track = track,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(26.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    lyrics.getOrNull(activeLyricIndex)?.text?.takeIf { it.isNotBlank() }?.let { line ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = line,
                                color = ambient.copy(alpha = 0.96f),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                        .padding(14.dp),
                ) {
                    TrackHeaderWithQuickActions(
                        track = track,
                        isBuffering = isBuffering,
                        isLyricsVisible = isLyricsVisible,
                        qualityOptions = qualityOptions,
                        selectedQualityLabel = selectedQualityLabel,
                        onToggleLike = onToggleLike,
                        onDownloadClick = onDownloadClick,
                        onToggleLyrics = onToggleLyrics,
                        onSelectQuality = onSelectQuality,
                    )
                    Spacer(Modifier.height(8.dp))
                    WaveAndTimestamps(
                        progress = progress,
                        positionSeconds = positionSeconds,
                        durationSeconds = durationSeconds,
                        isPlaying = isPlaying,
                        waveStyle = waveStyle,
                        onSeekFraction = onSeekFraction,
                    )
                    Spacer(Modifier.height(10.dp))
                    PlayerTransportAndFooterRow(
                        isPlaying = isPlaying,
                        isShuffle = isShuffle,
                        activeFooterTab = activeFooterTab,
                        onTogglePlay = onTogglePlay,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onToggleShuffle = onToggleShuffle,
                        onAddToPlaylist = onAddToPlaylist,
                        onSelectFooterTab = onSelectFooterTab,
                    )
                }
            }
        }
    }
}

/**
 * Exact Replica of Edge-Fade Split (Muse — Starlight design):
 * Left full-bleed artwork (or video) fading horizontally into pure dark control panel on wide screens,
 * and smooth vertical top-fade on portrait screens, complete with the signature Up Next pill.
 */
@Composable
private fun EdgeFadeSplitNowPlaying(
    track: MediaTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    playbackMode: PlaybackMode,
    waveStyle: WaveProgressStyle,
    isShuffle: Boolean,
    isLyricsVisible: Boolean,
    upNextFirst: MediaTrack?,
    activeFooterTab: NowPlayingFooterPanel,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    isWideLandscape: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onPlayTrack: (MediaTrack) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSelectFooterTab: (NowPlayingFooterPanel) -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onEnterFullscreenVideo: () -> Unit,
    onMinimize: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val baseDark = palette.bgPrimary
    val remainingSec = (durationSeconds - positionSeconds).coerceAtLeast(0)

    if (isWideLandscape) {
        // Horizontal Left-to-Right Edge-Fade Split matching user_layout_1.png
        Row(modifier = Modifier.fillMaxSize().background(baseDark)) {
            Box(
                modifier = Modifier
                    .weight(0.47f)
                    .fillMaxHeight()
                    .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
            ) {
                if (playbackMode == PlaybackMode.VIDEO) {
                    VideoStageWithControls(
                        track = track,
                        isPlaying = isPlaying,
                        positionSeconds = positionSeconds,
                        durationSeconds = durationSeconds,
                        qualityOptions = qualityOptions,
                        selectedQualityLabel = selectedQualityLabel,
                        onTogglePlay = onTogglePlay,
                        onSeekByDelta = onSeekByDelta,
                        onSelectQuality = onSelectQuality,
                        onEnterFullscreenVideo = onEnterFullscreenVideo,
                        videoStageContent = videoStageContent,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CraftArtwork(track = track, modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp), showVideoBadge = false)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.42f to Color.Transparent,
                                    0.78f to baseDark.copy(alpha = 0.65f),
                                    1f to baseDark,
                                ),
                            ),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(0.53f)
                    .fillMaxHeight()
                    .padding(horizontal = 28.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Minimalist top bar: < | Now Playing + [Audio|Video] | Dock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onMinimize) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Minimize", tint = palette.textPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.bgElevated)
                            .craftChipBorder(CircleShape)
                            .padding(3.dp),
                    ) {
                        ModeSegmentChip(label = "Audio", selected = playbackMode == PlaybackMode.AUDIO, onClick = { onSwitchMode(PlaybackMode.AUDIO) })
                        ModeSegmentChip(label = "Video", selected = playbackMode == PlaybackMode.VIDEO, onClick = { onSwitchMode(PlaybackMode.VIDEO) })
                    }
                    IconButton(onClick = onOpenDeskDock) {
                        Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desk Dock", tint = palette.textPrimary)
                    }
                }

                // Artist above bold Title + Like/Download/Lyrics icons
                TrackHeaderWithQuickActions(
                    track = track,
                    isBuffering = isBuffering,
                    isLyricsVisible = isLyricsVisible,
                    qualityOptions = qualityOptions,
                    selectedQualityLabel = selectedQualityLabel,
                    onToggleLike = onToggleLike,
                    onDownloadClick = onDownloadClick,
                    onToggleLyrics = onToggleLyrics,
                    onSelectQuality = onSelectQuality,
                    artistAboveTitle = true,
                )

                // Seekbar with elapsed & -remaining timestamps
                Column(modifier = Modifier.fillMaxWidth()) {
                    WaveScrubber(progress = progress, isPlaying = isPlaying, style = waveStyle, onSeek = onSeekFraction, height = 34.dp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatDuration(positionSeconds), color = palette.textMuted, fontSize = 11.5.sp)
                        Text("-${formatDuration(remainingSec)}", color = palette.textMuted, fontSize = 11.5.sp)
                    }
                }

                // 5 core transport buttons (Shuffle, Prev, Large White Circle Play/Pause, Next, Playlist+)
                PlayerTransportRowCore(
                    isPlaying = isPlaying,
                    isShuffle = isShuffle,
                    onTogglePlay = onTogglePlay,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onAddToPlaylist = onAddToPlaylist,
                    forceWhiteCircle = palette.isDark,
                )

                // Signature Up Next pill card + transparent footer tabs
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (upNextFirst != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.bgElevated)
                                .clickable { onPlayTrack(upNextFirst) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CraftArtwork(track = upNextFirst, modifier = Modifier.size(32.dp), shape = RoundedCornerShape(7.dp), showVideoBadge = false)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(upNextFirst.artist, color = palette.textMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(upNextFirst.title, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Next", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    FooterTabStrip(activeFooterTab = activeFooterTab, onSelectFooterTab = onSelectFooterTab)
                }
            }
        }
    } else {
        // Portrait Edge-Fade Split matching user_layout_1.png
        Box(modifier = Modifier.fillMaxSize().background(baseDark)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.47f)
                    .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
            ) {
                if (playbackMode == PlaybackMode.VIDEO) {
                    VideoStageWithControls(
                        track = track,
                        isPlaying = isPlaying,
                        positionSeconds = positionSeconds,
                        durationSeconds = durationSeconds,
                        qualityOptions = qualityOptions,
                        selectedQualityLabel = selectedQualityLabel,
                        onTogglePlay = onTogglePlay,
                        onSeekByDelta = onSeekByDelta,
                        onSelectQuality = onSelectQuality,
                        onEnterFullscreenVideo = onEnterFullscreenVideo,
                        videoStageContent = videoStageContent,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CraftArtwork(track = track, modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp), showVideoBadge = false)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.25f),
                                    0.42f to Color.Transparent,
                                    0.80f to baseDark.copy(alpha = 0.85f),
                                    1f to baseDark,
                                ),
                            ),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                NowPlayingTopStrip(playbackMode = playbackMode, onSwitchMode = onSwitchMode, onOpenDeskDock = onOpenDeskDock)

                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrackHeaderWithQuickActions(
                        track = track,
                        isBuffering = isBuffering,
                        isLyricsVisible = isLyricsVisible,
                        qualityOptions = qualityOptions,
                        selectedQualityLabel = selectedQualityLabel,
                        onToggleLike = onToggleLike,
                        onDownloadClick = onDownloadClick,
                        onToggleLyrics = onToggleLyrics,
                        onSelectQuality = onSelectQuality,
                        artistAboveTitle = true,
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        WaveScrubber(progress = progress, isPlaying = isPlaying, style = waveStyle, onSeek = onSeekFraction, height = 34.dp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatDuration(positionSeconds), color = palette.textMuted, fontSize = 11.5.sp)
                            Text("-${formatDuration(remainingSec)}", color = palette.textMuted, fontSize = 11.5.sp)
                        }
                    }

                    PlayerTransportRowCore(
                        isPlaying = isPlaying,
                        isShuffle = isShuffle,
                        onTogglePlay = onTogglePlay,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onToggleShuffle = onToggleShuffle,
                        onAddToPlaylist = onAddToPlaylist,
                        forceWhiteCircle = palette.isDark,
                    )

                    if (upNextFirst != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.bgElevated)
                                .clickable { onPlayTrack(upNextFirst) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CraftArtwork(track = upNextFirst, modifier = Modifier.size(30.dp), shape = RoundedCornerShape(7.dp), showVideoBadge = false)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(upNextFirst.artist, color = palette.textMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(upNextFirst.title, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Next", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }

                    FooterTabStrip(activeFooterTab = activeFooterTab, onSelectFooterTab = onSelectFooterTab)
                }
            }
        }
    }
}

/**
 * Exact Replica of Nebula Fullscreen Hero (The Weeknd — Starboy design in user_layout_2.jpg):
 * Full-bleed edge-to-edge hero art fading down into deep obsidian, vertical stack of 3 right-edge
 * floating circular action pills (Lyrics / Download / Glowing Ambient Heart), sleek scrubber, and
 * 3 huge rounded side-by-side transport pads [ |< ] [ || ] [ >| ].
 */
@Composable
private fun NebulaHeroNowPlaying(
    track: MediaTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    playbackMode: PlaybackMode,
    waveStyle: WaveProgressStyle,
    isLyricsVisible: Boolean,
    activeFooterTab: NowPlayingFooterPanel,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSelectFooterTab: (NowPlayingFooterPanel) -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onEnterFullscreenVideo: () -> Unit,
    onMinimize: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val ambient = Color(track.ambientColors.vibrantArgb)
    var showQualityMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
    ) {
        if (playbackMode == PlaybackMode.VIDEO) {
            VideoStageWithControls(
                track = track,
                isPlaying = isPlaying,
                positionSeconds = positionSeconds,
                durationSeconds = durationSeconds,
                qualityOptions = qualityOptions,
                selectedQualityLabel = selectedQualityLabel,
                onTogglePlay = onTogglePlay,
                onSeekByDelta = onSeekByDelta,
                onSelectQuality = onSelectQuality,
                onEnterFullscreenVideo = onEnterFullscreenVideo,
                videoStageContent = videoStageContent,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CraftArtwork(
                track = track,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
                showVideoBadge = false,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.35f),
                            0.35f to Color.Transparent,
                            0.64f to Color(track.ambientColors.darkArgb).copy(alpha = 0.80f),
                            0.84f to Color(0xFF08080A).copy(alpha = 0.96f),
                            1f to Color(0xFF060608),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Nebula top bar: circle < left | compact [Audio|Video] center | circle Dock right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClick = onMinimize),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Minimize", tint = Color.White)
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .padding(3.dp),
                ) {
                    ModeSegmentChip(label = "Audio", selected = playbackMode == PlaybackMode.AUDIO, onClick = { onSwitchMode(PlaybackMode.AUDIO) })
                    ModeSegmentChip(label = "Video", selected = playbackMode == PlaybackMode.VIDEO, onClick = { onSwitchMode(PlaybackMode.VIDEO) })
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClick = onOpenDeskDock),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desk Dock", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            // Bottom section matching user_layout_2.jpg exactly
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = track.title,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = track.artist + if (isBuffering) " • Loading..." else "",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Box {
                                Text(
                                    text = selectedQualityLabel,
                                    color = ambient,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable(enabled = !track.isPlayableOffline) { showQualityMenu = true },
                                )
                                VideoQualityDropdown(
                                    expanded = showQualityMenu,
                                    options = qualityOptions,
                                    selectedLabel = selectedQualityLabel,
                                    isLocal = track.isPlayableOffline,
                                    onDismiss = { showQualityMenu = false },
                                    onSelect = {
                                        showQualityMenu = false
                                        onSelectQuality(it)
                                    },
                                )
                            }
                        }
                    }

                    // Right vertical stack of 3 floating circular buttons matching user_layout_2.jpg
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onToggleLyrics),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = "Lyrics",
                                tint = if (isLyricsVisible) ambient else Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onDownloadClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (track.isPlayableOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                contentDescription = "Download",
                                tint = if (track.isPlayableOffline) ambient else Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(ambient)
                                .clickable(onClick = onToggleLike),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Nebula timeline bar + timestamps
                Column(modifier = Modifier.fillMaxWidth()) {
                    WaveScrubber(progress = progress, isPlaying = isPlaying, style = waveStyle, onSeek = onSeekFraction, height = 30.dp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatDuration(positionSeconds), color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                        Text(formatDuration(durationSeconds), color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                    }
                }

                // 3 Huge Rounded Bottom Pill Pads side-by-side [ |< ] [ || ] [ >| ] matching user_layout_2.jpg
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.15f)
                            .height(60.dp)
                            .clip(CircleShape)
                            .background(ambient.copy(alpha = 0.28f))
                            .border(1.dp, ambient.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        FooterTabStrip(activeFooterTab = activeFooterTab, onSelectFooterTab = onSelectFooterTab)
                    }
                    IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingTopStrip(
    playbackMode: PlaybackMode,
    onSwitchMode: (PlaybackMode) -> Unit,
    onOpenDeskDock: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.textPrimary.copy(alpha = 0.28f)),
        )
        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(palette.bgElevated.copy(alpha = 0.88f))
                    .craftChipBorder(CircleShape)
                    .padding(3.dp),
            ) {
                ModeSegmentChip(
                    label = "Audio",
                    selected = playbackMode == PlaybackMode.AUDIO,
                    onClick = { onSwitchMode(PlaybackMode.AUDIO) },
                )
                ModeSegmentChip(
                    label = "Video",
                    selected = playbackMode == PlaybackMode.VIDEO,
                    onClick = { onSwitchMode(PlaybackMode.VIDEO) },
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .background(palette.bgElevated.copy(alpha = 0.88f))
                    .craftChipBorder(CircleShape)
                    .clickable(onClick = onOpenDeskDock)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desk Dock", tint = palette.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Dock", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) palette.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (selected) {
                if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White
            } else {
                palette.textSecondary
            },
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ArtworkOrVideoStage(
    track: MediaTrack,
    isPlaying: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    playbackMode: PlaybackMode,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    onTogglePlay: () -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onEnterFullscreenVideo: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .craftChipBorder(RoundedCornerShape(26.dp))
            .craftGlobalSwipeGestures(
                onSwipeLeft = onNext,
                onSwipeRight = onPrevious,
            ),
    ) {
        if (playbackMode == PlaybackMode.VIDEO) {
            VideoStageWithControls(
                track = track,
                isPlaying = isPlaying,
                positionSeconds = positionSeconds,
                durationSeconds = durationSeconds,
                qualityOptions = qualityOptions,
                selectedQualityLabel = selectedQualityLabel,
                onTogglePlay = onTogglePlay,
                onSeekByDelta = onSeekByDelta,
                onSelectQuality = onSelectQuality,
                onEnterFullscreenVideo = onEnterFullscreenVideo,
                videoStageContent = videoStageContent,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CraftArtwork(
                track = track,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(26.dp),
                showVideoBadge = false,
            )
        }
    }
}

@Composable
private fun VideoStageWithControls(
    track: MediaTrack,
    isPlaying: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    onTogglePlay: () -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onEnterFullscreenVideo: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showHud by remember { mutableStateOf(true) }
    var showQualityMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable { showHud = !showHud },
    ) {
        videoStageContent(track, Modifier.fillMaxSize())

        if (showHud) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.45f to Color.Transparent,
                            0.72f to Color.Black.copy(alpha = 0.35f),
                            1f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
            )

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IconButton(onClick = { onSeekByDelta(-10) }) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(onClick = { onSeekByDelta(10) }) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${formatDuration(positionSeconds)} / ${formatDuration(durationSeconds)}",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showQualityMenu = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Video Quality", tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(selectedQualityLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        VideoQualityDropdown(
                            expanded = showQualityMenu,
                            options = qualityOptions,
                            selectedLabel = selectedQualityLabel,
                            isLocal = track.isPlayableOffline,
                            onDismiss = { showQualityMenu = false },
                            onSelect = {
                                showQualityMenu = false
                                onSelectQuality(it)
                            },
                        )
                    }
                    IconButton(onClick = onEnterFullscreenVideo, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen Video", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoQualityDropdown(
    expanded: Boolean,
    options: List<StreamCandidate>,
    selectedLabel: String,
    isLocal: Boolean,
    onDismiss: () -> Unit,
    onSelect: (StreamCandidate) -> Unit,
) {
    val palette = LocalCraftPalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(palette.bgElevated),
    ) {
        if (options.isEmpty()) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isLocal) "Original File Quality" else selectedLabel,
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                    )
                },
                onClick = onDismiss,
            )
        } else {
            options.forEach { cand ->
                val isSelected = cand.formatLabel == selectedLabel
                DropdownMenuItem(
                    text = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = cand.formatLabel,
                                color = if (isSelected) palette.accent else palette.textPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                            )
                            Text(
                                text = "${cand.codec.uppercase()} ${cand.bitrateKbps}kbps",
                                color = palette.textMuted,
                                fontSize = 11.sp,
                            )
                        }
                    },
                    onClick = { onSelect(cand) },
                )
            }
        }
    }
}

@Composable
private fun TrackHeaderWithQuickActions(
    track: MediaTrack,
    isBuffering: Boolean,
    isLyricsVisible: Boolean,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    onToggleLike: () -> Unit,
    onDownloadClick: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    artistAboveTitle: Boolean = false,
) {
    val palette = LocalCraftPalette.current
    var showQualityMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (artistAboveTitle) {
                Text(
                    text = track.artist + if (isBuffering) " • Loading..." else "",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = track.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = track.artist + if (isBuffering) " • Loading..." else "",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box {
                        Text(
                            text = when {
                                track.isLocal -> "Local"
                                track.isOfflineAvailable -> "Offline"
                                else -> selectedQualityLabel
                            },
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = !track.isPlayableOffline) { showQualityMenu = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        VideoQualityDropdown(
                            expanded = showQualityMenu,
                            options = qualityOptions,
                            selectedLabel = selectedQualityLabel,
                            isLocal = track.isPlayableOffline,
                            onDismiss = { showQualityMenu = false },
                            onSelect = {
                                showQualityMenu = false
                                onSelectQuality(it)
                            },
                        )
                    }
                }
            }
        }

        // 3 completely transparent, backgroundless header icons (Like, Download, Lyrics)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleLike, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (track.isLiked) Color(0xFFFB7185) else palette.textPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(onClick = onDownloadClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (track.isPlayableOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = "Download",
                    tint = if (track.isPlayableOffline) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(onClick = onToggleLyrics, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = "Lyrics",
                    tint = if (isLyricsVisible) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun WaveAndTimestamps(
    progress: Float,
    positionSeconds: Int,
    durationSeconds: Int,
    isPlaying: Boolean,
    waveStyle: WaveProgressStyle,
    onSeekFraction: (Float) -> Unit,
) {
    val palette = LocalCraftPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        WaveScrubber(
            progress = progress,
            isPlaying = isPlaying,
            style = waveStyle,
            onSeek = onSeekFraction,
            height = 36.dp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatDuration(positionSeconds), color = palette.textMuted, fontSize = 11.5.sp)
            Text(formatDuration(durationSeconds), color = palette.textMuted, fontSize = 11.5.sp)
        }
    }
}

@Composable
private fun PlayerTransportRowCore(
    isPlaying: Boolean,
    isShuffle: Boolean,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onAddToPlaylist: () -> Unit,
    forceWhiteCircle: Boolean = false,
) {
    val palette = LocalCraftPalette.current
    val circleBg = if (forceWhiteCircle) Color.White else palette.accent
    val circleTint = if (forceWhiteCircle || (palette.isDark && palette.accent == Color.White)) Color.Black else Color.White
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (isShuffle) palette.accent else palette.textSecondary,
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = palette.textPrimary,
                modifier = Modifier.size(30.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(circleBg)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = circleTint,
                modifier = Modifier.size(34.dp),
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = palette.textPrimary,
                modifier = Modifier.size(30.dp),
            )
        }
        IconButton(onClick = onAddToPlaylist) {
            Icon(
                imageVector = Icons.Rounded.PlaylistAdd,
                contentDescription = "Add to playlist",
                tint = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun PlayerTransportAndFooterRow(
    isPlaying: Boolean,
    isShuffle: Boolean,
    activeFooterTab: NowPlayingFooterPanel,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSelectFooterTab: (NowPlayingFooterPanel) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlayerTransportRowCore(
            isPlaying = isPlaying,
            isShuffle = isShuffle,
            onTogglePlay = onTogglePlay,
            onPrevious = onPrevious,
            onNext = onNext,
            onToggleShuffle = onToggleShuffle,
            onAddToPlaylist = onAddToPlaylist,
        )
        FooterTabStrip(activeFooterTab = activeFooterTab, onSelectFooterTab = onSelectFooterTab)
    }
}

@Composable
private fun FooterTabStrip(
    activeFooterTab: NowPlayingFooterPanel,
    onSelectFooterTab: (NowPlayingFooterPanel) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FooterTabTextButton(
            label = "UP NEXT",
            selected = activeFooterTab == NowPlayingFooterPanel.UP_NEXT,
            onClick = { onSelectFooterTab(NowPlayingFooterPanel.UP_NEXT) },
        )
        FooterTabTextButton(
            label = "LYRICS",
            selected = activeFooterTab == NowPlayingFooterPanel.LYRICS,
            onClick = { onSelectFooterTab(NowPlayingFooterPanel.LYRICS) },
        )
        FooterTabTextButton(
            label = "RELATED",
            selected = activeFooterTab == NowPlayingFooterPanel.RELATED,
            onClick = { onSelectFooterTab(NowPlayingFooterPanel.RELATED) },
        )
    }
}

@Composable
private fun FooterTabTextButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = if (selected) palette.accent else palette.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            fontSize = 11.5.sp,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 26.dp else 0.dp)
                .height(2.dp)
                .background(if (selected) palette.accent else Color.Transparent, CircleShape),
        )
    }
}

/**
 * Anchored Bottom Slide-Up Popup Sheet emerging directly from UP NEXT | LYRICS | RELATED
 * and sliding cleanly downward when dismissed or swiped down.
 */
@Composable
private fun NowPlayingSlideUpBottomSheet(
    activeTab: NowPlayingFooterPanel,
    upNextTracks: List<MediaTrack>,
    relatedTracks: List<MediaTrack>,
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    lyricsListState: LazyListState,
    sheetListState: LazyListState,
    onSelectTab: (NowPlayingFooterPanel) -> Unit,
    onPlayTrack: (MediaTrack) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    CraftSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.68f)
            .craftGlobalSwipeGestures(
                allowVerticalDown = {
                    val state = if (activeTab == NowPlayingFooterPanel.LYRICS) lyricsListState else sheetListState
                    state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset < 12
                },
                onSwipeDown = onClose,
            ),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgSecondary.copy(alpha = 0.96f))
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary.copy(alpha = 0.30f)),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    FooterTabStrip(activeFooterTab = activeTab, onSelectFooterTab = onSelectTab)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Panel", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            when (activeTab) {
                NowPlayingFooterPanel.LYRICS -> {
                    LazyColumn(
                        state = lyricsListState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(lyrics) { idx, line ->
                            val isCurrent = idx == activeLyricIndex
                            Text(
                                text = line.text,
                                color = if (isCurrent) palette.accent else palette.textSecondary,
                                fontSize = if (isCurrent) 19.sp else 15.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                lineHeight = 25.sp,
                            )
                        }
                    }
                }

                NowPlayingFooterPanel.UP_NEXT, NowPlayingFooterPanel.RELATED -> {
                    val list = if (activeTab == NowPlayingFooterPanel.UP_NEXT) upNextTracks else relatedTracks
                    val heading = if (activeTab == NowPlayingFooterPanel.UP_NEXT) {
                        upNextTracks.firstOrNull()?.let { "Next Song • ${it.title}" } ?: "Up Next Queue"
                    } else {
                        "Related Songs & Videos"
                    }

                    Text(
                        text = heading,
                        color = palette.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        state = sheetListState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(list, key = { "${activeTab.name}_${it.id}" }) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPlayTrack(candidate) }
                                    .padding(vertical = 6.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CraftArtwork(
                                    track = candidate,
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(9.dp),
                                    showVideoBadge = false,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.title, color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(candidate.artist, color = palette.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(formatDuration(candidate.durationSeconds), color = palette.textMuted, fontSize = 11.5.sp)
                            }
                        }
                    }
                }

                NowPlayingFooterPanel.NONE -> {}
            }
        }
    }
}

@Composable
fun VideoFullscreenOverlay(
    track: MediaTrack,
    isPlaying: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    waveStyle: WaveProgressStyle,
    qualityOptions: List<StreamCandidate>,
    selectedQualityLabel: String,
    aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    playbackSpeed: Float = 1.0f,
    supportsPiP: Boolean = false,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekByDelta: (Int) -> Unit,
    onSelectQuality: (StreamCandidate) -> Unit,
    onCycleAspectMode: () -> Unit = {},
    onSelectSpeed: (Float) -> Unit = {},
    onEnterPiP: () -> Unit = {},
    onAdjustBrightness: (Float) -> Float = { 0.7f },
    onAdjustVolume: (Float) -> Float = { 0.75f },
    onExitFullscreen: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    var showOverlayControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var interactionToken by remember { mutableIntStateOf(0) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var doubleTapFeedback by remember { mutableStateOf<Int?>(null) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudValue by remember { mutableFloatStateOf(0.7f) }
    var hudIsBrightness by remember { mutableStateOf(true) }
    var gestureToken by remember { mutableIntStateOf(0) }

    val progress = if (durationSeconds > 0) positionSeconds.toFloat() / durationSeconds.toFloat() else 0f
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    // Auto-hide HUD controls after 3.2s when playing
    LaunchedEffect(showOverlayControls, isPlaying, interactionToken, isLocked, showQualityMenu, showSpeedMenu) {
        if (showOverlayControls && isPlaying && !isLocked && !showQualityMenu && !showSpeedMenu) {
            delay(3200L)
            showOverlayControls = false
        }
    }

    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(750L)
            doubleTapFeedback = null
        }
    }

    LaunchedEffect(gestureToken, hudLabel) {
        if (hudLabel != null) {
            delay(1200L)
            hudLabel = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(isLocked, containerSize) {
                detectTapGestures(
                    onTap = {
                        interactionToken++
                        showOverlayControls = !showOverlayControls
                    },
                    onDoubleTap = { tapOffset ->
                        if (isLocked) return@detectTapGestures
                        val width = containerSize.width.coerceAtLeast(1)
                        interactionToken++
                        if (tapOffset.x < width * 0.45f) {
                            onSeekByDelta(-10)
                            doubleTapFeedback = -10
                        } else if (tapOffset.x > width * 0.55f) {
                            onSeekByDelta(10)
                            doubleTapFeedback = 10
                        } else {
                            onTogglePlay()
                        }
                    },
                )
            }
            .pointerInput(isLocked, containerSize) {
                var dragSideLeft = true
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        dragSideLeft = startOffset.x < (containerSize.width / 2f)
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (isLocked) return@detectVerticalDragGestures
                        change.consume()
                        val h = containerSize.height.coerceAtLeast(300).toFloat()
                        val deltaFraction = (-dragAmount / (h * 0.72f))
                        if (dragSideLeft) {
                            hudIsBrightness = true
                            hudValue = onAdjustBrightness(deltaFraction)
                            hudLabel = "Brightness"
                        } else {
                            hudIsBrightness = false
                            hudValue = onAdjustVolume(deltaFraction)
                            hudLabel = "Volume"
                        }
                        gestureToken++
                    },
                )
            },
    ) {
        videoStageContent(track, Modifier.fillMaxSize())

        // Double-tap seek visual badge (-10s / +10s)
        doubleTapFeedback?.let { deltaSec ->
            Row(
                modifier = Modifier
                    .align(if (deltaSec < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (deltaSec < 0) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = if (deltaSec < 0) "-10s" else "+10s",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }

        // Brightness / Volume vertical swipe HUD
        hudLabel?.let { label ->
            Column(
                modifier = Modifier
                    .align(if (hudIsBrightness) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.76f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (hudIsBrightness) Icons.Rounded.BrightnessHigh else Icons.Rounded.VolumeUp,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(82.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(hudValue.coerceIn(0.05f, 1f))
                            .clip(CircleShape)
                            .background(palette.accent),
                    )
                }
                Text(
                    text = "${(hudValue * 100).toInt()}%",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (isLocked) {
            if (showOverlayControls) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(1.dp, palette.accent.copy(alpha = 0.65f), CircleShape)
                        .clickable {
                            isLocked = false
                            interactionToken++
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock Screen", tint = palette.accent, modifier = Modifier.size(18.dp))
                    Text("Screen Locked • Tap to Unlock", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (showOverlayControls) {
            // Subtle vignette gradient so controls stay effortless to read on OLED Black
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.78f),
                            0.32f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            )

            // Top Floating Control Bar: Title, Speed, Quality, PiP, Lock, Close
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onExitFullscreen) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Exit Fullscreen", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = Color.White.copy(alpha = 0.70f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Playback Speed Selector (0.5x – 2.0x)
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .clickable {
                                    interactionToken++
                                    showSpeedMenu = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = "Playback Speed", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(
                                text = "${playbackSpeed}x",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        DropdownMenu(
                            expanded = showSpeedMenu,
                            onDismissRequest = { showSpeedMenu = false },
                            modifier = Modifier.background(Color(0xFF141418)),
                        ) {
                            speedOptions.forEach { spd ->
                                val active = spd == playbackSpeed
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${spd}x",
                                            color = if (active) palette.accent else Color.White,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    onClick = {
                                        showSpeedMenu = false
                                        interactionToken++
                                        onSelectSpeed(spd)
                                    },
                                )
                            }
                        }
                    }

                    // Video Quality Selector
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .clickable {
                                    interactionToken++
                                    showQualityMenu = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Quality", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(selectedQualityLabel, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        VideoQualityDropdown(
                            expanded = showQualityMenu,
                            options = qualityOptions,
                            selectedLabel = selectedQualityLabel,
                            isLocal = track.isPlayableOffline,
                            onDismiss = { showQualityMenu = false },
                            onSelect = {
                                showQualityMenu = false
                                interactionToken++
                                onSelectQuality(it)
                            },
                        )
                    }

                    if (supportsPiP) {
                        IconButton(
                            onClick = {
                                interactionToken++
                                onEnterPiP()
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    IconButton(
                        onClick = {
                            isLocked = true
                            showOverlayControls = true
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock Controls", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Center Frosted Transport Controls
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                IconButton(onClick = { interactionToken++; onPrevious() }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { interactionToken++; onSeekByDelta(-10) }) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.5.dp, palette.accent.copy(alpha = 0.72f), CircleShape)
                        .clickable {
                            interactionToken++
                            onTogglePlay()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = { interactionToken++; onSeekByDelta(10) }) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = { interactionToken++; onNext() }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }

            // Bottom Frosted Timeline + Aspect Ratio (Fit/Fill/Zoom) + Portrait<->Landscape Rotate
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WaveScrubber(
                    progress = progress,
                    isPlaying = isPlaying,
                    style = waveStyle,
                    onSeek = { frac ->
                        interactionToken++
                        onSeekFraction(frac)
                    },
                    height = 30.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatDuration(positionSeconds)} / ${formatDuration(durationSeconds)}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Aspect Mode Selector (Fit / Fill / Zoom)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .clickable {
                                    interactionToken++
                                    onCycleAspectMode()
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(aspectMode.label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Rotate / Exit Fullscreen button
                        IconButton(onClick = onExitFullscreen) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = "Toggle Orientation / Exit Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onExitFullscreen) {
                            Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit Fullscreen", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

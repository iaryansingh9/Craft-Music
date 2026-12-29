package com.craftmusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.craftmusic.core.model.LyricLine
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.PlayerLayoutStyle
import com.craftmusic.core.model.WaveProgressStyle
import com.craftmusic.ui.components.CraftArtwork
import com.craftmusic.ui.components.WaveScrubber
import com.craftmusic.ui.components.craftGlobalSwipeGestures
import com.craftmusic.ui.components.formatDuration
import com.craftmusic.ui.theme.AmbientLightingBackdrop
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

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
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onMinimize: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val activeTrack = track ?: return
    val palette = LocalCraftPalette.current
    val progress = if (durationSeconds > 0) positionSeconds.toFloat() / durationSeconds.toFloat() else 0f
    val lyricsListState = rememberLazyListState()
    val lyrics = activeTrack.lyrics.ifEmpty {
        listOf(
            LyricLine(0, "${activeTrack.title} — ${activeTrack.artist}"),
            LyricLine(12, "Ad-free lossless ambient stream ready"),
            LyricLine(24, "Swipe artwork left or right to skip track"),
            LyricLine(36, "Swipe down anywhere to minimize player"),
        )
    }
    val activeLyricIndex = lyrics.indexOfLast { it.timeSeconds <= positionSeconds }.coerceAtLeast(0)

    LaunchedEffect(activeLyricIndex, isLyricsVisible) {
        if (isLyricsVisible && activeLyricIndex in lyrics.indices) {
            lyricsListState.animateScrollToItem(activeLyricIndex.coerceAtLeast(0))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .craftGlobalSwipeGestures(
                allowVerticalDown = {
                    !isLyricsVisible ||
                        lyricsListState.firstVisibleItemIndex == 0 &&
                        lyricsListState.firstVisibleItemScrollOffset < 12
                },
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
                    lyrics = lyrics,
                    activeLyricIndex = activeLyricIndex,
                    isWideLandscape = isWideLandscape,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    onSwitchMode = onSwitchMode,
                    onToggleShuffle = onToggleShuffle,
                    onToggleLike = onToggleLike,
                    onToggleLyrics = onToggleLyrics,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenDeskDock = onOpenDeskDock,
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
                    isShuffle = isShuffle,
                    isLyricsVisible = isLyricsVisible,
                    lyrics = lyrics,
                    activeLyricIndex = activeLyricIndex,
                    isWideLandscape = isWideLandscape,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekFraction = onSeekFraction,
                    onSwitchMode = onSwitchMode,
                    onToggleShuffle = onToggleShuffle,
                    onToggleLike = onToggleLike,
                    onToggleLyrics = onToggleLyrics,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenDeskDock = onOpenDeskDock,
                    videoStageContent = videoStageContent,
                )
            }

            else -> {
                // Default confirmed YouTube Music Clean layout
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

                        Spacer(Modifier.height(if (isWideLandscape) 20.dp else 14.dp))

                        if (isWideLandscape) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(32.dp),
                            ) {
                                // Landscape preserves cover artwork / video on left while lyrics appear above wave on right
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ArtworkOrVideoStage(
                                        track = activeTrack,
                                        playbackMode = playbackMode,
                                        onNext = onNext,
                                        onPrevious = onPrevious,
                                        videoStageContent = videoStageContent,
                                        modifier = Modifier
                                            .widthIn(max = 410.dp)
                                            .aspectRatio(1f),
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    TrackTitleAndBadges(track = activeTrack, isBuffering = isBuffering)
                                    Spacer(Modifier.height(14.dp))

                                    if (isLyricsVisible) {
                                        InlineLyricsAboveWavePanel(
                                            lyrics = lyrics,
                                            activeLyricIndex = activeLyricIndex,
                                            listState = lyricsListState,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(155.dp)
                                                .padding(bottom = 12.dp),
                                        )
                                    }

                                    WaveAndTimestamps(
                                        progress = progress,
                                        positionSeconds = positionSeconds,
                                        durationSeconds = durationSeconds,
                                        isPlaying = isPlaying,
                                        waveStyle = waveStyle,
                                        onSeekFraction = onSeekFraction,
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    PlayerUtilityAndTransportRow(
                                        track = activeTrack,
                                        isPlaying = isPlaying,
                                        isShuffle = isShuffle,
                                        isLyricsVisible = isLyricsVisible,
                                        onTogglePlay = onTogglePlay,
                                        onToggleShuffle = onToggleShuffle,
                                        onToggleLike = onToggleLike,
                                        onDownloadClick = onDownloadClick,
                                        onAddToPlaylist = onAddToPlaylist,
                                        onToggleLyrics = onToggleLyrics,
                                    )
                                }
                            }
                        } else {
                            // Portrait YT Clean: Lyrics button swaps artwork in place cleanly
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedContent(
                                    targetState = isLyricsVisible,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "portraitArtworkLyricsSwap",
                                ) { showLyrics ->
                                    if (showLyrics) {
                                        PortraitLyricsSwapBox(
                                            lyrics = lyrics,
                                            activeLyricIndex = activeLyricIndex,
                                            listState = lyricsListState,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f),
                                        )
                                    } else {
                                        ArtworkOrVideoStage(
                                            track = activeTrack,
                                            playbackMode = playbackMode,
                                            onNext = onNext,
                                            onPrevious = onPrevious,
                                            videoStageContent = videoStageContent,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            TrackTitleAndBadges(track = activeTrack, isBuffering = isBuffering)
                            Spacer(Modifier.height(12.dp))
                            WaveAndTimestamps(
                                progress = progress,
                                positionSeconds = positionSeconds,
                                durationSeconds = durationSeconds,
                                isPlaying = isPlaying,
                                waveStyle = waveStyle,
                                onSeekFraction = onSeekFraction,
                            )
                            Spacer(Modifier.height(14.dp))
                            PlayerUtilityAndTransportRow(
                                track = activeTrack,
                                isPlaying = isPlaying,
                                isShuffle = isShuffle,
                                isLyricsVisible = isLyricsVisible,
                                onTogglePlay = onTogglePlay,
                                onToggleShuffle = onToggleShuffle,
                                onToggleLike = onToggleLike,
                                onDownloadClick = onDownloadClick,
                                onAddToPlaylist = onAddToPlaylist,
                                onToggleLyrics = onToggleLyrics,
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Swipe artwork left/right to change track • Swipe down anywhere to minimize",
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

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
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    isWideLandscape: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val baseDark = Color(track.ambientColors.darkArgb).copy(alpha = 0.98f)
    Box(modifier = Modifier.fillMaxSize().background(palette.bgPrimary)) {
        // Upper artwork with seamless vertical edge fade into ambient surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (isWideLandscape) 0.56f else 0.58f)
                .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
        ) {
            if (playbackMode == PlaybackMode.VIDEO) {
                videoStageContent(track, Modifier.fillMaxSize())
            } else {
                CraftArtwork(track = track, modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp), showVideoBadge = false)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.35f),
                            0.45f to Color.Transparent,
                            0.82f to baseDark.copy(alpha = 0.85f),
                            1f to palette.bgPrimary,
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWideLandscape) 34.dp else 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            NowPlayingTopStrip(
                playbackMode = playbackMode,
                onSwitchMode = onSwitchMode,
                onOpenDeskDock = onOpenDeskDock,
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                if (isLyricsVisible) {
                    CraftSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val current = lyrics.getOrNull(activeLyricIndex)?.text.orEmpty()
                            val next = lyrics.getOrNull(activeLyricIndex + 1)?.text.orEmpty()
                            Text(current, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (next.isNotBlank()) {
                                Text(next, color = palette.textMuted, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
                TrackTitleAndBadges(track = track, isBuffering = isBuffering)
                Spacer(Modifier.height(14.dp))
                WaveAndTimestamps(
                    progress = progress,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds,
                    isPlaying = isPlaying,
                    waveStyle = waveStyle,
                    onSeekFraction = onSeekFraction,
                )
                Spacer(Modifier.height(14.dp))
                PlayerUtilityAndTransportRow(
                    track = track,
                    isPlaying = isPlaying,
                    isShuffle = isShuffle,
                    isLyricsVisible = isLyricsVisible,
                    onTogglePlay = onTogglePlay,
                    onToggleShuffle = onToggleShuffle,
                    onToggleLike = onToggleLike,
                    onDownloadClick = onDownloadClick,
                    onAddToPlaylist = onAddToPlaylist,
                    onToggleLyrics = onToggleLyrics,
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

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
    isShuffle: Boolean,
    isLyricsVisible: Boolean,
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    isWideLandscape: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSwitchMode: (PlaybackMode) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDeskDock: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
    ) {
        if (playbackMode == PlaybackMode.VIDEO) {
            videoStageContent(track, Modifier.fillMaxSize())
        } else {
            CraftArtwork(
                track = track,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
                showVideoBadge = false,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.40f to Color.Black.copy(alpha = 0.25f),
                        0.80f to Color.Black.copy(alpha = 0.78f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWideLandscape) 36.dp else 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            NowPlayingTopStrip(
                playbackMode = playbackMode,
                onSwitchMode = onSwitchMode,
                onOpenDeskDock = onOpenDeskDock,
            )

            CraftSurfaceCard(
                shape = RoundedCornerShape(24.dp),
                tintAccent = Color(track.ambientColors.vibrantArgb),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    if (isLyricsVisible) {
                        Text(
                            text = lyrics.getOrNull(activeLyricIndex)?.text.orEmpty(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    TrackTitleAndBadges(track = track, isBuffering = isBuffering, forceLightText = true)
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
                    PlayerUtilityAndTransportRow(
                        track = track,
                        isPlaying = isPlaying,
                        isShuffle = isShuffle,
                        isLyricsVisible = isLyricsVisible,
                        onTogglePlay = onTogglePlay,
                        onToggleShuffle = onToggleShuffle,
                        onToggleLike = onToggleLike,
                        onDownloadClick = onDownloadClick,
                        onAddToPlaylist = onAddToPlaylist,
                        onToggleLyrics = onToggleLyrics,
                    )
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
            // Centered [Audio | Video] switcher
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(palette.bgElevated.copy(alpha = 0.85f))
                    .border(1.dp, palette.borderSubtle, CircleShape)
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

            // Top-Right Desk Dock trigger
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .background(palette.bgElevated.copy(alpha = 0.85f))
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .clickable(onClick = onOpenDeskDock)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desk Dock", tint = palette.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Dock", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
        )
    }
}

@Composable
private fun ArtworkOrVideoStage(
    track: MediaTrack,
    playbackMode: PlaybackMode,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ambient = Color(track.ambientColors.vibrantArgb)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .border(1.dp, ambient.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
            .craftGlobalSwipeGestures(
                onSwipeLeft = onNext,
                onSwipeRight = onPrevious,
            ),
    ) {
        if (playbackMode == PlaybackMode.VIDEO) {
            videoStageContent(track, Modifier.fillMaxSize())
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
private fun PortraitLyricsSwapBox(
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    CraftSurfaceCard(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(lyrics) { idx, line ->
                val isCurrent = idx == activeLyricIndex
                Text(
                    text = line.text,
                    color = if (isCurrent) palette.textPrimary else palette.textMuted,
                    fontSize = if (isCurrent) 19.sp else 15.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = 25.sp,
                )
            }
        }
    }
}

@Composable
private fun InlineLyricsAboveWavePanel(
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    CraftSurfaceCard(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(lyrics) { idx, line ->
                val active = idx == activeLyricIndex
                Text(
                    text = line.text,
                    color = if (active) palette.accent else palette.textSecondary,
                    fontSize = if (active) 16.sp else 13.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun TrackTitleAndBadges(
    track: MediaTrack,
    isBuffering: Boolean,
    forceLightText: Boolean = false,
) {
    val palette = LocalCraftPalette.current
    val primary = if (forceLightText) Color.White else palette.textPrimary
    val secondary = if (forceLightText) Color.White.copy(alpha = 0.78f) else palette.textSecondary

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = primary,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist + if (isBuffering) " • Resolving stream..." else "",
                color = secondary,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(palette.badgeBg)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = when {
                    track.isLocal -> "Local"
                    track.isOfflineAvailable -> "Offline"
                    else -> track.codecLabel.ifBlank { "OPUS" }
                },
                color = palette.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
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
private fun PlayerUtilityAndTransportRow(
    track: MediaTrack,
    isPlaying: Boolean,
    isShuffle: Boolean,
    isLyricsVisible: Boolean,
    onTogglePlay: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleLyrics: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 5 core bottom buttons (zero Prev/Next arrows — swipe handles track skipping)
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
            IconButton(onClick = onToggleLike) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (track.isLiked) Color(0xFFFB7185) else palette.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
            IconButton(onClick = onDownloadClick) {
                Icon(
                    imageVector = if (track.isPlayableOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = "Offline Download",
                    tint = if (track.isPlayableOffline) palette.accent else palette.textSecondary,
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

        // Single clean LYRICS pill trigger matching YT Music aesthetic
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isLyricsVisible) palette.accentSoft else palette.bgElevated)
                    .border(1.dp, if (isLyricsVisible) palette.accent else palette.borderSubtle, CircleShape)
                    .clickable(onClick = onToggleLyrics)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "LYRICS",
                    color = if (isLyricsVisible) palette.accent else palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    fontSize = 11.5.sp,
                )
            }
        }
    }
}

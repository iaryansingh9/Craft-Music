package com.craftmusic.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.craftmusic.ui.theme.craftChipBorder
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun DeskDockScreen(
    track: MediaTrack?,
    isPlaying: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    playbackMode: PlaybackMode,
    dockLayoutStyle: PlayerLayoutStyle,
    dockWaveStyle: WaveProgressStyle,
    isWakeLockActive: Boolean,
    isFullVideoInDock: Boolean = false,
    onSwitchMode: (PlaybackMode) -> Unit = {},
    onToggleFullVideo: () -> Unit = {},
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onToggleWakeLock: () -> Unit,
    onExitDock: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val activeTrack = track ?: return
    val palette = LocalCraftPalette.current
    val progress = if (durationSeconds > 0) positionSeconds.toFloat() / durationSeconds.toFloat() else 0f

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L)
        }
    }
    val clockStr = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    val dateStr = now.format(DateTimeFormatter.ofPattern("EEE, MMM d"))

    val lyrics = activeTrack.lyrics.ifEmpty {
        listOf(
            LyricLine(0, activeTrack.title),
            LyricLine(12, activeTrack.artist),
        )
    }
    val lyricIdx = lyrics.indexOfLast { it.timeSeconds <= positionSeconds }.coerceAtLeast(0)
    val currentLyric = lyrics.getOrNull(lyricIdx)?.text.orEmpty()
    val nextLyric = lyrics.getOrNull(lyricIdx + 1)?.text.orEmpty()
    val ambientAccent = Color(activeTrack.ambientColors.vibrantArgb)

    // Full-Video Desk Dock mode works cleanly across ALL 4 layout styles
    if (isFullVideoInDock) {
        FullVideoDeskDockOverlay(
            track = activeTrack,
            clockStr = clockStr,
            currentLyric = currentLyric,
            isPlaying = isPlaying,
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds,
            progress = progress,
            dockWaveStyle = dockWaveStyle,
            isWakeLockActive = isWakeLockActive,
            onTogglePlay = onTogglePlay,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeekFraction = onSeekFraction,
            onToggleWakeLock = onToggleWakeLock,
            onExitFullVideo = onToggleFullVideo,
            onExitDock = onExitDock,
            videoStageContent = videoStageContent,
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .craftGlobalSwipeGestures(onSwipeDown = onExitDock),
    ) {
        val isWide = maxWidth >= 600.dp || maxWidth > maxHeight * 1.15f
        val outerMaxHeight = maxHeight
        val isCompactHeight = outerMaxHeight < 520.dp

        when (dockLayoutStyle) {
            PlayerLayoutStyle.NEBULA_HERO -> {
                if (playbackMode == PlaybackMode.VIDEO) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        videoStageContent(activeTrack, Modifier.fillMaxSize())
                    }
                } else {
                    CraftArtwork(
                        track = activeTrack,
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
                                0f to Color.Black.copy(alpha = 0.50f),
                                0.45f to Color.Black.copy(alpha = 0.36f),
                                0.85f to Color.Black.copy(alpha = 0.86f),
                                1f to Color.Black.copy(alpha = 0.96f),
                            ),
                        ),
                )
            }

            PlayerLayoutStyle.SPLIT_FADE -> {
                Box(modifier = Modifier.fillMaxSize().background(palette.bgPrimary))
                AmbientLightingBackdrop(intensityMultiplier = 0.72f)
            }

            PlayerLayoutStyle.AMBIENT_GLASS_DOCK -> {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                AmbientLightingBackdrop(intensityMultiplier = 0.95f)
            }

            PlayerLayoutStyle.YT_CLEAN -> {
                AmbientLightingBackdrop(intensityMultiplier = 1.25f)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isWide) 26.dp else 14.dp,
                    vertical = if (isCompactHeight) 8.dp else 14.dp,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Dock Header: Clock + [Audio|Video] + [Full Video] + [Awake] + [Exit]
            DeskDockTopHudBar(
                clockStr = clockStr,
                dateStr = dateStr,
                playbackMode = playbackMode,
                isWide = isWide,
                isCompactHeight = isCompactHeight,
                isWakeLockActive = isWakeLockActive,
                onSwitchMode = onSwitchMode,
                onToggleFullVideo = onToggleFullVideo,
                onToggleWakeLock = onToggleWakeLock,
                onExitDock = onExitDock,
            )

            // Main Dock Content across ALL 4 layout styles
            when (dockLayoutStyle) {
                PlayerLayoutStyle.SPLIT_FADE -> {
                    SplitFadeDeskDockBody(
                        track = activeTrack,
                        isPlaying = isPlaying,
                        playbackMode = playbackMode,
                        currentLyric = currentLyric,
                        nextLyric = nextLyric,
                        ambientAccent = ambientAccent,
                        isWide = isWide,
                        isCompactHeight = isCompactHeight,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleFullVideo = onToggleFullVideo,
                        videoStageContent = videoStageContent,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }

                PlayerLayoutStyle.NEBULA_HERO -> {
                    NebulaHeroDeskDockBody(
                        track = activeTrack,
                        isPlaying = isPlaying,
                        currentLyric = currentLyric,
                        nextLyric = nextLyric,
                        ambientAccent = ambientAccent,
                        isCompactHeight = isCompactHeight,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleFullVideo = onToggleFullVideo,
                        playbackMode = playbackMode,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }

                PlayerLayoutStyle.AMBIENT_GLASS_DOCK -> {
                    AmbientGlassDeskDockBody(
                        track = activeTrack,
                        clockStr = clockStr,
                        dateStr = dateStr,
                        playbackMode = playbackMode,
                        currentLyric = currentLyric,
                        nextLyric = nextLyric,
                        ambientAccent = ambientAccent,
                        isPlaying = isPlaying,
                        isWide = isWide,
                        isCompactHeight = isCompactHeight,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onToggleFullVideo = onToggleFullVideo,
                        videoStageContent = videoStageContent,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }

                PlayerLayoutStyle.YT_CLEAN -> {
                    if (isWide) {
                        val artSize = when {
                            isCompactHeight -> 164.dp
                            else -> 236.dp
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = if (isCompactHeight) 6.dp else 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 22.dp else 32.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(0.88f)
                                    .fillMaxHeight()
                                    .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                                contentAlignment = Alignment.Center,
                            ) {
                                DockPrimaryVisual(
                                    track = activeTrack,
                                    isPlaying = isPlaying,
                                    playbackMode = playbackMode,
                                    dockLayoutStyle = dockLayoutStyle,
                                    artSize = artSize,
                                    ambientAccent = ambientAccent,
                                    onToggleFullVideo = onToggleFullVideo,
                                    videoStageContent = videoStageContent,
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1.18f),
                                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 7.dp else 13.dp),
                            ) {
                                Text(
                                    text = activeTrack.title,
                                    color = palette.textPrimary,
                                    fontSize = if (isCompactHeight) 19.sp else 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = if (isCompactHeight) 1 else 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = activeTrack.artist,
                                    color = palette.textSecondary,
                                    fontSize = if (isCompactHeight) 13.sp else 15.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )

                                CraftSurfaceCard(
                                    shape = RoundedCornerShape(if (isCompactHeight) 14.dp else 18.dp),
                                    tintAccent = ambientAccent,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(if (isCompactHeight) 9.dp else 15.dp),
                                    ) {
                                        Text(
                                            text = currentLyric,
                                            color = palette.textPrimary,
                                            fontSize = if (isCompactHeight) 14.5.sp else 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = if (isCompactHeight) 19.sp else 25.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (nextLyric.isNotBlank()) {
                                            Spacer(Modifier.height(if (isCompactHeight) 2.dp else 5.dp))
                                            Text(
                                                text = nextLyric,
                                                color = palette.textMuted,
                                                fontSize = if (isCompactHeight) 11.5.sp else 13.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                DeskDockVisualizerBars(
                                    isPlaying = isPlaying,
                                    ambientColor = ambientAccent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (isCompactHeight) 26.dp else 40.dp),
                                )
                            }
                        }
                    } else {
                        val portraitArtSize = if (outerMaxHeight < 640.dp) 164.dp else 198.dp
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier.craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                                contentAlignment = Alignment.Center,
                            ) {
                                DockPrimaryVisual(
                                    track = activeTrack,
                                    isPlaying = isPlaying,
                                    playbackMode = playbackMode,
                                    dockLayoutStyle = dockLayoutStyle,
                                    artSize = portraitArtSize,
                                    ambientAccent = ambientAccent,
                                    onToggleFullVideo = onToggleFullVideo,
                                    videoStageContent = videoStageContent,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = activeTrack.title,
                                color = palette.textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = activeTrack.artist,
                                color = palette.textSecondary,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            CraftSurfaceCard(
                                shape = RoundedCornerShape(16.dp),
                                tintAccent = ambientAccent,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                                    Text(
                                        text = currentLyric,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (nextLyric.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = nextLyric,
                                            color = palette.textMuted,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            DeskDockVisualizerBars(
                                isPlaying = isPlaying,
                                ambientColor = ambientAccent,
                                modifier = Modifier.fillMaxWidth().height(32.dp),
                            )
                        }
                    }
                }
            }

            // Bottom Dock Scrubber + Playback Controls
            if (dockLayoutStyle == PlayerLayoutStyle.NEBULA_HERO) {
                Column(verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)) {
                    WaveScrubber(
                        progress = progress,
                        isPlaying = isPlaying,
                        style = dockWaveStyle,
                        onSeek = onSeekFraction,
                        height = if (isCompactHeight) 22.dp else 30.dp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatDuration(positionSeconds), color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                        Text(formatDuration(durationSeconds), color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                    }
                    // 3 chunky Nebula Hero pill pads
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isCompactHeight) 44.dp else 54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onPrevious),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.15f)
                                .height(if (isCompactHeight) 44.dp else 54.dp)
                                .clip(CircleShape)
                                .background(ambientAccent.copy(alpha = 0.35f))
                                .border(1.dp, ambientAccent.copy(alpha = 0.65f), CircleShape)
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
                                .height(if (isCompactHeight) 44.dp else 54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onNext),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)) {
                    WaveScrubber(
                        progress = progress,
                        isPlaying = isPlaying,
                        style = dockWaveStyle,
                        onSeek = onSeekFraction,
                        height = if (isCompactHeight) 24.dp else 32.dp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatDuration(positionSeconds), color = palette.textMuted, fontSize = 12.sp)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            IconButton(onClick = onPrevious) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(if (isCompactHeight) 26.dp else 30.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (isCompactHeight) 48.dp else 60.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                                    .clickable(onClick = onTogglePlay),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                                    modifier = Modifier.size(if (isCompactHeight) 28.dp else 34.dp),
                                )
                            }
                            IconButton(onClick = onNext) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(if (isCompactHeight) 26.dp else 30.dp),
                                )
                            }
                        }

                        Text(formatDuration(durationSeconds), color = palette.textMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeskDockTopHudBar(
    clockStr: String,
    dateStr: String,
    playbackMode: PlaybackMode,
    isWide: Boolean,
    isCompactHeight: Boolean,
    isWakeLockActive: Boolean,
    onSwitchMode: (PlaybackMode) -> Unit,
    onToggleFullVideo: () -> Unit,
    onToggleWakeLock: () -> Unit,
    onExitDock: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = clockStr,
                color = palette.textPrimary,
                fontSize = when {
                    isCompactHeight -> 28.sp
                    isWide -> 46.sp
                    else -> 28.sp
                },
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                maxLines = 1,
                softWrap = false,
            )
            if (!isCompactHeight || isWide) {
                Text(
                    text = "$dateStr • Craft Dock",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Audio / Video switcher directly inside Desk Dock across ALL modes
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.bgElevated.copy(alpha = 0.9f))
                    .craftChipBorder(CircleShape)
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(PlaybackMode.AUDIO to "Audio", PlaybackMode.VIDEO to "Video").forEach { (mode, label) ->
                    val active = playbackMode == mode
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) palette.accent else Color.Transparent)
                            .clickable { onSwitchMode(mode) }
                            .padding(horizontal = if (isWide) 10.dp else 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (active) {
                                if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White
                            } else {
                                palette.textSecondary
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Full Video option right inside Desk Dock across ALL 4 layout modes
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accentSoft)
                    .craftChipBorder(CircleShape, selected = true)
                    .clickable(onClick = onToggleFullVideo)
                    .padding(horizontal = if (isWide) 10.dp else 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Full Video", tint = palette.accent, modifier = Modifier.size(15.dp))
                if (isWide) {
                    Spacer(Modifier.width(4.dp))
                    Text("Full Video", color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isWakeLockActive) palette.accentSoft else palette.bgElevated)
                    .craftChipBorder(CircleShape, selected = isWakeLockActive)
                    .clickable(onClick = onToggleWakeLock)
                    .padding(horizontal = if (isWide) 10.dp else 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LightMode,
                    contentDescription = "Wake Lock",
                    tint = if (isWakeLockActive) palette.accent else palette.textMuted,
                    modifier = Modifier.size(14.dp),
                )
                if (isWide) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isWakeLockActive) "Awake" else "Sleep",
                        color = if (isWakeLockActive) palette.accent else palette.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.bgElevated)
                    .craftChipBorder(CircleShape)
                    .clickable(onClick = onExitDock)
                    .padding(horizontal = if (isWide) 11.dp else 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CloseFullscreen, contentDescription = "Exit Dock", tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Exit", color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun SplitFadeDeskDockBody(
    track: MediaTrack,
    isPlaying: Boolean,
    playbackMode: PlaybackMode,
    currentLyric: String,
    nextLyric: String,
    ambientAccent: Color,
    isWide: Boolean,
    isCompactHeight: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFullVideo: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    if (isWide) {
        Row(
            modifier = modifier.padding(vertical = if (isCompactHeight) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
            ) {
                if (playbackMode == PlaybackMode.VIDEO) {
                    videoStageContent(track, Modifier.fillMaxSize())
                    IconButton(
                        onClick = onToggleFullVideo,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Full Video", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                } else {
                    CraftArtwork(track = track, modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(0.dp), showVideoBadge = false)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.45f to Color.Transparent,
                                    0.85f to palette.bgPrimary.copy(alpha = 0.72f),
                                    1f to palette.bgPrimary,
                                ),
                            ),
                    )
                }
            }

            Spacer(Modifier.width(18.dp))

            Column(
                modifier = Modifier.weight(1.1f),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 12.dp),
            ) {
                Text(track.artist, color = palette.textSecondary, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.title, color = palette.textPrimary, fontSize = if (isCompactHeight) 20.sp else 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                CraftSurfaceCard(shape = RoundedCornerShape(16.dp), tintAccent = ambientAccent) {
                    Column(modifier = Modifier.fillMaxWidth().padding(if (isCompactHeight) 10.dp else 14.dp)) {
                        Text(currentLyric, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = if (isCompactHeight) 14.sp else 17.sp, maxLines = 2)
                        if (nextLyric.isNotBlank()) {
                            Text(nextLyric, color = palette.textMuted, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
                DeskDockVisualizerBars(
                    isPlaying = isPlaying,
                    ambientColor = ambientAccent,
                    modifier = Modifier.fillMaxWidth().height(if (isCompactHeight) 26.dp else 38.dp),
                )
            }
        }
    } else {
        Column(
            modifier = modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
            ) {
                if (playbackMode == PlaybackMode.VIDEO) {
                    videoStageContent(track, Modifier.fillMaxSize())
                } else {
                    CraftArtwork(track = track, modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(20.dp), showVideoBadge = false)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.45f to Color.Transparent,
                                    1f to palette.bgPrimary,
                                ),
                            ),
                    )
                }
            }
            Text(track.title, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$currentLyric • ${track.artist}", color = palette.accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DeskDockVisualizerBars(isPlaying = isPlaying, ambientColor = ambientAccent, modifier = Modifier.fillMaxWidth().height(30.dp))
        }
    }
}

@Composable
private fun NebulaHeroDeskDockBody(
    track: MediaTrack,
    isPlaying: Boolean,
    currentLyric: String,
    nextLyric: String,
    ambientAccent: Color,
    isCompactHeight: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFullVideo: () -> Unit,
    playbackMode: PlaybackMode,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious)
            .padding(vertical = if (isCompactHeight) 6.dp else 14.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (playbackMode == PlaybackMode.VIDEO) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = onToggleFullVideo)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Expand Full Video", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = track.title,
            color = Color.White,
            fontSize = if (isCompactHeight) 22.sp else 30.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = track.artist,
            color = Color.White.copy(alpha = 0.80f),
            fontSize = if (isCompactHeight) 13.sp else 15.5.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(if (isCompactHeight) 6.dp else 12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 12.dp, vertical = if (isCompactHeight) 7.dp else 11.dp),
        ) {
            Column {
                Text(currentLyric, color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (isCompactHeight) 13.5.sp else 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (nextLyric.isNotBlank() && !isCompactHeight) {
                    Text(nextLyric, color = Color.White.copy(alpha = 0.65f), fontSize = 12.5.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(if (isCompactHeight) 6.dp else 10.dp))
        DeskDockVisualizerBars(
            isPlaying = isPlaying,
            ambientColor = ambientAccent,
            modifier = Modifier.fillMaxWidth().height(if (isCompactHeight) 24.dp else 36.dp),
        )
    }
}

@Composable
private fun FullVideoDeskDockOverlay(
    track: MediaTrack,
    clockStr: String,
    currentLyric: String,
    isPlaying: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    dockWaveStyle: WaveProgressStyle,
    isWakeLockActive: Boolean,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onToggleWakeLock: () -> Unit,
    onExitFullVideo: () -> Unit,
    onExitDock: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    val palette = LocalCraftPalette.current
    var showHud by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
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
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.3f to Color.Transparent,
                            0.7f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.85f),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    Text(clockStr, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleWakeLock) {
                        Icon(
                            Icons.Rounded.LightMode,
                            contentDescription = "Wake Lock",
                            tint = if (isWakeLockActive) palette.accent else Color.White.copy(alpha = 0.7f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .clickable(onClick = onExitFullVideo)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit Full Video", tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dock Split", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                    IconButton(onClick = onExitDock) {
                        Icon(Icons.Rounded.CloseFullscreen, contentDescription = "Exit Dock", tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (currentLyric.isNotBlank()) {
                    Text(currentLyric, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                WaveScrubber(progress = progress, isPlaying = isPlaying, style = dockWaveStyle, onSeek = onSeekFraction, height = 26.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatDuration(positionSeconds), color = Color.White.copy(alpha = 0.8f), fontSize = 11.5.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        IconButton(onClick = onPrevious) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(28.dp)) }
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp)) }
                    }
                    Text(formatDuration(durationSeconds), color = Color.White.copy(alpha = 0.8f), fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
private fun DockPrimaryVisual(
    track: MediaTrack,
    isPlaying: Boolean,
    playbackMode: PlaybackMode,
    dockLayoutStyle: PlayerLayoutStyle,
    artSize: Dp,
    ambientAccent: Color,
    onToggleFullVideo: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
) {
    if (playbackMode == PlaybackMode.VIDEO) {
        Box(
            modifier = Modifier
                .size(artSize)
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black),
        ) {
            videoStageContent(track, Modifier.fillMaxSize())
            IconButton(
                onClick = onToggleFullVideo,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f)),
            ) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Full Video in Dock", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        return
    }

    when (dockLayoutStyle) {
        PlayerLayoutStyle.AMBIENT_GLASS_DOCK -> {
            Box(
                modifier = Modifier
                    .size(artSize)
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.5.dp, ambientAccent.copy(alpha = 0.55f), RoundedCornerShape(26.dp)),
            ) {
                CraftArtwork(
                    track = track,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(26.dp),
                )
            }
        }
        PlayerLayoutStyle.SPLIT_FADE, PlayerLayoutStyle.YT_CLEAN, PlayerLayoutStyle.NEBULA_HERO -> {
            CraftArtwork(
                track = track,
                modifier = Modifier.size(artSize),
                shape = RoundedCornerShape(28.dp),
            )
        }
    }
}

@Composable
internal fun SpinningVinylArtwork(
    track: MediaTrack,
    isPlaying: Boolean,
    size: Dp,
    accentColor: Color,
) {
    var discAngle by remember(track.id) { mutableStateOf(0f) }
    LaunchedEffect(isPlaying, track.id) {
        var lastNs = 0L
        while (isPlaying) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = (ns - lastNs) / 1_000_000_000f
                    discAngle = (discAngle + dt * 32f) % 360f
                }
                lastNs = ns
            }
        }
    }

    val palette = LocalCraftPalette.current
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = discAngle }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF1E222A), Color(0xFF0A0C10), Color(0xFF1A1D24)),
                ),
            )
            .border(3.dp, accentColor.copy(alpha = 0.42f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize(0.76f)
                .clip(CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CraftArtwork(
                track = track,
                modifier = Modifier.fillMaxSize(),
                shape = CircleShape,
                showVideoBadge = false,
            )
        }
        Box(
            modifier = Modifier
                .size((size.value * 0.13f).dp.coerceAtLeast(18.dp))
                .clip(CircleShape)
                .background(palette.bgPrimary)
                .border(2.dp, Color.White.copy(alpha = 0.38f), CircleShape),
        )
    }
}

@Composable
private fun DeskDockVisualizerBars(
    isPlaying: Boolean,
    ambientColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    val transition = rememberInfiniteTransition(label = "dockVisualizer")
    val tick by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dockVizPhase",
    )

    Canvas(modifier = modifier) {
        val barCount = 24
        val spacing = size.width / barCount
        val barWidth = (spacing * 0.56f).coerceAtLeast(4f)
        for (i in 0 until barCount) {
            val factor = if (isPlaying) {
                0.24f + 0.72f * abs(sin(tick * 2f + i * 0.55f))
            } else {
                0.20f + 0.14f * ((i % 3) / 2f)
            }
            val barH = size.height * factor
            val x = i * spacing + (spacing - barWidth) / 2f
            val y = size.height - barH
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(ambientColor, palette.accent.copy(alpha = 0.72f))),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

@Composable
private fun AmbientGlassDeskDockBody(
    track: MediaTrack,
    clockStr: String,
    dateStr: String,
    playbackMode: PlaybackMode,
    currentLyric: String,
    nextLyric: String,
    ambientAccent: Color,
    isPlaying: Boolean,
    isWide: Boolean,
    isCompactHeight: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleFullVideo: () -> Unit,
    videoStageContent: @Composable (MediaTrack, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSyncedLyricsTab by remember { mutableStateOf(false) }

    if (isWide) {
        val visualSize = if (isCompactHeight) 170.dp else 236.dp
        Row(
            modifier = modifier.padding(vertical = if (isCompactHeight) 6.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 20.dp else 30.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(0.92f)
                    .fillMaxHeight()
                    .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                contentAlignment = Alignment.Center,
            ) {
                DockPrimaryVisual(
                    track = track,
                    isPlaying = isPlaying,
                    playbackMode = playbackMode,
                    dockLayoutStyle = PlayerLayoutStyle.AMBIENT_GLASS_DOCK,
                    artSize = visualSize,
                    ambientAccent = ambientAccent,
                    onToggleFullVideo = onToggleFullVideo,
                    videoStageContent = videoStageContent,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.12f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.055f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                    .padding(if (isCompactHeight) 12.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 7.dp else 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = clockStr,
                            color = Color.White,
                            fontSize = if (isCompactHeight) 28.sp else 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1).sp,
                        )
                        Text(
                            text = dateStr,
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 11.sp,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, ambientAccent.copy(alpha = 0.4f), CircleShape)
                            .clickable { showSyncedLyricsTab = !showSyncedLyricsTab }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (showSyncedLyricsTab) "Synced Lyric" else "Now Playing",
                            color = ambientAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = if (isCompactHeight) 18.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = if (isCompactHeight) 12.5.sp else 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (currentLyric.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .border(1.dp, ambientAccent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                            .padding(if (isCompactHeight) 8.dp else 12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = currentLyric,
                                color = Color.White,
                                fontSize = if (isCompactHeight) 13.5.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (nextLyric.isNotBlank()) {
                                Text(
                                    text = nextLyric,
                                    color = Color.White.copy(alpha = 0.50f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                DeskDockVisualizerBars(
                    isPlaying = isPlaying,
                    ambientColor = ambientAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 22.dp else 34.dp),
                )
            }
        }
    } else {
        val portraitArt = if (isCompactHeight) 156.dp else 198.dp
        Column(
            modifier = modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                contentAlignment = Alignment.Center,
            ) {
                DockPrimaryVisual(
                    track = track,
                    isPlaying = isPlaying,
                    playbackMode = playbackMode,
                    dockLayoutStyle = PlayerLayoutStyle.AMBIENT_GLASS_DOCK,
                    artSize = portraitArt,
                    ambientAccent = ambientAccent,
                    onToggleFullVideo = onToggleFullVideo,
                    videoStageContent = videoStageContent,
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.055f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (currentLyric.isNotBlank()) {
                    Text(
                        text = currentLyric,
                        color = ambientAccent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DeskDockVisualizerBars(
                    isPlaying = isPlaying,
                    ambientColor = ambientAccent,
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                )
            }
        }
    }
}

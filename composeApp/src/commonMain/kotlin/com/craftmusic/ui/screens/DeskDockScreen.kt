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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
            LyricLine(0, "${activeTrack.title} • ${activeTrack.artist}"),
            LyricLine(12, "StandBy Desk Dock • Swipe cover to switch song"),
            LyricLine(24, "Zero ads • Zero tracking • Local & Stream ready"),
        )
    }
    val lyricIdx = lyrics.indexOfLast { it.timeSeconds <= positionSeconds }.coerceAtLeast(0)
    val currentLyric = lyrics.getOrNull(lyricIdx)?.text.orEmpty()
    val nextLyric = lyrics.getOrNull(lyricIdx + 1)?.text.orEmpty()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .craftGlobalSwipeGestures(onSwipeDown = onExitDock),
    ) {
        val isWide = maxWidth >= 700.dp

        when (dockLayoutStyle) {
            PlayerLayoutStyle.NEBULA_HERO -> {
                CraftArtwork(
                    track = activeTrack,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                    showVideoBadge = false,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.84f), Color.Black.copy(alpha = 0.56f)),
                            ),
                        ),
                )
            }
            PlayerLayoutStyle.SPLIT_FADE -> {
                AmbientLightingBackdrop(intensityMultiplier = 1.25f)
            }
            else -> {
                AmbientLightingBackdrop(intensityMultiplier = 1.3f)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 34.dp else 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Dock Header: Clock + WakeLock toggle + Exit Dock
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = clockStr,
                        color = palette.textPrimary,
                        fontSize = if (isWide) 52.sp else 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1).sp,
                    )
                    Text(
                        text = "$dateStr • Craft Dock",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isWakeLockActive) palette.accentSoft else palette.bgElevated)
                            .border(1.dp, if (isWakeLockActive) palette.accent else palette.borderSubtle, CircleShape)
                            .clickable(onClick = onToggleWakeLock)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LightMode,
                            contentDescription = "Wake Lock",
                            tint = if (isWakeLockActive) palette.accent else palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isWakeLockActive) "Screen Awake" else "Auto Sleep",
                            color = if (isWakeLockActive) palette.accent else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.bgElevated)
                            .border(1.dp, palette.borderSubtle, CircleShape)
                            .clickable(onClick = onExitDock)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CloseFullscreen, contentDescription = "Exit Dock", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exit", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Main Dock Content: Artwork + Synced Lyrics Spotlight + Visualizer
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(34.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight()
                            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playbackMode == PlaybackMode.VIDEO) {
                            videoStageContent(
                                activeTrack,
                                Modifier
                                    .widthIn(max = 360.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(28.dp)),
                            )
                        } else {
                            CraftArtwork(
                                track = activeTrack,
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .aspectRatio(1f),
                                shape = RoundedCornerShape(28.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1.2f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = activeTrack.title,
                            color = palette.textPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = activeTrack.artist,
                            color = palette.textSecondary,
                            fontSize = 16.sp,
                        )

                        CraftSurfaceCard(
                            shape = RoundedCornerShape(20.dp),
                            tintAccent = Color(activeTrack.ambientColors.vibrantArgb),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                                Text(
                                    text = currentLyric,
                                    color = palette.textPrimary,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 28.sp,
                                )
                                if (nextLyric.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = nextLyric,
                                        color = palette.textMuted,
                                        fontSize = 14.sp,
                                    )
                                }
                            }
                        }

                        DeskDockVisualizerBars(
                            isPlaying = isPlaying,
                            ambientColor = Color(activeTrack.ambientColors.vibrantArgb),
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CraftArtwork(
                        track = activeTrack,
                        modifier = Modifier
                            .size(190.dp)
                            .craftGlobalSwipeGestures(onSwipeLeft = onNext, onSwipeRight = onPrevious),
                        shape = RoundedCornerShape(24.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(activeTrack.title, color = palette.textPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(activeTrack.artist, color = palette.textSecondary, fontSize = 14.sp, maxLines = 1)
                    Spacer(Modifier.height(12.dp))
                    CraftSurfaceCard(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(currentLyric, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            if (nextLyric.isNotBlank()) {
                                Text(nextLyric, color = palette.textMuted, fontSize = 13.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DeskDockVisualizerBars(
                        isPlaying = isPlaying,
                        ambientColor = Color(activeTrack.ambientColors.vibrantArgb),
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                    )
                }
            }

            // Bottom Dock Controls + WaveScrubber
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WaveScrubber(
                    progress = progress,
                    isPlaying = isPlaying,
                    style = dockWaveStyle,
                    onSeek = onSeekFraction,
                    height = 34.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatDuration(positionSeconds), color = palette.textMuted, fontSize = 12.sp)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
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
                        IconButton(onClick = onNext) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(30.dp))
                        }
                    }

                    Text(formatDuration(durationSeconds), color = palette.textMuted, fontSize = 12.sp)
                }
            }
        }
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

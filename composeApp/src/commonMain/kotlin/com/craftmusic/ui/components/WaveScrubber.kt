package com.craftmusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftmusic.core.model.WaveProgressStyle
import com.craftmusic.ui.theme.LocalCraftPalette
import com.craftmusic.ui.theme.LocalCraftSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Interactive 5-style smooth progress scrubber supporting horizontal drag + tap seek
 * while leaving vertical swipe gestures free for parent screen-wide Maximize/Minimize.
 */
@Composable
fun WaveScrubber(
    progress: Float,
    isPlaying: Boolean,
    style: WaveProgressStyle,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    accentOverride: Color? = null,
) {
    val palette = LocalCraftPalette.current
    val surface = LocalCraftSurface.current
    val clampedProgress = progress.coerceIn(0f, 1f)

    val primaryGlow = accentOverride ?: Color(surface.ambientColors.vibrantArgb)
    val secondaryGlow = palette.accent

    val infiniteTransition = rememberInfiniteTransition(label = "wavePhase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhaseFloat",
    )

    val activePhase = if (isPlaying) phase else 0.45f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(onSeek) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeek((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(onSeek) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSeek((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val thumbX = (w * clampedProgress).coerceIn(6f, w - 6f)
        val trackInactive = palette.textPrimary.copy(alpha = if (palette.isDark) 0.16f else 0.18f)

        when (style) {
            WaveProgressStyle.M3_WAVY -> {
                // Inactive straight tail
                drawLine(
                    color = trackInactive,
                    start = Offset(thumbX, cy),
                    end = Offset(w, cy),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // Active smooth sine wave
                val path = Path()
                val amp = if (isPlaying) 3.8.dp.toPx() else 1.5.dp.toPx()
                val freq = 0.055f
                val step = 4f
                var x = 0f
                while (x <= thumbX) {
                    val y = cy + amp * sin(x * freq - activePhase)
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += step
                }
                path.lineTo(thumbX, cy)
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(listOf(secondaryGlow, primaryGlow)),
                    style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round),
                )
                // Thumb pill indicator
                drawRoundRect(
                    color = palette.textPrimary,
                    topLeft = Offset(thumbX - 2.5.dp.toPx(), cy - 8.dp.toPx()),
                    size = Size(5.dp.toPx(), 16.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }

            WaveProgressStyle.DUAL_SILK_HELIX -> {
                // Background base line
                drawLine(
                    color = trackInactive,
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val pathA = Path()
                val pathB = Path()
                val amp = if (isPlaying) 5.5.dp.toPx() else 2.4.dp.toPx()
                var x = 0f
                while (x <= thumbX) {
                    val fade = ((x / thumbX.coerceAtLeast(1f))).coerceIn(0.25f, 1f)
                    val yA = cy + amp * fade * sin(x * 0.042f - activePhase)
                    val yB = cy + amp * fade * sin(x * 0.042f - activePhase + PI.toFloat())
                    if (x == 0f) {
                        pathA.moveTo(x, yA)
                        pathB.moveTo(x, yB)
                    } else {
                        pathA.lineTo(x, yA)
                        pathB.lineTo(x, yB)
                    }
                    x += 4f
                }
                drawPath(
                    path = pathB,
                    color = secondaryGlow.copy(alpha = 0.55f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = pathA,
                    brush = Brush.horizontalGradient(listOf(secondaryGlow, primaryGlow)),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawCircle(
                    color = primaryGlow.copy(alpha = 0.34f),
                    radius = 9.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.8.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
            }

            WaveProgressStyle.GLASS_PILL -> {
                val pillHeight = 9.dp.toPx()
                val top = cy - pillHeight / 2f
                drawRoundRect(
                    color = trackInactive,
                    topLeft = Offset(0f, top),
                    size = Size(w, pillHeight),
                    cornerRadius = CornerRadius(pillHeight / 2f),
                )
                // Ambient bloom under active pill
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            secondaryGlow.copy(alpha = 0.40f),
                            primaryGlow.copy(alpha = 0.45f),
                        ),
                    ),
                    topLeft = Offset(0f, top - 2.5.dp.toPx()),
                    size = Size(thumbX.coerceAtLeast(pillHeight), pillHeight + 5.dp.toPx()),
                    cornerRadius = CornerRadius(pillHeight),
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(secondaryGlow, primaryGlow)),
                    topLeft = Offset(0f, top),
                    size = Size(thumbX.coerceAtLeast(pillHeight), pillHeight),
                    cornerRadius = CornerRadius(pillHeight / 2f),
                )
                // Specular glass highlight
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f),
                    topLeft = Offset(4f, top + 1.5.dp.toPx()),
                    size = Size((thumbX - 8f).coerceAtLeast(0f), 2.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }

            WaveProgressStyle.ELASTIC_BEAM -> {
                // Continuous glowing ribbon with dynamic magnetic bulge near thumb
                drawLine(
                    color = trackInactive,
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val topPath = Path()
                val bottomPath = Path()
                val maxSpread = 7.dp.toPx()
                var x = 0f
                while (x <= w) {
                    val dist = (x - thumbX) / 38f
                    val bell = exp(-(dist * dist))
                    val ripple = if (isPlaying) 0.15f * sin(x * 0.08f + activePhase) else 0f
                    val halfThickness = if (x <= thumbX) {
                        (1.8.dp.toPx() + maxSpread * bell + ripple.dp.toPx()).coerceAtLeast(1.4.dp.toPx())
                    } else {
                        1.4.dp.toPx() + (maxSpread * bell * 0.55f)
                    }
                    if (x == 0f) {
                        topPath.moveTo(x, cy - halfThickness)
                        bottomPath.moveTo(x, cy + halfThickness)
                    } else {
                        topPath.lineTo(x, cy - halfThickness)
                        bottomPath.lineTo(x, cy + halfThickness)
                    }
                    x += 5f
                }
                val combined = Path().apply {
                    addPath(topPath)
                    x = w
                    while (x >= 0f) {
                        val dist = (x - thumbX) / 38f
                        val bell = exp(-(dist * dist))
                        val halfThickness = if (x <= thumbX) {
                            (1.8.dp.toPx() + maxSpread * bell).coerceAtLeast(1.4.dp.toPx())
                        } else {
                            1.4.dp.toPx() + (maxSpread * bell * 0.55f)
                        }
                        lineTo(x, cy + halfThickness)
                        x -= 5f
                    }
                    close()
                }
                drawPath(
                    path = combined,
                    brush = Brush.horizontalGradient(
                        0f to secondaryGlow.copy(alpha = 0.72f),
                        (clampedProgress).coerceIn(0.05f, 0.98f) to primaryGlow,
                        1f to trackInactive,
                    ),
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.5.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
            }

            WaveProgressStyle.COMET_RIBBON -> {
                drawLine(
                    color = trackInactive,
                    start = Offset(0f, cy),
                    end = Offset(w, cy),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val path = Path()
                var x = 0f
                val pulseOffset = if (isPlaying) 2.6.dp.toPx() else 0.8.dp.toPx()
                while (x <= thumbX) {
                    val progressRatio = x / thumbX.coerceAtLeast(1f)
                    val y = cy + pulseOffset * (1f - progressRatio * 0.5f) * cos(x * 0.048f - activePhase)
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += 4f
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        listOf(
                            secondaryGlow.copy(alpha = 0.35f),
                            secondaryGlow.copy(alpha = 0.85f),
                            primaryGlow,
                        ),
                    ),
                    style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round),
                )
                // Bright comet head halo
                drawCircle(
                    color = primaryGlow.copy(alpha = 0.25f),
                    radius = 12.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = primaryGlow.copy(alpha = 0.58f),
                    radius = 7.5.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.2.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
            }
        }
    }
}

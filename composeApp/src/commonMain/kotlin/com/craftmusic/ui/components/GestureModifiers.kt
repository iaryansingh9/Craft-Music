package com.craftmusic.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Screen-wide gesture interceptor in PointerEventPass.Initial so vertical and horizontal
 * swipes work smoothly even when starting over interactive buttons, artwork, or scrubbers,
 * while ordinary taps pass straight through to child click handlers.
 */
fun Modifier.craftGlobalSwipeGestures(
    enabled: Boolean = true,
    allowVerticalDown: () -> Boolean = { true },
    onSwipeUp: (() -> Unit)? = null,
    onSwipeDown: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
    onSwipeRight: (() -> Unit)? = null,
): Modifier = composed {
    if (!enabled) return@composed this
    val triggerPx = with(LocalDensity.current) { 44.dp.toPx() }
    val slopPx = with(LocalDensity.current) { 10.dp.toPx() }

    pointerInput(triggerPx, onSwipeUp, onSwipeDown, onSwipeLeft, onSwipeRight) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var totalDx = 0f
            var totalDy = 0f
            var lockedAxis: Char? = null
            var triggered = false

            while (!triggered) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                if (!change.pressed) break

                val delta = change.positionChange()
                totalDx += delta.x
                totalDy += delta.y

                if (lockedAxis == null) {
                    if (abs(totalDy) > slopPx && abs(totalDy) > abs(totalDx) * 1.2f) {
                        val canVertical = (totalDy < 0f && onSwipeUp != null) ||
                            (totalDy > 0f && onSwipeDown != null && allowVerticalDown())
                        if (canVertical) {
                            lockedAxis = 'V'
                        }
                    } else if (abs(totalDx) > slopPx && abs(totalDx) > abs(totalDy) * 1.2f) {
                        if (onSwipeLeft != null || onSwipeRight != null) {
                            lockedAxis = 'H'
                        }
                    }
                }

                when (lockedAxis) {
                    'V' -> {
                        if (totalDy < -triggerPx && onSwipeUp != null) {
                            change.consume()
                            triggered = true
                            onSwipeUp()
                        } else if (totalDy > triggerPx && onSwipeDown != null && allowVerticalDown()) {
                            change.consume()
                            triggered = true
                            onSwipeDown()
                        }
                    }
                    'H' -> {
                        if (totalDx < -triggerPx && onSwipeLeft != null) {
                            change.consume()
                            triggered = true
                            onSwipeLeft()
                        } else if (totalDx > triggerPx && onSwipeRight != null) {
                            change.consume()
                            triggered = true
                            onSwipeRight()
                        }
                    }
                }
            }
        }
    }
}

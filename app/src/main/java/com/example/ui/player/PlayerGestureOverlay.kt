package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.TechMonoLarge
import com.example.ui.theme.TechMonoMedium
import com.example.ui.util.FormatUtils
import kotlin.math.abs

sealed interface GestureHudState {
    data object None : GestureHudState
    data class Brightness(val fraction: Float) : GestureHudState
    data class Volume(val fraction: Float) : GestureHudState
    data class HorizontalSeek(val targetMs: Long, val deltaMs: Long) : GestureHudState
    data class DoubleTapSeek(val forward: Boolean, val totalDeltaSec: Int) : GestureHudState
    data object SpeedBoost2x : GestureHudState
}

@Composable
fun PlayerGestureSurface(
    isLocked: Boolean,
    isInPipMode: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    onSingleTap: () -> Unit,
    onDoubleTapSeek: (forward: Boolean) -> Unit,
    onLongPressBoostChange: (boosted: Boolean) -> Unit,
    onBrightnessDelta: (deltaFraction: Float) -> Unit,
    onVolumeDelta: (deltaFraction: Float) -> Unit,
    onHorizontalSeekUpdate: (targetMs: Long, deltaMs: Long) -> Unit,
    onHorizontalSeekCommit: (targetMs: Long) -> Unit,
    onZoomPanChange: (zoomDelta: Float, panDelta: Offset) -> Unit,
    onGestureEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isInPipMode) {
        Box(modifier = modifier.fillMaxSize())
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Tap, Double-Tap (±10s), and Long-Press (2x speed) layer
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = { offset ->
                        if (!isLocked) {
                            val forward = offset.x > size.width / 2f
                            onDoubleTapSeek(forward)
                        }
                    },
                    onLongPress = {
                        if (!isLocked) {
                            onLongPressBoostChange(true)
                        }
                    },
                    onPress = {
                        tryAwaitRelease()
                        onLongPressBoostChange(false)
                    },
                )
            }
            // Single-finger drag (brightness / volume / horizontal seek) + two-finger pinch/pan
            .pointerInput(isLocked, currentPositionMs, durationMs) {
                if (isLocked) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    val startY = down.position.y
                    val isLeftSide = startX < size.width * 0.45f
                    val isRightSide = startX > size.width * 0.55f

                    var mode = 0 // 0=undecided, 1=verticalLeft, 2=verticalRight, 3=horizontalSeek, 4=pinchZoom
                    var seekStartPos = currentPositionMs
                    var lastSeekTarget = currentPositionMs
                    var totalHorizontalDx = 0f

                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }

                        if (pressedCount >= 2) {
                            mode = 4
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                onZoomPanChange(zoomChange, panChange)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } else if (pressedCount == 1 && mode != 4) {
                            val change = event.changes.first()
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            val totalDx = change.position.x - startX
                            val totalDy = change.position.y - startY

                            if (mode == 0 && (abs(totalDx) > 22f || abs(totalDy) > 22f)) {
                                mode = if (abs(totalDx) > abs(totalDy) * 1.25f) {
                                    seekStartPos = currentPositionMs
                                    3
                                } else if (isLeftSide) {
                                    1
                                } else if (isRightSide) {
                                    2
                                } else {
                                    3
                                }
                            }

                            when (mode) {
                                1 -> {
                                    val deltaFrac = -dy / (size.height * 0.65f)
                                    onBrightnessDelta(deltaFrac)
                                    change.consume()
                                }
                                2 -> {
                                    val deltaFrac = -dy / (size.height * 0.65f)
                                    onVolumeDelta(deltaFrac)
                                    change.consume()
                                }
                                3 -> {
                                    totalHorizontalDx += dx
                                    // Full screen width drag = ±90 seconds (or full duration if shorter)
                                    val maxSpanMs = if (durationMs in 1L..90_000L) durationMs else 90_000L
                                    val deltaMs = ((totalHorizontalDx / size.width.coerceAtLeast(1)) * maxSpanMs).toLong()
                                    val maxDur = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                    lastSeekTarget = (seekStartPos + deltaMs).coerceIn(0L, maxDur)
                                    onHorizontalSeekUpdate(lastSeekTarget, lastSeekTarget - seekStartPos)
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (mode == 3) {
                        onHorizontalSeekCommit(lastSeekTarget)
                    }
                    if (mode != 0) {
                        onGestureEnd()
                    }
                }
            },
    )
}

@Composable
fun GestureHudOverlay(
    hudState: GestureHudState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Brightness / Volume vertical glass HUD
        AnimatedVisibility(
            visible = hudState is GestureHudState.Brightness || hudState is GestureHudState.Volume,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val isBrightness = hudState is GestureHudState.Brightness
            val fraction = when (hudState) {
                is GestureHudState.Brightness -> hudState.fraction
                is GestureHudState.Volume -> hudState.fraction
                else -> 0f
            }.coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Column(
                    modifier = Modifier
                        .width(156.dp)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (isBrightness) Icons.Rounded.BrightnessHigh else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = if (isBrightness) AccentCyan else ElectricViolet,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "${(fraction * 100).toInt()}%",
                        style = TechMonoLarge,
                        color = Color.White,
                    )
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .width(120.dp)
                            .height(6.dp),
                        color = if (isBrightness) AccentCyan else ElectricViolet,
                        trackColor = Color.White.copy(alpha = 0.2f),
                    )
                }
            }
        }

        // Horizontal scrub seek HUD
        AnimatedVisibility(
            visible = hudState is GestureHudState.HorizontalSeek,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val seek = hudState as? GestureHudState.HorizontalSeek
            if (seek != null) {
                val sign = if (seek.deltaMs >= 0L) "+" else "-"
                val absSec = abs(seek.deltaMs) / 1000L
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CinemaGlass,
                    border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (seek.deltaMs >= 0L) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = FormatUtils.formatDuration(seek.targetMs),
                            style = TechMonoLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "$sign${absSec}s",
                            style = TechMonoMedium,
                            color = AccentCyan,
                        )
                    }
                }
            }
        }

        // Double-tap ±10s indicator positioned on left or right third
        if (hudState is GestureHudState.DoubleTapSeek) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .align(if (hudState.forward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 40.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (hudState.forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = "${if (hudState.forward) "+" else "-"}${hudState.totalDeltaSec}s",
                        style = TechMonoLarge,
                        color = Color.White,
                    )
                }
            }
        }

        // Long-press 2× speed boost pill at top-center
        AnimatedVisibility(
            visible = hudState is GestureHudState.SpeedBoost2x,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.7f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_2x_boost),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

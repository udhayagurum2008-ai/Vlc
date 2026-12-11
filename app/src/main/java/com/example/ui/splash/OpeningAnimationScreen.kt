package com.example.ui.splash

import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.components.ClearPlayLogoMark
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.CinemaBlackBackground
import com.example.ui.theme.CinemaRaised
import com.example.ui.theme.CinemaTextMuted
import com.example.ui.theme.CinemaTextPrimary
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.TechMonoMedium
import kotlinx.coroutines.delay

private val ResolutionSteps = listOf("480p", "720p", "1080p", "1440p", "4K")

/**
 * Cinematic Midnight Cinema opening animation.
 * - Checks for an optional user-supplied `res/raw/intro.mp4` first; falls back to Compose Canvas.
 * - Full ~3 second sequence on cold start; 1 second condensed sequence on warm launch.
 * - Sound off by default; tap anywhere to skip; respects reduce-motion.
 */
@Composable
fun OpeningAnimationScreen(
    isColdStart: Boolean,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current

    val rawIntroResId = remember(context) {
        context.resources.getIdentifier("intro", "raw", context.packageName)
    }
    var useRawIntro by remember(rawIntroResId) { mutableStateOf(rawIntroResId != 0) }
    var finished by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    val skipLabel = stringResource(R.string.tap_to_skip)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlackBackground)
            .testTag("opening_animation_screen")
            .semantics { contentDescription = skipLabel }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { finishOnce() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (useRawIntro && rawIntroResId != 0) {
            RawIntroVideoPlayer(
                rawResId = rawIntroResId,
                onComplete = { finishOnce() },
                onErrorFallback = { useRawIntro = false },
            )
        } else {
            CanvasOpeningSequence(
                isColdStart = isColdStart,
                reduceMotion = reduceMotion,
                onComplete = { finishOnce() },
            )
        }

        // Subtle tap-to-skip cue at bottom
        Text(
            text = skipLabel,
            style = MaterialTheme.typography.labelMedium,
            color = CinemaTextMuted.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        )
    }
}

@Composable
private fun RawIntroVideoPlayer(
    rawResId: Int,
    onComplete: () -> Unit,
    onErrorFallback: () -> Unit,
) {
    val context = LocalContext.current
    val introPlayer = remember(rawResId) {
        androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
            val uri = Uri.parse("android.resource://${context.packageName}/$rawResId")
            setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
            // Sound off by default per spec
            volume = 0f
            addListener(object : androidx.media3.common.Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == androidx.media3.common.Player.STATE_ENDED) {
                        onComplete()
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    onErrorFallback()
                }
            })
            prepare()
            playWhenReady = true
        }
    }

    androidx.compose.runtime.DisposableEffect(introPlayer) {
        onDispose { introPlayer.release() }
    }

    AndroidView(
        factory = { ctx ->
            androidx.media3.ui.PlayerView(ctx).apply {
                useController = false
                player = introPlayer
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun CanvasOpeningSequence(
    isColdStart: Boolean,
    reduceMotion: Boolean,
    onComplete: () -> Unit,
) {
    val totalDurationMs = when {
        reduceMotion -> 650
        isColdStart -> 2950
        else -> 1050
    }

    val progress = remember { Animatable(0f) }

    LaunchedEffect(totalDurationMs) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = totalDurationMs,
                easing = LinearEasing,
            ),
        )
        delay(120)
        onComplete()
    }

    val p = progress.value

    // Phase timings inside 0f..1f
    val sharpenPass = ((p - 0.04f) / 0.56f).coerceIn(0f, 1f)
    val beamProgress = ((p - 0.44f) / 0.24f).coerceIn(0f, 1f)
    val logoFocus = if (reduceMotion) {
        1f
    } else {
        FastOutSlowInEasing.transform(((p - 0.48f) / 0.26f).coerceIn(0f, 1f))
    }
    val shimmer = ((p - 0.66f) / 0.24f).coerceIn(0f, 1f)
    val taglineAlpha = ((p - 0.72f) / 0.18f).coerceIn(0f, 1f)

    val resolutionIndex = (sharpenPass * (ResolutionSteps.size - 1))
        .toInt()
        .coerceIn(0, ResolutionSteps.lastIndex)

    // Full-screen Canvas: pixelated frame sharpening into crisp geometric cinema horizon + sweeping beam
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sweepX = w * (sharpenPass * 1.25f - 0.12f)

        // Stage 1: Coarse pixel blocks on the un-sharpened right side of the sweep
        val coarseCols = 14
        val coarseRows = 24
        val cellW = w / coarseCols
        val cellH = h / coarseRows

        if (!reduceMotion && p < 0.76f) {
            val fadeOutMosaic = (1f - ((p - 0.58f) / 0.18f).coerceIn(0f, 1f))
            for (row in 0 until coarseRows) {
                for (col in 0 until coarseCols) {
                    val cx = col * cellW + cellW * 0.5f
                    val cy = row * cellH + cellH * 0.5f
                    val hash = ((row * 31 + col * 17) % 13) / 13f
                    val distFromCenter = kotlin.math.hypot(
                        (cx - w * 0.5f) / (w * 0.5f),
                        (cy - h * 0.5f) / (h * 0.5f),
                    )
                    val baseIntensity = (1f - distFromCenter * 0.85f).coerceIn(0.08f, 1f)

                    if (cx > sweepX) {
                        // Pixelated / blocky raw frame
                        val blockColor = if ((row + col) % 3 == 0) {
                            ElectricViolet.copy(alpha = 0.14f * baseIntensity * (0.4f + hash * 0.6f) * fadeOutMosaic)
                        } else {
                            CinemaRaised.copy(alpha = 0.55f * baseIntensity * (0.5f + hash * 0.5f) * fadeOutMosaic)
                        }
                        drawRect(
                            color = blockColor,
                            topLeft = Offset(col * cellW + 2f, row * cellH + 2f),
                            size = Size(cellW - 4f, cellH - 4f),
                        )
                    } else {
                        // Sharpened fine pixel micro-grid after sweep passes
                        val crispAlpha = (0.16f * baseIntensity * fadeOutMosaic).coerceIn(0f, 0.2f)
                        drawLine(
                            color = AccentCyan.copy(alpha = crispAlpha),
                            start = Offset(col * cellW, row * cellH),
                            end = Offset((col + 1) * cellW, row * cellH),
                            strokeWidth = 1f,
                        )
                        drawLine(
                            color = ElectricViolet.copy(alpha = crispAlpha * 0.7f),
                            start = Offset(col * cellW, row * cellH),
                            end = Offset(col * cellW, (row + 1) * cellH),
                            strokeWidth = 1f,
                        )
                    }
                }
            }
        }

        // Sharpening front edge laser line
        if (!reduceMotion && sharpenPass > 0.02f && sharpenPass < 0.98f) {
            val edgeAlpha = (1f - kotlin.math.abs(sharpenPass - 0.5f) * 1.4f).coerceIn(0.2f, 0.95f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ElectricViolet.copy(alpha = 0.35f * edgeAlpha),
                        AccentCyan.copy(alpha = 0.75f * edgeAlpha),
                        Color.Transparent,
                    ),
                    startX = sweepX - 70f,
                    endX = sweepX + 24f,
                ),
                topLeft = Offset(sweepX - 70f, 0f),
                size = Size(94f, h),
            )
        }

        // Stage 2: Volumetric diagonal cinema light beam sweeping across before logo locks in
        if (!reduceMotion && beamProgress > 0.01f && beamProgress < 0.99f) {
            val beamX = -w * 0.3f + (w * 1.6f * beamProgress)
            val beamAlpha = kotlin.math.sin(beamProgress * kotlin.math.PI).toFloat().coerceIn(0f, 1f)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        ElectricViolet.copy(alpha = 0.28f * beamAlpha),
                        AccentCyan.copy(alpha = 0.42f * beamAlpha),
                        Color.White.copy(alpha = 0.25f * beamAlpha),
                        Color.Transparent,
                    ),
                    start = Offset(beamX - 180f, 0f),
                    end = Offset(beamX + 180f, h * 0.45f),
                ),
                topLeft = Offset(beamX - 180f, 0f),
                size = Size(360f, h),
            )
        }
    }

    // Center foreground: Resolution count-up transitioning into ClearPlay logo + tagline
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 32.dp),
    ) {
        if (logoFocus > 0.02f) {
            ClearPlayLogoMark(
                modifier = Modifier
                    .size(124.dp)
                    .alpha(logoFocus),
                ringRotationDegrees = (1f - logoFocus) * -75f,
                focusProgress = logoFocus,
                shimmerProgress = shimmer,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayMedium.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = CinemaTextPrimary,
                modifier = Modifier.alpha(logoFocus),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.titleMedium,
                color = AccentCyan.copy(alpha = 0.92f),
                modifier = Modifier.alpha(taglineAlpha),
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Resolution progression readout chip: 480p → 720p → 1080p → 1440p → 4K
        val chipAlpha = if (p < 0.85f) 1f else (1f - (p - 0.85f) / 0.15f).coerceIn(0f, 1f)
        if (!reduceMotion && chipAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .alpha(chipAlpha)
                    .background(
                        color = CinemaRaised.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                val progression = ResolutionSteps
                    .take(resolutionIndex + 1)
                    .joinToString(" → ")
                Text(
                    text = progression,
                    style = TechMonoMedium,
                    color = if (resolutionIndex == ResolutionSteps.lastIndex) {
                        AccentCyan
                    } else {
                        CinemaTextPrimary
                    },
                )
            }
        }
    }
}

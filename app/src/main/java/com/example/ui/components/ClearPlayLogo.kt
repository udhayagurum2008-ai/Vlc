package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.material3.MaterialTheme
import com.example.ui.theme.ClearPlayThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Geometric ClearPlay emblem: a violet-to-cyan play triangle locked inside
 * a segmented camera-lens sharpening focus ring.
 */
@Composable
fun ClearPlayLogoMark(
    modifier: Modifier = Modifier,
    ringRotationDegrees: Float = 0f,
    focusProgress: Float = 1f,
    shimmerProgress: Float = 0f,
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = ClearPlayThemeTokens.extended.accentCyan
    val highlight = Color.White

    Canvas(modifier = modifier) {
        val diameter = size.minDimension
        val radius = diameter * 0.44f
        val center = Offset(size.width / 2f, size.height / 2f)
        val gradientBrush = Brush.linearGradient(
            colors = listOf(primary, accent),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        )

        // Soft optical halo behind the emblem
        if (focusProgress > 0.2f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.24f * focusProgress),
                        accent.copy(alpha = 0.10f * focusProgress),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.38f,
                ),
                radius = radius * 1.38f,
                center = center,
            )
        }

        // Segmented outer sharpening focus ring
        val outerRadius = radius * (1.16f - 0.16f * focusProgress)
        val strokeWidth = diameter * 0.036f
        rotate(degrees = ringRotationDegrees, pivot = center) {
            val arcAngles = listOf(12f to 66f, 102f to 66f, 192f to 66f, 282f to 66f)
            arcAngles.forEach { (startAngle, sweep) ->
                drawArc(
                    brush = gradientBrush,
                    startAngle = startAngle,
                    sweepAngle = sweep * focusProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                    size = Size(outerRadius * 2f, outerRadius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }

            // Four precision cardinal focus ticks
            val tickAngles = listOf(0.0, 90.0, 180.0, 270.0)
            tickAngles.forEach { deg ->
                val rad = deg * PI / 180.0
                val inner = outerRadius * 0.84f
                val outer = outerRadius * 1.07f
                drawLine(
                    brush = gradientBrush,
                    start = Offset(
                        x = center.x + (inner * cos(rad)).toFloat(),
                        y = center.y + (inner * sin(rad)).toFloat(),
                    ),
                    end = Offset(
                        x = center.x + (outer * cos(rad)).toFloat(),
                        y = center.y + (outer * sin(rad)).toFloat(),
                    ),
                    strokeWidth = strokeWidth * 0.9f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Inner geometric play triangle (hollow aperture style)
        val triScale = (0.78f + 0.22f * focusProgress).coerceIn(0f, 1f)
        val triRadius = radius * 0.56f * triScale
        val offsetX = triRadius * 0.12f
        val path = Path().apply {
            moveTo(center.x - triRadius * 0.65f + offsetX, center.y - triRadius * 0.78f)
            lineTo(center.x + triRadius * 0.95f + offsetX, center.y)
            lineTo(center.x - triRadius * 0.65f + offsetX, center.y + triRadius * 0.78f)
            close()
        }
        drawPath(
            path = path,
            brush = gradientBrush,
            alpha = 0.22f * focusProgress,
        )
        drawPath(
            path = path,
            brush = gradientBrush,
            alpha = focusProgress.coerceIn(0f, 1f),
            style = Stroke(
                width = diameter * 0.068f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Lens-flare shimmer glint across the focus ring
        if (shimmerProgress > 0.01f && shimmerProgress < 0.99f) {
            val flareAlpha = sin(shimmerProgress * PI).toFloat().coerceIn(0f, 1f)
            val flareX = center.x - radius + (radius * 2f * shimmerProgress)
            val flareY = center.y - radius * 0.45f + (radius * 0.9f * shimmerProgress)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        highlight.copy(alpha = 0.85f * flareAlpha),
                        accent.copy(alpha = 0.45f * flareAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(flareX, flareY),
                    radius = radius * 0.48f,
                ),
                radius = radius * 0.48f,
                center = Offset(flareX, flareY),
            )
        }
    }
}

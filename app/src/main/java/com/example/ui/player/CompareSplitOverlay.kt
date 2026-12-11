package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.TechMonoSmall
import kotlin.math.roundToInt

/**
 * Real-time vertical Compare split handle rendered over the video surface.
 * Left of the handle displays unmodified source video; right displays the live GPU-enhanced frame.
 */
@Composable
fun CompareSplitOverlay(
    splitX: Float,
    sourceLabel: String,
    enhancedLabel: String,
    onSplitXChange: (Float) -> Unit,
    onExitCompare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentSplitX by rememberUpdatedState(splitX)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("compare_split_overlay"),
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val handleStripWidthDp = 56.dp
        val handleHalfPx = with(density) { (handleStripWidthDp / 2).toPx() }
        val offsetX = (totalWidthPx * splitX - handleHalfPx).roundToInt()

        // Left Original Label
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CinemaGlass,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 74.dp),
        ) {
            Text(
                text = "${stringResource(R.string.enhance_compare_original)} • $sourceLabel",
                style = TechMonoSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Right Enhanced Label
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CinemaGlass,
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.65f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 16.dp, top = 74.dp),
        ) {
            Text(
                text = enhancedLabel,
                style = TechMonoSmall,
                color = AccentCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Draggable vertical divider line + center handle knob
        Box(
            modifier = Modifier
                .offset { IntOffset(x = offsetX, y = 0) }
                .width(handleStripWidthDp)
                .fillMaxHeight()
                .pointerInput(totalWidthPx) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val next = (currentSplitX + dragAmount / totalWidthPx).coerceIn(0.05f, 0.95f)
                        onSplitXChange(next)
                    }
                }
                .testTag("compare_split_handle"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(AccentCyan.copy(alpha = 0.85f)),
            )
            Surface(
                shape = CircleShape,
                color = ElectricViolet,
                border = BorderStroke(2.dp, AccentCyan),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = stringResource(R.string.enhance_compare_hint),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // Bottom Compare hint & Done button
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CinemaGlass,
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.enhance_compare_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                TextButton(
                    onClick = onExitCompare,
                    modifier = Modifier.testTag("compare_exit_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = AccentCyan,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.watchflow.ScreenshotCaptureResult
import com.example.domain.watchflow.SkipIntroState
import com.example.domain.watchflow.UpNextCountdownState
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.CinemaBlackBackground
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.TechMonoSmall

@Composable
fun SkipIntroOverlayPill(
    state: SkipIntroState,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.isVisible,
        enter = fadeIn() + slideInHorizontally { it / 2 },
        exit = fadeOut() + slideOutHorizontally { it / 2 },
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CinemaGlass,
            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.7f)),
            modifier = Modifier.testTag("skip_intro_pill"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Surface(
                    onClick = onSkip,
                    shape = RoundedCornerShape(999.dp),
                    color = ElectricViolet.copy(alpha = 0.75f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.watch_flow_skip_intro, state.skipSeconds),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss skip intro",
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun UpNextCountdownCard(
    state: UpNextCountdownState,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val next = state.nextItem
    AnimatedVisibility(
        visible = state.isVisible && next != null,
        enter = fadeIn() + slideInHorizontally { it / 2 },
        exit = fadeOut() + slideOutHorizontally { it / 2 },
        modifier = modifier,
    ) {
        if (next != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .widthIn(min = 250.dp, max = 320.dp)
                    .testTag("up_next_countdown_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val progress = if (state.totalSeconds > 0) {
                                (state.secondsRemaining.toFloat() / state.totalSeconds.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            CircularProgressIndicator(
                                progress = { progress },
                                color = AccentCyan,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "${state.secondsRemaining}",
                                style = TechMonoSmall,
                                color = Color.White,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.watch_flow_up_next_label),
                                style = TechMonoSmall,
                                color = AccentCyan,
                            )
                            Text(
                                text = next.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.watch_flow_up_next_countdown, state.secondsRemaining),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("up_next_cancel_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.watch_flow_up_next_cancel),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                        Button(
                            onClick = onPlayNow,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentCyan,
                                contentColor = CinemaBlackBackground,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("up_next_play_now_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.watch_flow_up_next_play_now),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenshotCapturedCard(
    result: ScreenshotCaptureResult?,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = result != null && result.success,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        if (result != null && result.success) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CinemaGlass,
                border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("screenshot_saved_card"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.widthIn(max = 190.dp)) {
                        Text(
                            text = stringResource(R.string.watch_flow_screenshot_saved),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (result.displayName.isNotBlank()) {
                            Text(
                                text = result.displayName,
                                style = TechMonoSmall,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val uriStr = result.savedUriString
                    if (uriStr != null && uriStr.startsWith("content://")) {
                        Surface(
                            onClick = { onShare(uriStr) },
                            shape = RoundedCornerShape(10.dp),
                            color = AccentCyan.copy(alpha = 0.2f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.watch_flow_screenshot_share),
                                    tint = AccentCyan,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.watch_flow_screenshot_share),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentCyan,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss screenshot notice",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

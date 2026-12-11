package com.example.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.ThumbnailCacheManager
import com.example.domain.capability.CapabilityCalculator
import com.example.domain.capability.DeviceCapabilityReport
import com.example.domain.model.MediaDetailedInfo
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaType
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileInfoBottomSheet(
    item: MediaItem,
    details: MediaDetailedInfo?,
    isLoading: Boolean,
    capabilityReport: DeviceCapabilityReport?,
    thumbnailCacheManager: ThumbnailCacheManager,
    onPlayClick: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onMarkWatched: () -> Unit,
    onResetProgress: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = ClearPlayThemeTokens.extended
    val resolved = details?.mediaItem ?: item

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.file_info_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (resolved.mediaType == MediaType.VIDEO) {
                    VideoThumbnailImage(
                        uriString = resolved.uriString,
                        dateModifiedSec = resolved.dateModifiedSec,
                        contentDescription = resolved.title,
                        thumbnailCacheManager = thumbnailCacheManager,
                        modifier = Modifier
                            .width(120.dp)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = resolved.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = resolved.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extended.raisedSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (resolved.mediaType == MediaType.VIDEO) {
                            val resText = if (resolved.width > 0 && resolved.height > 0) {
                                "${resolved.width}×${resolved.height}" +
                                    if (resolved.resolutionBadge.label.isNotBlank()) " (${resolved.resolutionBadge.label})" else ""
                            } else {
                                "—"
                            }
                            InspectorRow(stringResource(R.string.file_info_resolution), resText)
                            InspectorRow(
                                stringResource(R.string.file_info_codec),
                                "${details?.videoCodec ?: "—"} (${details?.containerFormat ?: ""})",
                            )
                            InspectorRow(
                                stringResource(R.string.file_info_fps),
                                details?.frameRateFps?.let { String.format("%.2f fps", it) } ?: "—",
                            )
                        }
                        InspectorRow(
                            stringResource(R.string.file_info_duration),
                            FormatUtils.formatDuration(resolved.durationMs),
                        )
                        InspectorRow(
                            stringResource(R.string.file_info_size),
                            FormatUtils.formatFileSize(resolved.sizeBytes),
                        )
                        InspectorRow(
                            stringResource(R.string.file_info_bitrate),
                            FormatUtils.formatBitrate(details?.bitrateBps),
                        )
                        InspectorRow(
                            stringResource(R.string.file_info_audio),
                            details?.audioTracksSummary ?: "—",
                        )
                        InspectorRow(
                            stringResource(R.string.file_info_folder),
                            resolved.folderPath.ifBlank { resolved.folderName },
                        )
                    }
                }

                // Honest screen/upscale projection note for video items
                if (resolved.mediaType == MediaType.VIDEO && resolved.width > 0 && capabilityReport != null) {
                    val rec = capabilityReport.recommendedEnhanceTarget
                    val chip = CapabilityCalculator.formatHonestUpscaleChip(
                        sourceWidth = resolved.width,
                        sourceHeight = resolved.height,
                        enhancedWidth = rec.targetWidth,
                        enhancedHeight = rec.targetHeight,
                        screenWidth = capabilityReport.display.widthPx,
                        screenHeight = capabilityReport.display.heightPx,
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extended.accentCyanContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, extended.accentCyan.copy(alpha = 0.4f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.file_info_upscale_note),
                                style = MaterialTheme.typography.titleSmall,
                                color = extended.accentCyan,
                            )
                            Text(
                                text = chip,
                                style = TechMonoMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Upscaled from ${resolved.width}×${resolved.height} — sharpens edges cleanly, never native 4K.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.mutedText,
                            )
                        }
                    }
                }
            }

            // Phase 5 Watch Flow quick controls (Watch Later / Mark Watched / Reset Progress)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleWatchLater,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("file_info_watch_later_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WatchLater,
                        contentDescription = null,
                        tint = if (item.isWatchLater) extended.accentCyan else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (item.isWatchLater) R.string.watch_flow_in_watch_later else R.string.watch_flow_add_watch_later,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.lastPositionMs > 0L) {
                    OutlinedButton(
                        onClick = onResetProgress,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = stringResource(R.string.watch_flow_reset_progress),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onMarkWatched,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = stringResource(R.string.watch_flow_mark_watched),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = {
                    onDismiss()
                    onPlayClick()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("file_info_play_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.action_play))
            }
        }
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    val extended = ClearPlayThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = extended.mutedText,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = TechMonoMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    HorizontalDivider(color = extended.subtleOutline.copy(alpha = 0.6f))
}

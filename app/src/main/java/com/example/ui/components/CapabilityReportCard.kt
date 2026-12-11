package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.capability.CodecCapability
import com.example.domain.capability.DeviceCapabilityReport
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoLarge
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapabilityReportCard(
    report: DeviceCapabilityReport?,
    isScanning: Boolean,
    onShowHonestLimits: () -> Unit,
    onRescan: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        if (isScanning || report == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = extended.raisedSurface,
                    strokeWidth = 3.dp,
                )
                Text(
                    text = stringResource(R.string.capability_scanning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.mutedText,
                )
            }
            return@Surface
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Friendly headline capability banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                extended.accentCyan.copy(alpha = 0.14f),
                            ),
                        ),
                    )
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extended.accentCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = report.plainSummary,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("capability_plain_summary"),
                            )
                        }
                        if (onRescan != null) {
                            IconButton(
                                onClick = onRescan,
                                modifier = Modifier.testTag("capability_rescan_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.capability_rerun),
                                    tint = extended.mutedText,
                                )
                            }
                        }
                    }

                    Text(
                        text = report.screenResolutionNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                    )
                }
            }

            // Display & Panel telemetry
            SectionRowHeader(
                icon = Icons.Rounded.DisplaySettings,
                title = stringResource(R.string.capability_display_section),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TelemetryPill(
                    label = "Panel",
                    value = report.display.resolutionText,
                )
                TelemetryPill(
                    label = "Refresh",
                    value = "${report.display.activeRefreshRateHz.roundToInt()} Hz" +
                        if (report.display.supportedRefreshRatesHz.size > 1) {
                            " (${report.display.supportedRefreshRatesHz.joinToString("/") { "${it.roundToInt()}" }})"
                        } else {
                            ""
                        },
                )
                TelemetryPill(
                    label = "HDR",
                    value = if (report.display.isHdrSupported) {
                        report.display.hdrTypes.joinToString(", ")
                    } else {
                        stringResource(R.string.capability_hdr_not_supported)
                    },
                    highlighted = report.display.isHdrSupported,
                )
            }

            HorizontalDivider(color = extended.subtleOutline)

            // GPU telemetry
            SectionRowHeader(
                icon = Icons.Rounded.Memory,
                title = stringResource(R.string.capability_gpu_section),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = report.gpu.renderer,
                    style = TechMonoLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${report.gpu.vendor} • ${report.gpu.tier.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                )
            }

            HorizontalDivider(color = extended.subtleOutline)

            // Hardware Decoders Table
            SectionRowHeader(
                icon = Icons.Rounded.Videocam,
                title = stringResource(R.string.capability_decoders_section),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.codecs.forEach { codec ->
                    CodecCapabilityRow(codec = codec)
                }
            }

            // Honest limits button
            TextButton(
                onClick = onShowHonestLimits,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("what_enhance_cant_do_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.capability_what_enhance_cant_do))
            }
        }
    }
}

@Composable
private fun SectionRowHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun TelemetryPill(
    label: String,
    value: String,
    highlighted: Boolean = false,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) extended.accentCyanContainer else extended.raisedSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) extended.accentCyan.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = extended.mutedText,
            )
            Text(
                text = value,
                style = TechMonoMedium,
                color = if (highlighted) extended.accentCyan else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CodecCapabilityRow(codec: CodecCapability) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = extended.raisedSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = codec.displayName,
                        style = TechMonoLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val modeText = when {
                        codec.isHardwareAccelerated -> stringResource(R.string.capability_hw_accelerated)
                        codec.isAvailable -> stringResource(R.string.capability_sw_only)
                        else -> stringResource(R.string.capability_unavailable)
                    }
                    val modeColor = when {
                        codec.isHardwareAccelerated -> extended.accentCyan
                        codec.isAvailable -> extended.highlightAmber
                        else -> extended.mutedText
                    }
                    Text(
                        text = modeText,
                        style = TechMonoSmall,
                        color = modeColor,
                    )
                }
                Text(
                    text = codec.decoderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                val badge = codec.maxResolutionBadge.label.ifBlank { "—" }
                Text(
                    text = badge,
                    style = TechMonoLarge,
                    color = if (codec.isHardwareAccelerated) MaterialTheme.colorScheme.primary else extended.mutedText,
                )
                Text(
                    text = codec.maxResolutionFormatted,
                    style = TechMonoSmall,
                    color = extended.mutedText,
                )
            }
        }
    }
}

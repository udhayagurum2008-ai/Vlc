package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.domain.enhance.StatsForNerdsSnapshot
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.HighlightAmber
import com.example.ui.theme.TechMonoSmall
import java.util.Locale

@Composable
fun StatsForNerdsOverlay(
    stats: StatsForNerdsSnapshot,
    honestUpscaleLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaGlass.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .widthIn(min = 240.dp, max = 330.dp)
            .testTag("stats_for_nerds_overlay"),
    ) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.stats_for_nerds).uppercase(),
                    style = TechMonoSmall,
                    color = AccentCyan,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            StatRow(stringResource(R.string.stats_engine), stats.engineLabel)
            StatRow(stringResource(R.string.stats_decoder), stats.decoderName)
            StatRow(stringResource(R.string.stats_codec), "${stats.videoCodec} / ${stats.audioCodec}")
            StatRow(
                stringResource(R.string.stats_source),
                if (stats.sourceWidth > 0) {
                    "${stats.sourceWidth}×${stats.sourceHeight} @ ${String.format(Locale.US, "%.1f", stats.sourceFps)} fps"
                } else {
                    "—"
                },
            )
            StatRow(
                stringResource(R.string.stats_enhanced),
                if (stats.enhancedWidth > 0) {
                    "${stats.enhancedWidth}×${stats.enhancedHeight} ($honestUpscaleLabel)"
                } else {
                    honestUpscaleLabel
                },
            )
            StatRow(
                stringResource(R.string.stats_display),
                "${stats.displayLabel} ${stats.displayWidth}×${stats.displayHeight}",
            )
            StatRow(
                stringResource(R.string.stats_bitrate),
                formatBitratePair(stats.videoBitrateBps, stats.audioBitrateBps),
            )
            StatRow(
                stringResource(R.string.stats_dropped),
                "${stats.totalDroppedFrames} total (${stats.recentDroppedFrames} / 3s)",
                valueColor = if (stats.recentDroppedFrames > 0) HighlightAmber else Color.White,
            )
            StatRow(
                stringResource(R.string.stats_buffer),
                String.format(Locale.US, "%.1f s ahead", stats.bufferAheadMs / 1000f),
            )
            StatRow(
                stringResource(R.string.stats_gpu_effect),
                "${stats.gpuEffectStatus} • Cap ${stats.performanceGuardCeiling.label}",
                valueColor = if (stats.gpuEffectStatus.startsWith("ON")) AccentCyan else Color.White,
            )
            StatRow(
                stringResource(R.string.stats_thermal_battery),
                "${stats.thermalStatusLabel} • ${stats.batteryPercent}%${if (stats.isCharging) " ⚡" else ""}",
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color = Color.White,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$label:",
            style = TechMonoSmall,
            color = Color.White.copy(alpha = 0.65f),
        )
        Text(
            text = value,
            style = TechMonoSmall,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatBitratePair(videoBps: Long, audioBps: Long): String {
    val v = when {
        videoBps >= 1_000_000L -> String.format(Locale.US, "%.1f Mbps", videoBps / 1_000_000f)
        videoBps > 0L -> "${videoBps / 1_000L} kbps"
        else -> "—"
    }
    val a = if (audioBps > 0L) "${audioBps / 1_000L} kbps" else "—"
    return "V:$v  A:$a"
}

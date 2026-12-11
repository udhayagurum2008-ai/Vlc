package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.cinema.CinemaPicturePreset
import com.example.domain.cinema.CinemaPictureSettings
import com.example.domain.cinema.HdrToneMapMode
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoSmall
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinemaPictureSheetContent(
    uiState: PlayerUiState,
    onSelectPreset: (CinemaPicturePreset) -> Unit,
    onUpdatePicture: (CinemaPictureSettings) -> Unit,
    onSelectHdrMode: (HdrToneMapMode) -> Unit,
    onToggleMatchRefreshRate: () -> Unit,
    onResetPicture: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val pic = uiState.cinemaPicture

    // Header
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = extended.accentCyan)
            Text(
                text = stringResource(R.string.cinema_picture_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        TextButton(
            onClick = onResetPicture,
            modifier = Modifier.testTag("cinema_picture_reset_button"),
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.cinema_picture_reset))
        }
    }

    // Picture Presets
    Text(
        text = stringResource(R.string.cinema_picture_presets),
        style = MaterialTheme.typography.titleSmall,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CinemaPicturePreset.entries.forEach { preset ->
            FilterChip(
                selected = pic.preset == preset,
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.label) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("picture_preset_${preset.name.lowercase()}"),
            )
        }
    }

    // Real-time GPU Color & Gamma Sliders
    PictureSliderRow(
        label = stringResource(R.string.cinema_picture_warmth),
        valueText = when {
            pic.warmth > 0.05f -> "+${(pic.warmth * 100).toInt()} Warm"
            pic.warmth < -0.05f -> "${(pic.warmth * 100).toInt()} Cool"
            else -> "Neutral"
        },
        value = pic.warmth,
        valueRange = -1.0f..1.0f,
        onValueChange = {
            onUpdatePicture(pic.copy(preset = CinemaPicturePreset.CUSTOM, warmth = it))
        },
    )
    PictureSliderRow(
        label = stringResource(R.string.cinema_picture_gamma),
        valueText = String.format(Locale.US, "%.2f", pic.gamma),
        value = pic.gamma,
        valueRange = 0.70f..1.40f,
        onValueChange = {
            onUpdatePicture(pic.copy(preset = CinemaPicturePreset.CUSTOM, gamma = it))
        },
    )
    PictureSliderRow(
        label = stringResource(R.string.enhance_slider_brightness),
        valueText = "${if (pic.brightness >= 0f) "+" else ""}${(pic.brightness * 100).toInt()}%",
        value = pic.brightness,
        valueRange = -0.25f..0.25f,
        onValueChange = {
            onUpdatePicture(pic.copy(preset = CinemaPicturePreset.CUSTOM, brightness = it))
        },
    )
    PictureSliderRow(
        label = stringResource(R.string.enhance_slider_contrast),
        valueText = String.format(Locale.US, "%.2f×", pic.contrast),
        value = pic.contrast,
        valueRange = 0.70f..1.40f,
        onValueChange = {
            onUpdatePicture(pic.copy(preset = CinemaPicturePreset.CUSTOM, contrast = it))
        },
    )
    PictureSliderRow(
        label = stringResource(R.string.enhance_slider_saturation),
        valueText = if (pic.saturation <= 0.02f) "B&W" else "${(pic.saturation * 100).toInt()}%",
        value = pic.saturation,
        valueRange = 0.0f..1.50f,
        onValueChange = {
            onUpdatePicture(pic.copy(preset = CinemaPicturePreset.CUSTOM, saturation = it))
        },
    )

    HorizontalDivider(color = extended.subtleOutline)

    // Deinterlace Switch
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.cinema_picture_deinterlace),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.cinema_picture_deinterlace_desc),
                style = MaterialTheme.typography.bodySmall,
                color = extended.mutedText,
            )
        }
        Switch(
            checked = pic.deinterlaceEnabled,
            onCheckedChange = { onUpdatePicture(pic.copy(deinterlaceEnabled = it)) },
            modifier = Modifier.testTag("cinema_deinterlace_switch"),
        )
    }

    HorizontalDivider(color = extended.subtleOutline)

    // Honest HDR & Tone Mapping Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extended.raisedSurface,
        border = BorderStroke(1.dp, extended.subtleOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.HdrOn, contentDescription = null, tint = extended.accentCyan)
                Text(
                    text = stringResource(R.string.cinema_picture_hdr_title),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Text(
                text = uiState.hdrStatusText,
                style = TechMonoSmall,
                color = if (uiState.isSourceHdr) extended.accentCyan else extended.mutedText,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HdrToneMapMode.entries.forEach { mode ->
                    FilterChip(
                        selected = pic.hdrToneMapMode == mode,
                        onClick = { onSelectHdrMode(mode) },
                        label = { Text(mode.label) },
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
        }
    }

    // Honest Refresh-Rate Matching Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extended.raisedSurface,
        border = BorderStroke(1.dp, extended.subtleOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.DisplaySettings, contentDescription = null, tint = extended.accentCyan)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = stringResource(R.string.cinema_picture_refresh_rate),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = uiState.refreshRateMatch.statusText,
                        style = TechMonoSmall,
                        color = if (uiState.refreshRateMatch.isSupportedOnDevice) {
                            extended.accentCyan
                        } else {
                            extended.highlightAmber
                        },
                    )
                }
            }
            Switch(
                checked = pic.matchRefreshRateEnabled && uiState.refreshRateMatch.isSupportedOnDevice,
                enabled = uiState.refreshRateMatch.isSupportedOnDevice,
                onCheckedChange = { onToggleMatchRefreshRate() },
                modifier = Modifier.testTag("cinema_refresh_rate_switch"),
            )
        }
    }
}

@Composable
private fun PictureSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(text = valueText, style = TechMonoSmall, color = extended.accentCyan)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

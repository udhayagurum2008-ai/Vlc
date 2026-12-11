package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.domain.enhance.CustomEnhanceSettings
import com.example.domain.enhance.EnhanceMode
import com.example.domain.enhance.ResolutionCeiling
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnhanceSheetContent(
    uiState: PlayerUiState,
    onSelectMode: (EnhanceMode) -> Unit,
    onUpdateCustom: (CustomEnhanceSettings) -> Unit,
    onToggleCompareAndClose: () -> Unit,
    onToggleBatterySaver: () -> Unit,
    onSetGlobalDefault: (EnhanceMode) -> Unit,
    onToggleExternalDisplayTarget: () -> Unit,
    onToggleStatsForNerds: () -> Unit,
    onResetPerformanceGuard: () -> Unit,
    onShowHonestLimits: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val plan = uiState.enhanceRenderPlan

    // Header row with Compare action
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = extended.accentCyan,
            )
            Text(
                text = stringResource(R.string.enhance_panel_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        if (uiState.machine.currentItem?.isAudioOnly != true) {
            Button(
                onClick = onToggleCompareAndClose,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.compareEnabled) {
                        extended.accentCyan
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (uiState.compareEnabled) {
                        MaterialTheme.colorScheme.background
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                ),
                modifier = Modifier.testTag("enhance_compare_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Compare,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.enhance_compare_toggle))
            }
        }
    }

    // Honest Live Resolution & Telemetry Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extended.raisedSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (plan.isActive) extended.accentCyan.copy(alpha = 0.55f) else extended.subtleOutline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("enhance_live_info_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = plan.liveInfoChip,
                style = TechMonoMedium,
                color = if (plan.isActive) extended.accentCyan else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = plan.honestUpscaleLabel,
                style = MaterialTheme.typography.bodySmall,
                color = extended.mutedText,
            )
            if (plan.screenLimitationNote != null) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = extended.highlightAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = plan.screenLimitationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.highlightAmber,
                    )
                }
            }
            if (uiState.shaderFallbackActive) {
                Text(
                    text = stringResource(R.string.enhance_shader_fallback),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.highlightAmber,
                )
            }
            val guardState = uiState.performanceGuardState
            if (guardState.lastStepDownReason != null && guardState.currentCeiling != ResolutionCeiling.UHD_2160P) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Smooth-First Guard: capped at ${guardState.currentCeiling.label} (${guardState.lastStepDownReason})",
                        style = TechMonoSmall,
                        color = extended.highlightAmber,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onResetPerformanceGuard) {
                        Text("Reset")
                    }
                }
            }
        }
    }

    // External TV / Monitor Banner
    uiState.externalDisplay?.let { ext ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, extended.accentCyan.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = extended.accentCyan)
                    Column {
                        Text(
                            text = stringResource(
                                R.string.enhance_external_display_detected,
                                ext.name,
                                ext.resolutionLabel,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = stringResource(R.string.enhance_use_external_target),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText,
                        )
                    }
                }
                Switch(
                    checked = uiState.useExternalDisplayTarget,
                    onCheckedChange = { onToggleExternalDisplayTarget() },
                )
            }
        }
    }

    // Mode Selector Chips
    val matchLabel = if (uiState.externalDisplay != null && uiState.useExternalDisplayTarget) {
        stringResource(R.string.enhance_mode_match_external)
    } else {
        stringResource(R.string.enhance_mode_match_screen)
    }

    val modeItems = listOf(
        EnhanceMode.OFF to stringResource(R.string.enhance_mode_off),
        EnhanceMode.AUTO to stringResource(R.string.enhance_mode_auto),
        EnhanceMode.MATCH_SCREEN to matchLabel,
        EnhanceMode.SHARP_1440P to stringResource(R.string.enhance_mode_1440p),
        EnhanceMode.ULTRA_2160P to stringResource(R.string.enhance_mode_2160p),
        EnhanceMode.ANIME to stringResource(R.string.enhance_mode_anime),
        EnhanceMode.MOVIE to stringResource(R.string.enhance_mode_movie),
        EnhanceMode.SPORTS to stringResource(R.string.enhance_mode_sports),
        EnhanceMode.SCREEN_RECORDING to stringResource(R.string.enhance_mode_screen_rec),
        EnhanceMode.CUSTOM to stringResource(R.string.enhance_mode_custom),
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        modeItems.forEach { (mode, label) ->
            FilterChip(
                selected = uiState.enhanceMode == mode,
                onClick = { onSelectMode(mode) },
                label = { Text(label) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("enhance_mode_${mode.name.lowercase()}"),
            )
        }
    }

    // Custom Mode Real-Time Sliders
    if (uiState.enhanceMode == EnhanceMode.CUSTOM) {
        val custom = uiState.customEnhance
        HorizontalDivider(color = extended.subtleOutline)

        Text(
            text = stringResource(R.string.enhance_custom_target),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ResolutionCeiling.FHD_1080P,
                ResolutionCeiling.QHD_1440P,
                ResolutionCeiling.UHD_2160P,
            ).forEach { ceiling ->
                FilterChip(
                    selected = custom.targetCeiling == ceiling,
                    onClick = { onUpdateCustom(custom.copy(targetCeiling = ceiling)) },
                    label = { Text(ceiling.label) },
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }

        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_sharpness),
            valueText = "${(custom.sharpness * 100).toInt()}%",
            value = custom.sharpness,
            valueRange = 0f..1f,
            onValueChange = { onUpdateCustom(custom.copy(sharpness = it)) },
        )
        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_edge_boost),
            valueText = "${(custom.edgeBoost * 100).toInt()}%",
            value = custom.edgeBoost,
            valueRange = 0f..1f,
            onValueChange = { onUpdateCustom(custom.copy(edgeBoost = it)) },
        )
        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_denoise),
            valueText = "${(custom.denoise * 100).toInt()}%",
            value = custom.denoise,
            valueRange = 0f..1f,
            onValueChange = { onUpdateCustom(custom.copy(denoise = it)) },
        )
        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_deband),
            valueText = "${(custom.deband * 100).toInt()}%",
            value = custom.deband,
            valueRange = 0f..1f,
            onValueChange = { onUpdateCustom(custom.copy(deband = it)) },
        )
        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_contrast),
            valueText = String.format(Locale.US, "%.2f×", custom.contrast),
            value = custom.contrast,
            valueRange = 0.70f..1.40f,
            onValueChange = { onUpdateCustom(custom.copy(contrast = it)) },
        )
        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_saturation),
            valueText = String.format(Locale.US, "%.2f×", custom.saturation),
            value = custom.saturation,
            valueRange = 0.50f..1.50f,
            onValueChange = { onUpdateCustom(custom.copy(saturation = it)) },
        )
        EnhanceSliderRow(
            label = stringResource(R.string.enhance_slider_brightness),
            valueText = "${if (custom.brightness >= 0f) "+" else ""}${(custom.brightness * 100).toInt()}%",
            value = custom.brightness,
            valueRange = -0.25f..0.25f,
            onValueChange = { onUpdateCustom(custom.copy(brightness = it)) },
        )
    }

    HorizontalDivider(color = extended.subtleOutline)

    // Battery Saver Mode toggle
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = extended.accentCyan)
            Column {
                Text(
                    text = stringResource(R.string.enhance_battery_saver),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.enhance_battery_saver_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                )
            }
        }
        Switch(
            checked = uiState.batterySaverEnhanceEnabled,
            onCheckedChange = { onToggleBatterySaver() },
            modifier = Modifier.testTag("enhance_battery_saver_switch"),
        )
    }

    // Stats for Nerds toggle
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Rounded.QueryStats, contentDescription = null, tint = extended.accentCyan)
            Text(
                text = stringResource(R.string.stats_for_nerds),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Switch(
            checked = uiState.showStatsForNerds,
            onCheckedChange = { onToggleStatsForNerds() },
            modifier = Modifier.testTag("enhance_stats_nerds_switch"),
        )
    }

    // Global default & Honest limits buttons
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = { onSetGlobalDefault(uiState.enhanceMode) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("enhance_set_global_default_button"),
        ) {
            Text(stringResource(R.string.enhance_set_global_default))
        }
        TextButton(
            onClick = onShowHonestLimits,
            modifier = Modifier.height(48.dp),
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.capability_what_enhance_cant_do))
        }
    }
}

@Composable
private fun EnhanceSliderRow(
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

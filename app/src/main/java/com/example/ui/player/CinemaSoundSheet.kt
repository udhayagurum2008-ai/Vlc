package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.cinema.AudioEqPreset
import com.example.domain.cinema.CinemaCalculator
import com.example.domain.player.PlayerTrackInfo
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinemaSoundSheetContent(
    uiState: PlayerUiState,
    onSelectAudioTrack: (PlayerTrackInfo) -> Unit,
    onSelectEqPreset: (AudioEqPreset) -> Unit,
    onSetEqBandGain: (bandIndex: Int, gainDb: Float) -> Unit,
    onSetVolumeBoost: (Int) -> Unit,
    onToggleClearVoice: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleMonoDownmix: () -> Unit,
    onSetAudioDelayMs: (Long) -> Unit,
    onResetAudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    val audio = uiState.cinemaAudio
    val caps = uiState.audioHardwareCaps
    var selectedTab by remember { mutableIntStateOf(if (uiState.audioTracks.size > 1) 0 else 1) }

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
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = extended.accentCyan)
            Text(
                text = stringResource(R.string.cinema_sound_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        TextButton(
            onClick = onResetAudio,
            modifier = Modifier.testTag("cinema_sound_reset_button"),
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.cinema_sound_reset))
        }
    }

    // Two clean tabs: Tracks | EQ & Cinema Audio
    TabRow(
        selectedTabIndex = selectedTab,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("${stringResource(R.string.cinema_sound_tab_tracks)} (${uiState.audioTracks.size})") },
            modifier = Modifier.testTag("sound_tab_tracks"),
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text(stringResource(R.string.cinema_sound_tab_eq)) },
            modifier = Modifier.testTag("sound_tab_eq"),
        )
    }

    if (selectedTab == 0) {
        // Audio Track Selector
        if (uiState.audioTracks.isEmpty()) {
            Text(
                text = stringResource(R.string.player_no_audio_tracks),
                style = MaterialTheme.typography.bodyMedium,
                color = extended.mutedText,
            )
        } else {
            uiState.audioTracks.forEach { track ->
                Surface(
                    onClick = {
                        onSelectAudioTrack(track)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (track.isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    } else {
                        extended.raisedSurface
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (track.isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = track.label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (track.isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = extended.accentCyan,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    } else {
        // EQ & Cinema Audio Controls
        Text(
            text = stringResource(R.string.cinema_sound_eq_preset),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AudioEqPreset.entries.forEach { preset ->
                FilterChip(
                    selected = audio.preset == preset,
                    onClick = { onSelectEqPreset(preset) },
                    label = { Text(preset.label) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("audio_eq_preset_${preset.name.lowercase()}"),
                )
            }
        }

        // Volume Boost (LoudnessEnhancer)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = extended.accentCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.cinema_sound_volume_boost),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                val boostDb = (audio.volumeBoostPercent / 100f) * 12f
                Text(
                    text = "+${audio.volumeBoostPercent}% (${String.format(Locale.US, "+%.1f", boostDb)} dB)",
                    style = TechMonoMedium,
                    color = if (audio.volumeBoostPercent >= 75) extended.highlightAmber else extended.accentCyan,
                )
            }
            Slider(
                value = audio.volumeBoostPercent.toFloat(),
                onValueChange = { onSetVolumeBoost(it.toInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.testTag("cinema_volume_boost_slider"),
            )
            if (audio.volumeBoostPercent >= 75) {
                Text(
                    text = stringResource(R.string.cinema_sound_volume_boost_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.highlightAmber,
                )
            }
        }

        // Clear Voice, Night Mode, Mono Downmix toggles
        SoundToggleRow(
            icon = Icons.Rounded.RecordVoiceOver,
            title = stringResource(R.string.cinema_sound_clear_voice),
            subtitle = stringResource(R.string.cinema_sound_clear_voice_desc),
            checked = audio.clearVoiceEnabled,
            onToggle = onToggleClearVoice,
            testTag = "cinema_clear_voice_switch",
        )
        SoundToggleRow(
            icon = Icons.Rounded.Nightlight,
            title = stringResource(R.string.cinema_sound_night_mode),
            subtitle = stringResource(R.string.cinema_sound_night_mode_desc),
            checked = audio.nightModeEnabled,
            onToggle = onToggleNightMode,
            testTag = "cinema_night_mode_switch",
        )
        SoundToggleRow(
            icon = Icons.Rounded.Hearing,
            title = stringResource(R.string.cinema_sound_mono_downmix),
            subtitle = stringResource(R.string.cinema_sound_mono_downmix_desc),
            checked = audio.monoDownmixEnabled,
            onToggle = onToggleMonoDownmix,
            testTag = "cinema_mono_switch",
        )

        HorizontalDivider(color = extended.subtleOutline)

        // 5-Band Hardware Equalizer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = extended.accentCyan, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(R.string.cinema_sound_eq_bands),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        val effectiveBands = CinemaCalculator.computeEffectiveEqBandsDb(audio)
        effectiveBands.forEachIndexed { idx, gainDb ->
            val hz = caps.bandCenterFreqHz.getOrElse(idx) { listOf(60, 230, 910, 3600, 14000)[idx] }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = CinemaCalculator.formatBandFrequency(hz),
                    style = TechMonoSmall,
                    color = extended.mutedText,
                    modifier = Modifier.width(56.dp),
                )
                Slider(
                    value = gainDb,
                    onValueChange = { onSetEqBandGain(idx, it) },
                    valueRange = -12f..12f,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = String.format(Locale.US, "%+.1f", gainDb),
                    style = TechMonoSmall,
                    color = extended.accentCyan,
                    modifier = Modifier.width(44.dp),
                )
            }
        }

        HorizontalDivider(color = extended.subtleOutline)

        // Audio Delay for Bluetooth earbuds lip-sync
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = extended.accentCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.cinema_sound_audio_delay),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Text(
                    text = "+${audio.audioDelayMs} ms",
                    style = TechMonoMedium,
                    color = extended.accentCyan,
                )
            }
            Slider(
                value = audio.audioDelayMs.toFloat(),
                onValueChange = { onSetAudioDelayMs(it.toLong()) },
                valueRange = 0f..1000f,
                modifier = Modifier.testTag("cinema_audio_delay_slider"),
            )
        }

        // Honest Audio Hardware Capabilities Card (Spatial Audio & Passthrough)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = extended.raisedSurface,
            border = BorderStroke(1.dp, extended.subtleOutline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cinema_audio_hardware_card"),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.SpatialAudio, contentDescription = null, tint = extended.accentCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.cinema_sound_hardware_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Text(
                    text = "${stringResource(R.string.cinema_sound_spatial_label)}: ${caps.spatialAudioStatus}",
                    style = TechMonoSmall,
                    color = if (caps.isSpatialAudioActive) extended.accentCyan else extended.mutedText,
                )
                Text(
                    text = "${stringResource(R.string.cinema_sound_passthrough_label)}: ${caps.passthroughStatus}",
                    style = TechMonoSmall,
                    color = if (caps.passthroughSupportedCodecs.isNotEmpty()) extended.accentCyan else extended.mutedText,
                )
            }
        }
    }
}

@Composable
private fun SoundToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    val extended = ClearPlayThemeTokens.extended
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
            Icon(icon, contentDescription = null, tint = extended.accentCyan, modifier = Modifier.size(20.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = extended.mutedText)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(testTag),
        )
    }
}

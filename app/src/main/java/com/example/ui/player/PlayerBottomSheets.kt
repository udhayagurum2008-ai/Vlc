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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Tune
import com.example.R
import com.example.domain.cinema.AudioEqPreset
import com.example.domain.cinema.CinemaPicturePreset
import com.example.domain.cinema.CinemaPictureSettings
import com.example.domain.cinema.HdrToneMapMode
import com.example.domain.enhance.CustomEnhanceSettings
import com.example.domain.enhance.EnhanceMode
import com.example.domain.player.AspectRatioMode
import com.example.domain.player.LoopMode
import com.example.domain.player.PlayerEngineType
import com.example.domain.player.PlayerTrackInfo
import com.example.domain.player.SleepTimerOption
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.TechMonoSmall
import com.example.ui.util.FormatUtils
import java.util.Locale

enum class PlayerActiveSheet {
    NONE,
    SUBTITLES,
    AUDIO,
    PICTURE,
    SPEED,
    ASPECT,
    CHAPTERS,
    MORE,
    ENHANCE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerBottomSheetHost(
    activeSheet: PlayerActiveSheet,
    uiState: PlayerUiState,
    onDismiss: () -> Unit,
    onSelectAudioTrack: (PlayerTrackInfo) -> Unit,
    onSelectEmbeddedSubtitle: (PlayerTrackInfo) -> Unit,
    onDisableSubtitles: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAspectModeChange: (AspectRatioMode) -> Unit,
    onCustomAspectChange: (Float) -> Unit,
    onJumpChapter: (Long) -> Unit,
    onCycleLoopMode: () -> Unit,
    onSetAbA: () -> Unit,
    onSetAbB: () -> Unit,
    onClearAb: () -> Unit,
    onStepFrame: (Boolean) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onToggleBackgroundAudio: () -> Unit,
    onSelectEnhanceMode: (EnhanceMode) -> Unit,
    onUpdateCustomEnhance: (CustomEnhanceSettings) -> Unit,
    onToggleCompare: () -> Unit,
    onToggleBatterySaver: () -> Unit,
    onSetGlobalDefaultEnhance: (EnhanceMode) -> Unit,
    onToggleExternalDisplayTarget: () -> Unit,
    onToggleStatsForNerds: () -> Unit,
    onResetPerformanceGuard: () -> Unit,
    onShowHonestLimits: () -> Unit,
    onSelectPicturePreset: (CinemaPicturePreset) -> Unit,
    onUpdateCinemaPicture: (CinemaPictureSettings) -> Unit,
    onSelectHdrMode: (HdrToneMapMode) -> Unit,
    onToggleMatchRefreshRate: () -> Unit,
    onResetCinemaPicture: () -> Unit,
    onSelectAudioEqPreset: (AudioEqPreset) -> Unit,
    onSetEqBandGain: (Int, Float) -> Unit,
    onSetVolumeBoost: (Int) -> Unit,
    onToggleClearVoice: () -> Unit,
    onToggleNightModeAudio: () -> Unit,
    onToggleMonoDownmix: () -> Unit,
    onSetAudioDelayMs: (Long) -> Unit,
    onResetCinemaAudio: () -> Unit,
    onAddBookmark: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onJumpQueueIndex: (Int) -> Unit,
    onToggleAutoPlayNext: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onStartEnhancedExport: () -> Unit,
    onCancelEnhancedExport: () -> Unit,
    onShareExportedVideo: (String) -> Unit,
    onOpenSheet: (PlayerActiveSheet) -> Unit,
) {
    if (activeSheet == PlayerActiveSheet.NONE) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = ClearPlayThemeTokens.extended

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
            when (activeSheet) {
                PlayerActiveSheet.SUBTITLES -> {
                    Text(
                        text = stringResource(R.string.player_subtitles),
                        style = MaterialTheme.typography.headlineSmall,
                    )

                    SelectableTrackRow(
                        label = stringResource(R.string.player_subtitles_off),
                        selected = uiState.subtitlesDisabled,
                        onClick = onDisableSubtitles,
                    )

                    uiState.externalSubtitleTrack?.let { ext ->
                        SelectableTrackRow(
                            label = "External • ${ext.fileName} (${ext.format.name})",
                            selected = !uiState.subtitlesDisabled,
                            onClick = {},
                        )
                    }

                    if (uiState.embeddedSubtitleTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.player_no_embedded_subtitles),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText,
                        )
                    } else {
                        uiState.embeddedSubtitleTracks.forEach { track ->
                            SelectableTrackRow(
                                label = track.label,
                                selected = track.isSelected && uiState.externalSubtitleTrack == null && !uiState.subtitlesDisabled,
                                onClick = { onSelectEmbeddedSubtitle(track) },
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onPickExternalSubtitle,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("load_external_subtitle_button"),
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.player_subtitles_load_external))
                    }

                    HorizontalDivider(color = extended.subtleOutline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.player_subtitles_delay), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${if (uiState.subtitleDelayMs >= 0) "+" else ""}${uiState.subtitleDelayMs} ms",
                            style = TechMonoMedium,
                            color = extended.accentCyan,
                        )
                    }
                    Slider(
                        value = uiState.subtitleDelayMs.toFloat(),
                        onValueChange = { onSubtitleDelayChange((it / 100f).toLong() * 100L) },
                        valueRange = -5000f..5000f,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.player_subtitles_size), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${(uiState.subtitleSizeScale * 100).toInt()}%",
                            style = TechMonoMedium,
                            color = extended.accentCyan,
                        )
                    }
                    Slider(
                        value = uiState.subtitleSizeScale,
                        onValueChange = onSubtitleSizeChange,
                        valueRange = 0.7f..1.8f,
                    )
                }

                PlayerActiveSheet.AUDIO -> {
                    CinemaSoundSheetContent(
                        uiState = uiState,
                        onSelectAudioTrack = onSelectAudioTrack,
                        onSelectEqPreset = onSelectAudioEqPreset,
                        onSetEqBandGain = onSetEqBandGain,
                        onSetVolumeBoost = onSetVolumeBoost,
                        onToggleClearVoice = onToggleClearVoice,
                        onToggleNightMode = onToggleNightModeAudio,
                        onToggleMonoDownmix = onToggleMonoDownmix,
                        onSetAudioDelayMs = onSetAudioDelayMs,
                        onResetAudio = onResetCinemaAudio,
                        onDismiss = onDismiss,
                    )
                }

                PlayerActiveSheet.PICTURE -> {
                    CinemaPictureSheetContent(
                        uiState = uiState,
                        onSelectPreset = onSelectPicturePreset,
                        onUpdatePicture = onUpdateCinemaPicture,
                        onSelectHdrMode = onSelectHdrMode,
                        onToggleMatchRefreshRate = onToggleMatchRefreshRate,
                        onResetPicture = onResetCinemaPicture,
                    )
                }

                PlayerActiveSheet.SPEED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.player_speed),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f×", uiState.machine.baseSpeed),
                            style = TechMonoMedium,
                            color = extended.accentCyan,
                        )
                    }
                    Slider(
                        value = uiState.machine.baseSpeed,
                        onValueChange = { onSpeedChange((it * 20f).toInt() / 20f) },
                        valueRange = 0.25f..4.0f,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { spd ->
                            FilterChip(
                                selected = kotlin.math.abs(uiState.machine.baseSpeed - spd) < 0.03f,
                                onClick = { onSpeedChange(spd) },
                                label = { Text("${spd}×") },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }
                }

                PlayerActiveSheet.ASPECT -> {
                    Text(
                        text = stringResource(R.string.player_aspect),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AspectRatioMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.machine.aspectRatioMode == mode,
                                onClick = { onAspectModeChange(mode) },
                                label = { Text(mode.label) },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }
                    if (uiState.machine.aspectRatioMode == AspectRatioMode.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Custom ratio", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = String.format(Locale.US, "%.2f : 1", uiState.machine.customAspectRatio),
                                style = TechMonoMedium,
                                color = extended.accentCyan,
                            )
                        }
                        Slider(
                            value = uiState.machine.customAspectRatio,
                            onValueChange = onCustomAspectChange,
                            valueRange = 1.0f..2.6f,
                        )
                    }
                }

                PlayerActiveSheet.CHAPTERS -> {
                    BookmarksAndQueueSheetContent(
                        uiState = uiState,
                        onAddBookmark = onAddBookmark,
                        onDeleteBookmark = onDeleteBookmark,
                        onJumpPosition = onJumpChapter,
                        onJumpQueueIndex = onJumpQueueIndex,
                        onToggleAutoPlayNext = onToggleAutoPlayNext,
                        onDismiss = onDismiss,
                    )
                }

                PlayerActiveSheet.MORE -> {
                    Text(
                        text = stringResource(R.string.player_more),
                        style = MaterialTheme.typography.headlineSmall,
                    )

                    // Engine & stream status pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extended.raisedSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    if (uiState.engineType == PlayerEngineType.COMPATIBILITY) {
                                        R.string.player_engine_compatibility
                                    } else {
                                        R.string.player_engine_hardware
                                    },
                                ),
                                style = TechMonoMedium,
                                color = extended.accentCyan,
                            )
                            val dimText = if (uiState.videoWidth > 0) {
                                "${uiState.videoWidth}×${uiState.videoHeight} • ${uiState.videoFrameRateFps.toInt()} fps"
                            } else {
                                "Audio / Stream"
                            }
                            Text(
                                text = dimText,
                                style = TechMonoSmall,
                                color = extended.mutedText,
                            )
                        }
                    }

                    // Quick jumps to Picture & Bookmarks/Queue
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onOpenSheet(PlayerActiveSheet.PICTURE) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.cinema_picture_title))
                        }
                        OutlinedButton(
                            onClick = { onOpenSheet(PlayerActiveSheet.CHAPTERS) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Bookmarks, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.watch_flow_bookmarks_queue_title), maxLines = 1)
                        }
                    }

                    // Phase 5 Watch Flow quick row: Screenshot, Watch Later, Favorite
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.machine.currentItem?.isAudioOnly != true) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onCaptureScreenshot()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("player_screenshot_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.watch_flow_screenshot), maxLines = 1)
                            }
                        }
                        if (uiState.machine.currentItem?.isStream != true) {
                            OutlinedButton(
                                onClick = onToggleWatchLater,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WatchLater,
                                    contentDescription = null,
                                    tint = if (uiState.isCurrentWatchLater) extended.accentCyan else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.filter_watch_later),
                                    color = if (uiState.isCurrentWatchLater) extended.accentCyan else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                            OutlinedButton(
                                onClick = onToggleFavorite,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (uiState.isCurrentFavorite) extended.highlightAmber else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    // Background audio toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = extended.accentCyan)
                            Column {
                                Text(
                                    text = stringResource(R.string.player_background_audio),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Continue audio with media notification & headset buttons",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.mutedText,
                                )
                            }
                        }
                        Switch(
                            checked = uiState.machine.backgroundAudioEnabled,
                            onCheckedChange = { onToggleBackgroundAudio() },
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
                        ) {
                            Icon(Icons.Rounded.QueryStats, contentDescription = null, tint = extended.accentCyan)
                            Column {
                                Text(
                                    text = stringResource(R.string.stats_for_nerds),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Live decoder, resolution, bitrate, dropped frames & shader HUD",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.mutedText,
                                )
                            }
                        }
                        Switch(
                            checked = uiState.showStatsForNerds,
                            onCheckedChange = { onToggleStatsForNerds() },
                        )
                    }

                    HorizontalDivider(color = extended.subtleOutline)

                    // Loop & Frame-by-frame step
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCycleLoopMode,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            val loopRes = when (uiState.machine.loopMode) {
                                LoopMode.OFF -> R.string.player_loop_off
                                LoopMode.ONE -> R.string.player_loop_one
                                LoopMode.ALL -> R.string.player_loop_all
                            }
                            Text(stringResource(loopRes))
                        }
                        OutlinedButton(
                            onClick = { onStepFrame(false) },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.player_frame_prev))
                        }
                        OutlinedButton(
                            onClick = { onStepFrame(true) },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.player_frame_next))
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    // A-B Repeat controls
                    Text(
                        text = stringResource(R.string.player_ab_repeat),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onSetAbA,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            val label = uiState.machine.abRepeatStartMs?.let { "A: ${FormatUtils.formatDuration(it)}" }
                                ?: stringResource(R.string.player_ab_set_a)
                            Text(label)
                        }
                        OutlinedButton(
                            onClick = onSetAbB,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            val label = uiState.machine.abRepeatEndMs?.let { "B: ${FormatUtils.formatDuration(it)}" }
                                ?: stringResource(R.string.player_ab_set_b)
                            Text(label)
                        }
                        if (uiState.machine.abRepeatStartMs != null) {
                            OutlinedButton(
                                onClick = onClearAb,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.player_ab_clear))
                            }
                        }
                    }

                    HorizontalDivider(color = extended.subtleOutline)

                    // Sleep timer
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Nightlight, contentDescription = null, tint = extended.highlightAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.player_sleep_timer) +
                                if (uiState.machine.sleepRemainingMs > 0L) {
                                    " (${FormatUtils.formatDuration(uiState.machine.sleepRemainingMs)} left)"
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SleepTimerOption.entries.forEach { option ->
                            FilterChip(
                                selected = uiState.machine.sleepTimerOption == option,
                                onClick = { onSelectSleepTimer(option) },
                                label = { Text(option.label) },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }

                    // Phase 6: Export Enhanced MP4 copy (local video items only)
                    if (uiState.machine.currentItem?.isStream != true &&
                        uiState.machine.currentItem?.isAudioOnly != true
                    ) {
                        HorizontalDivider(color = extended.subtleOutline)
                        val exportState = uiState.videoExportState
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = extended.raisedSurface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (exportState.isExporting) {
                                    extended.accentCyan.copy(alpha = 0.7f)
                                } else {
                                    extended.subtleOutline
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_export_enhanced_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MovieCreation,
                                        contentDescription = null,
                                        tint = extended.accentCyan,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.export_enhanced_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Text(
                                    text = if (exportState.targetLabel.isNotBlank()) {
                                        exportState.targetLabel
                                    } else {
                                        stringResource(R.string.export_enhanced_desc)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.mutedText,
                                )

                                if (exportState.isExporting) {
                                    LinearProgressIndicator(
                                        progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = extended.accentCyan,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${exportState.progressPercent}%",
                                            style = TechMonoMedium,
                                            color = extended.accentCyan,
                                        )
                                        OutlinedButton(
                                            onClick = onCancelEnhancedExport,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("player_export_cancel_button"),
                                        ) {
                                            Text(stringResource(R.string.export_enhanced_cancel))
                                        }
                                    }
                                } else {
                                    if (exportState.completed) {
                                        Text(
                                            text = stringResource(R.string.export_enhanced_done) +
                                                if (exportState.outputDisplayName.isNotBlank()) {
                                                    " (${exportState.outputDisplayName})"
                                                } else {
                                                    ""
                                                },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = extended.accentCyan,
                                        )
                                    }
                                    exportState.errorMessage?.let { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = onStartEnhancedExport,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("player_export_start_button"),
                                        ) {
                                            Text(stringResource(R.string.export_enhanced_start))
                                        }
                                        val uri = exportState.outputUriString
                                        if (exportState.completed && !uri.isNullOrBlank() && uri.startsWith("content://")) {
                                            OutlinedButton(
                                                onClick = { onShareExportedVideo(uri) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("player_export_share_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Share,
                                                    contentDescription = stringResource(R.string.action_share),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(stringResource(R.string.action_share))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PlayerActiveSheet.ENHANCE -> {
                    EnhanceSheetContent(
                        uiState = uiState,
                        onSelectMode = onSelectEnhanceMode,
                        onUpdateCustom = onUpdateCustomEnhance,
                        onToggleCompareAndClose = {
                            onToggleCompare()
                            onDismiss()
                        },
                        onToggleBatterySaver = onToggleBatterySaver,
                        onSetGlobalDefault = onSetGlobalDefaultEnhance,
                        onToggleExternalDisplayTarget = onToggleExternalDisplayTarget,
                        onToggleStatsForNerds = onToggleStatsForNerds,
                        onResetPerformanceGuard = onResetPerformanceGuard,
                        onShowHonestLimits = onShowHonestLimits,
                    )
                }

                PlayerActiveSheet.NONE -> Unit
            }
        }
    }
}

@Composable
private fun SelectableTrackRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else extended.raisedSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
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
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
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

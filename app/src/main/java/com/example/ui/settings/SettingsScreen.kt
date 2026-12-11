package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.enhance.EnhanceMode
import com.example.domain.share.AppLanguageOption
import com.example.ui.components.CapabilityReportCard
import com.example.ui.components.WhatEnhanceCantDoSheet
import com.example.ui.library.LibraryUiState
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.TechMonoMedium
import com.example.ui.theme.ThemeMode
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: LibraryUiState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpeningAnimationToggle: (Boolean) -> Unit,
    onReplayOpening: () -> Unit,
    onReduceMotionToggle: (Boolean) -> Unit,
    onDefaultEnhanceModeChange: (String) -> Unit,
    onBatterySaverEnhanceToggle: (Boolean) -> Unit,
    onShowLiveEnhanceChipToggle: (Boolean) -> Unit,
    onAutoPlayNextToggle: (Boolean) -> Unit,
    onSkipIntroSecondsChange: (Int) -> Unit,
    onRescanCapabilities: () -> Unit,
    onClearThumbnailCache: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onOpenShareHub: () -> Unit,
    onOpenLicences: () -> Unit,
) {
    val context = LocalContext.current
    val extended = ClearPlayThemeTokens.extended
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showHonestLimits by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Appearance & Theme Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_appearance),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val themes = listOf(
                                ThemeMode.CINEMA_BLACK to R.string.settings_theme_cinema,
                                ThemeMode.DAYLIGHT to R.string.settings_theme_daylight,
                                ThemeMode.SYSTEM to R.string.settings_theme_system,
                            )
                            themes.forEach { (mode, labelRes) ->
                                FilterChip(
                                    selected = uiState.preferences.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = extended.subtleOutline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_opening_animation),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_opening_animation_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.mutedText,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.openingAnimationEnabled,
                                onCheckedChange = onOpeningAnimationToggle,
                                modifier = Modifier.testTag("opening_animation_switch"),
                            )
                        }

                        OutlinedButton(
                            onClick = onReplayOpening,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("replay_opening_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_replay_opening))
                        }

                        HorizontalDivider(color = extended.subtleOutline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_reduce_motion),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_reduce_motion_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.mutedText,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.reduceMotionOverride,
                                onCheckedChange = onReduceMotionToggle,
                                modifier = Modifier.testTag("reduce_motion_switch"),
                            )
                        }
                    }
                }
            }

            // Enhance & Performance Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_enhance_section),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_default_enhance),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val globalModes = listOf(
                            EnhanceMode.OFF to R.string.enhance_mode_off,
                            EnhanceMode.AUTO to R.string.enhance_mode_auto,
                            EnhanceMode.MATCH_SCREEN to R.string.enhance_mode_match_screen,
                            EnhanceMode.SHARP_1440P to R.string.enhance_mode_1440p,
                            EnhanceMode.ULTRA_2160P to R.string.enhance_mode_2160p,
                            EnhanceMode.ANIME to R.string.enhance_mode_anime,
                            EnhanceMode.MOVIE to R.string.enhance_mode_movie,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            globalModes.forEach { (mode, labelRes) ->
                                FilterChip(
                                    selected = uiState.preferences.defaultEnhanceMode.equals(mode.name, ignoreCase = true),
                                    onClick = { onDefaultEnhanceModeChange(mode.name) },
                                    label = { Text(stringResource(labelRes)) },
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = extended.subtleOutline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.batterySaverEnhanceEnabled,
                                onCheckedChange = onBatterySaverEnhanceToggle,
                                modifier = Modifier.testTag("settings_battery_saver_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_show_live_chip),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.showLiveEnhanceChip,
                                onCheckedChange = onShowLiveEnhanceChipToggle,
                                modifier = Modifier.testTag("settings_live_chip_switch"),
                            )
                        }
                    }
                }
            }

            // Phase 5: Watch Flow Settings & 100% Local Watch Stats Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_watch_flow_section),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_auto_play_next),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_auto_play_next_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.mutedText,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.autoPlayNextEnabled,
                                onCheckedChange = onAutoPlayNextToggle,
                                modifier = Modifier.testTag("settings_autoplay_next_switch"),
                            )
                        }

                        Text(
                            text = stringResource(R.string.settings_skip_intro_jump),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(30, 60, 85, 90, 120).forEach { sec ->
                                FilterChip(
                                    selected = uiState.preferences.skipIntroSeconds == sec,
                                    onClick = { onSkipIntroSecondsChange(sec) },
                                    label = { Text("${sec}s") },
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }

                        HorizontalDivider(color = extended.subtleOutline)

                        Text(
                            text = stringResource(R.string.settings_watch_stats_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val stats = uiState.watchStats
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WatchStatTile(
                                label = stringResource(R.string.settings_stat_watch_time),
                                value = FormatUtils.formatDuration(stats.totalWatchTimeMs),
                                modifier = Modifier.weight(1f),
                            )
                            WatchStatTile(
                                label = stringResource(R.string.settings_stat_started),
                                value = "${stats.totalVideosStarted}",
                                modifier = Modifier.weight(1f),
                            )
                            WatchStatTile(
                                label = stringResource(R.string.settings_stat_completed),
                                value = "${stats.totalCompleted}",
                                modifier = Modifier.weight(1f),
                            )
                            WatchStatTile(
                                label = stringResource(R.string.settings_stat_bookmarks),
                                value = "${stats.bookmarkCount}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_watch_stats_privacy),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText,
                        )
                    }
                }
            }

            // About Device & Hardware Capability Check
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_about_device),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    CapabilityReportCard(
                        report = uiState.capabilityReport,
                        isScanning = uiState.isScanningCapabilities,
                        onShowHonestLimits = { showHonestLimits = true },
                        onRescan = onRescanCapabilities,
                    )
                }
            }

            // Storage & Onboarding Tools
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_storage_cache),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = FormatUtils.formatFileSize(uiState.thumbnailCacheBytes),
                                    style = TechMonoMedium,
                                    color = extended.mutedText,
                                )
                            }
                            TextButton(
                                onClick = {
                                    onClearThumbnailCache()
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.settings_cache_cleared),
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("clear_cache_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_clear_cache))
                            }
                        }

                        HorizontalDivider(color = extended.subtleOutline)

                        // Language selector (System / English / Tamil / Hindi)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = extended.accentCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_language_section),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        val activeLanguage = AppLanguageOption.fromStored(uiState.preferences.appLanguageTag)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppLanguageOption.entries.forEach { option ->
                                FilterChip(
                                    selected = activeLanguage == option,
                                    onClick = { onLanguageChange(option.tag) },
                                    label = { Text(option.nativeLabel) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("settings_lang_${option.name.lowercase()}"),
                                )
                            }
                        }

                        HorizontalDivider(color = extended.subtleOutline)

                        OutlinedButton(
                            onClick = onOpenShareHub,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_share_hub_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.share_hub_title))
                        }

                        OutlinedButton(
                            onClick = onOpenLicences,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_licences_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_open_source_licences))
                        }

                        TextButton(
                            onClick = onReplayOnboarding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("replay_onboarding_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_replay_onboarding))
                        }
                    }
                }
            }

            // Privacy Pledge Footer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = extended.accentCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText,
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showHonestLimits) {
        WhatEnhanceCantDoSheet(onDismiss = { showHonestLimits = false })
    }
}

@Composable
private fun WatchStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = extended.raisedSurface,
        border = BorderStroke(1.dp, extended.subtleOutline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = TechMonoMedium,
                color = extended.accentCyan,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = extended.mutedText,
                maxLines = 1,
            )
        }
    }
}

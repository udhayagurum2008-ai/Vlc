package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.LibraryViewMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.clearPlayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clearplay_preferences",
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.CINEMA_BLACK,
    val openingAnimationEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.GRID,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.DATE_ADDED,
    val librarySortAscending: Boolean = false,
    val reduceMotionOverride: Boolean = false,
    val defaultEnhanceMode: String = "AUTO",
    val batterySaverEnhanceEnabled: Boolean = false,
    val showLiveEnhanceChip: Boolean = true,
    val defaultPicturePreset: String = "STANDARD",
    val defaultAudioEqPreset: String = "FLAT",
    val matchRefreshRateEnabled: Boolean = false,
    val autoPlayNextEnabled: Boolean = true,
    val upNextCountdownSec: Int = 8,
    val skipIntroSeconds: Int = 85,
    val appLanguageTag: String = "",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OPENING_ANIMATION = booleanPreferencesKey("opening_animation_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_ORDER = stringPreferencesKey("library_sort_order")
        val LIBRARY_SORT_ASCENDING = booleanPreferencesKey("library_sort_ascending")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion_override")
        val DEFAULT_ENHANCE_MODE = stringPreferencesKey("default_enhance_mode")
        val BATTERY_SAVER_ENHANCE = booleanPreferencesKey("battery_saver_enhance")
        val SHOW_LIVE_ENHANCE_CHIP = booleanPreferencesKey("show_live_enhance_chip")
        val DEFAULT_PICTURE_PRESET = stringPreferencesKey("default_picture_preset")
        val DEFAULT_AUDIO_EQ_PRESET = stringPreferencesKey("default_audio_eq_preset")
        val MATCH_REFRESH_RATE = booleanPreferencesKey("match_refresh_rate")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_enabled")
        val UP_NEXT_COUNTDOWN_SEC = intPreferencesKey("up_next_countdown_sec")
        val SKIP_INTRO_SECONDS = intPreferencesKey("skip_intro_seconds")
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
    }

    val preferencesFlow: Flow<UserPreferences> = context.clearPlayDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.CINEMA_BLACK.name)
            }.getOrDefault(ThemeMode.CINEMA_BLACK),
            openingAnimationEnabled = prefs[Keys.OPENING_ANIMATION] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            libraryViewMode = runCatching {
                LibraryViewMode.valueOf(prefs[Keys.LIBRARY_VIEW_MODE] ?: LibraryViewMode.GRID.name)
            }.getOrDefault(LibraryViewMode.GRID),
            librarySortOrder = runCatching {
                LibrarySortOrder.valueOf(prefs[Keys.LIBRARY_SORT_ORDER] ?: LibrarySortOrder.DATE_ADDED.name)
            }.getOrDefault(LibrarySortOrder.DATE_ADDED),
            librarySortAscending = prefs[Keys.LIBRARY_SORT_ASCENDING] ?: false,
            reduceMotionOverride = prefs[Keys.REDUCE_MOTION] ?: false,
            defaultEnhanceMode = prefs[Keys.DEFAULT_ENHANCE_MODE] ?: "AUTO",
            batterySaverEnhanceEnabled = prefs[Keys.BATTERY_SAVER_ENHANCE] ?: false,
            showLiveEnhanceChip = prefs[Keys.SHOW_LIVE_ENHANCE_CHIP] ?: true,
            defaultPicturePreset = prefs[Keys.DEFAULT_PICTURE_PRESET] ?: "STANDARD",
            defaultAudioEqPreset = prefs[Keys.DEFAULT_AUDIO_EQ_PRESET] ?: "FLAT",
            matchRefreshRateEnabled = prefs[Keys.MATCH_REFRESH_RATE] ?: false,
            autoPlayNextEnabled = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            upNextCountdownSec = (prefs[Keys.UP_NEXT_COUNTDOWN_SEC] ?: 8).coerceIn(3, 15),
            skipIntroSeconds = (prefs[Keys.SKIP_INTRO_SECONDS] ?: 85).coerceIn(15, 180),
            appLanguageTag = prefs[Keys.APP_LANGUAGE_TAG] ?: "",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.clearPlayDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOpeningAnimationEnabled(enabled: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.OPENING_ANIMATION] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setLibraryViewMode(mode: LibraryViewMode) {
        context.clearPlayDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode.name }
    }

    suspend fun setLibrarySortOrder(order: LibrarySortOrder, ascending: Boolean) {
        context.clearPlayDataStore.edit {
            it[Keys.LIBRARY_SORT_ORDER] = order.name
            it[Keys.LIBRARY_SORT_ASCENDING] = ascending
        }
    }

    suspend fun setReduceMotionOverride(enabled: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.REDUCE_MOTION] = enabled }
    }

    suspend fun setDefaultEnhanceMode(mode: String) {
        context.clearPlayDataStore.edit { it[Keys.DEFAULT_ENHANCE_MODE] = mode }
    }

    suspend fun setBatterySaverEnhanceEnabled(enabled: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.BATTERY_SAVER_ENHANCE] = enabled }
    }

    suspend fun setShowLiveEnhanceChip(show: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.SHOW_LIVE_ENHANCE_CHIP] = show }
    }

    suspend fun setDefaultPicturePreset(preset: String) {
        context.clearPlayDataStore.edit { it[Keys.DEFAULT_PICTURE_PRESET] = preset }
    }

    suspend fun setDefaultAudioEqPreset(preset: String) {
        context.clearPlayDataStore.edit { it[Keys.DEFAULT_AUDIO_EQ_PRESET] = preset }
    }

    suspend fun setMatchRefreshRateEnabled(enabled: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.MATCH_REFRESH_RATE] = enabled }
    }

    suspend fun setAutoPlayNextEnabled(enabled: Boolean) {
        context.clearPlayDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setUpNextCountdownSec(seconds: Int) {
        context.clearPlayDataStore.edit { it[Keys.UP_NEXT_COUNTDOWN_SEC] = seconds.coerceIn(3, 15) }
    }

    suspend fun setSkipIntroSeconds(seconds: Int) {
        context.clearPlayDataStore.edit { it[Keys.SKIP_INTRO_SECONDS] = seconds.coerceIn(15, 180) }
    }

    suspend fun setAppLanguageTag(tag: String) {
        context.clearPlayDataStore.edit { it[Keys.APP_LANGUAGE_TAG] = tag }
    }
}

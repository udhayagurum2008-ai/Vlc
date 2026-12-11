package com.example.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode {
    CINEMA_BLACK,
    DAYLIGHT,
    SYSTEM,
}

val LocalReduceMotion = staticCompositionLocalOf { false }

private val CinemaBlackColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = CinemaTextPrimary,
    primaryContainer = ElectricVioletDim,
    onPrimaryContainer = CinemaTextPrimary,
    secondary = AccentCyan,
    onSecondary = CinemaBlackBackground,
    secondaryContainer = AccentCyanDim,
    onSecondaryContainer = AccentCyan,
    tertiary = HighlightAmber,
    onTertiary = CinemaBlackBackground,
    tertiaryContainer = HighlightAmberDim,
    onTertiaryContainer = HighlightAmber,
    background = CinemaBlackBackground,
    onBackground = CinemaTextPrimary,
    surface = CinemaSurface,
    onSurface = CinemaTextPrimary,
    surfaceVariant = CinemaRaised,
    onSurfaceVariant = CinemaTextMuted,
    surfaceContainerLowest = CinemaBlackBackground,
    surfaceContainerLow = CinemaSurface,
    surfaceContainer = CinemaRaised,
    surfaceContainerHigh = CinemaSurfaceHighest,
    surfaceContainerHighest = CinemaSurfaceHighest,
    outline = CinemaOutline,
    outlineVariant = CinemaOutlineSubtle,
    error = CinemaError,
    onError = CinemaTextPrimary,
    errorContainer = CinemaErrorContainer,
    onErrorContainer = CinemaError,
)

private val DaylightColorScheme = lightColorScheme(
    primary = DaylightPrimary,
    onPrimary = DaylightSurface,
    primaryContainer = DaylightPrimaryContainer,
    onPrimaryContainer = DaylightPrimary,
    secondary = DaylightAccentCyan,
    onSecondary = DaylightSurface,
    secondaryContainer = DaylightAccentCyanContainer,
    onSecondaryContainer = DaylightAccentCyan,
    tertiary = DaylightHighlightAmber,
    onTertiary = DaylightSurface,
    tertiaryContainer = DaylightHighlightAmberContainer,
    onTertiaryContainer = DaylightHighlightAmber,
    background = DaylightBackground,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightRaised,
    onSurfaceVariant = DaylightTextMuted,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = DaylightBackground,
    surfaceContainer = DaylightRaised,
    surfaceContainerHigh = DaylightSurfaceHighest,
    surfaceContainerHighest = DaylightSurfaceHighest,
    outline = DaylightOutline,
    outlineVariant = DaylightOutlineSubtle,
    error = DaylightError,
    onError = DaylightSurface,
    errorContainer = DaylightErrorContainer,
    onErrorContainer = DaylightError,
)

@Composable
fun ClearPlayTheme(
    themeMode: ThemeMode = ThemeMode.CINEMA_BLACK,
    reduceMotionOverride: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.CINEMA_BLACK -> true
        ThemeMode.DAYLIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val colorScheme = if (useDark) CinemaBlackColorScheme else DaylightColorScheme
    val extendedColors = if (useDark) DarkClearPlayExtendedColors else LightClearPlayExtendedColors

    val context = LocalContext.current
    val systemAnimatorScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
    }
    val reduceMotion = reduceMotionOverride || systemAnimatorScale == 0f

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(
        LocalClearPlayColors provides extendedColors,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClearPlayTypography,
            shapes = ClearPlayShapes,
            content = content,
        )
    }
}

object ClearPlayThemeTokens {
    val extended: ClearPlayExtendedColors
        @Composable get() = LocalClearPlayColors.current
}

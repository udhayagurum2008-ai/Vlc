package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Dark "Cinema Black" palette — True-black OLED midnight cinema
val CinemaBlackBackground = Color(0xFF000000)
val CinemaSurface = Color(0xFF0E0F14)
val CinemaRaised = Color(0xFF171922)
val CinemaSurfaceHighest = Color(0xFF202330)
val CinemaOutline = Color(0xFF272A38)
val CinemaOutlineSubtle = Color(0xFF1B1E29)
val CinemaTextPrimary = Color(0xFFF2F4FA)
val CinemaTextMuted = Color(0xFF8D93A8)
val ElectricViolet = Color(0xFF8B5CFF)
val ElectricVioletDim = Color(0xFF312063)
val AccentCyan = Color(0xFF2DE2E6)
val AccentCyanDim = Color(0xFF103F43)
val HighlightAmber = Color(0xFFFFC857)
val HighlightAmberDim = Color(0xFF3E3012)
val CinemaError = Color(0xFFFF5C6C)
val CinemaErrorContainer = Color(0xFF42141B)
val CinemaGlass = Color(0xCC0E0F14)

// Light "Daylight" palette
val DaylightBackground = Color(0xFFF7F7FB)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightRaised = Color(0xFFEFEFF6)
val DaylightSurfaceHighest = Color(0xFFE5E6F0)
val DaylightOutline = Color(0xFFD5D8E5)
val DaylightOutlineSubtle = Color(0xFFE8EAF2)
val DaylightTextPrimary = Color(0xFF14151F)
val DaylightTextMuted = Color(0xFF5D6278)
val DaylightPrimary = Color(0xFF5B3FD9)
val DaylightPrimaryContainer = Color(0xFFE9E4FF)
val DaylightAccentCyan = Color(0xFF008B94)
val DaylightAccentCyanContainer = Color(0xFFD4F5F7)
val DaylightHighlightAmber = Color(0xFFB57A00)
val DaylightHighlightAmberContainer = Color(0xFFFFF1CE)
val DaylightError = Color(0xFFD63246)
val DaylightErrorContainer = Color(0xFFFFE5E8)
val DaylightGlass = Color(0xE6FFFFFF)

@Immutable
data class ClearPlayExtendedColors(
    val raisedSurface: Color,
    val subtleOutline: Color,
    val mutedText: Color,
    val accentCyan: Color,
    val accentCyanContainer: Color,
    val highlightAmber: Color,
    val highlightAmberContainer: Color,
    val glassSurface: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val isDark: Boolean,
)

val DarkClearPlayExtendedColors = ClearPlayExtendedColors(
    raisedSurface = CinemaRaised,
    subtleOutline = CinemaOutlineSubtle,
    mutedText = CinemaTextMuted,
    accentCyan = AccentCyan,
    accentCyanContainer = AccentCyanDim,
    highlightAmber = HighlightAmber,
    highlightAmberContainer = HighlightAmberDim,
    glassSurface = CinemaGlass,
    shimmerBase = CinemaRaised,
    shimmerHighlight = CinemaSurfaceHighest,
    isDark = true,
)

val LightClearPlayExtendedColors = ClearPlayExtendedColors(
    raisedSurface = DaylightRaised,
    subtleOutline = DaylightOutlineSubtle,
    mutedText = DaylightTextMuted,
    accentCyan = DaylightAccentCyan,
    accentCyanContainer = DaylightAccentCyanContainer,
    highlightAmber = DaylightHighlightAmber,
    highlightAmberContainer = DaylightHighlightAmberContainer,
    glassSurface = DaylightGlass,
    shimmerBase = DaylightRaised,
    shimmerHighlight = DaylightSurfaceHighest,
    isDark = false,
)

val LocalClearPlayColors = staticCompositionLocalOf { DarkClearPlayExtendedColors }

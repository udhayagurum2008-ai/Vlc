package com.example.domain.cinema

import kotlin.math.abs
import kotlin.math.roundToInt

enum class CinemaPicturePreset(val label: String) {
    STANDARD("Standard"),
    CINEMA("Cinema"),
    VIVID("Vivid"),
    WARM_NIGHT("Warm Night"),
    BLACK_AND_WHITE("B&W Film"),
    CUSTOM("Custom");

    companion object {
        fun fromStored(value: String?): CinemaPicturePreset {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STANDARD
        }
    }
}

enum class HdrToneMapMode(val label: String) {
    AUTO("Auto"),
    FORCE_SDR_TONEMAP("SDR Tone-Map"),
    HDR_PASSTHROUGH("Native HDR"),
}

data class CinemaPictureSettings(
    val preset: CinemaPicturePreset = CinemaPicturePreset.STANDARD,
    val warmth: Float = 0.0f,         // -1.0 (cool) .. +1.0 (warm night)
    val gamma: Float = 1.0f,          // 0.70 .. 1.40
    val brightness: Float = 0.0f,     // -0.25 .. +0.25
    val contrast: Float = 1.0f,       // 0.70 .. 1.40
    val saturation: Float = 1.0f,     // 0.0 (B&W) .. 1.50
    val deinterlaceEnabled: Boolean = false,
    val hdrToneMapMode: HdrToneMapMode = HdrToneMapMode.AUTO,
    val matchRefreshRateEnabled: Boolean = false,
) {
    val requiresGpuPass: Boolean
        get() = preset != CinemaPicturePreset.STANDARD ||
            abs(warmth) > 0.01f ||
            abs(gamma - 1.0f) > 0.01f ||
            abs(brightness) > 0.01f ||
            abs(contrast - 1.0f) > 0.01f ||
            abs(saturation - 1.0f) > 0.01f ||
            deinterlaceEnabled ||
            hdrToneMapMode == HdrToneMapMode.FORCE_SDR_TONEMAP
}

data class DisplayModeCandidate(
    val modeId: Int,
    val widthPx: Int,
    val heightPx: Int,
    val refreshRateHz: Float,
)

data class RefreshRateMatchResult(
    val isSupportedOnDevice: Boolean,
    val matchedModeId: Int?,
    val matchedRefreshRateHz: Float,
    val statusText: String,
)

enum class AudioEqPreset(val label: String) {
    FLAT("Flat"),
    CINEMA("Cinema"),
    CLEAR_VOICE("Clear Voice"),
    BASS_BOOST("Bass Boost"),
    NIGHT_MODE("Night"),
    MUSIC("Music"),
    CUSTOM("Custom");

    companion object {
        fun fromStored(value: String?): AudioEqPreset {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FLAT
        }
    }
}

data class CinemaAudioSettings(
    val preset: AudioEqPreset = AudioEqPreset.FLAT,
    val customBandGainsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val volumeBoostPercent: Int = 0, // 0..100 -> 0..1200 mB (+12 dB max)
    val clearVoiceEnabled: Boolean = false,
    val nightModeEnabled: Boolean = false,
    val monoDownmixEnabled: Boolean = false,
    val audioDelayMs: Long = 0L,     // 0..1000 ms for Bluetooth / speaker lip-sync
)

data class AudioHardwareCapabilities(
    val equalizerAvailable: Boolean = true,
    val loudnessEnhancerAvailable: Boolean = true,
    val bandCenterFreqHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val isSpatialAudioSupported: Boolean = false,
    val isSpatialAudioActive: Boolean = false,
    val isHeadTrackingSupported: Boolean = false,
    val spatialAudioStatus: String = "Not supported on this device",
    val passthroughSupportedCodecs: List<String> = emptyList(),
    val passthroughStatus: String = "Stereo PCM (no HDMI/AVR passthrough connected)",
)

object CinemaCalculator {

    const val MAX_LOUDNESS_GAIN_MB = 1200 // +12 dB safe ceiling

    fun picturePresetValues(preset: CinemaPicturePreset): CinemaPictureSettings {
        return when (preset) {
            CinemaPicturePreset.STANDARD -> CinemaPictureSettings(preset = CinemaPicturePreset.STANDARD)
            CinemaPicturePreset.CINEMA -> CinemaPictureSettings(
                preset = CinemaPicturePreset.CINEMA,
                warmth = 0.22f,
                gamma = 1.06f,
                brightness = -0.01f,
                contrast = 1.08f,
                saturation = 1.04f,
            )
            CinemaPicturePreset.VIVID -> CinemaPictureSettings(
                preset = CinemaPicturePreset.VIVID,
                warmth = -0.05f,
                gamma = 1.02f,
                brightness = 0.02f,
                contrast = 1.14f,
                saturation = 1.24f,
            )
            CinemaPicturePreset.WARM_NIGHT -> CinemaPictureSettings(
                preset = CinemaPicturePreset.WARM_NIGHT,
                warmth = 0.65f,
                gamma = 0.94f,
                brightness = -0.05f,
                contrast = 0.96f,
                saturation = 0.92f,
            )
            CinemaPicturePreset.BLACK_AND_WHITE -> CinemaPictureSettings(
                preset = CinemaPicturePreset.BLACK_AND_WHITE,
                warmth = 0.04f,
                gamma = 1.08f,
                brightness = 0.0f,
                contrast = 1.16f,
                saturation = 0.0f,
            )
            CinemaPicturePreset.CUSTOM -> CinemaPictureSettings(preset = CinemaPicturePreset.CUSTOM)
        }
    }

    /**
     * Resolves whether software HDR highlight tone-mapping should be active and produces
     * an honest display-aware status message.
     */
    fun resolveHdrToneMap(
        isSourceHdr: Boolean,
        isDisplayHdrSupported: Boolean,
        displayHdrTypes: List<String>,
        mode: HdrToneMapMode,
    ): Pair<Float, String> {
        val displaySummary = if (isDisplayHdrSupported && displayHdrTypes.isNotEmpty()) {
            displayHdrTypes.joinToString(" / ")
        } else {
            "SDR only"
        }

        return when {
            !isSourceHdr && mode == HdrToneMapMode.FORCE_SDR_TONEMAP ->
                0.45f to "Filmic highlight roll-off forced • Display: $displaySummary"
            !isSourceHdr ->
                0.0f to "Source is SDR • Display supports: $displaySummary"
            mode == HdrToneMapMode.HDR_PASSTHROUGH && isDisplayHdrSupported ->
                0.0f to "Native HDR pass-through active ($displaySummary)"
            mode == HdrToneMapMode.HDR_PASSTHROUGH && !isDisplayHdrSupported ->
                0.85f to "HDR not supported on this display — software SDR tone-mapping applied"
            mode == HdrToneMapMode.FORCE_SDR_TONEMAP ->
                0.85f to "Software HDR→SDR tone-mapping active"
            isDisplayHdrSupported ->
                0.0f to "HDR video matched to display ($displaySummary)"
            else ->
                0.85f to "HDR not supported on this display — software SDR tone-mapping applied"
        }
    }

    /**
     * Selects the smoothest supported display refresh mode matching [videoFps]
     * (e.g., 24fps -> 24 / 48 / 72 / 96 / 120 Hz; 30fps -> 60 / 120 Hz).
     */
    fun findBestRefreshRateMode(
        videoFps: Float,
        currentWidthPx: Int,
        currentHeightPx: Int,
        supportedModes: List<DisplayModeCandidate>,
    ): RefreshRateMatchResult {
        val sameResModes = supportedModes.filter {
            (currentWidthPx <= 0 || it.widthPx == currentWidthPx) &&
                (currentHeightPx <= 0 || it.heightPx == currentHeightPx)
        }.ifEmpty { supportedModes }

        val uniqueRates = sameResModes.map { (it.refreshRateHz * 10f).roundToInt() / 10f }.distinct()
        if (uniqueRates.size <= 1) {
            val fixedHz = uniqueRates.firstOrNull() ?: 60f
            return RefreshRateMatchResult(
                isSupportedOnDevice = false,
                matchedModeId = null,
                matchedRefreshRateHz = fixedHz,
                statusText = "Fixed ${fixedHz.roundToInt()} Hz display — refresh-rate matching not supported on this device",
            )
        }

        if (videoFps < 10f) {
            val defaultMode = sameResModes.maxByOrNull { it.refreshRateHz }
            return RefreshRateMatchResult(
                isSupportedOnDevice = true,
                matchedModeId = defaultMode?.modeId,
                matchedRefreshRateHz = defaultMode?.refreshRateHz ?: 60f,
                statusText = "Waiting for video frame rate (${uniqueRates.joinToString("/") { "${it.roundToInt()}Hz" }})",
            )
        }

        // Score each mode by how closely its refresh rate is an integer multiple of videoFps
        val best = sameResModes.minWithOrNull(
            compareBy<DisplayModeCandidate> { mode ->
                val multiple = (mode.refreshRateHz / videoFps).roundToInt().coerceAtLeast(1)
                val idealHz = videoFps * multiple
                abs(mode.refreshRateHz - idealHz) / idealHz
            }.thenBy { mode ->
                // Prefer exact 1x/2x multiples (e.g., 48Hz or 120Hz for 24fps) over arbitrary rates
                abs(mode.refreshRateHz - videoFps)
            },
        )

        return if (best != null) {
            val multiple = (best.refreshRateHz / videoFps).roundToInt().coerceAtLeast(1)
            val err = abs(best.refreshRateHz - videoFps * multiple)
            val msg = if (err <= 1.2f) {
                "Matched ${String.format(java.util.Locale.US, "%.1f", videoFps)} fps → ${best.refreshRateHz.roundToInt()} Hz (${multiple}× exact)"
            } else {
                "Closest available: ${best.refreshRateHz.roundToInt()} Hz for ${String.format(java.util.Locale.US, "%.1f", videoFps)} fps"
            }
            RefreshRateMatchResult(
                isSupportedOnDevice = true,
                matchedModeId = best.modeId,
                matchedRefreshRateHz = best.refreshRateHz,
                statusText = msg,
            )
        } else {
            RefreshRateMatchResult(
                isSupportedOnDevice = false,
                matchedModeId = null,
                matchedRefreshRateHz = 60f,
                statusText = "Refresh-rate matching not supported on this device",
            )
        }
    }

    /**
     * Returns canonical 5-band EQ curve in dB (Low, Low-Mid, Mid, High-Mid, Treble).
     */
    fun presetEqBandsDb(preset: AudioEqPreset): List<Float> {
        return when (preset) {
            AudioEqPreset.FLAT -> listOf(0f, 0f, 0f, 0f, 0f)
            AudioEqPreset.CINEMA -> listOf(3.5f, 1.5f, 1.0f, 2.5f, 2.0f)
            AudioEqPreset.CLEAR_VOICE -> listOf(-3.0f, -1.0f, 4.0f, 5.5f, 1.5f)
            AudioEqPreset.BASS_BOOST -> listOf(6.0f, 3.5f, 0.0f, 0.5f, 1.0f)
            AudioEqPreset.NIGHT_MODE -> listOf(-4.5f, -1.5f, 3.0f, 3.5f, -1.5f)
            AudioEqPreset.MUSIC -> listOf(3.0f, 1.0f, -0.5f, 2.0f, 3.5f)
            AudioEqPreset.CUSTOM -> listOf(0f, 0f, 0f, 0f, 0f)
        }
    }

    /**
     * Combines the chosen EQ preset/custom curve with Clear Voice and Night Mode modifiers,
     * safely clamped to [-12 dB, +12 dB].
     */
    fun computeEffectiveEqBandsDb(settings: CinemaAudioSettings): List<Float> {
        val base = if (settings.preset == AudioEqPreset.CUSTOM) {
            val padded = settings.customBandGainsDb.take(5)
            List(5) { idx -> padded.getOrElse(idx) { 0f } }
        } else {
            presetEqBandsDb(settings.preset)
        }

        val voiceOffset = if (settings.clearVoiceEnabled && settings.preset != AudioEqPreset.CLEAR_VOICE) {
            listOf(-1.5f, 0.0f, 2.5f, 3.5f, 0.5f)
        } else {
            listOf(0f, 0f, 0f, 0f, 0f)
        }

        val nightOffset = if (settings.nightModeEnabled && settings.preset != AudioEqPreset.NIGHT_MODE) {
            listOf(-3.5f, -1.0f, 1.5f, 2.0f, -1.0f)
        } else {
            listOf(0f, 0f, 0f, 0f, 0f)
        }

        return List(5) { idx ->
            (base[idx] + voiceOffset[idx] + nightOffset[idx]).coerceIn(-12f, 12f)
        }
    }

    /**
     * Maps Volume Boost (0..100%) + Night Mode / Clear Voice gentle lift into LoudnessEnhancer millibels.
     */
    fun computeLoudnessGainMb(settings: CinemaAudioSettings): Int {
        val userBoostMb = (settings.volumeBoostPercent.coerceIn(0, 100) / 100f * MAX_LOUDNESS_GAIN_MB).roundToInt()
        val nightLiftMb = if (settings.nightModeEnabled) 250 else 0
        val voiceLiftMb = if (settings.clearVoiceEnabled) 150 else 0
        return (userBoostMb + nightLiftMb + voiceLiftMb).coerceIn(0, MAX_LOUDNESS_GAIN_MB)
    }

    fun formatBandFrequency(hz: Int): String {
        return if (hz >= 1000) {
            val khz = hz / 1000f
            if (khz % 1f < 0.05f) "${khz.roundToInt()}kHz" else String.format(java.util.Locale.US, "%.1fkHz", khz)
        } else {
            "${hz}Hz"
        }
    }
}

package com.example.domain.cinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CinemaCalculatorTest {

    @Test
    fun picturePresetsProduceExpectedCharacteristics() {
        val bw = CinemaCalculator.picturePresetValues(CinemaPicturePreset.BLACK_AND_WHITE)
        assertEquals(0.0f, bw.saturation, 0.001f)
        assertTrue(bw.requiresGpuPass)

        val warm = CinemaCalculator.picturePresetValues(CinemaPicturePreset.WARM_NIGHT)
        assertTrue(warm.warmth > 0.5f)
        assertTrue(warm.requiresGpuPass)

        val std = CinemaCalculator.picturePresetValues(CinemaPicturePreset.STANDARD)
        assertFalse(std.requiresGpuPass)
    }

    @Test
    fun hdrToneMapAppliesSoftwareMappingWhenDisplayDoesNotSupportHdr() {
        val (strength, status) = CinemaCalculator.resolveHdrToneMap(
            isSourceHdr = true,
            isDisplayHdrSupported = false,
            displayHdrTypes = emptyList(),
            mode = HdrToneMapMode.AUTO,
        )
        assertTrue(strength > 0.5f)
        assertTrue(status.contains("not supported", ignoreCase = true))

        val (hdrPassStrength, hdrPassStatus) = CinemaCalculator.resolveHdrToneMap(
            isSourceHdr = true,
            isDisplayHdrSupported = true,
            displayHdrTypes = listOf("HDR10", "HLG"),
            mode = HdrToneMapMode.AUTO,
        )
        assertEquals(0.0f, hdrPassStrength, 0.001f)
        assertTrue(hdrPassStatus.contains("HDR10"))
    }

    @Test
    fun refreshRateMatcherSelectsExactMultipleAndDetectsFixedDisplays() {
        val fixedResult = CinemaCalculator.findBestRefreshRateMode(
            videoFps = 23.976f,
            currentWidthPx = 1080,
            currentHeightPx = 2400,
            supportedModes = listOf(DisplayModeCandidate(1, 1080, 2400, 60f)),
        )
        assertFalse(fixedResult.isSupportedOnDevice)
        assertTrue(fixedResult.statusText.contains("not supported", ignoreCase = true))

        val multiResult = CinemaCalculator.findBestRefreshRateMode(
            videoFps = 24.0f,
            currentWidthPx = 1080,
            currentHeightPx = 2400,
            supportedModes = listOf(
                DisplayModeCandidate(1, 1080, 2400, 60f),
                DisplayModeCandidate(2, 1080, 2400, 90f),
                DisplayModeCandidate(3, 1080, 2400, 120f),
            ),
        )
        assertTrue(multiResult.isSupportedOnDevice)
        assertEquals(3, multiResult.matchedModeId)
        assertEquals(120f, multiResult.matchedRefreshRateHz, 0.1f)
    }

    @Test
    fun audioEqCombinesPresetClearVoiceAndNightModeWithinSafeBounds() {
        val settings = CinemaAudioSettings(
            preset = AudioEqPreset.CINEMA,
            clearVoiceEnabled = true,
            nightModeEnabled = true,
            volumeBoostPercent = 80,
        )
        val bands = CinemaCalculator.computeEffectiveEqBandsDb(settings)
        assertEquals(5, bands.size)
        bands.forEach { db ->
            assertTrue("Band gain $db out of [-12, 12] dB", db in -12f..12f)
        }
        // Vocal high-mid band (index 3) should be prominently boosted
        assertTrue(bands[3] > bands[0])

        val gainMb = CinemaCalculator.computeLoudnessGainMb(settings)
        assertTrue(gainMb in 1..CinemaCalculator.MAX_LOUDNESS_GAIN_MB)
    }
}

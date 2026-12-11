package com.example.domain.capability

import com.example.domain.model.ResolutionBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapabilityCalculatorTest {

    @Test
    fun `classifies standard and ultrawide resolutions accurately`() {
        assertEquals(ResolutionBadge.UHD_8K, CapabilityCalculator.classifyResolution(7680, 4320))
        assertEquals(ResolutionBadge.UHD_4K, CapabilityCalculator.classifyResolution(3840, 2160))
        assertEquals(ResolutionBadge.UHD_4K, CapabilityCalculator.classifyResolution(3840, 1600))
        assertEquals(ResolutionBadge.QHD_2K, CapabilityCalculator.classifyResolution(2560, 1440))
        assertEquals(ResolutionBadge.FHD, CapabilityCalculator.classifyResolution(1920, 1080))
        assertEquals(ResolutionBadge.HD, CapabilityCalculator.classifyResolution(1280, 720))
        assertEquals(ResolutionBadge.SD, CapabilityCalculator.classifyResolution(854, 480))
        assertEquals(ResolutionBadge.UNKNOWN, CapabilityCalculator.classifyResolution(0, 0))
    }

    @Test
    fun `builds plain summary for 4K HEVC flagship phone with 1080p screen`() {
        val display = DisplayCapability(
            widthPx = 1080,
            heightPx = 2400,
            activeRefreshRateHz = 120f,
            supportedRefreshRatesHz = listOf(60f, 120f),
            isHdrSupported = true,
            hdrTypes = listOf("HDR10", "HLG"),
            isWideColorGamut = true,
        )
        val gpu = GpuCapability(
            renderer = "Adreno (TM) 740",
            vendor = "Qualcomm",
            glVersion = "OpenGL ES 3.2",
            tier = CapabilityCalculator.inferGpuTier("Adreno (TM) 740", "Qualcomm"),
        )
        val codecs = listOf(
            CodecCapability("video/hevc", "HEVC", true, true, "c2.qti.hevc.decoder", 3840, 2160),
            CodecCapability("video/avc", "H.264", true, true, "c2.qti.avc.decoder", 3840, 2160),
        )

        val report = CapabilityCalculator.buildReport(display, gpu, codecs, inspectedAtMs = 1000L)
        assertEquals(GpuTier.HIGH, report.gpu.tier)
        assertEquals(EnhanceTargetTier.QHD_1440P, report.recommendedEnhanceTarget)
        assertEquals("Plays up to 4K HEVC • Can enhance up to 1440p smoothly", report.plainSummary)
        assertTrue(report.screenResolutionNote.contains("1080×2400"))
        assertTrue(report.screenResolutionNote.contains("4K TV"))
    }

    @Test
    fun `limits entry gpu to 1080p enhancement smoothly`() {
        val display = DisplayCapability(
            widthPx = 720,
            heightPx = 1600,
            activeRefreshRateHz = 60f,
            supportedRefreshRatesHz = listOf(60f),
            isHdrSupported = false,
            hdrTypes = emptyList(),
            isWideColorGamut = false,
        )
        val gpu = GpuCapability(
            renderer = "Mali-G52",
            vendor = "ARM",
            glVersion = "OpenGL ES 3.2",
            tier = CapabilityCalculator.inferGpuTier("Mali-G52", "ARM"),
        )
        val codecs = listOf(
            CodecCapability("video/avc", "H.264", true, true, "c2.mtk.avc.decoder", 1920, 1080),
        )

        val report = CapabilityCalculator.buildReport(display, gpu, codecs)
        assertEquals(GpuTier.ENTRY, report.gpu.tier)
        assertEquals(EnhanceTargetTier.FHD_1080P, report.recommendedEnhanceTarget)
        assertTrue(report.plainSummary.contains("1080p smoothly"))
    }

    @Test
    fun `honest upscale chip labels source, enhanced target, and screen clearly`() {
        val chip = CapabilityCalculator.formatHonestUpscaleChip(
            sourceWidth = 1280,
            sourceHeight = 720,
            enhancedWidth = 3840,
            enhancedHeight = 2160,
            screenWidth = 1080,
            screenHeight = 2400,
        )
        assertEquals("Source 1280×720 → Enhanced 3840×2160 → Screen 1080×2400", chip)
        assertFalse(chip.contains("native 4K", ignoreCase = true))
    }
}

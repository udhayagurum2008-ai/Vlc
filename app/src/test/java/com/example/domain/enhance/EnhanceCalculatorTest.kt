package com.example.domain.enhance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhanceCalculatorTest {

    @Test
    fun computeRenderSizePreservesAspectRatioAndEvenDimensions() {
        // 16:9 720p -> 4K
        val uhd = EnhanceCalculator.computeRenderSize(1280, 720, 3840, 2160)
        assertEquals(3840 to 2160, uhd)

        // 21:9 ultrawide 1280x540 -> 1440p max box
        val ultrawide = EnhanceCalculator.computeRenderSize(1280, 540, 2560, 1440)
        assertEquals(2560 to 1080, ultrawide)

        // 4:3 SD 640x480 -> 1440p max box
        val sd43 = EnhanceCalculator.computeRenderSize(640, 480, 2560, 1440)
        assertEquals(1920 to 1440, sd43)

        // Portrait 720x1280 -> 1440p portrait box
        val portrait = EnhanceCalculator.computeRenderSize(720, 1280, 2560, 1440)
        assertEquals(1440 to 2560, portrait)
    }

    @Test
    fun computeRenderSizeNeverDownscalesNative4K() {
        val result = EnhanceCalculator.computeRenderSize(3840, 2160, 1920, 1080)
        assertEquals(3840 to 2160, result)
    }

    @Test
    fun buildRenderPlanShowsHonestLabelsAndScreenLimitationNote() {
        val plan = EnhanceCalculator.buildRenderPlan(
            mode = EnhanceMode.ULTRA_2160P,
            customSettings = CustomEnhanceSettings(),
            sourceWidth = 1280,
            sourceHeight = 720,
            phoneScreenWidth = 1080,
            phoneScreenHeight = 2400,
            externalDisplay = null,
            useExternalDisplayTarget = true,
            capabilityReport = null,
            performanceGuardCeiling = ResolutionCeiling.UHD_2160P,
            batterySaverEnabled = false,
            compareEnabled = false,
            compareSplitX = 0.5f,
        )

        assertTrue(plan.isActive)
        assertTrue(plan.isUpscaled)
        assertEquals(3840, plan.renderWidth)
        assertEquals(2160, plan.renderHeight)
        assertEquals("Upscaled from 1280×720", plan.honestUpscaleLabel)
        assertFalse(plan.honestUpscaleLabel.contains("native 4K", ignoreCase = true))
        assertTrue(plan.liveInfoChip.contains("Source 1280×720"))
        assertTrue(plan.liveInfoChip.contains("3840×2160"))
        assertTrue(plan.liveInfoChip.contains("1080×2400"))
        assertNotNull(plan.screenLimitationNote)
    }

    @Test
    fun buildRenderPlanMatchesExternal4KTvWithoutScreenLimitationNote() {
        val tv = ExternalDisplayInfo(
            displayId = 2,
            name = "Living Room TV",
            widthPx = 3840,
            heightPx = 2160,
            refreshRateHz = 60f,
        )
        val plan = EnhanceCalculator.buildRenderPlan(
            mode = EnhanceMode.MATCH_SCREEN,
            customSettings = CustomEnhanceSettings(),
            sourceWidth = 1280,
            sourceHeight = 720,
            phoneScreenWidth = 1080,
            phoneScreenHeight = 2400,
            externalDisplay = tv,
            useExternalDisplayTarget = true,
            capabilityReport = null,
            performanceGuardCeiling = ResolutionCeiling.UHD_2160P,
            batterySaverEnabled = false,
            compareEnabled = true,
            compareSplitX = 0.4f,
        )

        assertTrue(plan.isUsingExternalDisplay)
        assertEquals(3840, plan.renderWidth)
        assertEquals(2160, plan.renderHeight)
        assertNull(plan.screenLimitationNote)
        assertTrue(plan.shaderParams.compareEnabled)
        assertEquals(0.4f, plan.shaderParams.compareSplitX, 0.001f)
    }

    @Test
    fun batterySaverCaps4KModeAt1080p() {
        val plan = EnhanceCalculator.buildRenderPlan(
            mode = EnhanceMode.ULTRA_2160P,
            customSettings = CustomEnhanceSettings(),
            sourceWidth = 1280,
            sourceHeight = 720,
            phoneScreenWidth = 1080,
            phoneScreenHeight = 2400,
            externalDisplay = null,
            useExternalDisplayTarget = true,
            capabilityReport = null,
            performanceGuardCeiling = ResolutionCeiling.UHD_2160P,
            batterySaverEnabled = true,
            compareEnabled = false,
            compareSplitX = 0.5f,
        )

        assertEquals(ResolutionCeiling.FHD_1080P, plan.effectiveCeiling)
        assertEquals(1920, plan.renderWidth)
        assertEquals(1080, plan.renderHeight)
    }
}

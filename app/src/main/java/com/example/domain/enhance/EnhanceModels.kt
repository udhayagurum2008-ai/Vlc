package com.example.domain.enhance

import com.example.domain.capability.CapabilityCalculator
import com.example.domain.capability.DeviceCapabilityReport
import com.example.domain.capability.EnhanceTargetTier
import com.example.domain.cinema.CinemaPictureSettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class EnhanceMode(val shortLabel: String) {
    OFF("Off"),
    AUTO("Auto"),
    MATCH_SCREEN("Match"),
    SHARP_1440P("1440p"),
    ULTRA_2160P("4K"),
    ANIME("Anime"),
    MOVIE("Movie"),
    SPORTS("Sports"),
    SCREEN_RECORDING("Screen"),
    CUSTOM("Custom");

    companion object {
        fun fromStored(value: String?): EnhanceMode {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: AUTO
        }
    }
}

/**
 * Resolution ceiling ladder used both by Enhance presets and Performance Guard auto-step-down.
 */
enum class ResolutionCeiling(
    val label: String,
    val maxLongEdge: Int,
    val maxShortEdge: Int,
    val rank: Int,
) {
    OFF("Off", 0, 0, 0),
    FHD_1080P("1080p", 1920, 1080, 1),
    QHD_1440P("1440p", 2560, 1440, 2),
    UHD_2160P("2160p", 3840, 2160, 3);

    fun stepDown(): ResolutionCeiling = when (this) {
        UHD_2160P -> QHD_1440P
        QHD_1440P -> FHD_1080P
        FHD_1080P -> OFF
        OFF -> OFF
    }
}

/**
 * Live uniform parameters streamed every frame to the OpenGL ES fragment shader.
 * Updated atomically so sliders and Compare divider move at 60/120fps with zero pipeline rebuild.
 */
data class EnhanceShaderParams(
    val enabled: Boolean = true,
    val enhanceActive: Boolean = true,   // True when EASU+CAS upscaling/sharpening runs
    val sharpness: Float = 0.55f,        // CAS strength 0..1
    val edgeBoost: Float = 0.50f,        // EASU directional edge weight 0..1
    val denoise: Float = 0.12f,          // Edge-preserving bilateral denoise 0..1
    val deband: Float = 0.15f,           // Dark-gradient ordered deband 0..1
    val contrast: Float = 1.03f,         // 0.7..1.4
    val saturation: Float = 1.04f,       // 0.0..1.5
    val brightness: Float = 0.0f,        // -0.25..0.25
    val warmth: Float = 0.0f,            // -1.0..+1.0 color temperature shift
    val gamma: Float = 1.0f,             // 0.70..1.40 gamma curve
    val deinterlace: Boolean = false,    // Vertical bob/weave deinterlace for interlaced video
    val hdrToneMapStrength: Float = 0.0f,// 0..1 filmic highlight roll-off for HDR->SDR
    val animeLinePreserve: Float = 0.0f, // Extra line-art crispness in Anime mode 0..1
    val compareEnabled: Boolean = false,
    val compareSplitX: Float = 0.5f,     // 0.05..0.95 (left = original, right = enhanced)
)

data class CustomEnhanceSettings(
    val sharpness: Float = 0.60f,
    val edgeBoost: Float = 0.50f,
    val denoise: Float = 0.10f,
    val deband: Float = 0.15f,
    val contrast: Float = 1.04f,
    val saturation: Float = 1.04f,
    val brightness: Float = 0.0f,
    val targetCeiling: ResolutionCeiling = ResolutionCeiling.QHD_1440P,
)

data class ExternalDisplayInfo(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val refreshRateHz: Float,
) {
    val resolutionLabel: String get() = "${widthPx}×${heightPx}"
}

data class EnhanceRenderPlan(
    val requestedMode: EnhanceMode,
    val effectiveCeiling: ResolutionCeiling,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val renderWidth: Int,
    val renderHeight: Int,
    val activeScreenWidth: Int,
    val activeScreenHeight: Int,
    val isUsingExternalDisplay: Boolean,
    val isUpscaled: Boolean,
    val isActive: Boolean,
    val requiresGpuPipeline: Boolean = isActive,
    val shaderParams: EnhanceShaderParams,
    val liveInfoChip: String,
    val honestUpscaleLabel: String,
    val screenLimitationNote: String?,
)

data class StatsForNerdsSnapshot(
    val engineLabel: String = "Hardware",
    val decoderName: String = "—",
    val videoCodec: String = "—",
    val audioCodec: String = "—",
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val sourceFps: Float = 0f,
    val enhancedWidth: Int = 0,
    val enhancedHeight: Int = 0,
    val displayWidth: Int = 0,
    val displayHeight: Int = 0,
    val displayLabel: String = "Phone",
    val videoBitrateBps: Long = 0L,
    val audioBitrateBps: Long = 0L,
    val totalDroppedFrames: Long = 0L,
    val recentDroppedFrames: Int = 0,
    val bufferAheadMs: Long = 0L,
    val gpuEffectStatus: String = "OFF",
    val thermalStatusLabel: String = "Nominal",
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val performanceGuardCeiling: ResolutionCeiling = ResolutionCeiling.UHD_2160P,
)

object EnhanceCalculator {

    fun presetShaderParams(
        mode: EnhanceMode,
        custom: CustomEnhanceSettings,
        compareEnabled: Boolean,
        compareSplitX: Float,
    ): EnhanceShaderParams {
        val base = when (mode) {
            EnhanceMode.OFF -> EnhanceShaderParams(enabled = false)
            EnhanceMode.AUTO -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.54f,
                edgeBoost = 0.48f,
                denoise = 0.14f,
                deband = 0.18f,
                contrast = 1.03f,
                saturation = 1.03f,
                brightness = 0.0f,
            )
            EnhanceMode.MATCH_SCREEN -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.52f,
                edgeBoost = 0.52f,
                denoise = 0.10f,
                deband = 0.14f,
                contrast = 1.02f,
                saturation = 1.02f,
                brightness = 0.0f,
            )
            EnhanceMode.SHARP_1440P -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.64f,
                edgeBoost = 0.58f,
                denoise = 0.12f,
                deband = 0.16f,
                contrast = 1.04f,
                saturation = 1.04f,
                brightness = 0.0f,
            )
            EnhanceMode.ULTRA_2160P -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.72f,
                edgeBoost = 0.66f,
                denoise = 0.14f,
                deband = 0.20f,
                contrast = 1.05f,
                saturation = 1.05f,
                brightness = 0.0f,
            )
            EnhanceMode.ANIME -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.68f,
                edgeBoost = 0.80f,
                denoise = 0.26f,
                deband = 0.34f,
                contrast = 1.04f,
                saturation = 1.08f,
                brightness = 0.0f,
                animeLinePreserve = 0.85f,
            )
            EnhanceMode.MOVIE -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.34f,
                edgeBoost = 0.36f,
                denoise = 0.04f, // Film-grain friendly
                deband = 0.16f,
                contrast = 1.02f,
                saturation = 1.01f,
                brightness = 0.0f,
            )
            EnhanceMode.SPORTS -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.66f,
                edgeBoost = 0.55f,
                denoise = 0.08f,
                deband = 0.08f,
                contrast = 1.07f,
                saturation = 1.08f,
                brightness = 0.01f,
            )
            EnhanceMode.SCREEN_RECORDING -> EnhanceShaderParams(
                enabled = true,
                sharpness = 0.78f,
                edgeBoost = 0.74f,
                denoise = 0.0f, // Preserve crisp UI text
                deband = 0.0f,
                contrast = 1.03f,
                saturation = 1.0f,
                brightness = 0.0f,
            )
            EnhanceMode.CUSTOM -> EnhanceShaderParams(
                enabled = true,
                sharpness = custom.sharpness,
                edgeBoost = custom.edgeBoost,
                denoise = custom.denoise,
                deband = custom.deband,
                contrast = custom.contrast,
                saturation = custom.saturation,
                brightness = custom.brightness,
            )
        }
        return base.copy(
            compareEnabled = compareEnabled && base.enabled,
            compareSplitX = compareSplitX.coerceIn(0.05f, 0.95f),
        )
    }

    /**
     * Computes target output render size preserving exact source aspect ratio,
     * never downscaling the source, and always respecting the hardware/guard ceiling.
     */
    fun computeRenderSize(
        sourceWidth: Int,
        sourceHeight: Int,
        targetLongEdge: Int,
        targetShortEdge: Int,
    ): Pair<Int, Int> {
        if (sourceWidth <= 0 || sourceHeight <= 0) return sourceWidth to sourceHeight
        if (targetLongEdge <= 0 || targetShortEdge <= 0) return sourceWidth to sourceHeight

        val isLandscape = sourceWidth >= sourceHeight
        val maxW = if (isLandscape) targetLongEdge else targetShortEdge
        val maxH = if (isLandscape) targetShortEdge else targetLongEdge

        // Never downscale a higher-resolution source (e.g. native 4K stays native 4K)
        if (sourceWidth >= maxW && sourceHeight >= maxH) {
            return sourceWidth to sourceHeight
        }

        val scale = min(
            maxW.toFloat() / sourceWidth.toFloat(),
            maxH.toFloat() / sourceHeight.toFloat(),
        ).coerceAtLeast(1.0f)

        // Ensure even dimensions required by OpenGL ES / video texture pipelines
        val outW = ((sourceWidth * scale).roundToInt() / 2) * 2
        val outH = ((sourceHeight * scale).roundToInt() / 2) * 2
        return outW.coerceAtLeast(sourceWidth) to outH.coerceAtLeast(sourceHeight)
    }

    fun buildRenderPlan(
        mode: EnhanceMode,
        customSettings: CustomEnhanceSettings,
        sourceWidth: Int,
        sourceHeight: Int,
        phoneScreenWidth: Int,
        phoneScreenHeight: Int,
        externalDisplay: ExternalDisplayInfo?,
        useExternalDisplayTarget: Boolean,
        capabilityReport: DeviceCapabilityReport?,
        performanceGuardCeiling: ResolutionCeiling,
        batterySaverEnabled: Boolean,
        compareEnabled: Boolean,
        compareSplitX: Float,
        cinemaPicture: CinemaPictureSettings = CinemaPictureSettings(),
        hdrToneMapStrength: Float = 0f,
    ): EnhanceRenderPlan {
        val activeScreenW = if (externalDisplay != null && useExternalDisplayTarget) {
            externalDisplay.widthPx
        } else {
            phoneScreenWidth.coerceAtLeast(1080)
        }
        val activeScreenH = if (externalDisplay != null && useExternalDisplayTarget) {
            externalDisplay.heightPx
        } else {
            phoneScreenHeight.coerceAtLeast(1920)
        }

        val pictureNeedsGpu = cinemaPicture.requiresGpuPass || hdrToneMapStrength > 0.01f

        if (mode == EnhanceMode.OFF || performanceGuardCeiling == ResolutionCeiling.OFF) {
            val offChip = if (sourceWidth > 0 && sourceHeight > 0) {
                "Source ${sourceWidth}×${sourceHeight} (Original) → Screen ${activeScreenW}×${activeScreenH}"
            } else {
                "Enhance Off • Screen ${activeScreenW}×${activeScreenH}"
            }
            val pictureOnlyParams = EnhanceShaderParams(
                enabled = pictureNeedsGpu,
                enhanceActive = false,
                sharpness = 0f,
                edgeBoost = 0f,
                denoise = 0f,
                deband = 0f,
                contrast = cinemaPicture.contrast,
                saturation = cinemaPicture.saturation,
                brightness = cinemaPicture.brightness,
                warmth = cinemaPicture.warmth,
                gamma = cinemaPicture.gamma,
                deinterlace = cinemaPicture.deinterlaceEnabled,
                hdrToneMapStrength = hdrToneMapStrength,
                compareEnabled = false,
            )
            return EnhanceRenderPlan(
                requestedMode = mode,
                effectiveCeiling = ResolutionCeiling.OFF,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                renderWidth = sourceWidth,
                renderHeight = sourceHeight,
                activeScreenWidth = activeScreenW,
                activeScreenHeight = activeScreenH,
                isUsingExternalDisplay = externalDisplay != null && useExternalDisplayTarget,
                isUpscaled = false,
                isActive = false,
                requiresGpuPipeline = pictureNeedsGpu,
                shaderParams = pictureOnlyParams,
                liveInfoChip = offChip,
                honestUpscaleLabel = if (sourceWidth > 0) "Original ${sourceWidth}×${sourceHeight}" else "Original",
                screenLimitationNote = null,
            )
        }

        val capabilityCeiling = when (capabilityReport?.recommendedEnhanceTarget) {
            EnhanceTargetTier.UHD_4K -> ResolutionCeiling.UHD_2160P
            EnhanceTargetTier.QHD_1440P -> ResolutionCeiling.QHD_1440P
            EnhanceTargetTier.FHD_1080P, EnhanceTargetTier.NATIVE_ONLY, null -> ResolutionCeiling.FHD_1080P
        }

        val desiredCeiling = when (mode) {
            EnhanceMode.OFF -> ResolutionCeiling.OFF
            EnhanceMode.AUTO -> {
                val screenLong = max(activeScreenW, activeScreenH)
                val screenTier = when {
                    screenLong >= 3600 -> ResolutionCeiling.UHD_2160P
                    screenLong >= 2400 -> ResolutionCeiling.QHD_1440P
                    else -> ResolutionCeiling.FHD_1080P
                }
                minCeiling(capabilityCeiling, screenTier)
            }
            EnhanceMode.MATCH_SCREEN -> {
                val screenLong = max(activeScreenW, activeScreenH)
                when {
                    screenLong >= 3600 -> ResolutionCeiling.UHD_2160P
                    screenLong >= 2400 -> ResolutionCeiling.QHD_1440P
                    else -> ResolutionCeiling.FHD_1080P
                }
            }
            EnhanceMode.SHARP_1440P -> ResolutionCeiling.QHD_1440P
            EnhanceMode.ULTRA_2160P -> ResolutionCeiling.UHD_2160P
            EnhanceMode.ANIME, EnhanceMode.MOVIE, EnhanceMode.SPORTS, EnhanceMode.SCREEN_RECORDING -> capabilityCeiling
            EnhanceMode.CUSTOM -> customSettings.targetCeiling
        }

        val batteryCeiling = if (batterySaverEnabled) ResolutionCeiling.FHD_1080P else ResolutionCeiling.UHD_2160P
        val effectiveCeiling = minCeiling(desiredCeiling, minCeiling(performanceGuardCeiling, batteryCeiling))

        val (targetLong, targetShort) = if (mode == EnhanceMode.MATCH_SCREEN && !batterySaverEnabled &&
            effectiveCeiling.rank >= desiredCeiling.rank
        ) {
            max(activeScreenW, activeScreenH) to min(activeScreenW, activeScreenH)
        } else {
            effectiveCeiling.maxLongEdge to effectiveCeiling.maxShortEdge
        }

        val (renderW, renderH) = computeRenderSize(
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            targetLongEdge = targetLong,
            targetShortEdge = targetShort,
        )

        val isUpscaled = renderW > sourceWidth || renderH > sourceHeight
        val liveChip = if (sourceWidth > 0 && sourceHeight > 0) {
            CapabilityCalculator.formatHonestUpscaleChip(
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                enhancedWidth = renderW,
                enhancedHeight = renderH,
                screenWidth = activeScreenW,
                screenHeight = activeScreenH,
            )
        } else {
            "Enhance ${mode.shortLabel} → Screen ${activeScreenW}×${activeScreenH}"
        }

        val honestLabel = if (sourceWidth > 0 && sourceHeight > 0) {
            if (isUpscaled) {
                "Upscaled from ${sourceWidth}×${sourceHeight}"
            } else {
                "Sharpened at native ${sourceWidth}×${sourceHeight}"
            }
        } else {
            "Real-time GPU sharpening"
        }

        val screenLong = max(activeScreenW, activeScreenH)
        val screenShort = min(activeScreenW, activeScreenH)
        val renderLong = max(renderW, renderH)
        val renderShort = min(renderW, renderH)
        val limitationNote = if (renderW > 0 && renderLong > screenLong && renderShort > screenShort) {
            "Your screen can't show more than ${activeScreenW}×${activeScreenH}. Connect a 4K TV for the full effect."
        } else {
            null
        }

        val baseShader = presetShaderParams(mode, customSettings, compareEnabled, compareSplitX)
        val combinedShader = baseShader.copy(
            enhanceActive = true,
            contrast = (baseShader.contrast * cinemaPicture.contrast).coerceIn(0.6f, 1.5f),
            saturation = (baseShader.saturation * cinemaPicture.saturation).coerceIn(0.0f, 1.6f),
            brightness = (baseShader.brightness + cinemaPicture.brightness).coerceIn(-0.3f, 0.3f),
            warmth = cinemaPicture.warmth.coerceIn(-1f, 1f),
            gamma = cinemaPicture.gamma.coerceIn(0.7f, 1.4f),
            deinterlace = cinemaPicture.deinterlaceEnabled,
            hdrToneMapStrength = hdrToneMapStrength.coerceIn(0f, 1f),
        )

        return EnhanceRenderPlan(
            requestedMode = mode,
            effectiveCeiling = effectiveCeiling,
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            renderWidth = renderW,
            renderHeight = renderH,
            activeScreenWidth = activeScreenW,
            activeScreenHeight = activeScreenH,
            isUsingExternalDisplay = externalDisplay != null && useExternalDisplayTarget,
            isUpscaled = isUpscaled,
            isActive = true,
            requiresGpuPipeline = true,
            shaderParams = combinedShader,
            liveInfoChip = liveChip,
            honestUpscaleLabel = honestLabel,
            screenLimitationNote = limitationNote,
        )
    }

    private fun minCeiling(a: ResolutionCeiling, b: ResolutionCeiling): ResolutionCeiling {
        return if (a.rank <= b.rank) a else b
    }
}

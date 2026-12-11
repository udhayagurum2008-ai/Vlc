package com.example.domain.capability

import com.example.domain.model.ResolutionBadge
import kotlin.math.max
import kotlin.math.min

enum class GpuTier(val label: String) {
    HIGH("High-performance GPU"),
    MEDIUM("Mid-range GPU"),
    ENTRY("Entry-level GPU"),
    UNKNOWN("Standard mobile GPU"),
}

enum class EnhanceTargetTier(val label: String, val targetWidth: Int, val targetHeight: Int) {
    UHD_4K("2160p (4K)", 3840, 2160),
    QHD_1440P("1440p (2K)", 2560, 1440),
    FHD_1080P("1080p", 1920, 1080),
    NATIVE_ONLY("Match screen", 1280, 720),
}

data class CodecCapability(
    val mimeType: String,
    val displayName: String,
    val isHardwareAccelerated: Boolean,
    val isAvailable: Boolean,
    val decoderName: String,
    val maxWidth: Int,
    val maxHeight: Int,
) {
    val maxResolutionBadge: ResolutionBadge
        get() = CapabilityCalculator.classifyResolution(maxWidth, maxHeight)

    val maxResolutionFormatted: String
        get() = if (maxWidth > 0 && maxHeight > 0) "${maxWidth}×${maxHeight}" else "N/A"
}

data class DisplayCapability(
    val widthPx: Int,
    val heightPx: Int,
    val activeRefreshRateHz: Float,
    val supportedRefreshRatesHz: List<Float>,
    val isHdrSupported: Boolean,
    val hdrTypes: List<String>,
    val isWideColorGamut: Boolean,
) {
    val shortEdge: Int get() = min(widthPx, heightPx)
    val longEdge: Int get() = max(widthPx, heightPx)
    val resolutionText: String get() = "${widthPx}×${heightPx}"
    val badge: ResolutionBadge get() = CapabilityCalculator.classifyResolution(longEdge, shortEdge)
}

data class GpuCapability(
    val renderer: String,
    val vendor: String,
    val glVersion: String,
    val tier: GpuTier,
)

data class DeviceCapabilityReport(
    val display: DisplayCapability,
    val gpu: GpuCapability,
    val codecs: List<CodecCapability>,
    val bestDecodeSummary: String,
    val recommendedEnhanceTarget: EnhanceTargetTier,
    val plainSummary: String,
    val screenResolutionNote: String,
    val inspectedAtMs: Long,
)

object CapabilityCalculator {

    /**
     * Classifies video or display dimensions by standard Cinema/Broadcast resolution tiers.
     * Uses both long and short edge so portrait or ultrawide aspect ratios classify accurately.
     */
    fun classifyResolution(width: Int, height: Int): ResolutionBadge {
        if (width <= 0 || height <= 0) return ResolutionBadge.UNKNOWN
        val longEdge = max(width, height)
        val shortEdge = min(width, height)
        return when {
            longEdge >= 7200 || shortEdge >= 4000 -> ResolutionBadge.UHD_8K
            longEdge >= 3600 || shortEdge >= 2000 -> ResolutionBadge.UHD_4K
            longEdge >= 2400 || shortEdge >= 1350 -> ResolutionBadge.QHD_2K
            longEdge >= 1800 || shortEdge >= 1000 -> ResolutionBadge.FHD
            longEdge >= 1200 || shortEdge >= 680 -> ResolutionBadge.HD
            else -> ResolutionBadge.SD
        }
    }

    fun inferGpuTier(renderer: String, vendor: String): GpuTier {
        val normalized = "$vendor $renderer".lowercase()
        return when {
            normalized.contains("adreno") && (
                normalized.contains("750") ||
                    normalized.contains("740") ||
                    normalized.contains("730") ||
                    normalized.contains("830") ||
                    normalized.contains("660") ||
                    normalized.contains("650")
                ) -> GpuTier.HIGH
            normalized.contains("immortalis") ||
                normalized.contains("xclipse") ||
                normalized.contains("mali-g715") ||
                normalized.contains("mali-g720") ||
                normalized.contains("mali-g710") ||
                normalized.contains("mali-g78") ||
                normalized.contains("apple") -> GpuTier.HIGH
            normalized.contains("adreno") && (
                normalized.contains("64") ||
                    normalized.contains("63") ||
                    normalized.contains("62") ||
                    normalized.contains("71") ||
                    normalized.contains("72")
                ) -> GpuTier.MEDIUM
            normalized.contains("mali-g6") ||
                normalized.contains("mali-g7") ||
                normalized.contains("mali-g57") ||
                normalized.contains("powervr") -> GpuTier.MEDIUM
            normalized.contains("swiftshader") ||
                normalized.contains("llvmpipe") ||
                normalized.contains("emulator") ||
                normalized.contains("mali-g52") ||
                normalized.contains("adreno") -> GpuTier.ENTRY
            renderer.isBlank() -> GpuTier.UNKNOWN
            else -> GpuTier.MEDIUM
        }
    }

    fun computeRecommendedEnhanceTarget(
        display: DisplayCapability,
        gpu: GpuCapability,
        codecs: List<CodecCapability>,
    ): EnhanceTargetTier {
        val has4kHardwareDecode = codecs.any {
            it.isHardwareAccelerated && classifyResolution(it.maxWidth, it.maxHeight).sortRank >= ResolutionBadge.UHD_4K.sortRank
        }
        val displayIs4k = display.badge.sortRank >= ResolutionBadge.UHD_4K.sortRank
        val displayIs2k = display.badge.sortRank >= ResolutionBadge.QHD_2K.sortRank

        return when (gpu.tier) {
            GpuTier.HIGH -> when {
                displayIs4k && has4kHardwareDecode -> EnhanceTargetTier.UHD_4K
                has4kHardwareDecode -> EnhanceTargetTier.QHD_1440P
                else -> EnhanceTargetTier.FHD_1080P
            }
            GpuTier.MEDIUM -> when {
                displayIs2k && has4kHardwareDecode -> EnhanceTargetTier.QHD_1440P
                has4kHardwareDecode -> EnhanceTargetTier.QHD_1440P
                else -> EnhanceTargetTier.FHD_1080P
            }
            GpuTier.ENTRY, GpuTier.UNKNOWN -> EnhanceTargetTier.FHD_1080P
        }
    }

    fun buildReport(
        display: DisplayCapability,
        gpu: GpuCapability,
        codecs: List<CodecCapability>,
        inspectedAtMs: Long = System.currentTimeMillis(),
    ): DeviceCapabilityReport {
        val hevc = codecs.firstOrNull { it.mimeType == "video/hevc" && it.isHardwareAccelerated }
        val av1 = codecs.firstOrNull { it.mimeType == "video/av01" && it.isHardwareAccelerated }
        val h264 = codecs.firstOrNull { it.mimeType == "video/avc" && it.isHardwareAccelerated }
        val bestHwCodec = listOfNotNull(hevc, av1, h264)
            .maxByOrNull { it.maxResolutionBadge.sortRank }
            ?: codecs.filter { it.isHardwareAccelerated }.maxByOrNull { it.maxResolutionBadge.sortRank }

        val bestDecodeLabel = if (bestHwCodec != null && bestHwCodec.maxResolutionBadge != ResolutionBadge.UNKNOWN) {
            "Plays up to ${bestHwCodec.maxResolutionBadge.label} ${bestHwCodec.displayName}"
        } else {
            "Plays video via software decoding"
        }

        val recommendedEnhance = computeRecommendedEnhanceTarget(display, gpu, codecs)
        val enhanceLabel = when (recommendedEnhance) {
            EnhanceTargetTier.UHD_4K -> "Can enhance up to 2160p (4K) smoothly"
            EnhanceTargetTier.QHD_1440P -> "Can enhance up to 1440p smoothly"
            EnhanceTargetTier.FHD_1080P -> "Can enhance up to 1080p smoothly"
            EnhanceTargetTier.NATIVE_ONLY -> "Matches screen resolution cleanly"
        }

        val screenNote = honestDisplayNoteForTarget(
            targetWidth = 3840,
            targetHeight = 2160,
            screenWidth = display.widthPx,
            screenHeight = display.heightPx,
        )

        return DeviceCapabilityReport(
            display = display,
            gpu = gpu,
            codecs = codecs,
            bestDecodeSummary = bestDecodeLabel,
            recommendedEnhanceTarget = recommendedEnhance,
            plainSummary = "$bestDecodeLabel • $enhanceLabel",
            screenResolutionNote = screenNote,
            inspectedAtMs = inspectedAtMs,
        )
    }

    /**
     * Generates an honest screen-limitation note whenever the enhance target exceeds the
     * physical display pixels.
     */
    fun honestDisplayNoteForTarget(
        targetWidth: Int,
        targetHeight: Int,
        screenWidth: Int,
        screenHeight: Int,
    ): String {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return "Display resolution could not be read on this device."
        }
        val screenLong = max(screenWidth, screenHeight)
        val screenShort = min(screenWidth, screenHeight)
        val targetLong = max(targetWidth, targetHeight)
        val targetShort = min(targetWidth, targetHeight)

        return if (screenLong < targetLong && screenShort < targetShort) {
            "Your screen can't show more than ${screenWidth}×${screenHeight}. Use \"Match my screen\" here, or connect a 4K TV for the full effect."
        } else {
            "Your display (${screenWidth}×${screenHeight}) can show the full sharpened output directly."
        }
    }

    /**
     * Honest live chip label: never calls upscaled video "native 4K".
     */
    fun formatHonestUpscaleChip(
        sourceWidth: Int,
        sourceHeight: Int,
        enhancedWidth: Int,
        enhancedHeight: Int,
        screenWidth: Int,
        screenHeight: Int,
    ): String {
        return "Source ${sourceWidth}×${sourceHeight} → Enhanced ${enhancedWidth}×${enhancedHeight} → Screen ${screenWidth}×${screenHeight}"
    }
}

package com.example.data.capability

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.view.Display
import com.example.domain.capability.CapabilityCalculator
import com.example.domain.capability.CodecCapability
import com.example.domain.capability.DeviceCapabilityReport
import com.example.domain.capability.DisplayCapability
import com.example.domain.capability.GpuCapability
import com.example.domain.capability.GpuTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class DeviceCapabilityChecker(
    private val context: Context,
) {
    suspend fun inspectDevice(): DeviceCapabilityReport = withContext(Dispatchers.Default) {
        val displayCap = inspectDisplay()
        val gpuCap = inspectGpu()
        val codecCaps = inspectCodecs()
        CapabilityCalculator.buildReport(
            display = displayCap,
            gpu = gpuCap,
            codecs = codecCaps,
        )
    }

    private fun inspectDisplay(): DisplayCapability {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val dm = context.resources.displayMetrics

        if (display == null) {
            return DisplayCapability(
                widthPx = dm.widthPixels,
                heightPx = dm.heightPixels,
                activeRefreshRateHz = 60f,
                supportedRefreshRatesHz = listOf(60f),
                isHdrSupported = false,
                hdrTypes = emptyList(),
                isWideColorGamut = false,
            )
        }

        val activeMode = display.mode
        val widthPx = activeMode?.physicalWidth?.takeIf { it > 0 } ?: dm.widthPixels
        val heightPx = activeMode?.physicalHeight?.takeIf { it > 0 } ?: dm.heightPixels
        val activeHz = activeMode?.refreshRate ?: display.refreshRate

        val supportedRates = runCatching {
            display.supportedModes
                .map { (it.refreshRate * 10f).roundToInt() / 10f }
                .distinct()
                .sorted()
        }.getOrDefault(listOf(activeHz))

        val hdrTypes: List<String> = runCatching {
            val caps = display.hdrCapabilities
            @Suppress("DEPRECATION")
            val rawTypes = caps?.supportedHdrTypes ?: IntArray(0)
            rawTypes.toList().mapNotNull { type ->
                when (type) {
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                    else -> null
                }
            }.distinct()
        }.getOrDefault(emptyList())

        val isWideGamut = runCatching { display.isWideColorGamut }.getOrDefault(false)

        return DisplayCapability(
            widthPx = widthPx,
            heightPx = heightPx,
            activeRefreshRateHz = activeHz,
            supportedRefreshRatesHz = supportedRates.ifEmpty { listOf(activeHz) },
            isHdrSupported = hdrTypes.isNotEmpty(),
            hdrTypes = hdrTypes,
            isWideColorGamut = isWideGamut,
        )
    }

    private fun inspectCodecs(): List<CodecCapability> {
        val targetCodecs = listOf(
            "video/avc" to "H.264",
            "video/hevc" to "HEVC",
            "video/x-vnd.on2.vp9" to "VP9",
            "video/av01" to "AV1",
            "video/mp4v-es" to "MPEG-4",
        )

        val codecInfos = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.toList()
        }.getOrDefault(emptyList())

        return targetCodecs.map { (mime, displayName) ->
            val matchingDecoders = codecInfos.filter { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
            }

            if (matchingDecoders.isEmpty()) {
                CodecCapability(
                    mimeType = mime,
                    displayName = displayName,
                    isHardwareAccelerated = false,
                    isAvailable = false,
                    decoderName = "Not available",
                    maxWidth = 0,
                    maxHeight = 0,
                )
            } else {
                val bestDecoder = matchingDecoders.sortedWith(
                    compareByDescending<MediaCodecInfo> { isHardwareDecoder(it) }
                        .thenByDescending { info ->
                            val caps = runCatching {
                                info.getCapabilitiesForType(mime).videoCapabilities
                            }.getOrNull()
                            val w = caps?.supportedWidths?.upper ?: 0
                            val h = caps?.supportedHeights?.upper ?: 0
                            w.toLong() * h.toLong()
                        },
                ).first()

                val videoCaps = runCatching {
                    bestDecoder.getCapabilitiesForType(mime).videoCapabilities
                }.getOrNull()

                CodecCapability(
                    mimeType = mime,
                    displayName = displayName,
                    isHardwareAccelerated = isHardwareDecoder(bestDecoder),
                    isAvailable = true,
                    decoderName = bestDecoder.name,
                    maxWidth = videoCaps?.supportedWidths?.upper ?: 0,
                    maxHeight = videoCaps?.supportedHeights?.upper ?: 0,
                )
            }
        }
    }

    private fun isHardwareDecoder(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isHardwareAccelerated
        }
        val name = info.name.lowercase()
        val isSoftware = name.startsWith("omx.google.") ||
            name.startsWith("c2.android.") ||
            name.contains(".sw.") ||
            name.contains("ffmpeg")
        return !isSoftware
    }

    private fun inspectGpu(): GpuCapability {
        return runCatching {
            val eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == null || eglDisplay == EGL14.EGL_NO_DISPLAY) {
                return@runCatching unknownGpu()
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                return@runCatching unknownGpu()
            }
            try {
                val attribList = intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_NONE,
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfigs = IntArray(1)
                if (!EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0) ||
                    numConfigs[0] <= 0 ||
                    configs[0] == null
                ) {
                    return@runCatching unknownGpu()
                }
                val surfaceAttribs = intArrayOf(
                    EGL14.EGL_WIDTH, 1,
                    EGL14.EGL_HEIGHT, 1,
                    EGL14.EGL_NONE,
                )
                val eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, configs[0], surfaceAttribs, 0)
                val contextAttribs = intArrayOf(
                    EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                    EGL14.EGL_NONE,
                )
                val eglContext = EGL14.eglCreateContext(
                    eglDisplay,
                    configs[0],
                    EGL14.EGL_NO_CONTEXT,
                    contextAttribs,
                    0,
                )
                if (eglSurface == null || eglContext == null ||
                    eglSurface == EGL14.EGL_NO_SURFACE || eglContext == EGL14.EGL_NO_CONTEXT
                ) {
                    return@runCatching unknownGpu()
                }
                try {
                    EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                    val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.trim().orEmpty()
                    val vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.trim().orEmpty()
                    val glVersion = GLES20.glGetString(GLES20.GL_VERSION)?.trim().orEmpty()
                    GpuCapability(
                        renderer = renderer.ifBlank { "OpenGL ES GPU" },
                        vendor = vendor.ifBlank { "Unknown vendor" },
                        glVersion = glVersion.ifBlank { "OpenGL ES 2.0+" },
                        tier = CapabilityCalculator.inferGpuTier(renderer, vendor),
                    )
                } finally {
                    EGL14.eglMakeCurrent(
                        eglDisplay,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_CONTEXT,
                    )
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
            } finally {
                EGL14.eglTerminate(eglDisplay)
            }
        }.getOrElse { unknownGpu() }
    }

    private fun unknownGpu(): GpuCapability = GpuCapability(
        renderer = "Hardware GPU (OpenGL ES)",
        vendor = Build.HARDWARE.ifBlank { "Android" },
        glVersion = "OpenGL ES",
        tier = GpuTier.UNKNOWN,
    )
}

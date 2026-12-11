package com.example.player.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import com.example.domain.cinema.AudioHardwareCapabilities
import com.example.domain.cinema.CinemaAudioSettings
import com.example.domain.cinema.CinemaCalculator
import kotlin.math.roundToInt

/**
 * Manages real Android hardware audio effects ([Equalizer] and [LoudnessEnhancer])
 * bound to ExoPlayer's active audio session ID, plus hardware-honest inspection of
 * Spatial Audio and HDMI/AVR passthrough capabilities.
 */
class CinemaAudioController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var boundSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var lastSettings: CinemaAudioSettings = CinemaAudioSettings()

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == boundSessionId) return
        releaseEffects()
        boundSessionId = audioSessionId

        equalizer = runCatching {
            Equalizer(0, audioSessionId).apply { enabled = true }
        }.onFailure {
            Log.w(TAG, "Hardware Equalizer unavailable for session $audioSessionId", it)
        }.getOrNull()

        loudnessEnhancer = runCatching {
            LoudnessEnhancer(audioSessionId).apply { enabled = false }
        }.onFailure {
            Log.w(TAG, "LoudnessEnhancer unavailable for session $audioSessionId", it)
        }.getOrNull()

        applySettings(lastSettings)
    }

    fun applySettings(settings: CinemaAudioSettings) {
        lastSettings = settings
        val effectiveBandsDb = CinemaCalculator.computeEffectiveEqBandsDb(settings)
        val isFlat = effectiveBandsDb.all { kotlin.math.abs(it) < 0.05f }

        equalizer?.let { eq ->
            runCatching {
                val numBands = eq.numberOfBands.toInt().coerceAtLeast(0)
                val range = eq.bandLevelRange
                val minMb = range.getOrNull(0)?.toInt() ?: -1500
                val maxMb = range.getOrNull(1)?.toInt() ?: 1500
                eq.enabled = !isFlat
                if (!isFlat && numBands > 0) {
                    for (band in 0 until numBands) {
                        val mappedIdx = ((band.toFloat() / numBands.toFloat()) * effectiveBandsDb.size)
                            .toInt()
                            .coerceIn(0, effectiveBandsDb.lastIndex)
                        val targetMb = (effectiveBandsDb[mappedIdx] * 100f).roundToInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(band.toShort(), targetMb.toShort())
                    }
                }
            }.onFailure {
                Log.w(TAG, "Failed applying EQ bands", it)
            }
        }

        val gainMb = CinemaCalculator.computeLoudnessGainMb(settings)
        loudnessEnhancer?.let { enhancer ->
            runCatching {
                enhancer.setTargetGain(gainMb)
                enhancer.enabled = gainMb > 0
            }.onFailure {
                Log.w(TAG, "Failed applying LoudnessEnhancer gain", it)
            }
        }
    }

    fun inspectHardwareCapabilities(): AudioHardwareCapabilities {
        val bandFreqs = equalizer?.let { eq ->
            runCatching {
                val count = eq.numberOfBands.toInt().coerceIn(0, 10)
                (0 until count).map { band ->
                    (eq.getCenterFreq(band.toShort()) / 1000).coerceAtLeast(20)
                }
            }.getOrNull()
        }?.takeIf { it.isNotEmpty() } ?: listOf(60, 230, 910, 3600, 14000)

        // Spatial Audio honesty (Android 12L / API 32+)
        var spatialSupported = false
        var spatialActive = false
        var headTracking = false
        var spatialStatus = "Not supported on this device"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            runCatching {
                val spatializer = audioManager.spatializer
                val level = spatializer.immersiveAudioLevel
                spatialSupported = level != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
                spatialActive = spatialSupported && spatializer.isAvailable && spatializer.isEnabled
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    headTracking = spatializer.isHeadTrackerAvailable
                }
                spatialStatus = when {
                    !spatialSupported -> "Not supported on this device"
                    spatialActive && headTracking -> "Supported & Active (with head tracking)"
                    spatialActive -> "Supported & Active"
                    !spatializer.isAvailable -> "Supported (connect compatible headphones)"
                    else -> "Supported (turned off in Android sound settings)"
                }
            }
        }

        // HDMI / AVR Audio Passthrough honesty
        val passthroughCodecs = mutableSetOf<String>()
        var hasExternalAudioOut = false
        runCatching {
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            devices.forEach { dev ->
                val isDigitalOut = dev.type == AudioDeviceInfo.TYPE_HDMI ||
                    dev.type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_HDMI_EARC) ||
                    dev.type == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
                    dev.type == AudioDeviceInfo.TYPE_USB_DEVICE
                if (isDigitalOut) {
                    hasExternalAudioOut = true
                    dev.encodings.forEach { enc ->
                        when (enc) {
                            AudioFormat.ENCODING_AC3 -> passthroughCodecs.add("Dolby Digital (AC-3)")
                            AudioFormat.ENCODING_E_AC3 -> passthroughCodecs.add("Dolby Digital+ (E-AC-3)")
                            AudioFormat.ENCODING_E_AC3_JOC -> passthroughCodecs.add("Dolby Atmos (E-AC-3 JOC)")
                            AudioFormat.ENCODING_DTS -> passthroughCodecs.add("DTS")
                            AudioFormat.ENCODING_DTS_HD -> passthroughCodecs.add("DTS-HD")
                            AudioFormat.ENCODING_DOLBY_TRUEHD -> passthroughCodecs.add("Dolby TrueHD")
                        }
                    }
                }
            }
        }

        val passthroughStatus = when {
            passthroughCodecs.isNotEmpty() -> "Supported via HDMI/AVR: ${passthroughCodecs.joinToString(", ")}"
            hasExternalAudioOut -> "External digital output connected (Stereo PCM only)"
            else -> "No HDMI/AVR passthrough connected — decoding to Stereo PCM"
        }

        return AudioHardwareCapabilities(
            equalizerAvailable = equalizer != null,
            loudnessEnhancerAvailable = loudnessEnhancer != null,
            bandCenterFreqHz = bandFreqs,
            isSpatialAudioSupported = spatialSupported,
            isSpatialAudioActive = spatialActive,
            isHeadTrackingSupported = headTracking,
            spatialAudioStatus = spatialStatus,
            passthroughSupportedCodecs = passthroughCodecs.toList(),
            passthroughStatus = passthroughStatus,
        )
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        loudnessEnhancer = null
        boundSessionId = 0
    }

    companion object {
        private const val TAG = "CinemaAudioController"
    }
}

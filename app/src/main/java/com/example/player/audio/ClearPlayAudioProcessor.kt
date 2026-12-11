package com.example.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Real-time Media3 PCM16 AudioProcessor implementing:
 * - Mono downmix (for single-earbud listening)
 * - Night Mode dynamic soft-limiter (tames sudden loud peaks while keeping dialogue clear)
 * - Bluetooth/speaker audio sync delay ring buffer (0..1000 ms)
 */
@OptIn(UnstableApi::class)
class ClearPlayAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var monoDownmixEnabled: Boolean = false

    @Volatile
    private var nightModeLimiterEnabled: Boolean = false

    @Volatile
    private var audioDelayMs: Long = 0L

    private var delayBuffer: ShortArray = ShortArray(0)
    private var delayWritePos: Int = 0
    private var delayCapacitySamples: Int = 0

    fun updateSettings(
        monoDownmix: Boolean,
        nightModeLimiter: Boolean,
        delayMs: Long,
    ) {
        monoDownmixEnabled = monoDownmix
        nightModeLimiterEnabled = nightModeLimiter
        audioDelayMs = delayMs.coerceIn(0L, 1_000L)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        // Pre-allocate ring buffer capable of up to 1.05s of audio delay for instant lock-free updates
        val maxSamples = ((inputAudioFormat.sampleRate * 1.05f).roundToInt() * inputAudioFormat.channelCount)
            .coerceAtLeast(inputAudioFormat.channelCount * 1024)
        delayBuffer = ShortArray(maxSamples)
        delayCapacitySamples = maxSamples
        delayWritePos = 0
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remainingBytes = inputBuffer.remaining()
        if (remainingBytes <= 0) return

        val mono = monoDownmixEnabled
        val night = nightModeLimiterEnabled
        val delayMs = audioDelayMs
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)

        val outBuffer = replaceOutputBuffer(remainingBytes)

        // Fast-path passthrough when no DSP processing is active
        if (!mono && !night && delayMs <= 0L) {
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }

        val sampleCount = remainingBytes / 2
        val frameCount = sampleCount / channels
        val delaySamples = if (delayMs > 0L && delayCapacitySamples > 0) {
            val frames = ((sampleRate * delayMs) / 1000L).toInt()
            (frames * channels).coerceIn(0, delayCapacitySamples - channels)
        } else {
            0
        }

        val frameTemp = FloatArray(channels)
        for (f in 0 until frameCount) {
            var sum = 0f
            for (c in 0 until channels) {
                val raw = inputBuffer.short / 32768f
                frameTemp[c] = raw
                sum += raw
            }

            if (mono && channels > 1) {
                val avg = sum / channels
                for (c in 0 until channels) {
                    frameTemp[c] = avg
                }
            }

            for (c in 0 until channels) {
                var sample = frameTemp[c]
                if (night) {
                    // Gentle upward dialogue lift + smooth tanh soft-limiter on peaks
                    sample = softLimitNightSample(sample)
                }
                val quantized = (sample * 32767f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

                val outputSample = if (delaySamples > 0 && delayCapacitySamples > 0) {
                    delayBuffer[delayWritePos] = quantized
                    var readPos = delayWritePos - delaySamples
                    if (readPos < 0) readPos += delayCapacitySamples
                    val delayed = delayBuffer[readPos]
                    delayWritePos += 1
                    if (delayWritePos >= delayCapacitySamples) delayWritePos = 0
                    delayed
                } else {
                    quantized
                }
                outBuffer.putShort(outputSample)
            }
        }

        // Copy any trailing odd byte safely
        while (inputBuffer.hasRemaining()) {
            outBuffer.put(inputBuffer.get())
        }
        outBuffer.flip()
    }

    private fun softLimitNightSample(x: Float): Float {
        // Boost quiet whispers slightly while compressing explosions cleanly below 0.72 full scale
        val boosted = x * 1.35f
        val magnitude = abs(boosted)
        return if (magnitude <= 0.45f) {
            boosted
        } else {
            (tanh(boosted.toDouble() * 1.4) * 0.72).toFloat()
        }
    }

    override fun onFlush() {
        if (delayBuffer.isNotEmpty()) {
            delayBuffer.fill(0)
        }
        delayWritePos = 0
    }

    override fun onReset() {
        delayBuffer = ShortArray(0)
        delayCapacitySamples = 0
        delayWritePos = 0
    }
}

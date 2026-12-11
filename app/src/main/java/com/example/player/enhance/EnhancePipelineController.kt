package com.example.player.enhance

import androidx.annotation.OptIn
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.example.domain.enhance.EnhanceRenderPlan
import com.example.domain.enhance.EnhanceShaderParams
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class DecoderTelemetrySnapshot(
    val decoderName: String = "—",
    val isSoftwareDecoder: Boolean = false,
    val isSourceHdr: Boolean = false,
    val videoCodec: String = "—",
    val audioCodec: String = "—",
    val videoBitrateBps: Long = 0L,
    val audioBitrateBps: Long = 0L,
    val videoFps: Float = 0f,
    val totalDroppedFrames: Long = 0L,
)

/**
 * Manages attaching/detaching [ClearPlayEnhanceGlEffect] on Media3 [ExoPlayer],
 * updating live shader uniforms lock-free, and capturing hardware decoder / dropped-frame telemetry.
 */
@OptIn(UnstableApi::class)
class EnhancePipelineController(
    private val exoPlayer: ExoPlayer,
    private val onShaderFallback: (Throwable) -> Unit,
    private val onTelemetryUpdated: (DecoderTelemetrySnapshot) -> Unit,
    private val onAudioSessionIdChanged: (Int) -> Unit = {},
) {
    private val shaderParamsRef = AtomicReference(EnhanceShaderParams(enabled = false))
    private val windowDroppedFrames = AtomicInteger(0)
    private val totalDroppedFrames = AtomicLong(0L)

    @Volatile
    private var telemetry = DecoderTelemetrySnapshot()

    private var appliedActive: Boolean = false
    private var appliedWidth: Int = 0
    private var appliedHeight: Int = 0
    private var shaderFailedForSession: Boolean = false

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            val lower = decoderName.lowercase()
            val isSw = lower.startsWith("c2.android.") ||
                lower.startsWith("omx.google.") ||
                lower.contains(".sw.") ||
                lower.contains("ffmpeg")
            telemetry = telemetry.copy(
                decoderName = decoderName,
                isSoftwareDecoder = isSw,
            )
            onTelemetryUpdated(telemetry)
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            val codec = format.codecs?.takeIf { it.isNotBlank() }
                ?: format.sampleMimeType?.substringAfter('/')?.uppercase()
                ?: "—"
            val bitrate = when {
                format.bitrate > 0 -> format.bitrate.toLong()
                format.averageBitrate > 0 -> format.averageBitrate.toLong()
                format.peakBitrate > 0 -> format.peakBitrate.toLong()
                else -> telemetry.videoBitrateBps
            }
            val fps = if (format.frameRate > 1f) format.frameRate else telemetry.videoFps
            val isHdr = ColorInfo.isTransferHdr(format.colorInfo)
            telemetry = telemetry.copy(
                videoCodec = codec,
                videoBitrateBps = bitrate,
                videoFps = fps,
                isSourceHdr = isHdr,
            )
            onTelemetryUpdated(telemetry)
        }

        override fun onAudioSessionIdChanged(
            eventTime: AnalyticsListener.EventTime,
            audioSessionId: Int,
        ) {
            if (audioSessionId > 0) {
                onAudioSessionIdChanged(audioSessionId)
            }
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            val codec = format.codecs?.takeIf { it.isNotBlank() }
                ?: format.sampleMimeType?.substringAfter('/')?.uppercase()
                ?: "—"
            val bitrate = when {
                format.bitrate > 0 -> format.bitrate.toLong()
                format.averageBitrate > 0 -> format.averageBitrate.toLong()
                else -> telemetry.audioBitrateBps
            }
            telemetry = telemetry.copy(
                audioCodec = codec,
                audioBitrateBps = bitrate,
            )
            onTelemetryUpdated(telemetry)
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long,
        ) {
            if (droppedFrames > 0) {
                windowDroppedFrames.addAndGet(droppedFrames)
                val total = totalDroppedFrames.addAndGet(droppedFrames.toLong())
                telemetry = telemetry.copy(totalDroppedFrames = total)
                onTelemetryUpdated(telemetry)
            }
        }
    }

    init {
        exoPlayer.addAnalyticsListener(analyticsListener)
    }

    fun consumeWindowDroppedFrames(): Int = windowDroppedFrames.getAndSet(0)

    fun resetForNewMedia() {
        windowDroppedFrames.set(0)
        totalDroppedFrames.set(0L)
        shaderFailedForSession = false
        telemetry = DecoderTelemetrySnapshot()
        onTelemetryUpdated(telemetry)
    }

    fun updateLiveUniforms(params: EnhanceShaderParams) {
        shaderParamsRef.set(params)
    }

    /**
     * Synchronizes Media3 video effects with the computed [EnhanceRenderPlan].
     * Only rebuilds the Media3 effect chain when activation state or output texture dimensions change;
     * live slider/compare updates only swap [shaderParamsRef] with zero stutter.
     */
    fun applyRenderPlan(
        plan: EnhanceRenderPlan,
        isAudioOnly: Boolean,
        reprepareIfPlaying: Boolean = true,
    ) {
        shaderParamsRef.set(plan.shaderParams)

        val shouldAttach = plan.requiresGpuPipeline && !isAudioOnly && !shaderFailedForSession
        val targetW = if (shouldAttach) plan.renderWidth.coerceAtLeast(0) else 0
        val targetH = if (shouldAttach) plan.renderHeight.coerceAtLeast(0) else 0

        val pipelineChanged = (shouldAttach != appliedActive) ||
            (shouldAttach && (targetW != appliedWidth || targetH != appliedHeight))

        if (!pipelineChanged) return

        appliedActive = shouldAttach
        appliedWidth = targetW
        appliedHeight = targetH

        val effects = if (shouldAttach) {
            listOf(
                ClearPlayEnhanceGlEffect(
                    targetWidth = targetW,
                    targetHeight = targetH,
                    paramsRef = shaderParamsRef,
                    onShaderError = { err ->
                        shaderFailedForSession = true
                        appliedActive = false
                        onShaderFallback(err)
                    },
                ),
            )
        } else {
            emptyList()
        }

        val state = exoPlayer.playbackState
        val isPrepared = state == Player.STATE_READY || state == Player.STATE_BUFFERING
        if (reprepareIfPlaying && isPrepared) {
            val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val savedIndex = exoPlayer.currentMediaItemIndex.coerceAtLeast(0)
            val wasPlaying = exoPlayer.playWhenReady
            runCatching {
                exoPlayer.stop()
                exoPlayer.setVideoEffects(effects)
                exoPlayer.seekTo(savedIndex, savedPos)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = wasPlaying
            }.onFailure { err ->
                shaderFailedForSession = true
                appliedActive = false
                runCatching {
                    exoPlayer.setVideoEffects(emptyList())
                    exoPlayer.seekTo(savedIndex, savedPos)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = wasPlaying
                }
                onShaderFallback(err)
            }
        } else {
            runCatching {
                exoPlayer.setVideoEffects(effects)
            }.onFailure { err ->
                shaderFailedForSession = true
                appliedActive = false
                runCatching { exoPlayer.setVideoEffects(emptyList()) }
                onShaderFallback(err)
            }
        }
    }

    fun forceDetachEffects() {
        appliedActive = false
        appliedWidth = 0
        appliedHeight = 0
        shaderParamsRef.set(EnhanceShaderParams(enabled = false))
        runCatching { exoPlayer.setVideoEffects(emptyList()) }
    }

    fun getCurrentTelemetry(): DecoderTelemetrySnapshot = telemetry

    fun isShaderActive(): Boolean = appliedActive && !shaderFailedForSession

    fun isShaderFallback(): Boolean = shaderFailedForSession

    fun release() {
        exoPlayer.removeAnalyticsListener(analyticsListener)
    }
}

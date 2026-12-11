package com.example.player.engine

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.example.domain.player.PlaybackQueueItem
import com.example.player.audio.ClearPlayAudioProcessor

/**
 * Shared singleton holder for the Media3 ExoPlayer instance so the Compose Player UI
 * and [com.example.player.service.ClearPlayPlaybackService] share the exact same
 * playback pipeline with zero handoff stutter.
 */
@OptIn(UnstableApi::class)
class ClearPlayPlayerHolder(private val appContext: Context) {

    @Volatile
    private var exoPlayer: ExoPlayer? = null

    @Volatile
    var isBackgroundAudioAllowed: Boolean = false

    val audioProcessor: ClearPlayAudioProcessor = ClearPlayAudioProcessor()

    fun getOrCreatePlayer(): ExoPlayer {
        return exoPlayer ?: synchronized(this) {
            exoPlayer ?: buildExoPlayer().also { exoPlayer = it }
        }
    }

    private fun buildExoPlayer(): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(audioProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(appContext, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
    }

    fun buildMediaItem(item: PlaybackQueueItem): MediaItem {
        val uri = Uri.parse(item.uriString)
        val builder = MediaItem.Builder()
            .setMediaId(item.uriString)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setDisplayTitle(item.title)
                    .build(),
            )

        val inferredMime = inferStreamMimeType(item.uriString, item.mimeType)
        if (inferredMime != null) {
            builder.setMimeType(inferredMime)
        }
        return builder.build()
    }

    private fun inferStreamMimeType(uriString: String, declaredMime: String): String? {
        val lower = uriString.lowercase().substringBefore('?')
        return when {
            lower.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            lower.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            lower.startsWith("rtsp://") -> MimeTypes.APPLICATION_RTSP
            declaredMime.isNotBlank() && declaredMime != "video/*" && declaredMime != "audio/*" -> declaredMime
            else -> null
        }
    }

    fun releasePlayer() {
        synchronized(this) {
            exoPlayer?.release()
            exoPlayer = null
        }
    }
}

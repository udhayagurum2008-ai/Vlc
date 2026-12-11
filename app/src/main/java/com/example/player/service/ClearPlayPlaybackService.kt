package com.example.player.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.ClearPlayApplication
import com.example.MainActivity

/**
 * Foreground Media3 MediaSessionService powering background audio playback,
 * system media notification controls, lock-screen metadata, and headset buttons.
 */
@OptIn(UnstableApi::class)
class ClearPlayPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val holder = (application as ClearPlayApplication).container.playerHolder
        val player = holder.getOrCreatePlayer()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REOPEN_PLAYER, true)
        }
        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val holder = (application as ClearPlayApplication).container.playerHolder
        val player = mediaSession?.player
        val keepAlive = holder.isBackgroundAudioAllowed &&
            player != null &&
            player.playWhenReady &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED

        if (!keepAlive) {
            player?.pause()
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_REOPEN_PLAYER = "clearplay_reopen_player"
    }
}

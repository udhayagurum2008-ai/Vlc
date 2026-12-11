package com.example.domain.watchflow

import com.example.domain.player.PlaybackQueueItem

/**
 * Timestamped scene bookmark stored locally in Room for a video or audio item.
 */
data class MediaBookmark(
    val id: Long,
    val mediaUriString: String,
    val positionMs: Long,
    val label: String,
    val createdAtMs: Long,
)

/**
 * Floating "Up Next" countdown card state shown near the end of an episode or video
 * when another item follows in the playback queue.
 */
data class UpNextCountdownState(
    val isVisible: Boolean = false,
    val nextItem: PlaybackQueueItem? = null,
    val secondsRemaining: Int = 0,
    val totalSeconds: Int = 8,
    val triggeredForIndex: Int = -1,
)

/**
 * Smart "Skip Intro" pill state shown during the opening window of an episode or long video.
 */
data class SkipIntroState(
    val isVisible: Boolean = false,
    val targetPositionMs: Long = 0L,
    val skipSeconds: Int = 85,
)

/**
 * Result of capturing a live video frame screenshot to Pictures/ClearPlay.
 */
data class ScreenshotCaptureResult(
    val success: Boolean,
    val savedUriString: String? = null,
    val displayName: String = "",
    val message: String = "",
)

/**
 * Lightweight input snapshot used by [WatchFlowCalculator.computeWatchStats] so pure JVM tests
 * do not depend on Android or Room classes.
 */
data class WatchRecordSnapshot(
    val uriString: String,
    val lastPositionMs: Long,
    val durationMs: Long,
    val playCount: Int,
    val totalWatchedMs: Long,
    val isFavorite: Boolean,
    val isWatchLater: Boolean,
)

/**
 * 100% local on-device watch summary shown in ClearPlay Settings.
 */
data class WatchStatsSummary(
    val totalVideosStarted: Int = 0,
    val totalCompleted: Int = 0,
    val totalWatchTimeMs: Long = 0L,
    val favoriteCount: Int = 0,
    val watchLaterCount: Int = 0,
    val inProgressCount: Int = 0,
    val bookmarkCount: Int = 0,
)

/**
 * Pure-Kotlin watch-flow calculations (Up Next timing, Skip Intro eligibility, Watch Stats).
 */
object WatchFlowCalculator {

    const val DEFAULT_UP_NEXT_COUNTDOWN_SEC = 8
    const val DEFAULT_SKIP_INTRO_SEC = 85
    private const val MIN_DURATION_FOR_UP_NEXT_MS = 20_000L
    private const val MIN_DURATION_FOR_SKIP_INTRO_MS = 180_000L // 3 minutes

    /**
     * Determines whether the floating Up Next countdown card should be displayed for the
     * current playback position.
     *
     * Triggers inside the final `windowMs` (15 seconds, or 10% for shorter videos >= 20s)
     * when a next item exists, auto-play next is enabled, and the user has not dismissed it
     * for this queue index.
     */
    fun shouldShowUpNext(
        positionMs: Long,
        durationMs: Long,
        hasNextItem: Boolean,
        autoPlayNextEnabled: Boolean,
        dismissedForCurrentIndex: Boolean,
        isLoopOne: Boolean,
    ): Boolean {
        if (!hasNextItem || !autoPlayNextEnabled || dismissedForCurrentIndex || isLoopOne) {
            return false
        }
        if (durationMs < MIN_DURATION_FOR_UP_NEXT_MS || positionMs < 0L) {
            return false
        }
        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        val triggerWindowMs = minOf(15_000L, (durationMs * 0.15f).toLong().coerceAtLeast(8_000L))
        return remainingMs in 1L..triggerWindowMs
    }

    /**
     * Resolves the smart "Skip Intro" pill during the opening window of an episode or movie.
     *
     * Visible between 3 seconds and `skipIntroSeconds` (default 85s) on videos longer than
     * 3 minutes, unless already tapped for the current item.
     */
    fun resolveSkipIntroState(
        positionMs: Long,
        durationMs: Long,
        skipIntroSeconds: Int,
        alreadyDismissedOrUsed: Boolean,
        isAudioOnly: Boolean,
    ): SkipIntroState {
        val cleanSkipSec = skipIntroSeconds.coerceIn(15, 180)
        if (alreadyDismissedOrUsed || isAudioOnly || durationMs < MIN_DURATION_FOR_SKIP_INTRO_MS) {
            return SkipIntroState(isVisible = false, skipSeconds = cleanSkipSec)
        }
        val skipWindowEndMs = (cleanSkipSec * 1_000L).coerceAtMost(durationMs - 15_000L)
        if (positionMs in 3_000L..skipWindowEndMs) {
            val targetMs = (positionMs + cleanSkipSec * 1_000L)
                .coerceAtMost((durationMs - 5_000L).coerceAtLeast(0L))
            return SkipIntroState(
                isVisible = true,
                targetPositionMs = targetMs,
                skipSeconds = cleanSkipSec,
            )
        }
        return SkipIntroState(isVisible = false, skipSeconds = cleanSkipSec)
    }

    /**
     * Computes local watch statistics purely from Room metadata rows and bookmark count.
     */
    fun computeWatchStats(
        records: List<WatchRecordSnapshot>,
        bookmarkCount: Int,
    ): WatchStatsSummary {
        var started = 0
        var completed = 0
        var totalWatchMs = 0L
        var favorites = 0
        var watchLater = 0
        var inProgress = 0

        for (r in records) {
            if (r.isFavorite) favorites++
            if (r.isWatchLater) watchLater++
            if (r.playCount > 0 || r.lastPositionMs > 0L || r.totalWatchedMs > 0L) {
                started++
            }
            val effectiveWatched = if (r.totalWatchedMs > 0L) r.totalWatchedMs else r.lastPositionMs
            totalWatchMs += effectiveWatched.coerceAtLeast(0L)
            if (r.durationMs > 0L) {
                val frac = r.lastPositionMs.toFloat() / r.durationMs.toFloat()
                if (frac >= 0.90f) {
                    completed++
                } else if (frac in 0.02f..0.90f) {
                    inProgress++
                }
            }
        }

        return WatchStatsSummary(
            totalVideosStarted = started,
            totalCompleted = completed,
            totalWatchTimeMs = totalWatchMs,
            favoriteCount = favorites,
            watchLaterCount = watchLater,
            inProgressCount = inProgress,
            bookmarkCount = bookmarkCount.coerceAtLeast(0),
        )
    }
}

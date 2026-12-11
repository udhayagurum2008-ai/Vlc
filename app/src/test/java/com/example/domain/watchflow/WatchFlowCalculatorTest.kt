package com.example.domain.watchflow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchFlowCalculatorTest {

    @Test
    fun `up next triggers in final 15 seconds when next item exists`() {
        val show = WatchFlowCalculator.shouldShowUpNext(
            positionMs = 1_190_000L, // 10s remaining on a 20m episode
            durationMs = 1_200_000L,
            hasNextItem = true,
            autoPlayNextEnabled = true,
            dismissedForCurrentIndex = false,
            isLoopOne = false,
        )
        assertTrue(show)
    }

    @Test
    fun `up next stays hidden early in video or when loop one or dismissed`() {
        assertFalse(
            WatchFlowCalculator.shouldShowUpNext(
                positionMs = 600_000L,
                durationMs = 1_200_000L,
                hasNextItem = true,
                autoPlayNextEnabled = true,
                dismissedForCurrentIndex = false,
                isLoopOne = false,
            ),
        )
        assertFalse(
            WatchFlowCalculator.shouldShowUpNext(
                positionMs = 1_195_000L,
                durationMs = 1_200_000L,
                hasNextItem = true,
                autoPlayNextEnabled = true,
                dismissedForCurrentIndex = false,
                isLoopOne = true,
            ),
        )
        assertFalse(
            WatchFlowCalculator.shouldShowUpNext(
                positionMs = 1_195_000L,
                durationMs = 1_200_000L,
                hasNextItem = true,
                autoPlayNextEnabled = true,
                dismissedForCurrentIndex = true,
                isLoopOne = false,
            ),
        )
    }

    @Test
    fun `skip intro appears in opening window of long videos and jumps accurately`() {
        val state = WatchFlowCalculator.resolveSkipIntroState(
            positionMs = 12_000L,
            durationMs = 1_500_000L, // 25 min episode
            skipIntroSeconds = 85,
            alreadyDismissedOrUsed = false,
            isAudioOnly = false,
        )
        assertTrue(state.isVisible)
        assertEquals(97_000L, state.targetPositionMs)
        assertEquals(85, state.skipSeconds)
    }

    @Test
    fun `skip intro hides for short clips audio only or after opening window`() {
        val shortClip = WatchFlowCalculator.resolveSkipIntroState(
            positionMs = 10_000L,
            durationMs = 60_000L,
            skipIntroSeconds = 85,
            alreadyDismissedOrUsed = false,
            isAudioOnly = false,
        )
        assertFalse(shortClip.isVisible)

        val audioOnly = WatchFlowCalculator.resolveSkipIntroState(
            positionMs = 10_000L,
            durationMs = 600_000L,
            skipIntroSeconds = 85,
            alreadyDismissedOrUsed = false,
            isAudioOnly = true,
        )
        assertFalse(audioOnly.isVisible)

        val pastOpening = WatchFlowCalculator.resolveSkipIntroState(
            positionMs = 120_000L,
            durationMs = 1_500_000L,
            skipIntroSeconds = 85,
            alreadyDismissedOrUsed = false,
            isAudioOnly = false,
        )
        assertFalse(pastOpening.isVisible)
    }

    @Test
    fun `watch stats aggregates completed in progress watch later favorites and watch time`() {
        val stats = WatchFlowCalculator.computeWatchStats(
            records = listOf(
                WatchRecordSnapshot(
                    uriString = "content://v/1",
                    lastPositionMs = 950_000L,
                    durationMs = 1_000_000L,
                    playCount = 2,
                    totalWatchedMs = 1_200_000L,
                    isFavorite = true,
                    isWatchLater = false,
                ),
                WatchRecordSnapshot(
                    uriString = "content://v/2",
                    lastPositionMs = 300_000L,
                    durationMs = 1_000_000L,
                    playCount = 1,
                    totalWatchedMs = 300_000L,
                    isFavorite = false,
                    isWatchLater = true,
                ),
                WatchRecordSnapshot(
                    uriString = "content://v/3",
                    lastPositionMs = 0L,
                    durationMs = 500_000L,
                    playCount = 0,
                    totalWatchedMs = 0L,
                    isFavorite = false,
                    isWatchLater = true,
                ),
            ),
            bookmarkCount = 4,
        )

        assertEquals(2, stats.totalVideosStarted)
        assertEquals(1, stats.totalCompleted)
        assertEquals(1, stats.inProgressCount)
        assertEquals(1, stats.favoriteCount)
        assertEquals(2, stats.watchLaterCount)
        assertEquals(1_500_000L, stats.totalWatchTimeMs)
        assertEquals(4, stats.bookmarkCount)
    }
}

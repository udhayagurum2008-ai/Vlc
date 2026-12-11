package com.example.domain.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStateMachineTest {

    @Test
    fun `clamps playback speed between 0_25x and 4_0x and supports temporary 2x boost`() {
        var state = PlaybackMachineState()
        state = PlaybackStateMachine.setSpeed(state, 0.1f)
        assertEquals(0.25f, state.baseSpeed, 0.001f)

        state = PlaybackStateMachine.setSpeed(state, 5.5f)
        assertEquals(4.0f, state.baseSpeed, 0.001f)

        state = PlaybackStateMachine.setSpeed(state, 1.25f)
        assertEquals(1.25f, state.effectiveSpeed, 0.001f)

        state = PlaybackStateMachine.setBoost2x(state, true)
        assertEquals(2.0f, state.effectiveSpeed, 0.001f)

        state = PlaybackStateMachine.setBoost2x(state, false)
        assertEquals(1.25f, state.effectiveSpeed, 0.001f)
    }

    @Test
    fun `cycles loop mode and resolves queue next and previous wraparound`() {
        val queue = listOf(
            PlaybackQueueItem("uri://1", "One"),
            PlaybackQueueItem("uri://2", "Two"),
            PlaybackQueueItem("uri://3", "Three"),
        )
        var state = PlaybackMachineState(queue = queue, currentIndex = 2, loopMode = LoopMode.OFF)
        assertNull(PlaybackStateMachine.nextIndex(state))
        assertEquals(1, PlaybackStateMachine.previousIndex(state))

        state = PlaybackStateMachine.cycleLoopMode(state)
        assertEquals(LoopMode.ONE, state.loopMode)

        state = PlaybackStateMachine.cycleLoopMode(state)
        assertEquals(LoopMode.ALL, state.loopMode)
        assertEquals(0, PlaybackStateMachine.nextIndex(state))
        assertEquals(2, PlaybackStateMachine.previousIndex(state.copy(currentIndex = 0)))
    }

    @Test
    fun `handles A-B repeat boundaries and jump detection`() {
        var state = PlaybackMachineState()
        state = PlaybackStateMachine.setAbPointA(state, 10_000L)
        assertNull(PlaybackStateMachine.resolveAbRepeatJump(state, 15_000L))

        state = PlaybackStateMachine.setAbPointB(state, 20_000L)
        assertTrue(state.isAbRepeatActive)
        assertNull(PlaybackStateMachine.resolveAbRepeatJump(state, 19_500L))
        assertEquals(10_000L, PlaybackStateMachine.resolveAbRepeatJump(state, 20_000L))
        assertEquals(10_000L, PlaybackStateMachine.resolveAbRepeatJump(state, 20_500L))

        state = PlaybackStateMachine.clearAbRepeat(state)
        assertFalse(state.isAbRepeatActive)
    }

    @Test
    fun `resolves resume position thresholds cleanly`() {
        val duration = 100_000L
        assertEquals(0L, PlaybackStateMachine.resolveResumePosition(1_500L, duration))
        assertEquals(42_000L, PlaybackStateMachine.resolveResumePosition(42_000L, duration))
        assertEquals(0L, PlaybackStateMachine.resolveResumePosition(96_000L, duration))
    }

    @Test
    fun `computes frame step accurately for 24fps and 60fps`() {
        val next24 = PlaybackStateMachine.computeFrameStepPosition(10_000L, 60_000L, 24f, forward = true)
        assertEquals(10_041L, next24)

        val prev60 = PlaybackStateMachine.computeFrameStepPosition(10_000L, 60_000L, 60f, forward = false)
        assertEquals(9_984L, prev60)
    }

    @Test
    fun `ticks sleep timer and pauses when timer reaches zero`() {
        var state = PlaybackMachineState(isPlaying = true)
        state = PlaybackStateMachine.configureSleepTimer(state, SleepTimerOption.MIN_15)
        assertEquals(15 * 60_000L, state.sleepRemainingMs)

        val (after10Min, pause1) = PlaybackStateMachine.tickSleepTimer(state, 10 * 60_000L)
        assertFalse(pause1)
        assertEquals(5 * 60_000L, after10Min.sleepRemainingMs)

        val (afterEnd, pause2) = PlaybackStateMachine.tickSleepTimer(after10Min, 5 * 60_000L)
        assertTrue(pause2)
        assertEquals(SleepTimerOption.OFF, afterEnd.sleepTimerOption)
        assertFalse(afterEnd.isPlaying)
    }

    @Test
    fun `validates supported network stream schemes`() {
        assertTrue(PlaybackStateMachine.isSupportedStreamUrl("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"))
        assertTrue(PlaybackStateMachine.isSupportedStreamUrl("http://192.168.1.5:8080/live.mpd"))
        assertTrue(PlaybackStateMachine.isSupportedStreamUrl("rtsp://192.168.1.10:554/stream"))
        assertFalse(PlaybackStateMachine.isSupportedStreamUrl("ftp://example.com/movie.mkv"))
        assertFalse(PlaybackStateMachine.isSupportedStreamUrl("not a url"))
    }
}

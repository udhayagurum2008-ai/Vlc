package com.example.domain.player

/**
 * Pure-Kotlin playback state machine governing queue navigation, speed clamping,
 * A-B repeat looping, resume thresholds, frame stepping, sleep timers, and URL validation.
 */
data class PlaybackMachineState(
    val queue: List<PlaybackQueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val baseSpeed: Float = 1.0f,
    val isBoosted2x: Boolean = false,
    val loopMode: LoopMode = LoopMode.OFF,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val customAspectRatio: Float = 16f / 9f,
    val rotationLockMode: RotationLockMode = RotationLockMode.AUTO,
    val abRepeatStartMs: Long? = null,
    val abRepeatEndMs: Long? = null,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingMs: Long = 0L,
    val isLocked: Boolean = false,
    val backgroundAudioEnabled: Boolean = false,
) {
    val currentItem: PlaybackQueueItem?
        get() = queue.getOrNull(currentIndex)

    val effectiveSpeed: Float
        get() = if (isBoosted2x) 2.0f else baseSpeed

    val hasNext: Boolean
        get() = queue.isNotEmpty() && (currentIndex < queue.lastIndex || loopMode == LoopMode.ALL)

    val hasPrevious: Boolean
        get() = queue.isNotEmpty() && (currentIndex > 0 || loopMode == LoopMode.ALL)

    val isAbRepeatActive: Boolean
        get() = abRepeatStartMs != null && abRepeatEndMs != null && abRepeatEndMs > abRepeatStartMs
}

object PlaybackStateMachine {

    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 4.0f
    const val RESUME_MIN_POSITION_MS = 2_000L
    const val RESUME_MAX_FRACTION = 0.95f

    fun clampSpeed(speed: Float): Float = speed.coerceIn(MIN_SPEED, MAX_SPEED)

    fun setSpeed(state: PlaybackMachineState, speed: Float): PlaybackMachineState =
        state.copy(baseSpeed = clampSpeed(speed))

    fun setBoost2x(state: PlaybackMachineState, boosted: Boolean): PlaybackMachineState =
        state.copy(isBoosted2x = boosted)

    fun cycleLoopMode(state: PlaybackMachineState): PlaybackMachineState {
        val next = when (state.loopMode) {
            LoopMode.OFF -> LoopMode.ONE
            LoopMode.ONE -> LoopMode.ALL
            LoopMode.ALL -> LoopMode.OFF
        }
        return state.copy(loopMode = next)
    }

    fun setAbPointA(state: PlaybackMachineState, posMs: Long): PlaybackMachineState {
        val clamped = posMs.coerceAtLeast(0L)
        val end = state.abRepeatEndMs?.takeIf { it > clamped }
        return state.copy(abRepeatStartMs = clamped, abRepeatEndMs = end)
    }

    fun setAbPointB(state: PlaybackMachineState, posMs: Long): PlaybackMachineState {
        val start = state.abRepeatStartMs ?: 0L
        val clamped = posMs.coerceAtLeast(start + 500L)
        return state.copy(abRepeatStartMs = start, abRepeatEndMs = clamped)
    }

    fun clearAbRepeat(state: PlaybackMachineState): PlaybackMachineState =
        state.copy(abRepeatStartMs = null, abRepeatEndMs = null)

    /**
     * Returns the A-point timestamp to seek back to if playback crossed the B-point,
     * or null if playback should continue normally.
     */
    fun resolveAbRepeatJump(state: PlaybackMachineState, currentPosMs: Long): Long? {
        val start = state.abRepeatStartMs ?: return null
        val end = state.abRepeatEndMs ?: return null
        if (end <= start) return null
        return if (currentPosMs >= end) start else null
    }

    fun nextIndex(state: PlaybackMachineState): Int? {
        if (state.queue.isEmpty()) return null
        return when {
            state.currentIndex < state.queue.lastIndex -> state.currentIndex + 1
            state.loopMode == LoopMode.ALL -> 0
            else -> null
        }
    }

    fun previousIndex(state: PlaybackMachineState): Int? {
        if (state.queue.isEmpty()) return null
        return when {
            state.currentIndex > 0 -> state.currentIndex - 1
            state.loopMode == LoopMode.ALL -> state.queue.lastIndex
            else -> null
        }
    }

    /**
     * Determines whether a saved position should be resumed automatically.
     * Avoids resuming inside the first 2 seconds or final 5% (already finished).
     */
    fun resolveResumePosition(savedPosMs: Long, durationMs: Long): Long {
        if (savedPosMs < RESUME_MIN_POSITION_MS) return 0L
        if (durationMs <= 0L) return savedPosMs
        val fraction = savedPosMs.toFloat() / durationMs.toFloat()
        return if (fraction >= RESUME_MAX_FRACTION) 0L else savedPosMs
    }

    /**
     * Computes a precise single-frame seek target based on source frame rate (defaults to 24 fps).
     */
    fun computeFrameStepPosition(
        currentPosMs: Long,
        durationMs: Long,
        fps: Float,
        forward: Boolean,
    ): Long {
        val safeFps = if (fps in 5f..240f) fps else 24f
        val frameMs = (1000f / safeFps).toLong().coerceAtLeast(16L)
        val delta = if (forward) frameMs else -frameMs
        val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        return (currentPosMs + delta).coerceIn(0L, maxPos)
    }

    fun configureSleepTimer(state: PlaybackMachineState, option: SleepTimerOption): PlaybackMachineState {
        val remaining = when (option) {
            SleepTimerOption.OFF -> 0L
            SleepTimerOption.END_OF_VIDEO -> -1L
            else -> option.durationMs ?: 0L
        }
        return state.copy(
            sleepTimerOption = option,
            sleepRemainingMs = remaining,
        )
    }

    /**
     * Advances a timed sleep timer. Returns Pair(updatedState, shouldPauseNow).
     */
    fun tickSleepTimer(state: PlaybackMachineState, elapsedMs: Long): Pair<PlaybackMachineState, Boolean> {
        if (state.sleepTimerOption == SleepTimerOption.OFF || state.sleepTimerOption == SleepTimerOption.END_OF_VIDEO) {
            return state to false
        }
        val nextRemaining = (state.sleepRemainingMs - elapsedMs).coerceAtLeast(0L)
        return if (nextRemaining == 0L) {
            state.copy(
                sleepTimerOption = SleepTimerOption.OFF,
                sleepRemainingMs = 0L,
                isPlaying = false,
            ) to true
        } else {
            state.copy(sleepRemainingMs = nextRemaining) to false
        }
    }

    fun isSupportedStreamUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("rtsp://")
    }

    /**
     * Generates fallback evenly spaced timeline markers when a video has no embedded chapters.
     */
    fun generateFallbackChapters(durationMs: Long): List<ChapterMarker> {
        if (durationMs < 60_000L) return emptyList()
        val count = when {
            durationMs >= 5_400_000L -> 8 // 90m+
            durationMs >= 1_800_000L -> 6 // 30m+
            else -> 4
        }
        val step = durationMs / count
        return (0 until count).map { idx ->
            ChapterMarker(
                title = "Scene ${idx + 1}",
                startTimeMs = idx * step,
            )
        }
    }
}

package com.example.domain.enhance

enum class ThermalLevel(val label: String, val severityRank: Int) {
    NOMINAL("Nominal", 0),
    LIGHT("Warm", 1),
    MODERATE("Hot", 2),
    SEVERE("Overheating", 3),
    CRITICAL("Critical", 4),
}

data class PerformanceTelemetry(
    val droppedFramesInWindow: Int,
    val windowDurationMs: Long = 3_000L,
    val thermalLevel: ThermalLevel = ThermalLevel.NOMINAL,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val batterySaverEnabled: Boolean = false,
)

data class PerformanceGuardState(
    val currentCeiling: ResolutionCeiling = ResolutionCeiling.UHD_2160P,
    val lastStepDownReason: String? = null,
    val consecutiveHealthyWindows: Int = 0,
    val stepDownCount: Int = 0,
)

data class PerformanceGuardDecision(
    val newState: PerformanceGuardState,
    val steppedDown: Boolean,
    val reason: String?,
)

/**
 * Pure-Kotlin Smooth-First Performance Guard.
 *
 * Monitors dropped frames, thermal state, and battery level.
 * If the phone cannot sustain the active enhancement smoothly, automatically steps down
 * the resolution ceiling (2160p -> 1440p -> 1080p -> Off) and reports the reason.
 */
object PerformanceGuard {

    const val DROPPED_FRAMES_THRESHOLD = 6
    const val LOW_BATTERY_THRESHOLD_PERCENT = 15
    const val RECOVERY_WINDOWS_REQUIRED = 6 // 6 healthy 3s windows (~18s) before allowing step-up

    fun evaluate(
        state: PerformanceGuardState,
        telemetry: PerformanceTelemetry,
    ): PerformanceGuardDecision {
        // Battery saver strictly caps ceiling at 1080p (or lower if already stepped down)
        val baselineCeiling = if (telemetry.batterySaverEnabled && state.currentCeiling.rank > ResolutionCeiling.FHD_1080P.rank) {
            ResolutionCeiling.FHD_1080P
        } else {
            state.currentCeiling
        }

        val workingState = state.copy(currentCeiling = baselineCeiling)

        if (workingState.currentCeiling == ResolutionCeiling.OFF) {
            return PerformanceGuardDecision(
                newState = workingState,
                steppedDown = false,
                reason = null,
            )
        }

        // Check step-down triggers in priority order
        val criticalThermal = telemetry.thermalLevel.severityRank >= ThermalLevel.CRITICAL.severityRank
        if (criticalThermal) {
            return PerformanceGuardDecision(
                newState = workingState.copy(
                    currentCeiling = ResolutionCeiling.OFF,
                    lastStepDownReason = "Device temperature critical",
                    consecutiveHealthyWindows = 0,
                    stepDownCount = workingState.stepDownCount + 1,
                ),
                steppedDown = true,
                reason = "Device temperature critical",
            )
        }

        val stepDownReason = when {
            telemetry.droppedFramesInWindow >= DROPPED_FRAMES_THRESHOLD ->
                "Dropped ${telemetry.droppedFramesInWindow} frames"
            telemetry.thermalLevel == ThermalLevel.SEVERE ->
                "Device overheating"
            telemetry.thermalLevel == ThermalLevel.MODERATE && workingState.currentCeiling == ResolutionCeiling.UHD_2160P ->
                "Device getting hot at 4K"
            !telemetry.isCharging && telemetry.batteryPercent in 1..LOW_BATTERY_THRESHOLD_PERCENT &&
                workingState.currentCeiling.rank > ResolutionCeiling.FHD_1080P.rank ->
                "Low battery (${telemetry.batteryPercent}%)"
            else -> null
        }

        if (stepDownReason != null) {
            val lowered = workingState.currentCeiling.stepDown()
            return PerformanceGuardDecision(
                newState = workingState.copy(
                    currentCeiling = lowered,
                    lastStepDownReason = stepDownReason,
                    consecutiveHealthyWindows = 0,
                    stepDownCount = workingState.stepDownCount + 1,
                ),
                steppedDown = lowered != workingState.currentCeiling,
                reason = stepDownReason,
            )
        }

        // Healthy window: track stability; allow conservative recovery if previously throttled and cool
        val isCoolAndHealthy = telemetry.droppedFramesInWindow == 0 &&
            telemetry.thermalLevel.severityRank <= ThermalLevel.LIGHT.severityRank &&
            (telemetry.isCharging || telemetry.batteryPercent > LOW_BATTERY_THRESHOLD_PERCENT + 5)

        val nextHealthy = if (isCoolAndHealthy) workingState.consecutiveHealthyWindows + 1 else 0
        val maxAllowed = if (telemetry.batterySaverEnabled) ResolutionCeiling.FHD_1080P else ResolutionCeiling.UHD_2160P

        val recoveredCeiling = if (nextHealthy >= RECOVERY_WINDOWS_REQUIRED &&
            workingState.currentCeiling.rank < maxAllowed.rank
        ) {
            stepUp(workingState.currentCeiling, maxAllowed)
        } else {
            workingState.currentCeiling
        }

        return PerformanceGuardDecision(
            newState = workingState.copy(
                currentCeiling = recoveredCeiling,
                consecutiveHealthyWindows = if (recoveredCeiling != workingState.currentCeiling) 0 else nextHealthy,
            ),
            steppedDown = false,
            reason = null,
        )
    }

    private fun stepUp(current: ResolutionCeiling, maxAllowed: ResolutionCeiling): ResolutionCeiling {
        val next = when (current) {
            ResolutionCeiling.OFF -> ResolutionCeiling.FHD_1080P
            ResolutionCeiling.FHD_1080P -> ResolutionCeiling.QHD_1440P
            ResolutionCeiling.QHD_1440P -> ResolutionCeiling.UHD_2160P
            ResolutionCeiling.UHD_2160P -> ResolutionCeiling.UHD_2160P
        }
        return if (next.rank <= maxAllowed.rank) next else maxAllowed
    }
}

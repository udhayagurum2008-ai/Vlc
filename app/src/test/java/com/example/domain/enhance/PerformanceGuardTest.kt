package com.example.domain.enhance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceGuardTest {

    @Test
    fun stepsDownLadderOnRepeatedDroppedFrames() {
        var state = PerformanceGuardState(currentCeiling = ResolutionCeiling.UHD_2160P)
        val dropTelemetry = PerformanceTelemetry(droppedFramesInWindow = 8)

        val step1 = PerformanceGuard.evaluate(state, dropTelemetry)
        assertTrue(step1.steppedDown)
        assertEquals(ResolutionCeiling.QHD_1440P, step1.newState.currentCeiling)
        state = step1.newState

        val step2 = PerformanceGuard.evaluate(state, dropTelemetry)
        assertTrue(step2.steppedDown)
        assertEquals(ResolutionCeiling.FHD_1080P, step2.newState.currentCeiling)
        state = step2.newState

        val step3 = PerformanceGuard.evaluate(state, dropTelemetry)
        assertTrue(step3.steppedDown)
        assertEquals(ResolutionCeiling.OFF, step3.newState.currentCeiling)
        state = step3.newState

        val step4 = PerformanceGuard.evaluate(state, dropTelemetry)
        assertFalse(step4.steppedDown)
        assertEquals(ResolutionCeiling.OFF, step4.newState.currentCeiling)
    }

    @Test
    fun criticalThermalImmediatelyTurnsEnhanceOff() {
        val state = PerformanceGuardState(currentCeiling = ResolutionCeiling.UHD_2160P)
        val decision = PerformanceGuard.evaluate(
            state = state,
            telemetry = PerformanceTelemetry(
                droppedFramesInWindow = 0,
                thermalLevel = ThermalLevel.CRITICAL,
            ),
        )
        assertTrue(decision.steppedDown)
        assertEquals(ResolutionCeiling.OFF, decision.newState.currentCeiling)
        assertNotNull(decision.reason)
    }

    @Test
    fun moderateThermalStepsDownOnlyFrom4K() {
        val at4K = PerformanceGuard.evaluate(
            state = PerformanceGuardState(currentCeiling = ResolutionCeiling.UHD_2160P),
            telemetry = PerformanceTelemetry(
                droppedFramesInWindow = 0,
                thermalLevel = ThermalLevel.MODERATE,
            ),
        )
        assertTrue(at4K.steppedDown)
        assertEquals(ResolutionCeiling.QHD_1440P, at4K.newState.currentCeiling)

        val at1440 = PerformanceGuard.evaluate(
            state = PerformanceGuardState(currentCeiling = ResolutionCeiling.QHD_1440P),
            telemetry = PerformanceTelemetry(
                droppedFramesInWindow = 0,
                thermalLevel = ThermalLevel.MODERATE,
            ),
        )
        assertFalse(at1440.steppedDown)
        assertEquals(ResolutionCeiling.QHD_1440P, at1440.newState.currentCeiling)
    }

    @Test
    fun lowBatteryUnpluggedStepsDownAbove1080pButChargingDoesNot() {
        val unplugged = PerformanceGuard.evaluate(
            state = PerformanceGuardState(currentCeiling = ResolutionCeiling.QHD_1440P),
            telemetry = PerformanceTelemetry(
                droppedFramesInWindow = 0,
                batteryPercent = 12,
                isCharging = false,
            ),
        )
        assertTrue(unplugged.steppedDown)
        assertEquals(ResolutionCeiling.FHD_1080P, unplugged.newState.currentCeiling)

        val charging = PerformanceGuard.evaluate(
            state = PerformanceGuardState(currentCeiling = ResolutionCeiling.QHD_1440P),
            telemetry = PerformanceTelemetry(
                droppedFramesInWindow = 0,
                batteryPercent = 12,
                isCharging = true,
            ),
        )
        assertFalse(charging.steppedDown)
        assertEquals(ResolutionCeiling.QHD_1440P, charging.newState.currentCeiling)
    }

    @Test
    fun batterySaverEnforces1080pCap() {
        val decision = PerformanceGuard.evaluate(
            state = PerformanceGuardState(currentCeiling = ResolutionCeiling.UHD_2160P),
            telemetry = PerformanceTelemetry(
                droppedFramesInWindow = 0,
                batterySaverEnabled = true,
            ),
        )
        assertEquals(ResolutionCeiling.FHD_1080P, decision.newState.currentCeiling)
    }

    @Test
    fun recoversGraduallyAfterSustainedHealthyWindows() {
        var state = PerformanceGuardState(currentCeiling = ResolutionCeiling.FHD_1080P)
        val healthy = PerformanceTelemetry(
            droppedFramesInWindow = 0,
            thermalLevel = ThermalLevel.NOMINAL,
            batteryPercent = 85,
        )
        repeat(PerformanceGuard.RECOVERY_WINDOWS_REQUIRED - 1) {
            state = PerformanceGuard.evaluate(state, healthy).newState
            assertEquals(ResolutionCeiling.FHD_1080P, state.currentCeiling)
        }
        state = PerformanceGuard.evaluate(state, healthy).newState
        assertEquals(ResolutionCeiling.QHD_1440P, state.currentCeiling)
    }
}

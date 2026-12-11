package com.example.player.display

import android.app.Activity
import android.os.Build
import android.view.Display
import com.example.domain.cinema.CinemaCalculator
import com.example.domain.cinema.DisplayModeCandidate
import com.example.domain.cinema.RefreshRateMatchResult

/**
 * Inspects real Android display modes and applies preferredDisplayModeId on the player Activity
 * window when Match Video Refresh Rate is enabled. Restores default mode cleanly on exit.
 */
object DisplayRefreshRateController {

    fun inspectAndApply(
        activity: Activity?,
        videoFps: Float,
        matchEnabled: Boolean,
    ): RefreshRateMatchResult {
        if (activity == null) {
            return RefreshRateMatchResult(
                isSupportedOnDevice = false,
                matchedModeId = null,
                matchedRefreshRateHz = 60f,
                statusText = "Display mode inspection unavailable",
            )
        }

        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { activity.display }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            runCatching { activity.windowManager.defaultDisplay }.getOrNull()
        }

        if (display == null) {
            return RefreshRateMatchResult(
                isSupportedOnDevice = false,
                matchedModeId = null,
                matchedRefreshRateHz = 60f,
                statusText = "Refresh-rate matching not supported on this device",
            )
        }

        val currentMode = display.mode
        val candidates = runCatching {
            display.supportedModes.map { mode ->
                DisplayModeCandidate(
                    modeId = mode.modeId,
                    widthPx = mode.physicalWidth,
                    heightPx = mode.physicalHeight,
                    refreshRateHz = mode.refreshRate,
                )
            }
        }.getOrDefault(emptyList())

        val result = CinemaCalculator.findBestRefreshRateMode(
            videoFps = videoFps,
            currentWidthPx = currentMode?.physicalWidth ?: 0,
            currentHeightPx = currentMode?.physicalHeight ?: 0,
            supportedModes = candidates,
        )

        runCatching {
            val window = activity.window
            val attrs = window.attributes
            val desiredModeId = if (matchEnabled && result.isSupportedOnDevice && result.matchedModeId != null) {
                result.matchedModeId
            } else {
                0 // System default mode
            }
            if (attrs.preferredDisplayModeId != desiredModeId) {
                attrs.preferredDisplayModeId = desiredModeId
                window.attributes = attrs
            }
        }

        return result
    }

    fun restoreDefault(activity: Activity?) {
        if (activity == null) return
        runCatching {
            val window = activity.window
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != 0) {
                attrs.preferredDisplayModeId = 0
                window.attributes = attrs
            }
        }
    }
}

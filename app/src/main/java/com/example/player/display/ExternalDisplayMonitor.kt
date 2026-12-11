package com.example.player.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import com.example.domain.enhance.ExternalDisplayInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors real Android displays via [DisplayManager] to detect USB-C, HDMI, or wireless
 * external TVs/monitors and read their native physical resolution and refresh rate.
 */
class ExternalDisplayMonitor(context: Context) {

    private val displayManager = context.applicationContext
        .getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

    private val _externalDisplay = MutableStateFlow<ExternalDisplayInfo?>(null)
    val externalDisplay: StateFlow<ExternalDisplayInfo?> = _externalDisplay.asStateFlow()

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    init {
        refresh()
        runCatching {
            displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        }
    }

    fun refresh() {
        val external = runCatching {
            displayManager.displays
                .firstOrNull { display ->
                    display.displayId != Display.DEFAULT_DISPLAY &&
                        display.state != Display.STATE_OFF
                }
                ?.let { display ->
                    val mode = display.mode
                    ExternalDisplayInfo(
                        displayId = display.displayId,
                        name = display.name?.takeIf { it.isNotBlank() } ?: "External Display",
                        widthPx = mode.physicalWidth,
                        heightPx = mode.physicalHeight,
                        refreshRateHz = mode.refreshRate,
                    )
                }
        }.getOrNull()
        _externalDisplay.value = external
    }

    fun getPrimaryDisplaySize(): Pair<Int, Int> {
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
        val mode = display?.mode
        return if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
            mode.physicalWidth to mode.physicalHeight
        } else {
            1080 to 2400
        }
    }
}

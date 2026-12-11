package com.example.player.cast

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.provider.Settings
import android.view.Display
import com.example.domain.share.CastRouteStatus

/**
 * Inspects real Android MediaRouter wireless video routes and DisplayManager external displays
 * (HDMI / USB-C / Miracast / Cast) and reports hardware support honestly.
 */
class CastDeviceMonitor(
    private val context: Context,
) {
    fun inspectRoutes(): CastRouteStatus {
        val routes = mutableListOf<String>()
        var activeName = ""
        var connected = false

        runCatching {
            val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
            if (router != null) {
                val count = router.routeCount
                for (i in 0 until count) {
                    val info = router.getRouteAt(i)
                    val isVideoRoute = (info.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO) != 0
                    val name = info.name?.toString().orEmpty()
                    if (isVideoRoute && name.isNotBlank() && !name.equals("Phone", ignoreCase = true)) {
                        routes.add(name)
                        if (info == router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)) {
                            activeName = name
                            connected = true
                        }
                    }
                }
            }
        }

        runCatching {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val external = dm?.displays?.filter { it.displayId != Display.DEFAULT_DISPLAY }.orEmpty()
            external.forEach { d ->
                val label = "${d.name} (${d.mode.physicalWidth}×${d.mode.physicalHeight})"
                if (label !in routes) routes.add(label)
                if (!connected) {
                    connected = true
                    activeName = label
                }
            }
        }

        val note = when {
            connected -> "Connected to $activeName — ClearPlay can match this display's resolution."
            routes.isNotEmpty() -> "${routes.size} external display route(s) available."
            else -> "No wireless TV or HDMI display connected yet. Use System Cast / Wireless Display or stream directly over Wi-Fi to any Smart TV browser."
        }

        return CastRouteStatus(
            isWirelessDisplayConnected = connected,
            activeRouteName = activeName,
            availableRoutes = routes,
            statusNote = note,
        )
    }

    fun openSystemCastSettings(): Boolean {
        val intent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

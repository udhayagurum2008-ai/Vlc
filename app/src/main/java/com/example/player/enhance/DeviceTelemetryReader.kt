package com.example.player.enhance

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.domain.enhance.ThermalLevel

data class DeviceHealthSnapshot(
    val thermalLevel: ThermalLevel,
    val batteryPercent: Int,
    val isCharging: Boolean,
)

/**
 * Reads real Android hardware telemetry: PowerManager thermal status (API 29+)
 * and BatteryManager charge level & charging state.
 */
class DeviceTelemetryReader(context: Context) {

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    fun readSnapshot(): DeviceHealthSnapshot {
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (runCatching { powerManager.currentThermalStatus }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)) {
                PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NOMINAL
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN,
                -> ThermalLevel.CRITICAL
                else -> ThermalLevel.NOMINAL
            }
        } else {
            ThermalLevel.NOMINAL
        }

        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val capacity = runCatching {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }.getOrDefault(-1)

        val percent = if (capacity in 1..100) {
            capacity
        } else {
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else 100
        }

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            batteryManager.isCharging

        return DeviceHealthSnapshot(
            thermalLevel = thermal,
            batteryPercent = percent,
            isCharging = isCharging,
        )
    }
}

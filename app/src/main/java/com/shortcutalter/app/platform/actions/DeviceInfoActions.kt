package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

class DeviceInfoActions(private val context: Context) {

    val batteryLevel = actionHandler(
        ActionDefinition("device.battery_level", "Get Battery Level", ActionCategory.DEVICE, "The battery percentage, 0-100."),
    ) { _, _ ->
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        Value.Number(if (level >= 0 && scale > 0) (level * 100.0 / scale) else -1.0)
    }

    /** [BatteryManager.EXTRA_STATUS] is a separate field on the same sticky broadcast
     * [batteryLevel] already reads — `BATTERY_STATUS_CHARGING` or `BATTERY_STATUS_FULL`
     * both mean a charger is connected (a full battery still left plugged in reports
     * FULL, not CHARGING, but is just as much "on charge" from the user's point of view). */
    val isCharging = actionHandler(
        ActionDefinition("device.is_charging", "Is Charging", ActionCategory.DEVICE, "Whether the device is currently plugged in and charging."),
    ) { _, _ ->
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryStatus = status?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        Value.Bool(batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING || batteryStatus == BatteryManager.BATTERY_STATUS_FULL)
    }

    val all = listOf(batteryLevel, isCharging)
}

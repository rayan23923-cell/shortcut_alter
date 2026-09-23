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

    val all = listOf(batteryLevel)
}

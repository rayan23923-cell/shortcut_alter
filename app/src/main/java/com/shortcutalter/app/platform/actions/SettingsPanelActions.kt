package com.shortcutalter.app.platform.actions

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/**
 * Opens the system's quick Wi-Fi settings panel (`Settings.Panel.ACTION_WIFI`, API 29+)
 * — no permission, since it's just an intent to a system screen. Bluetooth is
 * deliberately not included here: toggling it programmatically needs
 * `BLUETOOTH_CONNECT` on API 31+ (a runtime permission the original roadmap entry
 * didn't account for), which is its own small PR, not bundled into this "no
 * permission" one.
 */
class SettingsPanelActions(private val context: Context) {

    val openWifiPanel = actionHandler(
        ActionDefinition("device.wifi_panel", "Wi-Fi Panel", ActionCategory.DEVICE, "Opens the quick Wi-Fi settings panel."),
    ) { _, ctx ->
        val intent = Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            throw ShortcutException("This device doesn't support the Wi-Fi settings panel")
        }
        context.startActivity(intent)
        ctx.lastResult
    }

    val all = listOf(openWifiPanel)
}

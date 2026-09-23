package com.shortcutalter.app.platform.actions

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition

/**
 * Opens a system panel/prompt for a radio the user might want on. Wi-Fi needs no
 * permission at all (just an intent to a system screen); Bluetooth is the deferred
 * Phase 1 item finally done — see [openBluetoothPanel]'s own doc comment for why it,
 * unlike Wi-Fi, needs a permission on newer Android versions.
 */
class SettingsPanelActions(private val context: Context, private val permissions: PermissionGate) {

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

    /**
     * Prompts the user to turn Bluetooth on (`BluetoothAdapter.ACTION_REQUEST_ENABLE`)
     * — the "Bluetooth panel/toggle" item deferred from Phase 1 (see docs/ROADMAP.md's
     * note): starting this exact intent throws a `SecurityException` on Android 12
     * (API 31)+ without `BLUETOOTH_CONNECT` (a real, verified platform requirement,
     * not the original roadmap table's wrong no-permission guess), so it's requested
     * only on API 31+ — older versions never needed a permission for this intent.
     */
    val openBluetoothPanel = actionHandler(
        ActionDefinition("device.bluetooth_panel", "Bluetooth Panel", ActionCategory.DEVICE, "Prompts to turn Bluetooth on."),
    ) { _, ctx ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.ensure("device.bluetooth_panel")
        }
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            throw ShortcutException("This device doesn't support Bluetooth")
        }
        context.startActivity(intent)
        ctx.lastResult
    }

    val all = listOf(openWifiPanel, openBluetoothPanel)
}

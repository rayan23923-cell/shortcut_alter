package com.shortcutalter.app.platform.actions

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.trigger.PowerMenuAccessibilityService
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

    /**
     * Mobile data has no toggle API for a normal app (needs `MODIFY_PHONE_STATE`, a
     * system-only permission, since Android 5) — same story as [openWifiPanel]/airplane
     * mode below. `Settings.Panel.ACTION_INTERNET_CONNECTIVITY` (API 29+) is the closest
     * real equivalent: a floating panel with both the mobile-data and Wi-Fi toggles,
     * matching this class's own "open a system panel, let the user flip it" pattern.
     * Falls back to the full Data Usage settings screen on older Android.
     */
    val openInternetPanel = actionHandler(
        ActionDefinition("device.internet_panel", "Internet Panel", ActionCategory.DEVICE, "Opens the quick mobile data / Wi-Fi settings panel."),
    ) { _, ctx ->
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_DATA_USAGE_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            throw ShortcutException("This device doesn't support the internet settings panel")
        }
        context.startActivity(intent)
        ctx.lastResult
    }

    /**
     * No floating panel exists for airplane mode (unlike Wi-Fi/internet above) — this
     * opens the full Airplane Mode settings screen instead. Toggling it directly needs
     * the same system-only permission class as mobile data (blocked for normal apps
     * since Android 4.2), so this is the closest a third-party app can get: one tap
     * away instead of digging through Settings manually.
     */
    val openAirplaneModeSettings = actionHandler(
        ActionDefinition("device.airplane_mode_settings", "Airplane Mode Settings", ActionCategory.DEVICE, "Opens the Airplane Mode settings screen."),
    ) { _, ctx ->
        val intent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            throw ShortcutException("This device doesn't support the Airplane Mode settings screen")
        }
        context.startActivity(intent)
        ctx.lastResult
    }

    /**
     * Opens the power menu (Restart/Power off) via
     * [com.shortcutalter.app.trigger.PowerMenuAccessibilityService] — the closest a
     * third-party app can get to a "restart the device" action, since actually rebooting
     * needs a system-only permission no app from the store can hold. Works the same way
     * on every device/OEM skin, unlike trying to auto-tap the menu's own Restart button
     * (label/layout differ per manufacturer) — the user taps it themselves.
     */
    val openPowerMenu = actionHandler(
        ActionDefinition("device.power_menu", "Power Menu", ActionCategory.DEVICE, "Opens the power menu (Restart / Power off)."),
    ) { _, ctx ->
        if (!PowerMenuAccessibilityService.isEnabled()) {
            throw ShortcutException(
                "Opening the power menu needs the \"Shortcut Alter Power Menu\" accessibility " +
                    "service turned on — turn it on in Settings > Accessibility, then run this again.",
            )
        }
        if (!PowerMenuAccessibilityService.openPowerMenu()) {
            throw ShortcutException("Couldn't open the power menu")
        }
        ctx.lastResult
    }

    val all = listOf(openWifiPanel, openBluetoothPanel, openInternetPanel, openAirplaneModeSettings, openPowerMenu)
}

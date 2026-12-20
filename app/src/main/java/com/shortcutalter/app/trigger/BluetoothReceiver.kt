package com.shortcutalter.app.trigger

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Runs the shortcut assigned (see [BluetoothEventStore]) when *any* Bluetooth device
 * connects or disconnects — headlessly, same as every other trigger. Manifest-
 * registered like [ChargerReceiver]: `ACTION_ACL_CONNECTED`/`ACTION_ACL_DISCONNECTED`
 * are both on Android 8+'s implicit-broadcast exemption list (unlike
 * `WifiTriggerReceiver`'s broadcast), so this fires even from a killed process.
 *
 * Deliberately never touches [BluetoothDevice.EXTRA_DEVICE]'s name/address — doing
 * that needs the `BLUETOOTH_CONNECT` runtime permission on API 31+, and this trigger
 * only needs to know *that* a device connected, not *which* one, so declaring that
 * permission here would be exactly the "just in case" permission creep
 * docs/PERMISSIONS.md's model exists to prevent.
 */
class BluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = BluetoothEventStore(context)
        val shortcutId = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> store.connectedShortcutId()
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> store.disconnectedShortcutId()
            else -> null
        } ?: return

        val pendingResult = goAsync()
        val container = (context.applicationContext as ShortcutAlterApp).container
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val shortcut = container.repository.get(shortcutId)
                if (shortcut != null && shortcut.enabled) {
                    container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

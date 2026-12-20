package com.shortcutalter.app.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Runs the shortcut assigned (see [AirplaneModeTriggerStore]) when airplane mode
 * turns on or off. Registered *dynamically* in `ShortcutAlterApp.onCreate`, same as
 * [WifiTriggerReceiver]: `Intent.ACTION_AIRPLANE_MODE_CHANGED` is not on Android 8+'s
 * implicit-broadcast exemption list (unlike the Bluetooth actions
 * [BluetoothReceiver] listens for), so a manifest-declared receiver would simply
 * never fire — this only runs while the app process is alive.
 *
 * The intent's own `"state"` boolean extra is used when present; some OEM builds
 * have been known to omit it, so [Settings.Global.AIRPLANE_MODE_ON] is the fallback
 * (no permission needed to read it).
 */
class AirplaneModeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_AIRPLANE_MODE_CHANGED) return
        val isOn = if (intent.hasExtra("state")) {
            intent.getBooleanExtra("state", false)
        } else {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }

        val store = AirplaneModeTriggerStore(context)
        val shortcutId = (if (isOn) store.onShortcutId() else store.offShortcutId()) ?: return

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

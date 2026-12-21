package com.shortcutalter.app.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Runs the shortcut assigned (see [WifiTriggerStore]) when connecting to its target
 * SSID. Registered *dynamically* in `ShortcutAlterApp.onCreate` rather than in the
 * manifest: `WifiManager.NETWORK_STATE_CHANGED_ACTION` is one of the implicit
 * broadcasts Android 8+ (API 26, this app's own minSdk) refuses to deliver to a
 * manifest-declared receiver at all — a real platform restriction, not a choice — so
 * this only fires while the app process is alive, unlike the boot/charger triggers.
 *
 * Reading the *current* SSID needs `ACCESS_FINE_LOCATION` on API 27+; that's requested
 * up front when the trigger is set up (`LibraryViewModel.setWifiTrigger`, while an
 * Activity exists to ask). If it was never granted, the read below returns
 * `"<unknown ssid>"` and the trigger just never matches, rather than crashing.
 */
class WifiTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WifiManager.NETWORK_STATE_CHANGED_ACTION) return
        val store = WifiTriggerStore(context)
        val targetSsid = store.ssid() ?: return
        val shortcutId = store.shortcutId() ?: return

        val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
        val currentSsid = wifiManager?.connectionInfo?.ssid?.trim('"')
        if (currentSsid != targetSsid) return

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

package com.shortcutalter.app.trigger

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
 * Runs the one shortcut [QuickRunStore] queued while the screen was locked (see
 * [QuickRunReceiver]), the moment the user actually unlocks — never before. Registered
 * *dynamically* in `ShortcutAlterApp.onCreate`, same as [AirplaneModeReceiver]/
 * [WifiTriggerReceiver]: `Intent.ACTION_USER_PRESENT` is not on Android 8+'s
 * implicit-broadcast exemption list either, so a manifest-declared receiver would simply
 * never fire.
 */
class UnlockPendingRunReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_USER_PRESENT) return
        val store = QuickRunStore(context)
        val shortcutId = store.pendingShortcutId() ?: return
        store.clearPending()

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

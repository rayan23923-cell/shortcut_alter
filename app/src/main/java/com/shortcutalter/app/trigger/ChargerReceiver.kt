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

/** Runs the shortcut assigned (see [ChargerEventStore]) to charger-connected or
 * charger-disconnected, whichever this broadcast is — headlessly, same as every
 * other trigger (see [HeadlessUserInteraction]). */
class ChargerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = ChargerEventStore(context)
        val shortcutId = when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> store.connectedShortcutId()
            Intent.ACTION_POWER_DISCONNECTED -> store.disconnectedShortcutId()
            else -> null
        } ?: return

        val pendingResult = goAsync()
        val container = (context.applicationContext as ShortcutAlterApp).container
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val shortcut = container.repository.get(shortcutId)
                if (shortcut != null) {
                    container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

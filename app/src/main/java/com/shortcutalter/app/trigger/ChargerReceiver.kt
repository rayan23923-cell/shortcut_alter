package com.shortcutalter.app.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Runs the shortcut assigned (see [ChargerEventStore]) to charger-connected or
 * charger-disconnected, whichever this broadcast is — headlessly, same as every
 * other trigger (see [HeadlessUserInteraction]). */
class ChargerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d("ChargerReceiver", "onReceive action=${intent.action}")
        // Glass battery widgets show charging state — refresh them on every plug/unplug,
        // whether or not a shortcut is assigned to this event.
        GlassWidgets.refreshSystem(context)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> com.shortcutalter.app.automation.AutomationEvents.fire(context, com.shortcutalter.core.automation.AutoTrigger.ChargerIn)
            Intent.ACTION_POWER_DISCONNECTED -> com.shortcutalter.app.automation.AutomationEvents.fire(context, com.shortcutalter.core.automation.AutoTrigger.ChargerOut)
        }
        val store = ChargerEventStore(context)
        val shortcutId = when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> store.connectedShortcutId()
            Intent.ACTION_POWER_DISCONNECTED -> store.disconnectedShortcutId()
            else -> null
        } ?: return.also { Log.d("ChargerReceiver", "no shortcut assigned for ${intent.action}") }

        Log.d("ChargerReceiver", "shortcutId=$shortcutId, requesting goAsync")
        val pendingResult = goAsync()
        val container = (context.applicationContext as ShortcutAlterApp).container
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val shortcut = container.repository.get(shortcutId)
                Log.d("ChargerReceiver", "repository.get($shortcutId) = $shortcut")
                if (shortcut != null && shortcut.enabled) {
                    container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
                    Log.d("ChargerReceiver", "run() completed")
                }
            } catch (e: Exception) {
                Log.e("ChargerReceiver", "run() threw", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

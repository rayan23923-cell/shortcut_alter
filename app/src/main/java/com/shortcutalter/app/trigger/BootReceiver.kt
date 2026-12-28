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
 * Fires on `ACTION_BOOT_COMPLETED` for two independent reasons: re-arming every enabled
 * [com.shortcutalter.core.model.TimeTrigger] (`AlarmManager` alarms don't survive a
 * reboot), and running whichever shortcut is assigned (see [BootTriggerStore]) as the
 * user-facing "run this on startup" trigger — unrelated to each other, just sharing the
 * one broadcast both need to react to. Also brings the wake-word listener back after a
 * reboot or an app update (`ACTION_MY_PACKAGE_REPLACED`).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // An update stops the wake-word listener; bring it back (the saved voice is kept).
            com.shortcutalter.app.wake.WakeWordService.ensureRunning(context, fromForeground = false)
            return
        }
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        com.shortcutalter.app.wake.WakeWordService.ensureRunning(context, fromForeground = false)
        val container = (context.applicationContext as ShortcutAlterApp).container

        container.timeTriggerRepository.triggers.value
            .filter { it.enabled }
            .forEach { container.timeTriggerScheduler.schedule(it) }
        com.shortcutalter.app.automation.AutomationScheduler.rescheduleAll(context)

        val shortcutId = BootTriggerStore(context).get() ?: return
        val pendingResult = goAsync()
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

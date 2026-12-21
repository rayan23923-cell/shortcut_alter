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
 * Fires once for a due [com.shortcutalter.core.model.TimeTrigger], runs its shortcut
 * headlessly (see [HeadlessUserInteraction]), and reschedules itself for the next day —
 * see [TimeTriggerScheduler]'s doc comment for why the alarm doesn't repeat on its own.
 * `goAsync()` extends the receiver's normally-synchronous lifetime long enough for the
 * run and reschedule to finish (a background run is expected to be quick; a shortcut
 * that legitimately needs longer than that is a WorkManager job, not an alarm receiver —
 * out of scope for this first cut).
 */
class TimeTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val shortcutId = intent.getStringExtra(TimeTriggerScheduler.EXTRA_SHORTCUT_ID) ?: return
        val pendingResult = goAsync()
        val container = (context.applicationContext as ShortcutAlterApp).container

        CoroutineScope(Dispatchers.Default).launch {
            try {
                val trigger = container.timeTriggerRepository.forShortcut(shortcutId)
                val shortcut = container.repository.get(shortcutId)
                if (trigger != null && shortcut != null && shortcut.enabled) {
                    container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
                    if (trigger.enabled) container.timeTriggerScheduler.schedule(trigger)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

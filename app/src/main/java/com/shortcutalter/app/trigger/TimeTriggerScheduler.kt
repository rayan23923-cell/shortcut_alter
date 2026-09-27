package com.shortcutalter.app.trigger

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.shortcutalter.core.model.TimeTrigger
import java.util.Calendar

/**
 * Schedules a [TimeTrigger]'s next daily fire via `AlarmManager.setAndAllowWhileIdle` —
 * deliberately inexact rather than `setExactAndAllowWhileIdle`, so this needs no
 * `SCHEDULE_EXACT_ALARM` permission on any API level. Same "skip a special-permission
 * flow for one feature" tradeoff as `LocationActions` choosing last-known location over
 * a fresh GPS fix: a shortcut firing within a few minutes of the set time, rather than
 * to the second, is an acceptable cost for not needing another permission dance.
 * [TimeTriggerReceiver] reschedules the next day's fire itself each time one fires,
 * since an inexact alarm doesn't repeat on its own.
 */
class TimeTriggerScheduler(private val context: Context) {
    private val alarmManager get() = context.getSystemService(AlarmManager::class.java)

    fun schedule(trigger: TimeTrigger) {
        if (!trigger.enabled) {
            cancel(trigger)
            return
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextFireTime(trigger), pendingIntentFor(trigger))
    }

    fun cancel(trigger: TimeTrigger) {
        alarmManager.cancel(pendingIntentFor(trigger))
    }

    private fun nextFireTime(trigger: TimeTrigger): Long {
        val now = Calendar.getInstance()
        val fire = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, trigger.hour)
            set(Calendar.MINUTE, trigger.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (fire.timeInMillis <= now.timeInMillis) fire.add(Calendar.DAY_OF_MONTH, 1)
        return fire.timeInMillis
    }

    private fun pendingIntentFor(trigger: TimeTrigger): PendingIntent {
        val intent = Intent(context, TimeTriggerReceiver::class.java)
            .putExtra(EXTRA_SHORTCUT_ID, trigger.shortcutId)
        return PendingIntent.getBroadcast(
            context, trigger.shortcutId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val EXTRA_SHORTCUT_ID = "shortcut_id"
    }
}

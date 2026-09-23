package com.shortcutalter.app.trigger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shortcutalter.app.ShortcutAlterApp

/** Re-arms every enabled TimeTrigger after a reboot — AlarmManager alarms don't survive one. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val container = (context.applicationContext as ShortcutAlterApp).container
        container.timeTriggerRepository.triggers.value
            .filter { it.enabled }
            .forEach { container.timeTriggerScheduler.schedule(it) }
    }
}

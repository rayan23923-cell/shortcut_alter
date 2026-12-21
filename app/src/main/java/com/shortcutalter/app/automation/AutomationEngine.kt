package com.shortcutalter.app.automation

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.automation.RingerMode
import com.shortcutalter.core.automation.matches
import com.shortcutalter.core.engine.Value

/** Runs the enabled rules that match an event. The same event can reach us twice (a
 * manifest receiver and a live listener both hear the charger), so repeats within a few
 * seconds are dropped. */
object AutomationEngine {
    private const val TAG = "Automation"
    private const val DEBOUNCE_MS = 4_000L
    private val lastFired = HashMap<String, Long>()

    suspend fun dispatch(context: Context, event: AutoTrigger) {
        val key = event.toString()
        val now = SystemClock.elapsedRealtime()
        synchronized(lastFired) {
            val last = lastFired[key]
            if (last != null && now - last < DEBOUNCE_MS) return
            lastFired[key] = now
        }
        val rules = AutomationStore.get(context).rules.value.filter { it.enabled && it.trigger.matches(event) }
        Log.d(TAG, "event=$event rules=${rules.size}")
        rules.forEach { rule ->
            runCatching { AutomationActions.perform(context, rule) }
                .onFailure { Log.w(TAG, "rule ${rule.id} failed", it) }
        }
    }
}

object AutomationActions {
    private const val CHANNEL = "automations"

    suspend fun perform(context: Context, rule: AutomationRule) {
        when (val action = rule.action) {
            AutoAction.ResumeMusic -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY)
            AutoAction.PauseMusic -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
            is AutoAction.OpenApp -> openApp(context, action, rule)
            is AutoAction.Ringer -> ringer(context, action, rule)
            is AutoAction.Remind -> notify(
                context, rule.id.hashCode(),
                action.text.ifBlank { context.getString(R.string.auto_remind_default) },
                AutomationText.trigger(context, rule.trigger),
                null,
            )
            is AutoAction.RunShortcut -> {
                val container = (context.applicationContext as ShortcutAlterApp).container
                container.repository.get(action.shortcutId)?.takeIf { it.enabled }?.let {
                    container.runner.run(it, HeadlessUserInteraction(context), Value.Empty)
                }
            }
        }
    }

    private fun mediaKey(context: Context, code: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun openApp(context: Context, action: AutoAction.OpenApp, rule: AutomationRule) {
        val launch = context.packageManager.getLaunchIntentForPackage(action.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
        // Android only lets an app open another app from the background when it may draw
        // over other apps; otherwise the rule leaves a one-tap notification instead.
        if (Settings.canDrawOverlays(context)) {
            runCatching { context.startActivity(launch) }.onSuccess { return }
        }
        val pending = PendingIntent.getActivity(context, rule.id.hashCode(), launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notify(context, rule.id.hashCode(), context.getString(R.string.auto_notify_open, action.label), AutomationText.trigger(context, rule.trigger), pending)
    }

    private fun ringer(context: Context, action: AutoAction.Ringer, rule: AutomationRule) {
        val audio = context.getSystemService(AudioManager::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)
        val target = when (action.mode) {
            RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
            RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.NORMAL -> AudioManager.RINGER_MODE_NORMAL
        }
        val previous = audio.ringerMode
        if (previous == target) return
        val ok = runCatching { audio.ringerMode = target }.isSuccess && audio.ringerMode == target
        if (!ok) {
            if (!nm.isNotificationPolicyAccessGranted) {
                val settings = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val pending = PendingIntent.getActivity(context, 9421, settings, PendingIntent.FLAG_IMMUTABLE)
                notify(context, rule.id.hashCode(), context.getString(R.string.auto_needs_dnd), AutomationText.trigger(context, rule.trigger), pending)
            }
            return
        }
        action.restoreAfterMinutes?.takeIf { it > 0 }?.let { AutomationScheduler.scheduleRingerRestore(context, it, previous) }
    }

    fun restoreRinger(context: Context, mode: Int) {
        if (mode !in listOf(AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_NORMAL)) return
        runCatching { context.getSystemService(AudioManager::class.java).ringerMode = mode }
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notify(context: Context, id: Int, title: String, text: String, tap: PendingIntent?) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.auto_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .apply { if (tap != null) setContentIntent(tap) }
            .build()
        nm.notify(CHANNEL.hashCode() xor id, notification)
    }
}

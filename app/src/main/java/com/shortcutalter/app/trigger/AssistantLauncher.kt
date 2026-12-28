package com.shortcutalter.app.trigger

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.VoiceRunActivity

/**
 * Opens Wamid's voice assistant ([VoiceRunActivity]) from somewhere that isn't on screen:
 * a shake, a headset button, a Quick Settings tile. Android only lets a background app
 * open a screen when it may draw over other apps (the floating button's permission); without
 * it, a heads-up notification appears instead and one tap opens the assistant.
 */
object AssistantLauncher {
    enum class Source { SHAKE, HEADSET, TILE, LOCK_ICON, POWER_MENU, GEMINI }

    private const val CHANNEL_ID = "assistant_prompt"
    private const val NOTIFICATION_ID = 4833

    fun intent(context: Context, source: Source): Intent =
        Intent(context, VoiceRunActivity::class.java)
            .putExtra(VoiceRunActivity.EXTRA_SOURCE, source.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun open(context: Context, source: Source) {
        val app = context.applicationContext
        if (Settings.canDrawOverlays(app)) {
            val started = runCatching { app.startActivity(intent(app, source)) }.isSuccess
            if (started) return
        }
        prompt(app, source)
    }

    private fun prompt(context: Context, source: Source) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.assistant_prompt_channel), NotificationManager.IMPORTANCE_HIGH)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val tap = PendingIntent.getActivity(
            context, 4833, intent(context, source),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.assistant_prompt_title))
            .setContentText(context.getString(R.string.assistant_prompt_text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setTimeoutAfter(15_000)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }
}

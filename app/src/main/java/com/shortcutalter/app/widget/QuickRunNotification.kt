package com.shortcutalter.app.widget

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.shortcutalter.app.R
import com.shortcutalter.app.trigger.QuickRunReceiver

/**
 * The always-on "run a shortcut from here" notification (opt-in via the library's app-bar
 * mic toggle — see `LibraryViewModel.quickRunEnabled`). Two ways in, same destination:
 * - Type: a [RemoteInput] action, so replying works straight from the lock screen the
 *   same way a chat app's quick-reply does — no unlocking needed just to *submit* a name.
 * - Say: a normal action that opens [VoiceRunActivity]; Android itself requires an
 *   unlock before an Activity can show over a locked screen, so voice never bypasses that.
 * Either way [QuickRunReceiver] decides whether the match actually runs now or waits for
 * [com.shortcutalter.app.trigger.UnlockPendingRunReceiver] — never sight-unseen on a
 * locked screen. [post] both creates and updates the one notification, since a RemoteInput
 * reply has no other visible result to show the outcome in.
 */
object QuickRunNotification {
    const val CHANNEL_ID = "quick_run"
    const val NOTIFICATION_ID = 7301
    const val REMOTE_INPUT_KEY = "quick_run_query"

    fun post(context: Context, status: String? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.quickrun_channel_name), NotificationManager.IMPORTANCE_LOW)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val remoteInput = RemoteInput.Builder(REMOTE_INPUT_KEY).setLabel(context.getString(R.string.quickrun_notif_type_label)).build()
        val replyPendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, QuickRunReceiver::class.java),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val typeAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notification, context.getString(R.string.quickrun_notif_type_action), replyPendingIntent,
        )
            .addRemoteInput(remoteInput)
            .build()

        val voicePendingIntent = PendingIntent.getActivity(
            context, 0, Intent(context, VoiceRunActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val voiceAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notification, context.getString(R.string.quickrun_notif_say_action), voicePendingIntent,
        ).build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.quickrun_notif_title))
            .setContentText(status ?: context.getString(R.string.quickrun_notif_default_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Public on purpose: a shortcut's *name* isn't sensitive, and the whole point
            // is to type/say one from a locked screen — QuickRunReceiver's own
            // isKeyguardLocked check is what actually gates a run while locked, not
            // whether these buttons are reachable.
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(typeAction)
            .addAction(voiceAction)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS revoked after the toggle was turned on — nothing to surface it to here.
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}

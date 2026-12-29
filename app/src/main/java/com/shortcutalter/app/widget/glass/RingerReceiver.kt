package com.shortcutalter.app.widget.glass

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings

/**
 * The ring / vibrate / silent knob. Android treats silent as Do Not Disturb, so without that
 * access the silent stop opens the system page where the user can allow it.
 */
class RingerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val mode = intent.getIntExtra(EXTRA_MODE, AudioManager.RINGER_MODE_NORMAL)
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        runCatching { audio.ringerMode = mode }
        GlassWidgets.refreshKind(context, GlassWidgetKind.TOGGLES)
    }

    companion object {
        private const val EXTRA_MODE = "mode"

        fun current(context: Context): Int =
            context.getSystemService(AudioManager::class.java)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        fun intent(context: Context, mode: Int): PendingIntent {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val allowed = context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true
            if (mode == AudioManager.RINGER_MODE_SILENT && !allowed) {
                val ask = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return PendingIntent.getActivity(context, REQUEST, ask, flags)
            }
            val set = Intent(context, RingerReceiver::class.java).putExtra(EXTRA_MODE, mode).setData(Uri.parse("shortcutalter://ringer/$mode"))
            return PendingIntent.getBroadcast(context, REQUEST + mode, set, flags)
        }

        private const val REQUEST = 7400
    }
}

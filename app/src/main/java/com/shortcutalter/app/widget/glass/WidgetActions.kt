package com.shortcutalter.app.widget.glass

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.shortcutalter.app.widget.glass.mold.SwitchMolds

/**
 * What the buttons on the drawn widgets do. A setting Android lets an app change is changed on
 * the spot; for the rest the button opens the system's own panel or page. Where a permission is
 * missing, the button opens the page that gives it, once, instead of doing nothing.
 */
class WidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            VOLUME_UP, VOLUME_DOWN -> context.getSystemService(AudioManager::class.java)?.adjustStreamVolume(
                AudioManager.STREAM_MUSIC, if (intent.action == VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0,
            )
            LIGHT_UP, LIGHT_DOWN -> runCatching {
                val next = (brightness(context) + if (intent.action == LIGHT_UP) .1f else -.1f).coerceIn(0f, 1f)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (1 + next * next * 254).toInt())
            }
            DND -> runCatching {
                val m = context.getSystemService(NotificationManager::class.java)
                m.setInterruptionFilter(if (m.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
            ROTATE -> runCatching {
                val on = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 0 else 1)
            }
        }
        refresh(context)
    }

    companion object {
        const val VOLUME_UP = "volume_up"
        const val VOLUME_DOWN = "volume_down"
        const val LIGHT_UP = "light_up"
        const val LIGHT_DOWN = "light_down"
        private const val DND = "dnd"
        private const val ROTATE = "rotate"
        private const val REQUEST = 7600
        private val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        /** Redraws everything that shows a setting or a level. */
        fun refresh(context: Context) = listOf(GlassWidgetKind.SWITCH, GlassWidgetKind.LEVEL, GlassWidgetKind.DEVICE, GlassWidgetKind.MEDIA, GlassWidgetKind.TOGGLES)
            .forEach { runCatching { GlassWidgets.refreshKind(context, it) } }

        /** Brightness the way the eye sees it: the system's number grows with the square. */
        fun brightness(context: Context): Float = kotlin.math.sqrt((Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) - 1).coerceIn(0, 254) / 254f)

        fun intent(context: Context, action: String): PendingIntent {
            if ((action == LIGHT_UP || action == LIGHT_DOWN || action == ROTATE) && !Settings.System.canWrite(context)) {
                return page(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            }
            return PendingIntent.getBroadcast(context, REQUEST, Intent(context, WidgetActions::class.java).setAction(action), FLAGS)
        }

        private fun page(context: Context, intent: Intent): PendingIntent = PendingIntent.getActivity(context, REQUEST, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)

        /** Calls, or opens the dialler where calling isn't allowed; or starts a message. */
        fun reach(context: Context, number: String, sms: Boolean, code: Int): PendingIntent {
            val may = ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val intent = if (sms) Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))) else Intent(if (may) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
            return PendingIntent.getActivity(context, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)
        }

        internal fun setting(context: Context, s: SwitchMolds.Setting): PendingIntent {
            val panels = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            return when (s) {
                SwitchMolds.Setting.TORCH -> PendingIntent.getBroadcast(context, REQUEST, Intent(context, TorchToggleReceiver::class.java), FLAGS)
                SwitchMolds.Setting.SOUND, SwitchMolds.Setting.VIBRATE -> {
                    val now = RingerReceiver.current(context); val vibrate = s == SwitchMolds.Setting.VIBRATE
                    RingerReceiver.intent(context, if (vibrate == (now == AudioManager.RINGER_MODE_VIBRATE)) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE)
                }
                SwitchMolds.Setting.DND ->
                    if (context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true) intent(context, DND)
                    else page(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                SwitchMolds.Setting.ROTATE -> intent(context, ROTATE)
                SwitchMolds.Setting.WIFI -> page(context, Intent(if (panels) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS))
                SwitchMolds.Setting.DATA -> page(context, Intent(if (panels) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS))
                SwitchMolds.Setting.BLUETOOTH -> page(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                SwitchMolds.Setting.HOTSPOT -> page(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
                SwitchMolds.Setting.LOCATION -> page(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                SwitchMolds.Setting.AIRPLANE -> page(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                SwitchMolds.Setting.DARK -> page(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))
                SwitchMolds.Setting.ALARM -> page(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
            }
        }
    }
}

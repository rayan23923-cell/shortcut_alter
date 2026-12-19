package com.shortcutalter.app.automation

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AppShortcut
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.RingerMode
import com.shortcutalter.core.prayer.Prayer
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How a rule reads and looks: each half as one short phrase, plus a muted icon tile
 * colour (the same quiet tints as the More tab, never saturated). */
object AutomationText {
    fun trigger(context: Context, t: AutoTrigger): String = when (t) {
        AutoTrigger.HeadphonesIn -> context.getString(R.string.auto_t_headphones_in)
        AutoTrigger.HeadphonesOut -> context.getString(R.string.auto_t_headphones_out)
        AutoTrigger.ChargerIn -> context.getString(R.string.auto_t_charger_in)
        AutoTrigger.ChargerOut -> context.getString(R.string.auto_t_charger_out)
        AutoTrigger.BatteryLow -> context.getString(R.string.auto_t_battery_low)
        is AutoTrigger.PrayerTime -> t.prayer?.let { name ->
            val p = runCatching { Prayer.valueOf(name) }.getOrNull()
            context.getString(R.string.auto_t_prayer_one, p?.let { GlassWidgetRenderer.prayerName(context, it) } ?: name)
        } ?: context.getString(R.string.auto_t_prayer_all)
        is AutoTrigger.TimeOfDay -> context.getString(R.string.auto_t_time, clock(t.hour, t.minute))
    }

    fun action(context: Context, a: AutoAction): String = when (a) {
        AutoAction.ResumeMusic -> context.getString(R.string.auto_a_play)
        AutoAction.PauseMusic -> context.getString(R.string.auto_a_pause)
        is AutoAction.OpenApp -> context.getString(R.string.auto_a_open, a.label)
        is AutoAction.Ringer -> {
            val base = context.getString(
                when (a.mode) {
                    RingerMode.SILENT -> R.string.auto_a_silent
                    RingerMode.VIBRATE -> R.string.auto_a_vibrate
                    RingerMode.NORMAL -> R.string.auto_a_ring
                },
            )
            a.restoreAfterMinutes?.takeIf { it > 0 }?.let { base + " " + context.getString(R.string.auto_a_for, duration(context, it)) } ?: base
        }
        is AutoAction.Remind -> if (a.text.isBlank()) context.getString(R.string.auto_a_remind_blank) else context.getString(R.string.auto_a_remind, a.text)
        is AutoAction.RunShortcut -> context.getString(R.string.auto_a_shortcut, a.name)
    }

    fun duration(context: Context, minutes: Int): String = when {
        minutes % 60 == 0 && minutes >= 60 -> context.resources.getQuantityString(R.plurals.auto_hours, minutes / 60, minutes / 60)
        else -> context.resources.getQuantityString(R.plurals.auto_minutes, minutes, minutes)
    }

    fun clock(hour: Int, minute: Int): String =
        LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

    fun icon(t: AutoTrigger): ImageVector = when (t) {
        AutoTrigger.HeadphonesIn -> Icons.Default.Headphones
        AutoTrigger.HeadphonesOut -> Icons.Default.HeadsetOff
        AutoTrigger.ChargerIn -> Icons.Default.BatteryChargingFull
        AutoTrigger.ChargerOut -> Icons.Default.PowerOff
        AutoTrigger.BatteryLow -> Icons.Default.BatteryAlert
        is AutoTrigger.PrayerTime -> Icons.Default.Mosque
        is AutoTrigger.TimeOfDay -> Icons.Default.AccessTime
    }

    fun icon(a: AutoAction): ImageVector = when (a) {
        AutoAction.ResumeMusic -> Icons.Default.PlayArrow
        AutoAction.PauseMusic -> Icons.Default.Pause
        is AutoAction.OpenApp -> Icons.Default.OpenInNew
        is AutoAction.Ringer -> when (a.mode) {
            RingerMode.SILENT -> Icons.Default.NotificationsOff
            RingerMode.VIBRATE -> Icons.Default.Vibration
            RingerMode.NORMAL -> Icons.Default.VolumeUp
        }
        is AutoAction.Remind -> Icons.Default.NotificationsActive
        is AutoAction.RunShortcut -> Icons.Default.AppShortcut
    }

    fun tint(t: AutoTrigger): Color = when (t) {
        AutoTrigger.HeadphonesIn, AutoTrigger.HeadphonesOut -> Color(0xFF8E7CC3)
        AutoTrigger.ChargerIn, AutoTrigger.ChargerOut -> Color(0xFF6FA287)
        AutoTrigger.BatteryLow -> Color(0xFFC08B5C)
        is AutoTrigger.PrayerTime -> Color(0xFF5E9A8C)
        is AutoTrigger.TimeOfDay -> Color(0xFF6F8FAF)
    }

    fun tint(a: AutoAction): Color = when (a) {
        AutoAction.ResumeMusic, AutoAction.PauseMusic -> Color(0xFFB0707E)
        is AutoAction.OpenApp -> Color(0xFF6F8FAF)
        is AutoAction.Ringer -> Color(0xFF8A8F98)
        is AutoAction.Remind -> Color(0xFFB7A06A)
        is AutoAction.RunShortcut -> Color(0xFF8E7CC3)
    }
}

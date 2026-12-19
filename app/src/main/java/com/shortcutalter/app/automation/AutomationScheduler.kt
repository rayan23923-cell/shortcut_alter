package com.shortcutalter.app.automation

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.PrayerAdjustments
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.prayer.Prayer
import com.shortcutalter.core.prayer.PrayerCalculator
import com.shortcutalter.core.prayer.PrayerMethod
import com.shortcutalter.core.prayer.adjusted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Arms the alarms behind clock-based rules: one per "every day at" rule, and a single one
 * for the next adhan when any prayer rule exists (it re-arms itself for the one after).
 * Exact when Android allows it without asking (below 12, or when the user already allowed
 * alarms), otherwise the inexact while-idle kind, which can land a few minutes late.
 */
object AutomationScheduler {
    private const val ACTION_TIME = "com.shortcutalter.app.automation.TIME"
    private const val ACTION_PRAYER = "com.shortcutalter.app.automation.PRAYER"
    const val ACTION_RESTORE_RINGER = "com.shortcutalter.app.automation.RESTORE_RINGER"
    private const val EXTRA_HOUR = "hour"
    private const val EXTRA_MINUTE = "minute"
    private const val EXTRA_PRAYER = "prayer"
    const val EXTRA_RINGER = "ringer"
    private val DAILY = listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)

    fun rescheduleAll(context: Context) {
        val rules = AutomationStore.get(context).rules.value.filter { it.enabled }
        val prefs = context.getSharedPreferences("automation_alarms", Context.MODE_PRIVATE)
        // Cancel whatever was armed last time, then arm the current set.
        prefs.getStringSet("times", emptySet())!!.forEach { key ->
            val (h, m) = key.split(':').map { it.toInt() }
            alarms(context).cancel(timeIntent(context, h, m))
        }
        val times = rules.mapNotNull { it.trigger as? AutoTrigger.TimeOfDay }.distinct()
        times.forEach { arm(context, nextDaily(it.hour, it.minute), timeIntent(context, it.hour, it.minute)) }
        prefs.edit().putStringSet("times", times.map { "${it.hour}:${it.minute}" }.toSet()).apply()

        if (rules.any { it.trigger is AutoTrigger.PrayerTime }) schedulePrayer(context) else alarms(context).cancel(prayerIntent(context, null))
    }

    /** The next adhan for the user's prayer settings, as (prayer, time). */
    fun nextPrayer(context: Context, after: ZonedDateTime? = null): Pair<Prayer, ZonedDateTime> {
        val (place, method) = prayerSettings(context)
        val now = after ?: ZonedDateTime.now(place.zone)
        val adjustments = PrayerAdjustments.get(context)
        for (dayOffset in 0..1L) {
            val date: LocalDate = now.toLocalDate().plusDays(dayOffset)
            val offset = place.zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
            val times = PrayerCalculator.compute(date, place.lat, place.lon, offset, method).adjusted(adjustments)
            DAILY.forEach { p ->
                val at = date.atTime(times[p]).atZone(place.zone)
                if (at.isAfter(now)) return p to at
            }
        }
        error("no prayer within two days")
    }

    /** Where prayer times are computed: the first prayer widget's city and method, else the
     * device's last location (if allowed), else Baghdad — the same rule the voice
     * assistant uses, so «متى الصلاة» and the automation never disagree. */
    fun prayerSettings(context: Context): Pair<WidgetPlace, PrayerMethod> {
        val ids = runCatching {
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, GlassWidgets.providerClass(GlassWidgetKind.PRAYER)))
        }.getOrNull()
        val config = ids?.firstOrNull()?.let { GlassWidgetStore(context).get(it) }
        val place = WidgetPlace.resolve(context, config?.cityId.orEmpty())
        val method = runCatching { PrayerMethod.valueOf(config?.prayerMethod ?: "MWL") }.getOrDefault(PrayerMethod.MWL)
        return place to method
    }

    fun schedulePrayer(context: Context) {
        val (prayer, at) = runCatching { nextPrayer(context) }.getOrNull() ?: return
        arm(context, at.toInstant().toEpochMilli(), prayerIntent(context, prayer))
    }

    fun scheduleRingerRestore(context: Context, minutes: Int, previousMode: Int) {
        val intent = Intent(context, AutomationAlarmReceiver::class.java)
            .setAction(ACTION_RESTORE_RINGER)
            .putExtra(EXTRA_RINGER, previousMode)
        val pending = PendingIntent.getBroadcast(context, 9420, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        arm(context, System.currentTimeMillis() + minutes * 60_000L, pending)
    }

    private fun arm(context: Context, atMillis: Long, pending: PendingIntent) {
        val manager = alarms(context)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        runCatching {
            if (exact) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }.onFailure { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending) }
    }

    private fun nextDaily(hour: Int, minute: Int): Long {
        val now = ZonedDateTime.now()
        var at = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.toInstant().toEpochMilli()
    }

    private fun timeIntent(context: Context, hour: Int, minute: Int): PendingIntent {
        val intent = Intent(context, AutomationAlarmReceiver::class.java)
            .setAction(ACTION_TIME)
            .setData(Uri.parse("wamid://automation/time/$hour/$minute"))
            .putExtra(EXTRA_HOUR, hour)
            .putExtra(EXTRA_MINUTE, minute)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun prayerIntent(context: Context, prayer: Prayer?): PendingIntent {
        val intent = Intent(context, AutomationAlarmReceiver::class.java)
            .setAction(ACTION_PRAYER)
            .setData(Uri.parse("wamid://automation/prayer"))
            .putExtra(EXTRA_PRAYER, prayer?.name)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    internal fun handle(context: Context, intent: Intent, done: () -> Unit) {
        val event: AutoTrigger? = when (intent.action) {
            ACTION_TIME -> AutoTrigger.TimeOfDay(intent.getIntExtra(EXTRA_HOUR, -1), intent.getIntExtra(EXTRA_MINUTE, -1))
            ACTION_PRAYER -> intent.getStringExtra(EXTRA_PRAYER)?.let { AutoTrigger.PrayerTime(it) }
            ACTION_RESTORE_RINGER -> {
                AutomationActions.restoreRinger(context, intent.getIntExtra(EXTRA_RINGER, -1))
                null
            }
            else -> null
        }
        // Re-arm first: the daily alarms don't repeat on their own.
        when (intent.action) {
            ACTION_TIME -> {
                val h = intent.getIntExtra(EXTRA_HOUR, 0)
                val m = intent.getIntExtra(EXTRA_MINUTE, 0)
                arm(context, nextDaily(h, m), timeIntent(context, h, m))
            }
            ACTION_PRAYER -> {
                val (next, at) = runCatching { nextPrayer(context, ZonedDateTime.now().plusMinutes(1)) }.getOrNull() ?: (null to null)
                if (next != null && at != null) arm(context, at.toInstant().toEpochMilli(), prayerIntent(context, next))
            }
        }
        if (event == null) {
            done()
            return
        }
        CoroutineScope(Dispatchers.Default).launch {
            try {
                AutomationEngine.dispatch(context, event)
            } finally {
                done()
            }
        }
    }
}

class AutomationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        AutomationScheduler.handle(context.applicationContext, intent) { pending.finish() }
    }
}

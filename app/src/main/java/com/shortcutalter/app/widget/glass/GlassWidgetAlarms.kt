package com.shortcutalter.app.widget.glass

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.time.LocalDate
import java.time.ZoneId

/**
 * Wakes date-bound widgets when their content changes instead of polling: just after
 * midnight (date, hijri, countdown, quote) and just after the next prayer (prayer times).
 * Inexact alarms, no SCHEDULE_EXACT_ALARM permission: a minute or two of slack is fine,
 * and the providers' own updatePeriodMillis is the backstop.
 */
object GlassWidgetAlarms {
    private val midnightKinds = listOf(
        GlassWidgetKind.DATE, GlassWidgetKind.HIJRI, GlassWidgetKind.COUNTDOWN, GlassWidgetKind.QUOTE, GlassWidgetKind.PRAYER,
        GlassWidgetKind.CALENDAR, GlassWidgetKind.PROGRESS,
    )

    fun scheduleMidnight(context: Context) {
        val at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 60_000
        midnightKinds.forEach { kind -> schedule(context, kind, at, MIDNIGHT_BASE + kind.ordinal, windowMs = 5 * 60_000) }
    }

    fun scheduleAt(context: Context, kind: GlassWidgetKind, atMillis: Long) {
        schedule(context, kind, atMillis, NEXT_BASE + kind.ordinal, windowMs = 60_000)
    }

    private fun schedule(context: Context, kind: GlassWidgetKind, atMillis: Long, requestCode: Int, windowMs: Long) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, GlassWidgets.providerClass(kind)))
        if (ids.isEmpty()) return
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
            component = ComponentName(context, GlassWidgets.providerClass(kind))
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            data = Uri.parse("shortcutalter://glass-widget/alarm/$requestCode")
        }
        val pending = PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching { alarms.setWindow(AlarmManager.RTC, atMillis, windowMs, pending) }
    }

    private const val MIDNIGHT_BASE = 7100
    private const val NEXT_BASE = 7200
}

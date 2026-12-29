package com.shortcutalter.app.widget.glass

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Keeps the drawn faces true. A launcher can run a TextClock by itself, but not a drawing, so
 * drawn clocks are redrawn at each minute and drawn batteries when the level changes.
 *
 * The alarm is a non-waking one: with the screen off nothing runs, and the first tick comes
 * the moment the phone wakes. While Wamid's process is alive the system's own minute
 * broadcast does the same, which covers Android 12+, where exact alarms need a permission
 * Wamid doesn't ask for.
 */
object WidgetTicker {
    const val ACTION_TICK = "com.shortcutalter.app.WIDGET_TICK"
    private const val REQUEST = 7300
    private const val MINUTE = 60_000L

    /** Batteries alone don't need every minute. */
    private const val BATTERY_EVERY = 5 * MINUTE

    @Volatile private var lastMinute = 0L
    @Volatile private var lastLevel = -1

    private fun ids(context: Context, kind: GlassWidgetKind, drawn: (Int) -> Boolean): List<Int> {
        val store = GlassWidgetStore(context)
        val placed: IntArray? = AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, GlassWidgets.providerClass(kind)))
        return (placed ?: IntArray(0)).filter { drawn(store.get(it).layout) }
    }

    private fun clocks(context: Context) =
        ids(context, GlassWidgetKind.CLOCK) { it >= GlassWidgetRenderer.FACE_CLOCKS && it != GlassWidgetRenderer.FACE_DIAL } +
            ids(context, GlassWidgetKind.WORLDCLOCK) { it >= GlassWidgetKind.WORLDCLOCK.molded } +
            listOf(GlassWidgetKind.DIGITS, GlassWidgetKind.DIAL, GlassWidgetKind.CALENDAR).flatMap { ids(context, it) { true } }

    private fun batteries(context: Context) = listOf(GlassWidgetKind.SYSTEM, GlassWidgetKind.DEVICE).flatMap { ids(context, it) { true } }

    /** Buttons that show a setting, which can be changed behind their back. */
    private fun switches(context: Context) = listOf(GlassWidgetKind.SWITCH, GlassWidgetKind.LEVEL).flatMap { ids(context, it) { true } }

    @Volatile private var lastSettings = ""

    /** Redraws the buttons if any setting is no longer what they show. */
    private fun settings(context: Context) {
        val placed = switches(context)
        if (placed.isEmpty()) return
        val now = com.shortcutalter.app.widget.glass.mold.SwitchMolds.signature(com.shortcutalter.app.widget.glass.mold.MoldData(context, GlassWidgetConfig(), 0, false))
        if (now == lastSettings) return
        lastSettings = now
        placed.forEach { runCatching { GlassWidgets.redraw(context, it) } }
    }

    /** Registered once with the application, for as long as the process lives. */
    fun register(context: Context) {
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_SCREEN_ON) }
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = tick(context)
        }, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // While Wamid is alive a button follows its setting at once; otherwise at the next tick.
        val changes = IntentFilter().apply {
            listOf(
                "android.net.wifi.WIFI_STATE_CHANGED", "android.bluetooth.adapter.action.STATE_CHANGED", Intent.ACTION_AIRPLANE_MODE_CHANGED,
                "android.media.RINGER_MODE_CHANGED", "android.media.VOLUME_CHANGED_ACTION", "android.location.MODE_CHANGED",
                "android.app.action.INTERRUPTION_FILTER_CHANGED", AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED, Intent.ACTION_CONFIGURATION_CHANGED,
            ).forEach(::addAction)
        }
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = settings(context)
        }, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun tick(context: Context, force: Boolean = false) {
        val minute = System.currentTimeMillis() / MINUTE
        if (minute != lastMinute || force) {
            lastMinute = minute
            clocks(context).forEach { runCatching { GlassWidgets.redraw(context, it) } }
        }
        val level = context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (level != lastLevel) {
            lastLevel = level
            batteries(context).forEach { runCatching { GlassWidgets.redraw(context, it) } }
        }
        settings(context)
        schedule(context)
    }

    fun schedule(context: Context) {
        val now = System.currentTimeMillis()
        val every = when {
            clocks(context).isNotEmpty() -> MINUTE
            batteries(context).isNotEmpty() || switches(context).isNotEmpty() -> BATTERY_EVERY
            else -> return
        }
        val at = (now / every + 1) * every
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context, REQUEST, Intent(ACTION_TICK).setComponent(ComponentName(context, GlassClockWidget::class.java)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val exact = every == MINUTE && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms())
        runCatching { if (exact) alarms.setExact(AlarmManager.RTC, at, pending) else alarms.setWindow(AlarmManager.RTC, at, MINUTE, pending) }
    }
}

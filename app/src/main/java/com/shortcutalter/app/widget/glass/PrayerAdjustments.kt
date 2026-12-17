package com.shortcutalter.app.widget.glass

import android.content.Context
import com.shortcutalter.core.prayer.Prayer

/**
 * The user's manual prayer-time corrections in minutes (positive = later), one per prayer.
 * App-wide: every prayer widget and the voice answers use them.
 */
object PrayerAdjustments {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("prayer_adjust", Context.MODE_PRIVATE)

    fun get(context: Context): Map<Prayer, Int> {
        val p = prefs(context)
        return Prayer.entries.associateWith { p.getInt(it.name, 0) }
    }

    fun set(context: Context, prayer: Prayer, minutes: Int) {
        prefs(context).edit().putInt(prayer.name, minutes.coerceIn(-60, 60)).apply()
    }
}

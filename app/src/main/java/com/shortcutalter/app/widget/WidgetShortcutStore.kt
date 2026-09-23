package com.shortcutalter.app.widget

import android.content.Context

/**
 * Maps each placed widget instance's id to the shortcut it runs. Plain SharedPreferences:
 * a handful of small int-to-string entries, not data that earns a DataStore or a table.
 */
class WidgetShortcutStore(context: Context) {
    private val prefs = context.getSharedPreferences("widget_shortcuts", Context.MODE_PRIVATE)

    fun shortcutIdFor(widgetId: Int): String? = prefs.getString(widgetId.toString(), null)

    fun assign(widgetId: Int, shortcutId: String) {
        prefs.edit().putString(widgetId.toString(), shortcutId).apply()
    }

    fun remove(widgetId: Int) {
        prefs.edit().remove(widgetId.toString()).apply()
    }
}

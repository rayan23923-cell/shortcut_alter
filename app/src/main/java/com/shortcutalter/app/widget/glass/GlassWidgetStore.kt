package com.shortcutalter.app.widget.glass

import android.content.Context

/**
 * Per-widget-id configuration for every glass widget. Plain SharedPreferences with one
 * key per field (prefixed by the widget id) — same reasoning as WidgetShortcutStore: a
 * handful of tiny values per widget, never queried, so a database would be overkill.
 */
class GlassWidgetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("glass_widgets", Context.MODE_PRIVATE)

    fun get(widgetId: Int): GlassWidgetConfig {
        val p = "$widgetId."
        val defaults = GlassWidgetConfig()
        val defaultStyle = defaults.style
        return GlassWidgetConfig(
            style = GlassWidgetStyle(
                tint = prefs.getInt(p + KEY_TINT, defaultStyle.tint),
                opacity = prefs.getInt(p + KEY_OPACITY, defaultStyle.opacity),
                lightText = prefs.getBoolean(p + KEY_LIGHT_TEXT, defaultStyle.lightText),
                accent = prefs.getInt(p + KEY_ACCENT, defaultStyle.accent),
            ),
            countdownTitle = prefs.getString(p + KEY_COUNTDOWN_TITLE, "").orEmpty(),
            countdownEpochDay = if (prefs.contains(p + KEY_COUNTDOWN_DAY)) prefs.getLong(p + KEY_COUNTDOWN_DAY, 0) else null,
            dockShortcutIds = prefs.getString(p + KEY_DOCK, null)
                ?.split(DOCK_SEPARATOR)
                ?: emptyList(),
        )
    }

    fun save(widgetId: Int, config: GlassWidgetConfig) {
        val p = "$widgetId."
        prefs.edit().apply {
            putInt(p + KEY_TINT, config.style.tint)
            putInt(p + KEY_OPACITY, config.style.opacity)
            putBoolean(p + KEY_LIGHT_TEXT, config.style.lightText)
            putInt(p + KEY_ACCENT, config.style.accent)
            putString(p + KEY_COUNTDOWN_TITLE, config.countdownTitle)
            if (config.countdownEpochDay != null) putLong(p + KEY_COUNTDOWN_DAY, config.countdownEpochDay) else remove(p + KEY_COUNTDOWN_DAY)
            putString(p + KEY_DOCK, config.dockShortcutIds.joinToString(DOCK_SEPARATOR))
        }.apply()
    }

    fun remove(widgetId: Int) {
        val p = "$widgetId."
        prefs.edit().apply {
            prefs.all.keys.filter { it.startsWith(p) }.forEach { remove(it) }
        }.apply()
    }

    private companion object {
        const val KEY_TINT = "tint"
        const val KEY_OPACITY = "opacity"
        const val KEY_LIGHT_TEXT = "lightText"
        const val KEY_ACCENT = "accent"
        const val KEY_COUNTDOWN_TITLE = "cdTitle"
        const val KEY_COUNTDOWN_DAY = "cdDay"
        const val KEY_DOCK = "dock"
        // Shortcut ids are UUIDs, so a pipe can never appear inside one.
        const val DOCK_SEPARATOR = "|"
    }
}

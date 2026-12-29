package com.shortcutalter.app.widget.glass

import android.content.Context

/**
 * Per-widget-id configuration for every glass widget. Plain SharedPreferences with one
 * key per field (prefixed by the widget id) — a handful of tiny values per widget, never
 * queried, so a database would be overkill.
 */
class GlassWidgetStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("glass_widgets", Context.MODE_PRIVATE)

    /** The widget as it should be drawn: its own content and layout, in the Studio's look. */
    fun get(widgetId: Int): GlassWidgetConfig = WidgetStudio.look(app).on(stored(widgetId))

    private fun stored(widgetId: Int): GlassWidgetConfig {
        val p = "$widgetId."
        val d = GlassWidgetConfig()
        val ds = d.style
        return GlassWidgetConfig(
            style = GlassWidgetStyle(
                tint = prefs.getInt(p + "tint", ds.tint),
                opacity = prefs.getInt(p + "opacity", ds.opacity),
                lightText = prefs.getBoolean(p + "lightText", ds.lightText),
                accent = prefs.getInt(p + "accent", ds.accent),
            ),
            layout = prefs.getInt(p + "layout", 0),
            tapShortcutId = prefs.getString(p + "tap", "").orEmpty(),
            countdownTitle = prefs.getString(p + "cdTitle", "").orEmpty(),
            countdownEpochDay = if (prefs.contains(p + "cdDay")) prefs.getLong(p + "cdDay", 0) else null,
            dockShortcutIds = prefs.getString(p + "dock", null)?.split(SEPARATOR) ?: emptyList(),
            text = prefs.getString(p + "text", "").orEmpty(),
            caption = prefs.getString(p + "caption", "").orEmpty(),
            cityId = prefs.getString(p + "city", "").orEmpty(),
            prayerMethod = prefs.getString(p + "method", d.prayerMethod) ?: d.prayerMethod,
            photoPath = prefs.getString(p + "photo", "").orEmpty(),
            fontKey = prefs.getString(p + "font", null) ?: WidgetFonts.DEFAULT_KEY,
            appPackages = prefs.getString(p + "apps", null)?.split(SEPARATOR) ?: emptyList(),
            contacts = prefs.getString(p + "contacts", null)?.split(SEPARATOR) ?: emptyList(),
            cities = prefs.getString(p + "cities", null)?.split(SEPARATOR)?.filter { it.isNotBlank() } ?: emptyList(),
            shape = prefs.getInt(p + "shape", 0),
            padding = prefs.getInt(p + "padding", -1),
            // Coloured notes from before the Studio keep their paper.
            ownLook = prefs.getBoolean(
                p + "own",
                prefs.getInt(p + "opacity", 0) == 100 && GlassPalette.noteColors.any { it.argb == prefs.getInt(p + "tint", 0) },
            ),
        )
    }

    /** The look most of the placed widgets had, or null when there are none. */
    internal fun commonLook(): WidgetLook? = prefs.all.keys
        .mapNotNull { it.removeSuffix(".tint").takeIf { id -> id != it }?.toIntOrNull() }
        .filter { it > 0 }.map(::stored).filter { !it.ownLook }
        .groupingBy { WidgetLook(it.style, it.fontKey) }.eachCount().maxByOrNull { it.value }?.key

    fun save(widgetId: Int, config: GlassWidgetConfig) {
        val p = "$widgetId."
        prefs.edit().apply {
            putInt(p + "tint", config.style.tint)
            putInt(p + "opacity", config.style.opacity)
            putBoolean(p + "lightText", config.style.lightText)
            putInt(p + "accent", config.style.accent)
            putInt(p + "layout", config.layout)
            putString(p + "tap", config.tapShortcutId)
            putString(p + "cdTitle", config.countdownTitle)
            if (config.countdownEpochDay != null) putLong(p + "cdDay", config.countdownEpochDay) else remove(p + "cdDay")
            putString(p + "dock", config.dockShortcutIds.joinToString(SEPARATOR))
            putString(p + "text", config.text)
            putString(p + "caption", config.caption)
            putString(p + "city", config.cityId)
            putString(p + "method", config.prayerMethod)
            putString(p + "photo", config.photoPath)
            putString(p + "font", config.fontKey)
            putString(p + "apps", config.appPackages.joinToString(SEPARATOR))
            putString(p + "contacts", config.contacts.joinToString(SEPARATOR))
            putString(p + "cities", config.cities.joinToString(SEPARATOR))
            putInt(p + "shape", config.shape)
            putInt(p + "padding", config.padding)
            putBoolean(p + "own", config.ownLook)
        }.apply()
    }

    fun remove(widgetId: Int) {
        val p = "$widgetId."
        prefs.edit().apply { prefs.all.keys.filter { it.startsWith(p) }.forEach { remove(it) } }.apply()
    }

    private companion object {
        // Shortcut ids are UUIDs, so a pipe can never appear inside one.
        const val SEPARATOR = "|"
    }
}

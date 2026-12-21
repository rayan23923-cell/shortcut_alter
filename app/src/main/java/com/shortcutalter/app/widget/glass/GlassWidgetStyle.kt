package com.shortcutalter.app.widget.glass

/**
 * Which glass widget a placed instance is. Each kind has its own AppWidgetProvider
 * subclass (the launcher's widget picker lists providers, not kinds), but they all share
 * one renderer, one style model and one configuration screen. A kind has one or more
 * [layoutCount] layouts; with the shared finishes they make up the design library
 * ([WidgetDesigns]).
 */
enum class GlassWidgetKind(val layoutCount: Int) {
    CLOCK(8),
    DATE(8),
    PROGRESS(2),
    SYSTEM(2),
    COUNTDOWN(2),
    DOCK(2),
    NOTE(3),
    PRAYER(3),
    QIBLA(2),
    QUOTE(3),
    HIJRI(4),
    PHOTO(1),
    MEDIA(8),
    APPS(2),
    CONTACTS(2),
    SCANNER(2),
    SOUNDFX(2),
    WEATHER(5),
    TODO(3),
    SEARCH(2),
    WORLDCLOCK(2),
    ALARM(2),
}

/**
 * Per-widget look. Everything a user can tweak on a glass widget's chrome lives here so
 * every kind gets the same customization for free:
 *
 * @param tint colour the frosted pane is tinted with (ARGB, alpha ignored — see [opacity]).
 * @param opacity 0–100: how solid the pane is. Low = clear glass, high = frosted/opaque.
 * @param lightText white text (for dark/colourful wallpapers) vs. ink text (light wallpapers).
 * @param accent colour of progress bars, highlights and the countdown number.
 */
data class GlassWidgetStyle(
    val tint: Int = GlassPalette.tints.first().argb,
    val opacity: Int = 28,
    val lightText: Boolean = true,
    val accent: Int = GlassPalette.accents.first().argb,
) {
    /** 0–255 alpha for the pane ImageView, from [opacity]. */
    val paneAlpha: Int get() = (opacity.coerceIn(0, 100) * 255) / 100
}

data class NamedColor(val key: String, val argb: Int)

/** A named, ready-made [GlassWidgetStyle] — the "finish" axis of the design library. */
data class GlassFinish(val key: String, val style: GlassWidgetStyle)

object GlassPalette {
    // Calm, slightly desaturated tints and accents (no neon, no purple-to-pink).
    val tints = listOf(
        NamedColor("frost", 0xFFFFFFFF.toInt()),
        NamedColor("smoke", 0xFF101114.toInt()),
        NamedColor("paper", 0xFFF6F4EF.toInt()),
        NamedColor("slate", 0xFF2C3440.toInt()),
        NamedColor("sage", 0xFF1E2A22.toInt()),
        NamedColor("sand", 0xFFE8DCC8.toInt()),
        NamedColor("navy", 0xFF0F1B2A.toInt()),
        NamedColor("clay", 0xFF3A2620.toInt()),
    )

    val accents = listOf(
        NamedColor("white", 0xFFFFFFFF.toInt()),
        NamedColor("blue", 0xFF4D8DFF.toInt()),
        NamedColor("sage", 0xFF8FC29A.toInt()),
        NamedColor("amber", 0xFFE0A243.toInt()),
        NamedColor("teal", 0xFF5FC0CB.toInt()),
        NamedColor("terracotta", 0xFFD0714F.toInt()),
        NamedColor("rose", 0xFFD28A9A.toInt()),
        NamedColor("ink", 0xFF1C1B19.toInt()),
    )

    /** The finishes every widget design comes in. The first [CLOCK_FINISHES] are also
     * used for clocks. */
    val finishes = listOf(
        GlassFinish("frost", GlassWidgetStyle(0xFFFFFFFF.toInt(), 24, true, 0xFFFFFFFF.toInt())),
        GlassFinish("smoke", GlassWidgetStyle(0xFF101114.toInt(), 58, true, 0xFF4D8DFF.toInt())),
        GlassFinish("paper", GlassWidgetStyle(0xFFF6F4EF.toInt(), 94, false, 0xFF2B59C3.toInt())),
        GlassFinish("ink", GlassWidgetStyle(0xFF0B0B0C.toInt(), 92, true, 0xFFE0A243.toInt())),
        GlassFinish("clear", GlassWidgetStyle(0xFFFFFFFF.toInt(), 6, true, 0xFFFFFFFF.toInt())),
        GlassFinish("sage", GlassWidgetStyle(0xFF1E2A22.toInt(), 80, true, 0xFF8FC29A.toInt())),
        GlassFinish("mist", GlassWidgetStyle(0xFFFFFFFF.toInt(), 62, false, 0xFF2B59C3.toInt())),
        GlassFinish("night", GlassWidgetStyle(0xFF0F1B2A.toInt(), 86, true, 0xFF5FC0CB.toInt())),
        GlassFinish("sand", GlassWidgetStyle(0xFFE8DCC8.toInt(), 90, false, 0xFFD0714F.toInt())),
        GlassFinish("onyx", GlassWidgetStyle(0xFF000000.toInt(), 72, true, 0xFFE0A243.toInt())),
        GlassFinish("ice", GlassWidgetStyle(0xFF2C3440.toInt(), 38, true, 0xFF4D8DFF.toInt())),
        GlassFinish("clay", GlassWidgetStyle(0xFF3A2620.toInt(), 82, true, 0xFFD28A9A.toInt())),
    )
    const val CLOCK_FINISHES = 4

    /** Solid paper colours for the checklist note (to-do widget): soft pastels and two
     * darks. Picking one makes the pane opaque, with ink or white text to suit. */
    val noteColors = listOf(
        NamedColor("chalk", 0xFFF7F6F2.toInt()),
        NamedColor("lemon", 0xFFFFF4B0.toInt()),
        NamedColor("peach", 0xFFF9D2B6.toInt()),
        NamedColor("coral", 0xFFF4B9B0.toInt()),
        NamedColor("mint", 0xFFD7EFCD.toInt()),
        NamedColor("lagoon", 0xFFC6E5DF.toInt()),
        NamedColor("sky", 0xFFD2E3EF.toInt()),
        NamedColor("lilac", 0xFFDDD2EA.toInt()),
        NamedColor("blush", 0xFFF2DEDD.toInt()),
        NamedColor("stone", 0xFFE5DECF.toInt()),
        NamedColor("graphite", 0xFF2B2D31.toInt()),
        NamedColor("night", 0xFF151617.toInt()),
    )

    fun noteStyle(color: Int): GlassWidgetStyle {
        val light = androidx.core.graphics.ColorUtils.calculateLuminance(color) > 0.5
        return GlassWidgetStyle(color, 100, !light, if (light) 0xFF2B59C3.toInt() else 0xFF8AB4F8.toInt())
    }

    const val TEXT_LIGHT = 0xFFFFFFFF.toInt()
    const val TEXT_LIGHT_DIM = 0xB3FFFFFF.toInt()
    const val TEXT_DARK = 0xFF1C1B19.toInt()
    const val TEXT_DARK_DIM = 0x991C1B19.toInt()
}

/** Everything stored for one placed glass widget. */
data class GlassWidgetConfig(
    val style: GlassWidgetStyle = GlassWidgetStyle(),
    /** Which of the kind's layouts (0 until [GlassWidgetKind.layoutCount]). */
    val layout: Int = 0,
    /** When set, tapping the widget runs this shortcut instead of the kind's default action. */
    val tapShortcutId: String = "",
    /** COUNTDOWN only. */
    val countdownTitle: String = "",
    /** COUNTDOWN only: target date as an epoch day (LocalDate.toEpochDay); null = next New Year. */
    val countdownEpochDay: Long? = null,
    /** DOCK only: up to [DOCK_SLOTS] shortcut ids, "" for an empty slot. */
    val dockShortcutIds: List<String> = emptyList(),
    /** NOTE/QUOTE: the text shown (blank = the kind's default content). */
    val text: String = "",
    /** QUOTE: attribution line. NOTE: title. */
    val caption: String = "",
    /** PRAYER/QIBLA: a city id from [WidgetCities] or "" for the last known device location. */
    val cityId: String = "",
    /** PRAYER: a [com.shortcutalter.core.prayer.PrayerMethod] name. */
    val prayerMethod: String = "MWL",
    /** PHOTO: absolute path of the cropped copy kept in the app's files. */
    val photoPath: String = "",
    /** DATE/HIJRI calligraphy layouts: a [WidgetFonts] key. */
    val fontKey: String = WidgetFonts.DEFAULT_KEY,
    /** APPS: up to [DOCK_SLOTS] package names, "" for an empty slot. */
    val appPackages: List<String> = emptyList(),
    /** WORLDCLOCK: [WidgetCities] ids shown after the local time. */
    val cities: List<String> = emptyList(),
    /** CONTACTS: up to [DOCK_SLOTS] "name\u001Fnumber" entries, "" for an empty slot. */
    val contacts: List<String> = emptyList(),
    /** Pane shape: 0 rounded, 1 soft, 2 square, 3 circle (see [GlassShapes]). */
    val shape: Int = 0,
    /** Inner padding in dp; -1 keeps the design's own. */
    val padding: Int = -1,
) {
    companion object {
        const val DOCK_SLOTS = 4
    }
}

/** The pane shapes a widget can take (Glassify-style "shape" option). */
object GlassShapes {
    const val COUNT = 4
    fun fill(shape: Int) = when (shape) {
        1 -> com.shortcutalter.app.R.drawable.glass_widget_fill_soft
        2 -> com.shortcutalter.app.R.drawable.glass_widget_fill_square
        3 -> com.shortcutalter.app.R.drawable.glass_widget_fill_circle
        else -> com.shortcutalter.app.R.drawable.glass_widget_fill
    }
    fun edge(shape: Int) = when (shape) {
        1 -> com.shortcutalter.app.R.drawable.glass_widget_edge_soft
        2 -> com.shortcutalter.app.R.drawable.glass_widget_edge_square
        3 -> com.shortcutalter.app.R.drawable.glass_widget_edge_circle
        else -> com.shortcutalter.app.R.drawable.glass_widget_edge
    }
}

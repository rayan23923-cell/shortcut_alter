package com.shortcutalter.app.widget.glass

import com.shortcutalter.app.R

/**
 * Which glass widget a placed instance is. Each kind has its own AppWidgetProvider
 * subclass (the launcher's widget picker lists providers, not kinds), but they all share
 * one renderer, one style model and one configuration screen. A kind has one or more
 * [layoutCount] layouts; with the shared finishes they make up the design library
 * ([WidgetDesigns]).
 */
enum class GlassWidgetKind(
    /** How many layouts came before the drawn designs ([com.shortcutalter.app.widget.glass.mold.Molds]), which follow them. */
    val molded: Int,
) {
    CLOCK(21),
    DATE(8),
    PROGRESS(3),
    SYSTEM(10),
    COUNTDOWN(3),
    DOCK(5),
    NOTE(4),
    PRAYER(4),
    QIBLA(3),
    QUOTE(4),
    HIJRI(4),
    PHOTO(3),
    MEDIA(11),
    APPS(5),
    CONTACTS(4),
    SCANNER(2),
    SOUNDFX(2),
    WEATHER(9),
    TODO(3),
    SEARCH(4),
    WORLDCLOCK(2),
    ALARM(2),
    TOGGLES(5),

    /** The time alone, wide. */
    DIGITS(0),
    /** Clocks with hands. */
    DIAL(0),
    /** The month, the week and the year, wide. */
    CALENDAR(0),
    /** One setting of the phone per widget. */
    SWITCH(0),
    /** Volume, brightness and the ringer. */
    LEVEL(0),
    /** What the phone says about itself. */
    DEVICE(0),
    /** One app. */
    LAUNCHER(0);

    val layoutCount: Int get() = molded + com.shortcutalter.app.widget.glass.mold.Molds.of(this).size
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
    val opacity: Int = GlassPalette.OBSIDIAN_OPACITY,
    val lightText: Boolean = true,
    val accent: Int = GlassPalette.accents[1].argb,
) {
    /** 0–255 alpha for the pane ImageView, from [opacity]. */
    val paneAlpha: Int get() = (opacity.coerceIn(0, 100) * 255) / 100
}

data class NamedColor(val key: String, val argb: Int)

/** A named, ready-made [GlassWidgetStyle] — the "finish" axis of the design library. */
data class GlassFinish(val key: String, val style: GlassWidgetStyle)

object GlassPalette {
    // Neutral panes; the accents are few, solid and vivid.
    val tints = listOf(
        NamedColor("obsidian", 0xFF1D1B1E.toInt()),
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
        NamedColor("lime", 0xFFC6FF00.toInt()),
        NamedColor("yellow", 0xFFF7CB00.toInt()),
        NamedColor("orange", 0xFFFF8F00.toInt()),
        NamedColor("red", 0xFFFF2D55.toInt()),
        NamedColor("pink", 0xFFFF4A9E.toInt()),
        NamedColor("purple", 0xFF8F5BFF.toInt()),
        NamedColor("blue", 0xFF1283FF.toInt()),
        NamedColor("cyan", 0xFF00AEFF.toInt()),
        NamedColor("teal", 0xFF00BF95.toInt()),
        NamedColor("green", 0xFF00C52E.toInt()),
        NamedColor("ink", 0xFF1C1B19.toInt()),
    )

    fun accent(key: String): Int = accents.first { it.key == key }.argb

    /** How solid clear frosted glass is. */
    const val SIGNATURE_OPACITY = 36

    /** How solid the dark glass every design starts in is: see-through, and still dark enough to read on. */
    const val OBSIDIAN_OPACITY = 59

    /** The finishes every widget design comes in. The first [CLOCK_FINISHES] are also
     * used for clocks. */
    val finishes = listOf(
        GlassFinish("obsidian", GlassWidgetStyle(0xFF1D1B1E.toInt(), OBSIDIAN_OPACITY, true, 0xFFC6FF00.toInt())),
        GlassFinish("frost", GlassWidgetStyle(0xFFFFFFFF.toInt(), SIGNATURE_OPACITY, true, 0xFFF7CB00.toInt())),
        GlassFinish("smoke", GlassWidgetStyle(0xFF101114.toInt(), 58, true, 0xFF1283FF.toInt())),
        GlassFinish("paper", GlassWidgetStyle(0xFFF6F4EF.toInt(), 94, false, 0xFF1283FF.toInt())),
        GlassFinish("ink", GlassWidgetStyle(0xFF0B0B0C.toInt(), 92, true, 0xFFFF8F00.toInt())),
        GlassFinish("clear", GlassWidgetStyle(0xFFFFFFFF.toInt(), 6, true, 0xFFF7CB00.toInt())),
        GlassFinish("sage", GlassWidgetStyle(0xFF1E2A22.toInt(), 80, true, 0xFF00BF95.toInt())),
        GlassFinish("mist", GlassWidgetStyle(0xFFFFFFFF.toInt(), 62, false, 0xFF8F5BFF.toInt())),
        GlassFinish("night", GlassWidgetStyle(0xFF0F1B2A.toInt(), 86, true, 0xFF00AEFF.toInt())),
        GlassFinish("sand", GlassWidgetStyle(0xFFE8DCC8.toInt(), 90, false, 0xFFFF8F00.toInt())),
        GlassFinish("onyx", GlassWidgetStyle(0xFF000000.toInt(), 72, true, 0xFF8F5BFF.toInt())),
        GlassFinish("ice", GlassWidgetStyle(0xFF2C3440.toInt(), 38, true, 0xFFFF4A9E.toInt())),
        GlassFinish("clay", GlassWidgetStyle(0xFF3A2620.toInt(), 82, true, 0xFFFF8F00.toInt())),
    )
    const val CLOCK_FINISHES = 5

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
    /** Pane shape: 0 the design's own, 1 soft, 2 square, 3 circle, 4 capsule (see [GlassShapes]). */
    val shape: Int = 0,
    /** Inner padding in dp; -1 keeps the design's own. */
    val padding: Int = -1,
    /** Keeps this widget's own style, font, shape and padding instead of the Studio's ([WidgetLook]):
     * a coloured note, or a widget Gemini was asked to design in a given colour. */
    val ownLook: Boolean = false,
) {
    companion object {
        const val DOCK_SLOTS = 6
    }
}

/** The pane shapes a widget can take. Each comes as a see-through body lit from the top
 * right, a flat body for solid finishes, and a rim. */
object GlassShapes {
    const val COUNT = 5
    const val CIRCLE = 3
    const val PILL = 4

    /** Above this opacity a pane is flat: fading part of a solid colour would look dirty. */
    private const val FLAT_FROM = 60

    fun fill(shape: Int, opacity: Int) = if (opacity >= FLAT_FROM) {
        when (shape) {
            1 -> R.drawable.glass_widget_fill_soft
            2 -> R.drawable.glass_widget_fill_square
            CIRCLE -> R.drawable.glass_widget_fill_circle
            PILL -> R.drawable.glass_widget_fill_pill
            else -> R.drawable.glass_widget_fill
        }
    } else {
        when (shape) {
            1 -> R.drawable.glass_widget_grad_soft
            2 -> R.drawable.glass_widget_grad_square
            CIRCLE -> R.drawable.glass_widget_grad_circle
            PILL -> R.drawable.glass_widget_grad_pill
            else -> R.drawable.glass_widget_grad
        }
    }

    fun edge(shape: Int) = when (shape) {
        1 -> R.drawable.glass_widget_edge_soft
        2 -> R.drawable.glass_widget_edge_square
        CIRCLE -> R.drawable.glass_widget_edge_circle
        PILL -> R.drawable.glass_widget_edge_pill
        else -> R.drawable.glass_widget_edge
    }
}

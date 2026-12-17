package com.shortcutalter.app.widget.glass

/**
 * Which glass widget a placed instance is. Each kind has its own AppWidgetProvider
 * subclass (the launcher's widget picker lists providers, not kinds), but they all share
 * one renderer, one style model and one configuration screen.
 */
enum class GlassWidgetKind {
    CLOCK,
    PROGRESS,
    SYSTEM,
    COUNTDOWN,
    DOCK,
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

object GlassPalette {
    val tints = listOf(
        NamedColor("frost", 0xFFFFFFFF.toInt()),
        NamedColor("midnight", 0xFF0E0D24.toInt()),
        NamedColor("violet", 0xFF6C4BFF.toInt()),
        NamedColor("ocean", 0xFF1F7BFF.toInt()),
        NamedColor("teal", 0xFF14B8A6.toInt()),
        NamedColor("rose", 0xFFFF4F9A.toInt()),
        NamedColor("amber", 0xFFFFB020.toInt()),
        NamedColor("graphite", 0xFF3B3B46.toInt()),
    )

    val accents = listOf(
        NamedColor("lavender", 0xFFB7A8FF.toInt()),
        NamedColor("sky", 0xFF7CC8FF.toInt()),
        NamedColor("mint", 0xFF6EF0C2.toInt()),
        NamedColor("peach", 0xFFFFB38A.toInt()),
        NamedColor("pink", 0xFFFF8CC6.toInt()),
        NamedColor("lemon", 0xFFFFE27A.toInt()),
        NamedColor("white", 0xFFFFFFFF.toInt()),
        NamedColor("indigo", 0xFF4B3BD6.toInt()),
    )

    const val TEXT_LIGHT = 0xFFFFFFFF.toInt()
    const val TEXT_LIGHT_DIM = 0xB3FFFFFF.toInt()
    const val TEXT_DARK = 0xFF16142B.toInt()
    const val TEXT_DARK_DIM = 0x9916142B.toInt()
}

/** Everything stored for one placed glass widget. */
data class GlassWidgetConfig(
    val style: GlassWidgetStyle = GlassWidgetStyle(),
    /** COUNTDOWN only. */
    val countdownTitle: String = "",
    /** COUNTDOWN only: target date as an epoch day (LocalDate.toEpochDay); null = next New Year. */
    val countdownEpochDay: Long? = null,
    /** DOCK only: up to [DOCK_SLOTS] shortcut ids, "" for an empty slot. */
    val dockShortcutIds: List<String> = emptyList(),
) {
    companion object {
        const val DOCK_SLOTS = 4
    }
}

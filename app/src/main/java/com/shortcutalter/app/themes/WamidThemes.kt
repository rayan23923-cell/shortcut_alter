package com.shortcutalter.app.themes

import com.shortcutalter.app.trigger.AppThemeMode

/**
 * A one-tap look for the whole phone, within what Android lets an app change: a generated
 * wallpaper (from Android 12 the system's own colours follow it), the system text size,
 * Wamid's theme and font, every glass widget's finish and font, and the icon style used by
 * the app/dock widgets and by "replacement" home-screen icons.
 */
data class WamidTheme(
    val key: String,
    val nameAr: String,
    val nameEn: String,
    /** Wallpaper gradient, top to bottom. */
    val wall: List<Int>,
    /** Soft light blobs drawn over the gradient. */
    val glow: List<Int>,
    /** Faint eight-point-star lattice over the wallpaper. */
    val pattern: Boolean,
    val appMode: AppThemeMode,
    val appFont: String,
    val widgetFinish: String,
    val widgetFont: String,
    val icon: IconStyle,
    val fontScale: Float,
)

/** How themed app icons are drawn: a shaped plate in two colours, the app's glyph on top. */
data class IconStyle(val shape: Int, val top: Int, val bottom: Int, val glyph: Int) {
    companion object {
        const val SQUIRCLE = 0
        const val CIRCLE = 1
        const val ROUNDED = 2
        const val LEAF = 3
    }
}

object WamidThemes {
    private fun c(hex: Long) = hex.toInt()

    val all: List<WamidTheme> = listOf(
        WamidTheme(
            "baghdad_night", "ليل بغداد", "Baghdad Night",
            listOf(c(0xFF0B1430), c(0xFF16264D), c(0xFF2A3D6B)), listOf(c(0x66C9A45C), c(0x403A6EA5)), true,
            AppThemeMode.MIDNIGHT, "el_messiri", "night", "amiri",
            IconStyle(IconStyle.CIRCLE, c(0xFF22386A), c(0xFF0E1838), c(0xFFE8C987)), 1.0f,
        ),
        WamidTheme(
            "sands", "رمال", "Sands",
            listOf(c(0xFFF1E4CC), c(0xFFD9BB93), c(0xFFA9774F)), listOf(c(0x66FFF3DC), c(0x408C5A3C)), false,
            AppThemeMode.SAND, "tajawal", "sand", "",
            IconStyle(IconStyle.SQUIRCLE, c(0xFFF6EBD8), c(0xFFDDBF98), c(0xFF6B4226)), 1.0f,
        ),
        WamidTheme(
            "emerald", "زمرد", "Emerald",
            listOf(c(0xFF0B2F25), c(0xFF175943), c(0xFF2E8A69)), listOf(c(0x559BD3B0), c(0x33E8D9A0)), true,
            AppThemeMode.FOREST, "plex_arabic", "sage", "noto_kufi",
            IconStyle(IconStyle.ROUNDED, c(0xFF237257), c(0xFF0E3B2E), c(0xFFDFF3E6)), 1.0f,
        ),
        WamidTheme(
            "ocean", "بحر", "Ocean",
            listOf(c(0xFF0A2635), c(0xFF145774), c(0xFF4FA3C0)), listOf(c(0x558FD3E8), c(0x33FFFFFF)), false,
            AppThemeMode.OCEAN, "cairo", "ice", "",
            IconStyle(IconStyle.SQUIRCLE, c(0xFFEAF7FB), c(0xFFC3E7F2), c(0xFF135A75)), 1.0f,
        ),
        WamidTheme(
            "mist", "ضباب", "Mist",
            listOf(c(0xFFE6EAEE), c(0xFFC4CCD4), c(0xFF8E9AA6)), listOf(c(0x66FFFFFF), c(0x33505C68)), false,
            AppThemeMode.PAPER, "almarai", "mist", "",
            IconStyle(IconStyle.CIRCLE, c(0xFFF6F8FA), c(0xFFDDE2E7), c(0xFF3E4A56)), 1.0f,
        ),
        WamidTheme(
            "onyx", "فحم", "Onyx",
            listOf(c(0xFF0B0B0D), c(0xFF17171B), c(0xFF26262C)), listOf(c(0x44E0A243), c(0x22FFFFFF)), true,
            AppThemeMode.GRAPHITE, "changa", "onyx", "reem_kufi",
            IconStyle(IconStyle.ROUNDED, c(0xFF2A2A30), c(0xFF121214), c(0xFFE0A243)), 1.0f,
        ),
        WamidTheme(
            "rose", "ورد", "Rose",
            listOf(c(0xFFF6E2DF), c(0xFFE0B3AE), c(0xFFA86A6E)), listOf(c(0x66FFF4F1), c(0x338A4B52)), false,
            AppThemeMode.ROSE, "markazi", "clay", "aref_ruqaa",
            IconStyle(IconStyle.LEAF, c(0xFFFCEFEC), c(0xFFF0CFCB), c(0xFF8A4B52)), 1.05f,
        ),
        WamidTheme(
            "dawn", "فجر", "Dawn",
            listOf(c(0xFF22385E), c(0xFF7E8FB0), c(0xFFF2C79E)), listOf(c(0x66FFE2B8), c(0x33FFFFFF)), false,
            AppThemeMode.LIGHT, "readex", "frost", "",
            IconStyle(IconStyle.SQUIRCLE, c(0xFFFFFFFF), c(0xFFF4E2CF), c(0xFF22385E)), 1.0f,
        ),
    )

    fun byKey(key: String?) = all.firstOrNull { it.key == key }
}

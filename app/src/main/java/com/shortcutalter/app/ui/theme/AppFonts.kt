package com.shortcutalter.app.ui.theme

import android.content.Context
import androidx.annotation.FontRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.shortcutalter.app.R

/** A typeface the whole app's UI can be set in (all bundled fonts are SIL OFL). */
data class AppFont(val key: String, @FontRes val res: Int?, val nameAr: String, val nameEn: String)

/**
 * The app-wide UI font (Settings > Look & font). Held in Compose state at process level, so
 * every screen that uses [ShortcutAlterTheme] switches at once, no restart. Only fonts that
 * stay readable at body sizes are offered; the decorative ones remain widget-only.
 */
object AppFonts {
    const val DEFAULT = "readex"
    const val SYSTEM = "system"

    val all: List<AppFont> = listOf(
        AppFont(DEFAULT, R.font.readex_pro, "ريدكس (افتراضي)", "Readex (default)"),
        AppFont(SYSTEM, null, "خط النظام", "System font"),
        AppFont("cairo", R.font.cal_cairo, "القاهرة", "Cairo"),
        AppFont("tajawal", R.font.cal_tajawal, "تجوال", "Tajawal"),
        AppFont("almarai", R.font.cal_almarai, "المراعي", "Almarai"),
        AppFont("plex_arabic", R.font.cal_plex_arabic, "بلكس عربي", "Plex Arabic"),
        AppFont("changa", R.font.cal_changa, "شنقة", "Changa"),
        AppFont("el_messiri", R.font.cal_el_messiri, "المسيري", "El Messiri"),
        AppFont("baloo", R.font.cal_baloo_bhaijaan, "بالو", "Baloo"),
        AppFont("noto_kufi", R.font.cal_noto_kufi, "كوفي نوتو", "Noto Kufi"),
        AppFont("reem_kufi", R.font.cal_reem_kufi, "ريم كوفي", "Reem Kufi"),
        AppFont("kufam", R.font.cal_kufam, "كوفام", "Kufam"),
        AppFont("noto_naskh", R.font.cal_noto_naskh, "نسخ نوتو", "Noto Naskh"),
        AppFont("markazi", R.font.cal_markazi, "مركزي", "Markazi"),
        AppFont("amiri", R.font.amiri_bold, "الأميري", "Amiri"),
        AppFont("lateef", R.font.cal_lateef, "لطيف", "Lateef"),
        AppFont("mirza", R.font.cal_mirza, "ميرزا", "Mirza"),
    )

    var currentKey: String by mutableStateOf(DEFAULT)
        private set

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("theme", Context.MODE_PRIVATE)

    fun load(context: Context) {
        currentKey = prefs(context).getString("font", DEFAULT)?.takeIf { k -> all.any { it.key == k } } ?: DEFAULT
    }

    fun set(context: Context, key: String) {
        prefs(context).edit().putString("font", key).apply()
        currentKey = key
    }

    /** Titles set like posters: an angular kufi, unless the owner chose a font of their own. */
    fun poster(): FontFamily = family(if (currentKey == DEFAULT) "kufam" else currentKey)

    fun family(key: String): FontFamily {
        if (key == DEFAULT) return ReadexPro
        val font = all.firstOrNull { it.key == key } ?: return ReadexPro
        val res = font.res ?: return FontFamily.Default
        // One file per family, registered for the common weights so Compose doesn't fall back
        // to the system font for Medium/Bold text. Variable files take the weight itself.
        @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
        return FontFamily(
            listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
                .map { Font(res, it, variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(it.weight))) },
        )
    }
}

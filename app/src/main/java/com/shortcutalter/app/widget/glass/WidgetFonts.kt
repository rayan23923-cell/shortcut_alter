package com.shortcutalter.app.widget.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import com.shortcutalter.app.R

/** One Arabic typeface the calligraphy widgets can draw day and month names in (all SIL OFL). */
data class WidgetFont(
    val key: String,
    @FontRes val res: Int,
    /** Arabic name shown in the picker. */
    val nameAr: String,
    /** English name shown in the picker for other languages. */
    val nameEn: String,
    /** Style family, used to group the picker. */
    val family: Family,
) {
    enum class Family { NASKH, RUQAA, KUFI, DIWANI, MODERN, DISPLAY }
}

/**
 * The calligraphy fonts. RemoteViews can't change a TextView's typeface at runtime, so the
 * renderer draws the name into a bitmap with [render] and the layout shows it in an ImageView.
 */
object WidgetFonts {
    /** "" = each widget's own designed font (Amiri for the calligraphy names). */
    const val DEFAULT_KEY = ""

    /** The font widgets are designed in: even, geometric, Arabic and Latin together. */
    const val SIGNATURE_KEY = "readex"

    val all: List<WidgetFont> = listOf(
        WidgetFont("amiri", R.font.amiri_bold, "الأميري", "Amiri", WidgetFont.Family.NASKH),
        WidgetFont("aref_ruqaa", R.font.cal_aref_ruqaa, "رقعة عارف", "Aref Ruqaa", WidgetFont.Family.RUQAA),
        WidgetFont("nastaliq", R.font.cal_nastaliq, "نستعليق", "Nastaliq", WidgetFont.Family.DIWANI),
        WidgetFont("alkalami", R.font.cal_alkalami, "القلمي", "Alkalami", WidgetFont.Family.DIWANI),
        WidgetFont("qahiri", R.font.cal_qahiri, "القاهري", "Qahiri", WidgetFont.Family.KUFI),
        WidgetFont("reem_kufi", R.font.cal_reem_kufi, "ريم كوفي", "Reem Kufi", WidgetFont.Family.KUFI),
        WidgetFont("noto_kufi", R.font.cal_noto_kufi, "كوفي نوتو", "Noto Kufi", WidgetFont.Family.KUFI),
        WidgetFont("kufam", R.font.cal_kufam, "كوفام", "Kufam", WidgetFont.Family.KUFI),
        WidgetFont("noto_naskh", R.font.cal_noto_naskh, "نسخ نوتو", "Noto Naskh", WidgetFont.Family.NASKH),
        WidgetFont("lateef", R.font.cal_lateef, "لطيف", "Lateef", WidgetFont.Family.NASKH),
        WidgetFont("mirza", R.font.cal_mirza, "ميرزا", "Mirza", WidgetFont.Family.NASKH),
        WidgetFont("markazi", R.font.cal_markazi, "مركزي", "Markazi", WidgetFont.Family.NASKH),
        WidgetFont("katibeh", R.font.cal_katibeh, "كاتبة", "Katibeh", WidgetFont.Family.DISPLAY),
        WidgetFont("vibes", R.font.cal_vibes, "فايبز", "Vibes", WidgetFont.Family.DISPLAY),
        WidgetFont("rakkas", R.font.cal_rakkas, "رقّاص", "Rakkas", WidgetFont.Family.DISPLAY),
        WidgetFont("lalezar", R.font.cal_lalezar, "لاله‌زار", "Lalezar", WidgetFont.Family.DISPLAY),
        WidgetFont("jomhuria", R.font.cal_jomhuria, "جمهورية", "Jomhuria", WidgetFont.Family.DISPLAY),
        WidgetFont("blaka", R.font.cal_blaka, "بلاكا", "Blaka", WidgetFont.Family.DISPLAY),
        WidgetFont("marhey", R.font.cal_marhey, "مرحي", "Marhey", WidgetFont.Family.DISPLAY),
        WidgetFont("el_messiri", R.font.cal_el_messiri, "المسيري", "El Messiri", WidgetFont.Family.MODERN),
        WidgetFont("changa", R.font.cal_changa, "شنقة", "Changa", WidgetFont.Family.MODERN),
        WidgetFont("cairo", R.font.cal_cairo, "القاهرة", "Cairo", WidgetFont.Family.MODERN),
        WidgetFont("tajawal", R.font.cal_tajawal, "تجوال", "Tajawal", WidgetFont.Family.MODERN),
        WidgetFont("almarai", R.font.cal_almarai, "المراعي", "Almarai", WidgetFont.Family.MODERN),
        WidgetFont("plex_arabic", R.font.cal_plex_arabic, "بلكس عربي", "Plex Arabic", WidgetFont.Family.MODERN),
        WidgetFont(SIGNATURE_KEY, R.font.readex_pro, "ريدكس", "Readex", WidgetFont.Family.MODERN),
        WidgetFont("baloo", R.font.cal_baloo_bhaijaan, "بالو", "Baloo", WidgetFont.Family.MODERN),
    )

    fun byKey(key: String): WidgetFont = all.firstOrNull { it.key == key } ?: all.first()

    private val cache = HashMap<String, Typeface>()

    fun typeface(context: Context, font: WidgetFont): Typeface = synchronized(cache) {
        cache.getOrPut(font.key) {
            runCatching { ResourcesCompat.getFont(context, font.res) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        }
    }

    /** Drawn text height in pixels; the ImageView scales the bitmap down to fit (fitCenter). */
    private const val TEXT_PX = 120f

    /**
     * Draws [text] in [font] and [color] into a tightly-cropped bitmap, with room above and
     * below for tashkeel and descenders. Variable fonts are asked for their bold weight.
     */
    fun render(context: Context, text: String, font: WidgetFont, color: Int): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = typeface(context, font)
            textSize = TEXT_PX
            this.color = color
            textAlign = Paint.Align.LEFT
            runCatching { fontVariationSettings = "'wght' 700" }
        }
        val fm = paint.fontMetrics
        val pad = TEXT_PX * 0.12f
        val width = paint.measureText(text).coerceAtLeast(1f)
        // Some display fonts report tight metrics but draw marks outside them: add headroom.
        val top = minOf(fm.top, -TEXT_PX * 1.05f)
        val bottom = maxOf(fm.bottom, TEXT_PX * 0.45f)
        val w = (width + pad * 2).toInt().coerceIn(1, 1400)
        val h = (bottom - top + pad).toInt().coerceIn(1, 400)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawText(text, pad, -top + pad / 2, paint)
        return bitmap
    }
}

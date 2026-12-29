package com.shortcutalter.app.widget.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.widget.RemoteViews
import com.shortcutalter.app.R
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * RemoteViews for a widget drawn in a chosen Arabic font.
 *
 * Launchers inflate widgets with a restricted context in which TextView ignores font
 * resources, so the build generates font copies of each layout where every TextView with an
 * id is an ImageView (see WidgetFontVariantsTask in app/build.gradle.kts). This class takes
 * the renderer's usual setTextViewText/setTextColor calls for those views, and [flush] draws
 * each text in the font into a small alpha-only bitmap, coloured on the launcher side with a
 * colour filter (a quarter of the size of a colour bitmap, which keeps the update well under
 * the binder limit). Every other call goes straight through.
 */
class FontRemoteViews(
    private val context: Context,
    layoutRes: Int,
    private val font: WidgetFont?,
    private val specs: Map<Int, TextSpec>,
) : RemoteViews(context.packageName, layoutRes) {

    data class TextSpec(val sp: Float, val weight: Int, val lines: Int, val color: Int, val staticText: String)

    private val texts = HashMap<Int, CharSequence>()
    private val colors = HashMap<Int, Int>()

    private fun drawn(viewId: Int) = font != null && viewId in specs

    override fun setTextViewText(viewId: Int, text: CharSequence?) {
        if (drawn(viewId)) texts[viewId] = text ?: "" else super.setTextViewText(viewId, text)
    }

    override fun setTextColor(viewId: Int, color: Int) {
        if (drawn(viewId)) colors[viewId] = color else super.setTextColor(viewId, color)
    }

    /** Draws every converted view's text; call once the renderer has set everything. */
    fun flush() {
        val font = font ?: return
        val typeface = WidgetFonts.typeface(context, font)
        specs.forEach { (id, spec) ->
            val text = texts[id] ?: spec.staticText
            val color = colors[id] ?: spec.color
            super.setImageViewBitmap(id, renderText(context, text.toString(), typeface, spec, tight = font.key == WidgetFonts.SIGNATURE_KEY))
            super.setInt(id, "setColorFilter", color or OPAQUE)
            super.setInt(id, "setImageAlpha", Color.alpha(color))
            super.setContentDescription(id, text)
        }
    }

    companion object {
        private const val OPAQUE = 0xFF000000.toInt()
        private const val MAX_PIXELS = 360_000
        private const val MULTILINE_WIDTH_DP = 300f

        private var metaCache: JSONObject? = null

        private fun meta(context: Context): JSONObject = metaCache ?: runCatching {
            context.resources.openRawResource(R.raw.widget_text_meta).bufferedReader().use { JSONObject(it.readText()) }
        }.getOrDefault(JSONObject()).also { metaCache = it }

        /** The converted views of [baseLayout] (the layout as designed), by view id. */
        fun specsFor(context: Context, baseLayout: Int, defaultText: Int, dimText: Int): Map<Int, TextSpec> {
            val res = context.resources
            val list = meta(context).optJSONArray(res.getResourceEntryName(baseLayout)) ?: return emptyMap()
            val out = HashMap<Int, TextSpec>()
            for (i in 0 until list.length()) {
                val o = list.getJSONObject(i)
                @Suppress("DiscouragedApi")
                val id = res.getIdentifier(o.getString("id"), "id", context.packageName)
                if (id == 0) continue
                val color = when (o.optString("color")) {
                    "glass_widget_text_dim" -> dimText
                    else -> defaultText
                }
                val raw = o.optString("text")
                val static = if (raw.startsWith("@string/")) {
                    @Suppress("DiscouragedApi")
                    val sid = res.getIdentifier(raw.removePrefix("@string/"), "string", context.packageName)
                    if (sid != 0) context.getString(sid) else ""
                } else {
                    raw
                }
                out[id] = TextSpec(o.optDouble("sp", 14.0).toFloat(), o.optInt("w", 400), o.optInt("lines", 1), color, static)
            }
            return out
        }

        private fun renderText(context: Context, text: String, typeface: Typeface, spec: TextSpec, tight: Boolean): Bitmap {
            val dm = context.resources.displayMetrics
            val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, spec.sp, dm)
                color = Color.BLACK
                val variable = runCatching { setFontVariationSettings("'wght' ${spec.weight}") }.getOrDefault(false)
                // Static fonts have no weight axis: embolden bold labels instead.
                if (!variable && spec.weight >= 600) isFakeBoldText = true
            }
            val single = spec.lines <= 1
            val width = if (single) {
                ceil(paint.measureText(text)).toInt().coerceAtLeast(1) + (paint.textSize * 0.2f).toInt()
            } else {
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, MULTILINE_WIDTH_DP, dm).toInt()
            }
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                // Readex keeps every mark inside its own line; the calligraphy faces need the extra room.
                .setIncludePad(!tight)
                .setMaxLines(spec.lines.coerceAtLeast(1))
                .setEllipsize(if (single) null else TextUtils.TruncateAt.END)
                .build()
            val w = width.coerceAtLeast(1)
            val h = layout.height.coerceAtLeast(1)
            // Keep each bitmap small: scale very long or very large texts down (the view
            // only ever shrinks them further, never enlarges).
            val scale = if (w * h > MAX_PIXELS) sqrt(MAX_PIXELS.toFloat() / (w * h)) else 1f
            val bitmap = Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), Bitmap.Config.ALPHA_8)
            Canvas(bitmap).apply {
                scale(scale, scale)
                layout.draw(this)
            }
            return bitmap
        }
    }
}

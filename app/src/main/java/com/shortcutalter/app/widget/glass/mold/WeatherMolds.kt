package com.shortcutalter.app.widget.glass.mold

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.core.prayer.Prayer
import com.shortcutalter.core.weather.WeatherCondition
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

/** The sky now and in the coming days, the air, the wind, the sun and the moon. */
internal object WeatherMolds {
    private val Pen.now get() = d.report?.current
    private val Pen.cond get() = now?.condition ?: WeatherCondition.CLOUDY
    private val Pen.isDay get() = now?.isDay ?: true
    private fun Pen.name(k: WeatherCondition? = now?.condition) = k?.let { GlassWidgetRenderer.weatherConditionName(d.context, it) } ?: d.s(R.string.weather_loading)
    private fun Pen.t(v: Double?) = d.temp(v)
    /** Where the day stands between its coldest and its warmest. */
    private val Pen.warmth: Float get() { val a = d.report?.today ?: return .5f; val n = now ?: return .5f; return ((n.tempC - a.minC) / (a.maxC - a.minC).coerceAtLeast(1.0)).toFloat().coerceIn(.08f, 1f) }
    private fun Pen.inPlace() = d.s(R.string.mold_in, d.place.name)
    private fun Pen.wind() = d.s(R.string.mold_kmh, String.format(Locale.US, "%.0f", now?.windKmh ?: 0.0))

    // ---- Air and sun strength ----
    private class Scale(val value: Int?, val part: Float, val level: String, val advice: String)
    private fun Pen.air(): Scale {
        val v = d.aqi ?: return Scale(null, 0f, d.s(R.string.weather_loading), "")
        val i = listOf(50, 100, 150, 200, 300).count { v > it }
        return Scale(v, (v / 300f).coerceIn(.04f, 1f), d.context.resources.getStringArray(R.array.mold_air)[i], d.context.resources.getStringArray(R.array.mold_air_advice)[i])
    }
    private fun Pen.uv(): Scale {
        val v = d.report?.today?.uvMax ?: return Scale(null, 0f, d.s(R.string.weather_loading), "")
        val i = listOf(2.99, 5.99, 7.99, 10.99).count { v > it }
        return Scale(Math.round(v).toInt(), (v / 12).toFloat().coerceIn(.04f, 1f), d.context.resources.getStringArray(R.array.mold_uv)[i], d.context.resources.getStringArray(R.array.mold_uv_advice)[i])
    }
    private val Scale.shown get() = value?.toString() ?: "--"
    private fun Pen.face(x: Float, y: Float, r: Float, s: Scale) = smile(x, y, r, acc, r * .19f, 1f - s.part * 1.6f)

    private fun lowBar(unit: String, scale: Pen.() -> Scale, mark: Pen.(Scale) -> Unit) = Mold(152f, 68f, Cuts.slim) {
        val s = scale(); left("${s.shown} $unit", 16f, 22f, 18f, weight = 700, maxW = 84f); left(s.level, 16f, 38f, 11f, weight = 600, maxW = 84f); bar(16f, 52f, 136f, 55.4f, s.part, acc, well); mark(s)
    }
    private fun stacked(unit: String, scale: Pen.() -> Scale, mark: Pen.(Scale) -> Unit) = Mold(152f, 152f) {
        val s = scale(); mark(s); text("${s.shown} $unit", cx, 70f, 20f, weight = 700); text(s.level, cx, 87f, 11.5f, weight = 600); text(inPlace(), cx, 101f, 11.5f, weight = 600); capsule(15f, 121f, 137f, 137f, s.part)
    }
    private fun spectrum(title: Int, scale: Pen.() -> Scale) = Mold(152f, 152f) {
        val s = scale(); left(d.s(title), 15f, 17f, 8.5f, weight = 700, maxW = 66f); right(d.place.name, 137f, 17f, 8.5f, weight = 600, maxW = 54f)
        left(s.shown, 16f, 73f, 34f, weight = 700); left(s.level, 17f, 98f, 14.5f, acc, 700); left(s.advice, 17f, 113f, 10.5f, dim, 500)
        c.drawRoundRect(RectF(15f, 127f, 137f, 131.6f), 2.3f, 2.3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(15f, 0f, 137f, 0f, intArrayOf(0xFF4BB543.toInt(), 0xFFD9E021.toInt(), 0xFFF7931E.toInt(), 0xFFE5352B.toInt(), 0xFF8E2C8E.toInt()), null, Shader.TileMode.CLAMP)
        })
        val x = 15f + 122f * s.part; rr(x - 1.4f, 123.4f, x + 1.4f, 135.2f, 1.4f, ink)
    }

    // ---- Rise and set ----
    private class Suns(val rise: LocalTime?, val set: LocalTime?)
    private fun Pen.suns(): Suns {
        val a = d.report?.today
        if (a?.sunrise != null && a.sunset != null) return Suns(a.sunrise!!.toLocalTime(), a.sunset!!.toLocalTime())
        // Without a forecast the sky can be computed.
        val p = GlassWidgetRenderer.prayerTimesFor(d.place, d.today, d.config.prayerMethod)
        return Suns(p[Prayer.SUNRISE], p[Prayer.MAGHRIB])
    }
    private fun Pen.stamp(t: LocalTime?) = t?.let { d.clock(it) } ?: "--:--"
    private fun Pen.half(t: LocalTime?) = if (t == null || d.is24) "" else d.date("a", t)

    /** Half a sun on the line at [y], with an arrow for where it is going. */
    private fun Pen.rising(x: Float, y: Float, up: Boolean, k: Float = 1f, below: Boolean = false) {
        c.save(); if (below) c.scale(1f, -1f, x, y)
        c.drawArc(RectF(x - 6.5f * k, y - 6.5f * k, x + 6.5f * k, y + 6.5f * k), 180f, 180f, false, stroke(acc, 2.3f * k, Paint.Cap.BUTT))
        for (a in listOf(-72f, -38f, 38f, 72f)) line(px(x, a, 9.6f * k), py(y, a, 9.6f * k), px(x, a, 12.6f * k), py(y, a, 12.6f * k), acc, 2f * k)
        c.restore()
        val s = if (below) -1 else 1; val from = y - s * 11f * k; val to = y - s * 24f * k
        line(x, from, x, to, acc, 2f * k); val tip = if (up) minOf(from, to) else maxOf(from, to); val q = if (up) 1 else -1
        c.drawPath(Path().apply { moveTo(x - 4.4f * k, tip + q * 4.4f * k); lineTo(x, tip); lineTo(x + 4.4f * k, tip + q * 4.4f * k) }, stroke(acc, 2f * k))
    }
    private fun oneSun(up: Boolean) = Mold(152f, 68f, Cuts.slim) {
        val t = suns().let { if (up) it.rise else it.set }
        left(d.s(if (up) R.string.mold_sunrise_in else R.string.mold_sunset_in, d.place.name), 19f, 22f, 11.5f, weight = 600, maxW = 116f); left(stamp(t), 19f, 41f, 19f, weight = 700)
        line(0f, 66f, 152f, 66f, acc, 2.2f, Paint.Cap.BUTT); rising(115f, 66f, up)
    }

    /** Days since a new moon, 0 until 29.53. */
    private fun Pen.moonAge(): Double { val days = d.today.toEpochDay() + .5 - 10962.76; return ((days % SYNODIC) + SYNODIC) % SYNODIC }
    private const val SYNODIC = 29.530588853

    private fun Pen.forecast(l: Float, r: Float, t: Float, n: Int, hourly: Boolean) {
        val step = (r - l) / n
        if (hourly) (d.report?.nextHours(n * 2).orEmpty().filterIndexed { i, _ -> i % 2 == 0 }).take(n).forEachIndexed { i, x ->
            val m = l + (i + .5f) * step; text(if (d.is24) "${x.time.hour}:00" else "${d.hourOf(x.time.toLocalTime())} ${d.date("a", x.time)}", m, t + 12f, 9.5f, dim, 600, maxW = step - 3); sky(x.condition, x.isDay, m, t + 32f, 17f); text(t(x.tempC), m, t + 54f, 13f, weight = 700)
        } else d.report?.days.orEmpty().take(n).forEachIndexed { i, x ->
            val m = l + (i + .5f) * step; text(d.dayShort(x.date.dayOfWeek), m, t + 11f, 9.5f, weight = 600, maxW = step - 3); sky(x.condition, true, m, t + 28f, 16f)
            text("↑" + t(x.maxC), m, t + 46f, 9.5f, weight = 700); text("↓" + t(x.minC), m, t + 59f, 9.5f, dim, 600)
        }
    }
    private fun Pen.head() {
        sky(cond, isDay, 28f, 28f, 25f); left(t(now?.tempC), 48f, 28f, 22f, weight = 600)
        right(d.place.name, 284f, 21f, 13f, acc, 700, 130f); right(name(), 284f, 37f, 10f, weight = 500, maxW = 130f)
    }

    val all = listOf(
        Mold(152f, 152f) { sky(cond, isDay, cx, 31f, 38f); text(t(now?.tempC), cx + 4f, 72f, 33f, weight = 700); text(inPlace(), cx, 98f, 18f, weight = 500, maxW = 122f); capsule(15f, 121f, 137f, 137f, warmth) },
        Mold(152f, 152f, Cuts.circle) { d.said += name(); sky(cond, isDay, cx, cy, 78f) },
        Mold(300f, 146f) {
            gloss(11f, 11f, 115f, 135f, 14f); sky(cond, isDay, 63f, 73f, 72f)
            left(d.place.name, 128f, 34f, 15f, acc, 700); left(t(now?.tempC), 127f, 62f, 33f, weight = 300)
            left(d.s(R.string.weather_line, name(), t(now?.feelsC)), 128f, 89f, 12f, weight = 600); left("${d.s(R.string.mold_humidity)} ${now?.humidity ?: 0}% · ${wind()}", 128f, 108f, 11.5f, weight = 600)
        },
        Mold(152f, 152f) { sky(cond, isDay, 120f, 25f, 33f); left(t(now?.tempC), 17f, 78f, 38f, acc, 700); left(d.place.name, 17f, 108f, 21f, weight = 700, maxW = 120f); left(name(), 17f, 130f, 13f, weight = 600) },
        Mold(152f, 68f, Cuts.slim) { left(t(now?.tempC), 17f, 23f, 26f, acc, 700); left(name(), 18f, 41f, 11.5f, weight = 500, maxW = 82f); sky(cond, isDay, 124f, 25f, 25f); bar(16f, 50f, 137f, 56.6f, warmth, acc, well) },
        Mold(330f, 72f, Cuts.pill) { disc(36f, cy, 27f, acc); text(t(now?.tempC), 37f, cy, 18f, onAcc, 700, maxW = 42f); left(name(), 78f, 28f, 16f, weight = 700, maxW = 180f); left(d.report?.today?.let { d.s(R.string.weather_hilo, t(it.maxC), t(it.minC)) } ?: "", 78f, 48f, 12f, dim, 600, 180f); sky(cond, isDay, 294f, cy, 38f) },
        lowBar("AQI", { air() }) { icon(R.drawable.symf_air, 122f, 26f, 34f, acc) },
        stacked("AQI", { air() }) { icon(R.drawable.symf_air, cx, 33f, 38f, acc) },
        spectrum(R.string.mold_air_title) { air() },
        lowBar("UV", { uv() }) { face(122f, 27f, 13.5f, it) },
        stacked("UV", { uv() }) { face(cx, 34f, 18f, it) },
        spectrum(R.string.mold_uv_title) { uv() },
        // Five days as a list.
        Mold(152f, 158f) {
            left(d.place.name, 18f, 17f, 14f, weight = 700, maxW = 116f); left(t(now?.tempC), 17f, 41f, 26f, weight = 500); d.report?.today?.let { right(t(it.maxC), 134f, 34f, 11f, weight = 500); right(t(it.minC), 134f, 49f, 11f, dim, 500) }
            d.report?.days.orEmpty().drop(1).take(4).forEachIndexed { i, x -> val y = 71f + i * 22f; left(d.dayShort(x.date.dayOfWeek), 18f, y, 11.5f, weight = 500, maxW = 38f); sky(x.condition, true, 72f, y, 14f); right("${t(x.minC)}  ${t(x.maxC)}", 134f, y, 11.5f, weight = 500) }
        },
        Mold(300f, 160f) { head(); for (i in 0 until 4) { val l = 11f + i * 70.5f; gloss(l, 58f, l + 66f, 149f, 11f); d.report?.days?.getOrNull(i + 1)?.let { x -> val m = l + 33f; text(d.dayShort(x.date.dayOfWeek), m, 73f, 11f, weight = 600, maxW = 58f); sky(x.condition, true, m, 98f, 29f); text("↑${t(x.maxC)} ↓${t(x.minC)}", m, 130f, 11f, weight = 700, maxW = 58f) } } },
        Mold(300f, 160f) { head(); rr(11f, 58f, 289f, 149f, 13f, well); c.save(); c.translate(0f, 12f); forecast(14f, 286f, 58f, 6, true); c.restore() },
        Mold(300f, 160f) { head(); rr(11f, 58f, 289f, 149f, 13f, well); c.save(); c.translate(0f, 10f); forecast(14f, 286f, 58f, 6, false); c.restore() },
        Mold(300f, 140f) {
            rr(11f, 11f, 131f, 129f, 14f, acc); val k = Pen(c, d, ink, onAcc, w, h); k.sky(cond, isDay, 71f, 40f, 40f); text(t(now?.tempC), 73f, 80f, 31f, onAcc, 700); text(name(), 71f, 110f, 12f, onAcc, 700, maxW = 108f)
            text(d.place.name, 213f, 21f, 16f, acc, 700, maxW = 140f)
            d.report?.days.orEmpty().drop(1).take(3).forEachIndexed { i, x -> val t = 36f + i * 32f; gloss(140f, t, 288f, t + 28f, 14f); text(d.dayShort(x.date.dayOfWeek), 166f, t + 14f, 11f, weight = 600, maxW = 40f); sky(x.condition, true, 204f, t + 14f, 18f); text("${t(x.maxC)} / ${t(x.minC)}", 252f, t + 14f, 11.5f, weight = 700, maxW = 62f) }
        },
        // Everything about now, in five tiles.
        Mold(300f, 146f) {
            gloss(10f, 10f, 196f, 78f, 14f); sky(cond, isDay, 74f, 45f, 38f); left(t(now?.tempC), 102f, 44f, 31f, weight = 600)
            for ((i, p) in listOf(R.drawable.symf_water_drop to "${now?.humidity ?: 0}%", R.drawable.symf_navigation to wind()).withIndex()) { val t = 10f + i * 35.5f; rr(203f, t, 290f, t + 32.5f, 9f, well); icon(p.first, 220f, t + 16f, 14f, acc); left(p.second, 232f, t + 16f, 11.5f, weight = 700, maxW = 54f) }
            for ((i, p) in listOf(air() to "AQI", uv() to "UV").withIndex()) { val l = 10f + i * 143f; rr(l, 85f, l + 137f, 118f, 9f, well); if (i == 0) icon(R.drawable.symf_air, l + 24f, 101.5f, 19f, acc) else face(l + 24f, 101.5f, 8.5f, p.first); left("${p.first.shown} ${p.second}", l + 42f, 96f, 11.5f, weight = 700, maxW = 88f); left(p.first.level, l + 42f, 109f, 9f, dim, 600, 88f) }
            text("${d.place.name}  ·  ${d.date("EEE d MMM")}", cx, 132f, 11f, acc, 700, maxW = 260f)
        },
        Mold(250f, 250f, Cuts.circle) {
            for (i in 0 until 60) line(px(cx, i * 6f, 96f), py(cy, i * 6f, 96f), px(cx, i * 6f, if (i % 15 == 0) 112f else 100f), py(cy, i * 6f, if (i % 15 == 0) 112f else 100f), if (i % 15 == 0) ink else off, 1.6f)
            val deg = now?.windDeg?.toFloat() ?: 135f
            // The wind is named after where it comes from; the arrow shows where it goes.
            val to = (deg + 180) % 360
            line(px(cx, to, 52f), py(cy, to, 52f), px(cx, to, 84f), py(cy, to, 84f), acc, 5f)
            for (s in listOf(-1, 1)) line(px(cx, to, 86f), py(cy, to, 86f), px(cx, to + s * 9f, 70f), py(cy, to + s * 9f, 70f), acc, 5f)
            text(d.context.resources.getStringArray(R.array.mold_compass)[Math.round(deg / 45).mod(8)], cx, 98f, 17f, weight = 700, maxW = 90f); text(d.s(R.string.mold_wind), cx, 122f, 16f, dim, 600, maxW = 96f); text(wind(), cx, 146f, 19f, weight = 700, maxW = 96f)
        },
        Mold(152f, 152f) {
            c.save(); c.rotate(((now?.windDeg ?: 45.0).toFloat() + 180) % 360, cx, 37f); icon(R.drawable.symf_navigation, cx, 37f, 36f, acc); c.restore()
            text(wind(), cx, 84f, 21f, weight = 700); text(d.s(R.string.mold_wind), cx, 103f, 11.5f, dim, 500); text(inPlace(), cx, 116f, 11.5f, dim, 500); bar(16f, 132f, 136f, 135.4f, ((now?.windKmh ?: 0.0) / 60).toFloat().coerceIn(.04f, 1f), acc, well)
        },
        // Sunrise over sunset, each with its horizon.
        Mold(152f, 152f, cut = { w, h -> Path().apply { addRoundRect(RectF(0f, 0f, w, h * .49f), w * .145f, w * .145f, Path.Direction.CW); addRoundRect(RectF(0f, h * .51f, w, h), w * .145f, w * .145f, Path.Direction.CW) } }) {
            val s = suns()
            for ((t, y, up) in listOf(Triple(s.rise, 0f, true), Triple(s.set, 77.5f, false))) { left(stamp(t), 15f, y + 24f, 18f, weight = 700); left(half(t), 15f, y + 40f, 10f, weight = 700); line(0f, y + 72.4f, w, y + 72.4f, acc, 2.2f, Paint.Cap.BUTT); rising(108f, y + 72.4f, up) }
        },
        Mold(152f, 152f) {
            val s = suns(); text("${stamp(s.rise)} ${half(s.rise)}", cx, 31f, 17f, weight = 700); text("${stamp(s.set)} ${half(s.set)}", cx, 120f, 17f, weight = 700)
            line(0f, cy, w, cy, acc, 2.2f, Paint.Cap.BUTT); rising(38f, cy, true); rising(114f, cy, false, below = true)
        },
        oneSun(true), oneSun(false),
        // Tonight's moon, lit as it is.
        Mold(152f, 152f) {
            val age = moonAge(); val phase = age / SYNODIC; val x = cx; val y = 66f; val r = 42f
            c.drawCircle(x, y, r, fill(0x33FFFFFF))
            // The edge of the light is half an ellipse; its width follows the phase.
            val k = cos(2 * PI * phase).toFloat(); val waxing = phase < .5
            val lit = Path().apply {
                arcTo(RectF(x - r, y - r, x + r, y + r), -90f, if (waxing) 180f else -180f, true)
                val e = RectF(x - r * kotlin.math.abs(k), y - r, x + r * kotlin.math.abs(k), y + r)
                arcTo(e, 90f, if ((k > 0) == waxing) -180f else 180f, false); close()
            }
            c.drawPath(lit, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.RadialGradient(x - r * .3f, y - r * .4f, r * 1.7f, 0xFFF4F3EF.toInt(), 0xFFAFAEA9.toInt(), Shader.TileMode.CLAMP) })
            c.save(); c.clipPath(Path().apply { addCircle(x, y, r, Path.Direction.CW) })
            for ((mx, my, mr) in listOf(Triple(-.32f, -.28f, .24f), Triple(.10f, -.44f, .16f), Triple(.30f, -.05f, .20f), Triple(-.12f, .20f, .17f), Triple(.18f, .46f, .13f), Triple(-.48f, .30f, .11f), Triple(.52f, .34f, .09f))) c.drawCircle(x + mx * r, y + my * r, mr * r, fill(0x24202020))
            c.restore()
            text(d.context.resources.getStringArray(R.array.mold_moon)[Math.round(phase * 8).toInt() % 8], cx, 131f, 12.5f, weight = 600)
        },
    )
}

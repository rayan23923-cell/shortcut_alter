package com.shortcutalter.app.widget.glass.mold

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.shortcutalter.app.R
import com.shortcutalter.app.player.MediaKeyReceiver
import com.shortcutalter.app.player.NowPlaying
import com.shortcutalter.app.widget.glass.WidgetActions

/** What is playing, with its buttons. */
internal object MediaMolds {
    private fun key(l: Float, t: Float, r: Float, b: Float, key: String) = Zone(l, t, r, b) { d, _ -> MediaKeyReceiver.intent(d.context, key) }
    private const val PREV = MediaKeyReceiver.PREVIOUS
    private const val PLAY = MediaKeyReceiver.TOGGLE
    private const val NEXT = MediaKeyReceiver.NEXT

    private class Song(val title: String, val artist: String, val info: NowPlaying.Info, val part: Float)
    private fun Pen.song(): Song {
        val i = NowPlaying.current(d.context)
        return Song(i.title ?: d.s(R.string.glass_media_idle_title), i.artist ?: i.appLabel ?: d.s(R.string.glass_media_idle_subtitle), i, if (d.preview) .62f else i.fraction)
    }
    private fun Pen.play(s: Song, x: Float, y: Float, size: Float, color: Int) = icon(if (s.info.playing && !d.preview) R.drawable.symf_pause else R.drawable.symf_play_arrow, x, y, size, color)
    private fun Pen.prev(x: Float, y: Float, size: Float, color: Int = ink) = icon(R.drawable.symf_skip_previous, x, y, size, color)
    private fun Pen.next(x: Float, y: Float, size: Float, color: Int = ink) = icon(R.drawable.symf_skip_next, x, y, size, color)
    private fun Pen.glossDisc(x: Float, y: Float, r: Float) = gloss(x - r, y - r, x + r, y + r, r)

    /** The sleeve, or until there is one a record of our own on the accent. */
    private fun Pen.cover(s: Song, l: Float, t: Float, r: Float, b: Float, radius: Float) {
        val box = RectF(l, t, r, b); val p = Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) }
        val art = s.info.art
        if (art != null) { picture(art, p, box); return }
        body(p, acc); c.save(); c.clipPath(p)
        val m = minOf(r - l, b - t); val x = box.centerX(); val y = box.centerY()
        c.drawCircle(x, y, m * .36f, fill(0xFF141416.toInt())); for (i in 1..4) c.drawCircle(x, y, m * (.36f - i * .045f), stroke(0x24FFFFFF, m * .006f))
        c.drawCircle(x, y, m * .12f, fill(acc)); c.drawCircle(x, y, m * .03f, fill(0xFF141416.toInt()))
        for (a in listOf(-30f, 150f)) arc(x, y, m * .27f, a, 32f, 0x55FFFFFF, m * .012f)
        c.restore()
    }

    /** Three buttons around a lit capsule, centred on ([x], [y]). */
    private fun Pen.keys(s: Song, x: Float, y: Float, k: Float) {
        for (q in listOf(-1, 1)) glossDisc(x + q * 45f * k, y, 10.5f * k)
        prev(x - 45f * k, y, 14f * k); next(x + 45f * k, y, 14f * k)
        rr(x - 30f * k, y - 11f * k, x + 30f * k, y + 11f * k, 11f * k, acc); play(s, x, y, 19f * k, onAcc)
    }

    private val quarters = listOf(key(76f, 0f, 152f, 76f, NEXT), key(0f, 76f, 76f, 152f, PLAY), key(76f, 76f, 152f, 152f, PREV))

    val all = listOf(
        Mold(152f, 152f, zones = quarters) {
            val s = song(); d.said += s.title; cover(s, 13f, 13f, 72f, 72f, 9f)
            for ((l, t) in listOf(80f to 13f, 13f to 80f, 80f to 80f)) rr(l, t, l + 59f, t + 59f, 9f, well)
            next(109.5f, 42.5f, 21f); play(s, 42.5f, 109.5f, 23f, ink); prev(109.5f, 109.5f, 21f)
        },
        Mold(300f, 140f, zones = listOf(key(140f, 88f, 172f, 140f, PREV), key(172f, 88f, 228f, 140f, PLAY), key(228f, 88f, 262f, 140f, NEXT))) {
            val s = song(); cover(s, 11f, 11f, 129f, 129f, 13f); left(s.title, 142f, 34f, 16f, weight = 700, maxW = 146f); left(s.artist, 142f, 55f, 14f, dim, 500, 146f)
            bar(142f, 79f, 288f, 84f, s.part, acc, WidgetGrey); prev(154f, 112f, 23f); rr(174f, 100f, 226f, 124f, 12f, acc); play(s, 200f, 112f, 20f, onAcc); next(246f, 112f, 23f)
        },
        Mold(152f, 152f, zones = listOf(key(0f, 108f, 46f, 152f, PREV), key(46f, 108f, 106f, 152f, PLAY), key(106f, 108f, 152f, 152f, NEXT))) {
            val s = song(); text(s.title, cx, 83f, 16f, weight = 600, maxW = 126f); text(s.artist, cx, 101f, 13.5f, dim, 400, maxW = 126f); keys(s, cx, 128f, 1f)
        },
        Mold(330f, 72f, Cuts.pill, zones = listOf(key(186f, 0f, 226f, 72f, PREV), key(226f, 0f, 282f, 72f, PLAY), key(282f, 0f, 330f, 72f, NEXT))) {
            val s = song(); cover(s, 10f, 10f, 62f, 62f, 26f); left(s.title, 74f, 27f, 15f, weight = 700, maxW = 108f); left(s.artist, 74f, 46f, 11.5f, dim, 500, 108f); keys(s, 252f, cy, 1.18f)
        },
        Mold(228f, 152f, zones = listOf(key(78f, 0f, 146f, 76f, NEXT), key(0f, 76f, 78f, 152f, PLAY), key(78f, 76f, 146f, 152f, PREV), Zone(146f, 0f, 228f, 76f) { d, _ -> WidgetActions.intent(d.context, WidgetActions.VOLUME_UP) }, Zone(146f, 76f, 228f, 152f) { d, _ -> WidgetActions.intent(d.context, WidgetActions.VOLUME_DOWN) })) {
            val s = song(); d.said += s.title; cover(s, 11f, 11f, 73f, 73f, 10f); gloss(81f, 11f, 143f, 73f, 10f); rr(11f, 80f, 73f, 142f, 10f, acc); gloss(81f, 80f, 143f, 142f, 10f)
            next(112f, 42f, 22f); play(s, 42f, 111f, 25f, onAcc); prev(112f, 111f, 22f)
            val v = SwitchMolds.volume(d); gloss(152f, 11f, 217f, 142f, 32f); c.save(); c.clipPath(Path().apply { addRoundRect(RectF(152f, 11f, 217f, 142f), 32f, 32f, Path.Direction.CW) }); c.drawRect(152f, 142f - 131f * v, 217f, 142f, fill(acc)); c.restore()
            val y = 142f - 131f * v; fun on(at: Float) = if (at > y) onAcc else ink
            text("${Math.round(v * 100)}%", 184.5f, 76.5f, 13f, on(76f), 700, maxW = 50f); line(179f, 28f, 190f, 28f, on(28f), 2.2f); line(184.5f, 22.5f, 184.5f, 33.5f, on(28f), 2.2f); line(179f, 126f, 190f, 126f, on(126f), 2.2f)
        },
        Mold(180f, 90f, Cuts.pill, zones = listOf(key(0f, 0f, 90f, 90f, PLAY))) { val s = song(); disc(45f, cy, 37f, acc); play(s, 45f, cy, 34f, onAcc); left(s.title, 94f, 37f, 16.5f, weight = 700, maxW = 70f); left(s.artist, 94f, 56f, 11.5f, weight = 600, maxW = 70f) },
        Mold(152f, 152f, zones = listOf(key(0f, 114f, 46f, 152f, PREV), key(46f, 114f, 106f, 152f, PLAY), key(106f, 114f, 152f, 152f, NEXT))) {
            val s = song(); cover(s, 8f, 8f, 144f, 112f, 15f)
            val p = Path().apply { addRoundRect(RectF(8f, 8f, 144f, 112f), 15f, 15f, Path.Direction.CW) }
            c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 44f, 0f, 112f, 0x00000000, 0xC8000000.toInt(), Shader.TileMode.CLAMP) })
            text(s.title, cx, 82f, 14.5f, -1, 700, maxW = 122f); text(s.artist, cx, 99f, 11.5f, 0xCCFFFFFF.toInt(), 500, maxW = 122f); keys(s, cx, 131f, .94f)
        },
        // The sleeve inside a ring that runs with the song.
        Mold(250f, 250f, Cuts.circle, zones = listOf(key(0f, 80f, 60f, 170f, PREV), key(60f, 60f, 190f, 190f, PLAY), key(190f, 80f, 250f, 170f, NEXT))) {
            val s = song(); d.said += s.title; arc(cx, cy, 113f, 0f, 360f, off, 9f); arc(cx, cy, 113f, -90f, 360 * s.part, acc, 9f); cover(s, 53f, 53f, 197f, 197f, 72f); prev(33f, cy, 30f); next(217f, cy, 30f)
        },
        Mold(152f, 152f, zones = listOf(key(0f, 0f, 152f, 152f, PLAY))) { val s = song(); d.said += s.title; play(s, cx, cy, 92f, ink) },
        Mold(152f, 152f, zones = listOf(key(0f, 50f, 50f, 108f, PREV), key(50f, 50f, 102f, 108f, PLAY), key(102f, 50f, 152f, 108f, NEXT))) {
            val s = song(); text(s.title, cx, 24f, 15f, weight = 600, maxW = 126f); text(s.artist, cx, 41f, 12.5f, dim, 400, maxW = 126f); prev(31f, 79f, 20f); disc(cx, 79f, 19f, acc); play(s, cx, 79f, 23f, onAcc); next(121f, 79f, 20f); capsule(14f, 111f, 138f, 140f, s.part)
        },
        Mold(152f, 152f, zones = listOf(key(0f, 46f, 50f, 98f, PREV), key(50f, 46f, 102f, 98f, PLAY), key(102f, 46f, 152f, 98f, NEXT))) {
            val s = song(); text(s.title, cx, 21f, 14f, weight = 600, maxW = 126f); text(s.artist, cx, 36f, 12f, weight = 400, maxW = 126f); for (q in listOf(31f, 121f)) glossDisc(q, 70f, 13f)
            prev(31f, 70f, 17f); disc(cx, 70f, 19f, acc); play(s, cx, 70f, 23f, onAcc); next(121f, 70f, 17f); dots(15f, 105f, 8.13f, 10.6f, 3.9f, 16, 64, Math.round(s.part * 64), acc)
        },
    )

    private const val WidgetGrey = 0x66FFFFFF
}

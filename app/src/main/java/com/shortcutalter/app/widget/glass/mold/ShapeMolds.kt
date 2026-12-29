package com.shortcutalter.app.widget.glass.mold

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.WidgetActions
import com.shortcutalter.app.widget.glass.WidgetArt
import com.shortcutalter.app.widget.glass.WidgetPhotos
import kotlin.math.PI

/** Photos, single apps, folders and people, each cut to a shape. */
internal object ShapeMolds {
    private val shapes: List<(Float, Float) -> Path> = listOf(
        Cuts.flower(6, .62f), Cuts.squircle(4.2), Cuts.arch, Cuts.leaf, Cuts.regular(3, 60f), Cuts.spool, Cuts.pebble, Cuts.drop, Cuts.regular(3, 34f),
        Cuts.regular(4, 40f), Cuts.polygon(34f, -112f to 0f, -60f to -84f, 60f to -84f, 112f to 0f, 60f to 84f, -60f to 84f), Cuts.regular(5, 44f), Cuts.regular(7, 40f),
        Cuts.wavy(8, .13), Cuts.wavy(8, .07), Cuts.wavy(4, .17, PI / 4), Cuts.wavy(6, .045), Cuts.wavy(7, .05), Cuts.wavy(9, .045), Cuts.wavy(12, .045), Cuts.flower(4, .72f, PI / 4),
        Cuts.flower(8, .42f), Cuts.star(12, .74f), Cuts.star(10, .80f, 16f), Cuts.petals(16, .13f), Cuts.petals(8, .24f), Cuts.flower(10, .36f), Cuts.flower(4, .55f), Cuts.pixels(12),
        Cuts.twoPills, Cuts.splash, Cuts.puddle, Cuts.discs(3), Cuts.discs(6), Cuts.chevronHeart, Cuts.regular(6, 22f), Cuts.hourglass, Cuts.heart, Cuts.circle, Cuts.wavy(5, .10),
    )

    /** Until a photo is picked: our own hills under a low sun. */
    private fun Pen.landscape() {
        c.drawRect(0f, 0f, w, h, fill(acc)); c.drawCircle(w * .74f, h * .27f, w * .11f, fill(0xFF17171A.toInt()))
        fun hill(color: Int, vararg p: Float) = c.drawPath(Path().apply { moveTo(p[0] * w, h); for (i in 2 until p.size step 4) quadTo(p[i] * w, p[i + 1] * h, p[i + 2] * w, p[i + 3] * h); close() }, fill(color))
        hill(0xFF3A3A3E.toInt(), .34f, 1f, .56f, .62f, .68f, .50f, .74f, .44f, .80f, .50f, .98f, .74f, 1.3f, 1f)
        hill(0xFF17171A.toInt(), -.3f, 1f, .10f, .56f, .28f, .38f, .36f, .30f, .44f, .38f, .66f, .66f, .92f, 1f)
    }

    private fun photo(cut: (Float, Float) -> Path) = Mold(152f, 152f, cut, flood = true) {
        d.said += d.s(R.string.glass_widget_photo_name)
        val b = d.config.photoPath.takeIf { it.isNotBlank() }?.let(WidgetPhotos::raw)
        if (b == null) landscape() else picture(b, Path().apply { addRect(0f, 0f, w, h, Path.Direction.CW) }, RectF(0f, 0f, w, h))
    }
    val photos = shapes.map(::photo)

    // ---- Apps -------------------------------------------------------------------------------

    private fun MoldData.app(i: Int): String? = apps.getOrNull(i)
    private fun open(slot: Int): (MoldData, Int) -> PendingIntent? = { m, code -> m.app(slot)?.let { p -> m.context.packageManager.getLaunchIntentForPackage(p) }?.let { PendingIntent.getActivity(m.context, code, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) } }
    private fun Pen.title(pkg: String): String = runCatching { d.context.packageManager.let { it.getApplicationLabel(it.getApplicationInfo(pkg, 0)).toString() } }.getOrDefault(pkg)

    /** An app's own icon as a disc, or a plus where none was picked. */
    private fun Pen.app(i: Int, x: Float, y: Float, size: Float) {
        val pkg = d.app(i)
        val b = pkg?.let { p -> runCatching { WidgetArt.discIcon(d.context.packageManager.getApplicationIcon(p), 132) }.getOrNull() }
        if (b == null) { line(x - size * .16f, y, x + size * .16f, y, dim, size * .07f); line(x, y - size * .16f, x, y + size * .16f, dim, size * .07f); return }
        d.said += title(pkg)
        c.drawBitmap(b, null, RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG))
    }

    val launchers = listOf(Cuts.tile, Cuts.squircle(4.2), Cuts.circle, Cuts.drop, Cuts.pixels(10), Cuts.wavy(4, .12, PI / 4), Cuts.wavy(8, .06), Cuts.star(8, .82f, 26f), Cuts.regular(3, 60f), Cuts.twoPills, Cuts.regular(5, 44f), Cuts.regular(4, 24f), Cuts.heart, Cuts.flower(6, .62f))
        .map { cut -> Mold(152f, 152f, cut, zones = listOf(Zone(0f, 0f, 152f, 152f, open(0)))) { app(0, cx, cy + if (cut === Cuts.heart) -6f else 0f, 66f) } } +
        Mold(152f, 72f, Cuts.slim, zones = listOf(Zone(0f, 0f, 152f, 72f, open(0)))) { text(d.app(0)?.let { title(it) } ?: d.s(R.string.glass_apps_empty), cx, cy, 20f, weight = 600, maxW = 128f) }

    /** A folder: glossy tiles where [slots] says, each opening its app. */
    private fun folder(w: Float, h: Float, slots: List<RectF>, glossy: Boolean) = Mold(w, h, zones = slots.mapIndexed { i, b -> Zone(b.left - 2, b.top - 2, b.right + 2, b.bottom + 2, open(i)) }) {
        slots.forEachIndexed { i, b -> val q = b.width() * .2f; if (glossy) gloss(b.left, b.top, b.right, b.bottom, q) else rr(b.left, b.top, b.right, b.bottom, q, well); app(i, b.centerX(), b.centerY(), b.width() * .62f) }
    }
    private fun grid(l: Float, t: Float, cols: Int, rows: Int, size: Float, gap: Float) = (0 until rows * cols).map { i -> val x = l + (i % cols) * (size + gap); val y = t + (i / cols) * (size + gap); RectF(x, y, x + size, y + size) }
    val folders = listOf(
        folder(152f, 152f, grid(11f, 11f, 2, 2, 60f, 10f), true),
        folder(300f, 128f, grid(13f, 13f, 5, 2, 47f, 9.7f), true),
        folder(152f, 152f, grid(12f, 12f, 3, 3, 37f, 8.5f), true),
        folder(152f, 152f, grid(12f, 12f, 2, 1, 60f, 8f) + grid(12f, 80f, 4, 2, 27f, 6.6f), true),
        folder(152f, 152f, grid(12f, 12f, 1, 2, 60f, 8f) + grid(80f, 12f, 2, 4, 27f, 6.6f), true),
        folder(330f, 76f, grid(12f, 12f, 5, 1, 52f, 11.5f), true),
        folder(152f, 152f, grid(11f, 11f, 2, 2, 60f, 10f), false),
        folder(300f, 128f, grid(13f, 13f, 5, 2, 47f, 9.7f), false),
        folder(152f, 152f, grid(12f, 12f, 3, 3, 37f, 8.5f), false),
        folder(152f, 152f, grid(12f, 12f, 2, 1, 60f, 8f) + grid(12f, 80f, 4, 2, 27f, 6.6f), false),
        // Rounds of different cuts, as if spilled from a pocket.
        Mold(152f, 152f, zones = listOf(Zone(4f, 74f, 78f, 148f, open(0)), Zone(78f, 74f, 112f, 110f, open(1)), Zone(112f, 74f, 148f, 110f, open(2)), Zone(78f, 110f, 112f, 148f, open(3)), Zone(112f, 110f, 148f, 148f, open(4)))) {
            left(d.s(R.string.mold_my_apps), 14f, 28f, 25f, weight = 700); left(d.s(R.string.mold_my_apps_line), 14f, 53f, 12.5f, weight = 600)
            c.drawPath(Cuts.wavy(12, .05)(62f, 62f).apply { offset(9f, 80f) }, fill(well)); app(0, 40f, 111f, 36f)
            val spots = listOf(Triple(95f, 95f, Cuts.squircle(5.0)), Triple(129f, 95f, Cuts.wavy(7, .04)), Triple(95f, 128f, Cuts.wavy(4, .12, PI / 4)), Triple(129f, 128f, Cuts.circle))
            spots.forEachIndexed { i, (x, y, cut) -> val p = cut(29f, 29f).apply { offset(x - 14.5f, y - 14.5f) }; if (i == 1 || i == 2) body(p, acc) else c.drawPath(p, fill(well)); app(i + 1, x, y, 19f) }
        },
    )

    // ---- People -----------------------------------------------------------------------------

    private class Person(val name: String, val number: String)
    private fun MoldData.person(i: Int): Person? = config.contacts.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { Person(it.substringBefore('\u001F').ifBlank { it.substringAfter('\u001F') }, it.substringAfter('\u001F', "")) }
        ?: if (preview) Person(context.resources.getStringArray(R.array.mold_people)[i % 4], "") else null
    private fun call(i: Int, sms: Boolean = false): (MoldData, Int) -> PendingIntent? = { d, code -> d.person(i)?.number?.takeIf { it.isNotBlank() }?.let { WidgetActions.reach(d.context, it, sms, code) } }
    private fun Pen.who(i: Int) = d.person(i)?.name ?: d.s(R.string.glass_contacts_empty)
    private fun Pen.initials(i: Int) = d.person(i)?.name?.split(' ')?.filter { it.isNotBlank() }?.take(if (d.arabic) 1 else 2)?.joinToString("") { it.take(1) } ?: "+"
    private fun Pen.round(icon: Int, x: Float, y: Float, r: Float, lit: Boolean) { disc(x, y, r, if (lit) acc else well); icon(icon, x, y, r * .95f, if (lit) onAcc else ink) }

    val contacts = listOf(
        Mold(152f, 152f, zones = listOf(Zone(0f, 82f, 76f, 152f, call(0)), Zone(76f, 82f, 152f, 152f, call(0, true)))) { gloss(11f, 11f, 141f, 74f, 31.5f); text(who(0), cx, 42.5f, 18f, weight = 700, maxW = 108f); round(R.drawable.symf_call, 42.5f, 110f, 31f, true); round(R.drawable.symf_chat, 109.5f, 110f, 31f, false) },
        Mold(152f, 152f, zones = listOf(Zone(82f, 0f, 152f, 76f, call(0, true)), Zone(82f, 76f, 152f, 152f, call(0)))) {
            gloss(11f, 13f, 74f, 139f, 31.5f); para(who(0), 15f, cy, 55f, 16.5f, weight = 700, lines = 3); round(R.drawable.symf_chat, 110f, 44f, 30.5f, false); round(R.drawable.symf_call, 110f, 108.5f, 30.5f, true)
        },
        Mold(152f, 152f, zones = listOf(Zone(0f, 100f, 76f, 152f, call(0, true)), Zone(76f, 100f, 152f, 152f, call(0)))) {
            text(who(0), cx, 62f, 24f, weight = 700, maxW = 126f); rr(10f, 108f, 73f, 142f, 17f, acc); rr(79f, 108f, 142f, 142f, 17f, well); icon(R.drawable.symf_chat, 41.5f, 125f, 20f, onAcc); icon(R.drawable.symf_call, 110.5f, 125f, 20f)
        },
        Mold(152f, 72f, Cuts.pill, zones = listOf(Zone(0f, 0f, 152f, 72f, call(0)))) { disc(35f, cy, 25f, acc); icon(R.drawable.symf_call, 35f, cy, 27f, onAcc); text(who(0), 104f, cy, 19f, weight = 700, maxW = 76f) },
        Mold(152f, 72f, Cuts.pill, zones = listOf(Zone(0f, 0f, 152f, 72f, call(0, true)))) { disc(35f, cy, 25f, acc); icon(R.drawable.symf_chat, 35f, cy, 25f, onAcc); text(who(0), 104f, cy, 19f, weight = 700, maxW = 76f) },
        Mold(152f, 152f, zones = (0..3).map { i -> Zone(76f * (i % 2), 76f * (i / 2), 76f * (i % 2) + 76f, 76f * (i / 2) + 76f, call(i)) }) {
            for (i in 0..3) { val l = 11f + 67f * (i % 2); val t = 11f + 67f * (i / 2); if (i == 0) rr(l, t, l + 63f, t + 63f, 13f, acc) else gloss(l, t, l + 63f, t + 63f, 13f); val col = if (i == 0) onAcc else ink; text(initials(i), l + 31.5f, t + 25f, 22f, col, 700); text(who(i).substringBefore(' '), l + 31.5f, t + 49f, 10.5f, col, 600, maxW = 54f) }
        },
    )
}

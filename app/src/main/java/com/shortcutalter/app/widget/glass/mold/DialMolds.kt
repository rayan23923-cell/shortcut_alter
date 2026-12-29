package com.shortcutalter.app.widget.glass.mold

import android.graphics.Path
import android.graphics.RectF
import com.shortcutalter.app.widget.glass.WidgetArt

/** Dials with hands, each with its own way of marking the hours. */
internal object DialMolds {
    private const val S = 250f
    private fun round(draw: Pen.() -> Unit) = Mold(S, S, Cuts.circle, draw = draw)
    private fun square(draw: Pen.() -> Unit) = Mold(S, S, draw = draw)

    /** Marks from [from] to [to] of the radius at every [step] degrees. */
    private fun Pen.ticks(step: Float, from: Float, to: Float, width: Float, color: Int, skip: (Int) -> Boolean = { false }) {
        var i = 0
        while (i * step < 360f) { val a = i * step; if (!skip(i)) line(px(cx, a, from * 125), py(cy, a, from * 125), px(cx, a, to * 125), py(cy, a, to * 125), color, width); i++ }
    }
    private fun Pen.around(n: Int, r: Float, draw: Pen.(Int, Float, Float, Float) -> Unit) { for (i in 0 until n) { val a = 360f * i / n; draw(i, px(cx, a, r * 125), py(cy, a, r * 125), a) } }
    private fun Pen.turned(x: Float, y: Float, a: Float, draw: Pen.() -> Unit) { c.save(); c.rotate(a, x, y); draw(); c.restore() }
    private fun hour(i: Int) = if (i == 0) 12 else i
    private val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    /** Words on a dial are shapes: always in the dial's own face. */
    private fun Pen.serif() = font(com.shortcutalter.app.R.font.digits_06)

    private fun Pen.spark(x: Float, y: Float, r: Float, color: Int) = c.drawPath(Path().apply {
        moveTo(x, y - r); quadTo(x, y, x + r * .6f, y); quadTo(x, y, x, y + r); quadTo(x, y, x - r * .6f, y); quadTo(x, y, x, y - r); close()
    }, fill(color))
    private fun Pen.heart(x: Float, y: Float, r: Float, color: Int) = c.drawPath(Cuts.heart(2 * r, 2 * r).apply { offset(x - r, y - r) }, fill(color))

    val all = listOf(
        // A square dial: marks run along its sides.
        square {
            for (i in 0 until 60) {
                val a = i * 6f; val vx = px(0f, a, 1f); val vy = py(0f, a, 1f); val k = 1 / maxOf(kotlin.math.abs(vx), kotlin.math.abs(vy))
                val big = i % 5 == 0; if (big && i % 15 == 0) continue
                val o = 112f * k; val n = (if (big) 92f else 105f) * k
                line(cx + vx * n, cy + vy * n, cx + vx * o, cy + vy * o, if (big) ink else dim, if (big) 2f else 1f)
            }
            text("12", cx, 58f, 29f, weight = 500); text("6", cx, 193f, 29f, weight = 500); text("3", 196f, cy, 29f, weight = 500); text("9", 54f, cy, 29f, weight = 500)
            hands(cx, cy, 118f, Hands.LIT)
        },
        // Four marks and nothing more.
        square { ticks(90f, .68f, .9f, 5f, off); hands(cx, cy, 118f, Hands.LIT) },
        round { ticks(6f, .87f, .94f, 1.8f, dim); around(12, .70f) { i, x, y, _ -> text("${hour(i)}", x, y, 25f, weight = 600) }; hands(cx, cy, 122f, Hands.LIT) },
        round {
            around(60, .86f) { i, x, y, _ -> c.drawCircle(x, y, if (i % 15 == 0) 7.6f else if (i % 5 == 0) 4.2f else 1.7f, fill(ink)) }
            for (q in 0 until 4) for (k in 1..2) c.drawCircle(px(cx, q * 90f, (.86f - k * .13f) * 125), py(cy, q * 90f, (.86f - k * .13f) * 125), 2.8f, fill(ink))
            hands(cx, cy, 122f, Hands.LIT)
        },
        round { around(48, .87f) { _, x, y, a -> turned(x, y, a) { heart(x, y, 6.2f, ink) } }; hands(cx, cy, 122f, Hands.LIT) },
        // Bare glass.
        round { hands(cx, cy, 122f, Hands.HOLLOW) },
        round {
            around(12, .72f) { i, x, y, a ->
                when {
                    i == 0 -> body(Path().apply { moveTo(x - 15f, y - 12f); lineTo(x + 15f, y - 12f); lineTo(x, y + 16f); close() }, acc)
                    i % 3 == 0 -> turned(x, y, a) { rr(x - 10f, y - 20f, x + 10f, y + 20f, 10f, ink) }
                    else -> c.drawCircle(x, y, 11.5f, fill(off))
                }
            }
            hands(cx, cy, 122f, Hands.LIT)
        },
        round { ticks(6f, .86f, .93f, 1.6f, off); ticks(30f, .80f, .93f, 2.6f, dim); around(12, .66f) { i, x, y, a -> turned(x, y, if (a in 91f..269f) a + 180 else a) { text("${hour(i)}", x, y, 17f, dim, 500) } }; hands(cx, cy, 122f, Hands.HOLLOW) },
        round { around(12, .76f) { i, x, y, a -> turned(x, y, a) { text(ROMAN[i], x, y, 27f, off, 600, face = android.graphics.Typeface.SERIF) } }; ticks(30f, .93f, .945f, 3f, off); hands(cx, cy, 122f, Hands.HOLLOW) },
        // Numerals so large that they lean on one another.
        square { around(12, .72f) { i, x, y, a -> turned(x, y, a) { text("${hour(i)}", x, y, 56f, off, face = serif()) } }; hands(cx, cy, 118f, Hands.HOLLOW) },
        round {
            val f = font(com.shortcutalter.app.R.font.digits_14)
            text("12", cx, 46f, 74f, off, face = f); text("06", cx, 206f, 74f, off, face = f)
            for ((s, x) in listOf("9" to 58f, "3" to 194f)) { c.save(); c.scale(1.25f, 1.7f, x, cy); text(s, x, cy, 100f, off, face = f); c.restore() }
            hands(cx, cy, 122f, Hands.HOLLOW)
        },
        round { ticks(6f, .84f, .93f, 1.2f, dim) { it % 5 == 0 }; ticks(30f, .74f, .93f, 1.9f, ink); hands(cx, cy, 122f, Hands.LIT) },
        round { ticks(30f, .70f, .92f, 1.6f, ink); around(12, .95f) { _, x, y, _ -> c.drawCircle(x, y, 1.8f, fill(ink)) }; hands(cx, cy, 122f, Hands.LIT) },
        // Numerals that stand on the rim.
        round { around(12, .82f) { i, x, y, a -> turned(x, y, a) { text("${hour(i)}", x, y, 28f, weight = 700) } }; hands(cx, cy, 122f, Hands.LIT) },
        round { around(48, .85f) { i, x, y, a -> val main = i % 12 == 0; turned(x, y, a) { spark(x, y, if (main) 12f else 10f, if (main) acc else off) } }; hands(cx, cy, 122f, Hands.LIT) },
        round { ticks(30f, .66f, .90f, 3.4f, ink) { it == 0 }; hands(cx, cy, 122f, Hands.HOLLOW) },
        round { ticks(30f, .70f, .90f, 6f, ink); hands(cx, cy, 122f, Hands.LIT) },
        round { around(12, .80f) { i, x, y, a -> turned(x, y, a) { heart(x, y, 11f, if (i == 0) acc else off) } }; hands(cx, cy, 122f, Hands.BATON) },
    )
}

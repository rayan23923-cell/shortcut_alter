package com.shortcutalter.app.widget.glass

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.shortcutalter.app.widget.glass.mold.MoldData
import com.shortcutalter.app.widget.glass.mold.Molds
import com.shortcutalter.app.widget.glass.mold.Pen
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The drawn designs ([Molds]) as pictures (WAMID_SHOTS=1), one file each, and a check that none comes out empty. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoldShotTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun shoot(tag: String) {
        shadowOf(context.getSystemService(BatteryManager::class.java)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY, 68)
        val keep = System.getenv("WAMID_SHOTS") == "1"
        val dir = File("build/widget-shots/molds-$tag").apply { mkdirs() }
        val d = context.resources.displayMetrics.density
        val empty = mutableListOf<String>()
        GlassWidgetKind.entries.forEach { kind ->
            Molds.of(kind).forEachIndexed { i, m ->
                val k = if (m.w > 200 && m.w / m.h > 1.3f) 330f / m.w else 160f / maxOf(m.w, m.h)
                val w = (m.w * k).toInt() + 10; val h = (m.h * k).toInt() + 10
                val config = GlassWidgetConfig(style = GlassPalette.finishes.first().style, layout = kind.molded + i)
                val v = GlassWidgetRenderer.render(context, kind, 7, config, preview = true, size = w to h).apply(context, FrameLayout(context))
                v.measure(View.MeasureSpec.makeMeasureSpec((w * d).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((h * d).toInt(), View.MeasureSpec.EXACTLY))
                v.layout(0, 0, (w * d).toInt(), (h * d).toInt())
                val b = Bitmap.createBitmap((w * d).toInt(), (h * d).toInt(), Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
                if ((0 until b.width step 7).all { b.getPixel(it, b.height / 2) == 0 }) empty += "$kind-$i"
                if (keep) File(dir, "$kind-$i.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        assertTrue("Nothing drawn: $empty", empty.isEmpty())
    }

    @Test @Config(sdk = [30], application = Application::class, qualifiers = "en-w411dp-h891dp-night-xhdpi")
    fun `every drawn design draws something`() = shoot("en")

    @Test @Config(sdk = [30], application = Application::class, qualifiers = "ar-rIQ-w411dp-h891dp-night-xhdpi")
    fun `the drawn designs in Arabic`() { assumeTrue(System.getenv("WAMID_SHOTS") == "1"); shoot("ar") }

    /** Small print stays readable from arm's length: nothing under [SMALLEST] dp on a widget of the usual size. */
    private fun readable() {
        val small = GlassWidgetKind.entries.flatMap { kind ->
            Molds.of(kind).mapIndexedNotNull { i, m ->
                val dp = if (m.w > 200 && m.w / m.h > 1.3f) 330f / m.w else 160f / maxOf(m.w, m.h)
                val data = MoldData(context, GlassWidgetConfig(style = GlassPalette.finishes.first().style, layout = kind.molded + i), 7, preview = true)
                val pen = Pen(Canvas(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)), data, -1, 0xFFC6FF00.toInt(), m.w, m.h)
                m.draw(pen)
                (data.smallest * dp).takeIf { it < SMALLEST }?.let { "$kind-$i %.1f dp \"%s\"".format(it, data.smallestText) }
            }
        }
        assertTrue("Too small to read:\n" + small.joinToString("\n"), small.isEmpty())
    }

    @Test @Config(sdk = [30], application = Application::class, qualifiers = "en-w411dp-h891dp-night-xhdpi")
    fun `nothing is written too small`() = readable()

    @Test @Config(sdk = [30], application = Application::class, qualifiers = "ar-rIQ-w411dp-h891dp-night-xhdpi")
    fun `nothing is written too small in Arabic`() = readable()

    private companion object { const val SMALLEST = 9f }
}

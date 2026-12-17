package com.shortcutalter.app.widget.glass

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.shortcutalter.app.player.PlayerState
import com.shortcutalter.app.player.Track
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the media and sound-effect widget designs onto a wallpaper-like background and
 * saves one contact sheet (build/widget-shots/widget-sound.png) that CI uploads, so the
 * designs can be looked at without a phone. Never fails the build: it only produces pictures.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ar-w411dp-h891dp-xhdpi")
class WidgetScreenshotTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun draw(kind: GlassWidgetKind, layout: Int, finish: Int, wDp: Int, hDp: Int): Bitmap {
        val d = context.resources.displayMetrics.density
        val design = WidgetDesigns.all.first { it.kind == kind && it.layout == layout && it.finish == GlassPalette.finishes[finish] }
        val views = GlassWidgetRenderer.render(context, kind, 7, design.config(), preview = false)
        val parent = FrameLayout(context)
        val v = views.apply(context, parent)
        val w = (wDp * d).toInt()
        val h = (hDp * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        return bmp
    }

    @Test
    fun `media and sound widgets contact sheet`() {
        runCatching {
            PlayerState.update {
                it.copy(queue = listOf(Track("content://demo/1", "أغنية تجريبية"), Track("content://demo/2", "b")), index = 0,
                    playing = true, active = true, positionMs = 72_000, durationMs = 215_000)
            }
            val shots = mutableListOf<Pair<Bitmap, Int>>() // bitmap, finish index
            val sizes = mapOf(0 to (320 to 150), 1 to (320 to 90), 2 to (320 to 180), 3 to (320 to 170), 4 to (320 to 140),
                5 to (320 to 80), 6 to (320 to 140), 7 to (320 to 260))
            for ((layout, size) in sizes) shots += draw(GlassWidgetKind.MEDIA, layout, 0, size.first, size.second) to 0
            for ((layout, size) in sizes) shots += draw(GlassWidgetKind.MEDIA, layout, 2, size.first, size.second) to 2
            shots += draw(GlassWidgetKind.SOUNDFX, 0, 0, 320, 230) to 0
            shots += draw(GlassWidgetKind.SOUNDFX, 1, 0, 320, 250) to 0
            shots += draw(GlassWidgetKind.SOUNDFX, 0, 2, 320, 230) to 2
            shots += draw(GlassWidgetKind.SOUNDFX, 1, 2, 320, 250) to 2

            val d = context.resources.displayMetrics.density
            val gap = (16 * d).toInt()
            val colW = shots.maxOf { it.first.width }
            // Two columns: finish 0 left, finish 2 right.
            val left = shots.filter { it.second == 0 }.map { it.first }
            val right = shots.filter { it.second == 2 }.map { it.first }
            val colH = { l: List<Bitmap> -> l.sumOf { it.height + gap } + gap }
            val sheet = Bitmap.createBitmap(colW * 2 + gap * 3, maxOf(colH(left), colH(right)), Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet)
            c.drawRect(0f, 0f, sheet.width.toFloat(), sheet.height.toFloat(), Paint().apply {
                shader = LinearGradient(0f, 0f, sheet.width.toFloat(), sheet.height.toFloat(),
                    intArrayOf(0xFF2E4A62.toInt(), 0xFF5B4B73.toInt(), 0xFF9A6A55.toInt()), null, Shader.TileMode.CLAMP)
            })
            for ((ci, col) in listOf(left, right).withIndex()) {
                var y = gap
                for (b in col) {
                    c.drawBitmap(b, (gap + ci * (colW + gap)).toFloat(), y.toFloat(), null)
                    y += b.height + gap
                }
            }
            val out = File("build/widget-shots").apply { mkdirs() }
            File(out, "widget-sound.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            println("widget sheet: ${sheet.width}x${sheet.height}")
        }.onFailure { println("widget screenshots skipped: $it") }
        PlayerState.update { PlayerState.State() }
    }
}

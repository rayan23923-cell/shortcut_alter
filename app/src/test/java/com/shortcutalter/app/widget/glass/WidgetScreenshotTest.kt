package com.shortcutalter.app.widget.glass

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
import com.shortcutalter.app.player.NowPlayingPane
import com.shortcutalter.app.player.PlayerState
import com.shortcutalter.app.player.Track
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws widget designs (and the player screen) onto a wallpaper-like background and saves
 * contact sheets under build/widget-shots that CI prints and uploads, so designs can be
 * reviewed without a phone. Never fails the build: it only produces pictures.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ar-w411dp-h891dp-night-xhdpi")
class WidgetScreenshotTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun demoTrack() {
        PlayerState.update {
            it.copy(queue = listOf(Track("content://demo/1", "أغنية تجريبية"), Track("content://demo/2", "مقطع ثاني"), Track("content://demo/3", "تلاوة")),
                index = 0, playing = true, active = true, positionMs = 72_000, durationMs = 215_000)
        }
    }

    @After fun reset() = PlayerState.update { PlayerState.State() }

    private fun draw(kind: GlassWidgetKind, layout: Int, finish: String, wDp: Int, hDp: Int, preview: Boolean = false): Bitmap {
        val d = context.resources.displayMetrics.density
        val style = GlassPalette.finishes.first { it.key == finish }.style
        val views = GlassWidgetRenderer.render(context, kind, 7, GlassWidgetConfig(style = style, layout = layout), preview = preview)
        val v = views.apply(context, FrameLayout(context))
        return snap(v, (wDp * d).toInt(), (hDp * d).toInt())
    }

    private fun snap(v: View, w: Int, h: Int): Bitmap {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        return bmp
    }

    /** Lays [columns] out side by side over a gradient and writes build/widget-shots/[name]. */
    private fun sheet(name: String, columns: List<List<Bitmap>>) {
        val d = context.resources.displayMetrics.density
        val gap = (16 * d).toInt()
        val colW = columns.flatten().maxOf { it.width }
        val height = columns.maxOf { col -> col.sumOf { it.height + gap } } + gap
        val out = Bitmap.createBitmap(colW * columns.size + gap * (columns.size + 1), height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, out.width.toFloat(), out.height.toFloat(),
                intArrayOf(0xFF283E8C.toInt(), 0xFF4B3A8F.toInt(), 0xFF1F6FB2.toInt(), 0xFF9A6A55.toInt()), null, Shader.TileMode.CLAMP)
        })
        columns.forEachIndexed { ci, col ->
            var y = gap
            col.forEach { b ->
                c.drawBitmap(b, (gap + ci * (colW + gap) + (colW - b.width) / 2).toFloat(), y.toFloat(), null)
                y += b.height + gap
            }
        }
        val dir = File("build/widget-shots").apply { mkdirs() }
        File(dir, name).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("sheet $name: ${out.width}x${out.height}")
    }

    @Test fun `todo checklist designs`() = runCatching {
        val d = context.resources.displayMetrics.density
        fun shot(layout: Int, style: GlassWidgetStyle) = snap(
            GlassWidgetRenderer.render(context, GlassWidgetKind.TODO, 7, GlassWidgetConfig(style = style, layout = layout), preview = true)
                .apply(context, FrameLayout(context)),
            (300 * d).toInt(), (250 * d).toInt(),
        )
        val glass = GlassPalette.finishes.first { it.key == "frost" }.style
        val lemon = GlassPalette.noteStyle(GlassPalette.noteColors[1].argb)
        val night = GlassPalette.noteStyle(GlassPalette.noteColors.last().argb)
        sheet("widget-todo.png", listOf(
            (0..2).map { shot(it, glass) },
            (0..2).map { shot(it, lemon) },
            (0..2).map { shot(it, night) },
        ))
    }.onFailure { println("todo screenshots skipped: $it") }.let { }

    @Test fun `clock designs`() = runCatching {
        val sizes = listOf(170 to 170, 170 to 170, 170 to 170, 340 to 160, 340 to 150, 340 to 150, 170 to 150, 170 to 170)
        val col = { finish: String -> sizes.mapIndexed { i, (w, h) -> draw(GlassWidgetKind.CLOCK, i, finish, w, h) } }
        sheet("widget-clocks.png", listOf(col("smoke"), col("mist")))
    }.onFailure { println("clock screenshots skipped: $it") }.let { }

    @Test fun `media and sound widgets`() = runCatching {
        val sizes = listOf(320 to 150, 320 to 90, 320 to 180, 320 to 170, 320 to 140, 320 to 80, 320 to 140, 320 to 260)
        val col = { finish: String ->
            sizes.mapIndexed { i, (w, h) -> draw(GlassWidgetKind.MEDIA, i, finish, w, h) } +
                listOf(draw(GlassWidgetKind.SOUNDFX, 0, finish, 320, 230), draw(GlassWidgetKind.SOUNDFX, 1, finish, 320, 250))
        }
        sheet("widget-sound.png", listOf(col("smoke"), col("frost")))
    }.onFailure { println("sound screenshots skipped: $it") }.let { }

    @Test fun `weather widgets`() = runCatching {
        val sizes = listOf(170 to 170, 340 to 180, 340 to 260, 340 to 240, 340 to 240)
        val col = { finish: String -> sizes.mapIndexed { i, (w, h) -> draw(GlassWidgetKind.WEATHER, i, finish, w, h, preview = true) } }
        sheet("widget-weather.png", listOf(col("smoke"), col("frost")))
    }.onFailure { println("weather screenshots skipped: $it") }.let { }

    @Test fun `launcher widgets`() = runCatching {
        val col = { finish: String ->
            listOf(
                draw(GlassWidgetKind.SEARCH, 0, finish, 340, 64, preview = true),
                draw(GlassWidgetKind.SEARCH, 1, finish, 340, 140, preview = true),
                draw(GlassWidgetKind.WORLDCLOCK, 0, finish, 340, 230, preview = true),
                draw(GlassWidgetKind.WORLDCLOCK, 1, finish, 340, 140, preview = true),
                draw(GlassWidgetKind.ALARM, 0, finish, 170, 150, preview = true),
                draw(GlassWidgetKind.ALARM, 1, finish, 340, 100, preview = true),
            )
        }
        sheet("widget-launcher.png", listOf(col("smoke"), col("frost")))
    }.onFailure { println("launcher screenshots skipped: $it") }.let { }

    @Test fun `player screen`() = runCatching {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { ShortcutAlterTheme { NowPlayingPane() } }
        shadowOf(Looper.getMainLooper()).idle()
        val d = context.resources.displayMetrics.density
        val root = activity.window.decorView
        val shot = snap(root, (411 * d).toInt(), (891 * d).toInt())
        sheet("player.png", listOf(listOf(shot)))
    }.onFailure { println("player screenshot skipped: $it") }.let { }
}

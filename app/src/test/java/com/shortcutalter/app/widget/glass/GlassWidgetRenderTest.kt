package com.shortcutalter.app.widget.glass

import android.app.Application
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Renders every design in the library and inflates it exactly as a launcher does
 * (RemoteViews.apply), so a layout the widget host can't inflate, or an action aimed at
 * the wrong view type, fails here instead of showing "Can't load widget" on a phone.
 */
@RunWith(RobolectricTestRunner::class)
// Android 11 too: some calls that restyle a widget only exist, or are only allowed, later.
@Config(sdk = [30, 34], application = Application::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) // The drawn designs use more of Path than the legacy shadow knows.
class GlassWidgetRenderTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun check(preview: Boolean): List<String> {
        val failures = mutableListOf<String>()
        WidgetDesigns.all.forEach { design ->
            for (lightText in listOf(true, false)) {
                val config = design.config().let { it.copy(style = it.style.copy(lightText = lightText)) }
                runCatching {
                    val views = GlassWidgetRenderer.render(context, design.kind, 42, config, preview)
                    views.apply(context, FrameLayout(context))
                }.onFailure { e ->
                    failures += "${design.id} light=$lightText preview=$preview: ${e.javaClass.simpleName}: ${e.message} " +
                        (e.cause?.let { "<- ${it.javaClass.simpleName}: ${it.message}" } ?: "") +
                        " @ ${e.stackTrace.take(4).joinToString(" | ")}"
                }
            }
        }
        return failures
    }

    @Test
    fun `every widget design renders and inflates`() {
        val failures = check(preview = false) + check(preview = true)
        assertTrue("${failures.size} failures:\n" + failures.distinct().take(40).joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `every design inflates in every Arabic font`() {
        val failures = mutableListOf<String>()
        val res = context.resources
        WidgetFonts.all.forEachIndexed { i, font ->
            // The drawn designs share one layout whatever the font, so one font covers them all.
            WidgetDesigns.all.filter { it.kind != GlassWidgetKind.DOCK && it.finish == GlassPalette.finishes.first() && (i == 1 || it.layout < it.kind.molded) }.forEach { design ->
                val config = design.config().copy(fontKey = font.key)
                runCatching {
                    GlassWidgetRenderer.render(context, design.kind, 42, config, preview = true).apply(context, FrameLayout(context))
                }.onFailure { e -> failures += "${design.id} font=${font.key}: ${e.javaClass.simpleName}: ${e.message}" }
            }
            // The build must have generated this font's copy of the layouts.
            @Suppress("DiscouragedApi")
            val id = res.getIdentifier("widget_g_date_0__" + res.getResourceEntryName(font.res), "layout", context.packageName)
            if (id == 0) failures += "missing generated layouts for ${font.key}"
        }
        assertTrue("${failures.size} failures:\n" + failures.distinct().take(40).joinToString("\n"), failures.isEmpty())
    }

    @Test fun `the wheel clock's neighbours are whole minutes away`() {
        listOf(180 to "GMT+03:00", 181 to "GMT+03:01", 178 to "GMT+02:58", -1 to "GMT-00:01", 0 to "GMT+00:00").forEach { (minutes, id) ->
            org.junit.Assert.assertEquals(id, GlassWidgetRenderer.wheelZone(minutes))
            org.junit.Assert.assertEquals(minutes * 60_000, java.util.TimeZone.getTimeZone(id).rawOffset)
        }
    }

    @Test fun `a poster keeps every word in order`() {
        listOf("ومن يتوكل على الله فهو حسبه", "Go", "one two three", "a b c d e f g h i j k", "  spaced   out  ").forEach { text ->
            val lines = WidgetArt.posterLines(text)
            org.junit.Assert.assertEquals(text.trim().split(Regex("\\s+")), lines.flatMap { it.split(" ") })
            assertTrue(lines.size <= 5 && lines.none { it.isBlank() })
        }
    }
}

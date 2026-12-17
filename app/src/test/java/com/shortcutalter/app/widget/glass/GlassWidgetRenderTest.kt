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
@Config(sdk = [34], application = Application::class)
class GlassWidgetRenderTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun check(preview: Boolean): List<String> {
        val failures = mutableListOf<String>()
        // The dock reads the app's shortcut repository (needs the real Application), so
        // only its layouts are covered here, through the design-independent inflate below.
        WidgetDesigns.all.filter { it.kind != GlassWidgetKind.DOCK }.forEach { design ->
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
}

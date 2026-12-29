package com.shortcutalter.app.widget.glass

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** One look for all widgets, and the few that keep their own. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class WidgetLookTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val red = 0xFFFF0000.toInt()

    @Test fun `every widget follows the studio except one with its own look`() {
        val store = GlassWidgetStore(app)
        store.save(5, GlassWidgetConfig(layout = 3, text = "hi"))
        store.save(6, GlassWidgetConfig(style = GlassPalette.noteStyle(GlassPalette.noteColors[1].argb), ownLook = true))
        WidgetStudio.set(app, WidgetLook(GlassWidgetStyle(accent = red), "cairo", shape = 2))
        store.get(5).let {
            assertEquals(red, it.style.accent); assertEquals("cairo", it.fontKey); assertEquals(2, it.shape)
            assertEquals(3, it.layout); assertEquals("hi", it.text)
        }
        assertEquals(GlassPalette.noteColors[1].argb, store.get(6).style.tint)
        assertEquals("a widget placed later", red, store.get(99).style.accent)
    }

    @Test fun `the first look is the commonest one already at home`() {
        val store = GlassWidgetStore(app)
        val night = GlassPalette.finishes.first { it.key == "night" }.style
        listOf(1, 2).forEach { id ->
            app.getSharedPreferences("glass_widgets", 0).edit().putInt("$id.tint", night.tint).putInt("$id.opacity", night.opacity)
                .putBoolean("$id.lightText", night.lightText).putInt("$id.accent", night.accent).commit()
        }
        store.save(3, GlassWidgetConfig(style = GlassWidgetStyle(accent = red)))
        assertEquals(WidgetLook(night), store.commonLook())
    }

    @Test fun `the old default look becomes dark glass, a chosen one stays`() {
        val frost = GlassPalette.finishes.first { it.key == "frost" }.style
        val prefs = app.getSharedPreferences("widget_studio", 0)
        prefs.edit().clear().putInt("tint", frost.tint).putInt("opacity", frost.opacity).putBoolean("light", true)
            .putInt("accent", frost.accent).putString("font", "cairo").commit()
        assertEquals(WidgetLook().copy(fontKey = "cairo"), WidgetStudio.read(app))
        prefs.edit().putInt("accent", red).commit()
        assertEquals(red, WidgetStudio.read(app).style.accent)
        prefs.edit().putInt("accent", frost.accent).putBoolean("dark_glass", true).commit()
        assertEquals(frost, WidgetStudio.read(app).style)
    }

    @Test fun `a heart keeps a design and a second one drops it`() {
        val design = WidgetDesigns.of(GlassWidgetKind.CLOCK).first()
        assertEquals(true, WidgetFavorites.has(WidgetFavorites.toggle(app, design), design))
        assertEquals(false, WidgetFavorites.has(WidgetFavorites.toggle(app, design), design))
    }
}

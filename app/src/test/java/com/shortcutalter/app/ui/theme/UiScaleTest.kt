package com.shortcutalter.app.ui.theme

import android.app.Application
import android.app.Dialog
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 34], application = Application::class, qualifiers = "w360dp-h800dp-320dpi")
class UiScaleTest {
    class Screen : ScaledActivity()

    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun open() = Robolectric.buildActivity(Screen::class.java).setup()

    @Test fun `normal size changes nothing`() {
        assertNull(UiScale.overrideFor(Configuration(app.resources.configuration), UiSizes.Normal))
        assertNull(UiScale.overrideFor(Configuration(app.resources.configuration), UiSizes(icons = 80)))
        assertEquals(app.resources.displayMetrics.density, open().get().resources.displayMetrics.density, 0f)
    }

    @Test fun `each size is independent of the others`() {
        val real = app.resources.displayMetrics.density
        UiScale.set(app, UiSizes(text = 90, icons = 120, elements = 80))
        val r = open().get().resources
        assertEquals(real * 0.8f, r.displayMetrics.density, 0.01f)
        assertEquals("text", real * 0.9f, r.displayMetrics.density * r.configuration.fontScale, 0.01f)
        assertEquals("icons", real * 1.2f, r.displayMetrics.density * UiScale.get(app).iconFactor, 0.01f)
    }

    @Test fun `the window keeps its width in pixels`() {
        UiScale.set(app, UiSizes(elements = 80))
        val c = open().get().resources.configuration
        assertEquals(450, c.screenWidthDp)
        assertEquals(256, c.densityDpi)
    }

    @Test fun `dialogs follow, the application and its widgets do not`() {
        val real = app.resources.displayMetrics.density
        UiScale.set(app, UiSizes(elements = 80))
        assertEquals(real * 0.8f, Dialog(open().get()).context.resources.displayMetrics.density, 0.01f)
        assertEquals(real, app.resources.displayMetrics.density, 0f)
    }

    @Test fun `a screen left in the background is reopened at the new size`() {
        val screen = open()
        screen.pause().stop()
        UiScale.set(app, UiSizes.Small)
        screen.restart().start()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(screen.get().isChangingConfigurations || screen.get().sizes == UiSizes.Small)
    }

    @Test fun `saved values out of range are brought back in`() {
        UiScale.set(app, UiSizes(text = 10, icons = 500, elements = 0))
        assertEquals(UiSizes(80, 130, 80), UiScale.get(app))
    }
}

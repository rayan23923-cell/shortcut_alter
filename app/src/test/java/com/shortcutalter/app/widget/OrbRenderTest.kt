package com.shortcutalter.app.widget

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the listening orb at a few moments (quiet, speaking) so its look can be checked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class OrbRenderTest {
    @Test
    fun `orb renders`() {
        val w = 900
        val h = 340
        val img = ImageBitmap(w, h)
        val canvas = Canvas(img)
        val scope = CanvasDrawScope()
        scope.draw(Density(2f), LayoutDirection.Ltr, canvas, Size(w.toFloat(), h.toFloat())) {
            drawRect(Color(0xFF15151F))
            val states = listOf(Triple(0f, false, 0f), Triple(0.3f, true, 80f), Triple(0.9f, true, 200f))
            states.forEachIndexed { i, (voice, active, spin) ->
                inset(left = i * 300f, top = 0f, right = (2 - i) * 300f, bottom = 0f) {
                    drawWamidOrb(voice, active, spin, drift = 1f + i, ripple = 0.3f, breathe = 1f)
                }
            }
        }
        val out = File(System.getProperty("orb.out") ?: "build/orb.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { img.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        println("ORB written to ${out.absolutePath}")
    }
}

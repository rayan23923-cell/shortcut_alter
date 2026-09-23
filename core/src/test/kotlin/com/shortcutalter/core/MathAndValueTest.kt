package com.shortcutalter.core

import com.shortcutalter.core.engine.Interpolator
import com.shortcutalter.core.engine.MathEvaluator
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ShortcutCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MathAndValueTest {
    @Test
    fun `math follows precedence and associativity`() {
        assertEquals(7.0, MathEvaluator.evaluate("1 + 2 * 3"))
        assertEquals(9.0, MathEvaluator.evaluate("(1 + 2) * 3"))
        assertEquals(512.0, MathEvaluator.evaluate("2 ^ 3 ^ 2"))
        assertEquals(-4.0, MathEvaluator.evaluate("-2 * 2"))
        assertEquals(1.0, MathEvaluator.evaluate("10 % 3"))
        assertEquals(2.5, MathEvaluator.evaluate("5 / 2"))
    }

    @Test
    fun `malformed math is a user-facing error`() {
        listOf("", "1 +", "(1", "1 2", "abc", "1..2").forEach {
            assertFailsWith<ShortcutException>(it) { MathEvaluator.evaluate(it) }
        }
    }

    @Test
    fun `single placeholders keep their type`() {
        val list = Value.ListValue(listOf(Value.Text("a"), Value.Text("b")))
        val vars = mapOf("xs" to list, "n" to Value.Number(3.0))
        assertEquals(list, Interpolator.resolve("{{ xs }}", vars::get))
        assertEquals(Value.Text("n=3 xs=a\nb ?="), Interpolator.resolve("n={{n}} xs={{xs}} ?={{missing}}", vars::get))
        assertEquals(Value.Empty, Interpolator.resolve("{{missing}}", vars::get))
    }

    @Test
    fun `numbers format without trailing zeros`() {
        assertEquals("3", Value.Number(3.0).asText())
        assertEquals("2.5", Value.Number(2.5).asText())
    }

    @Test
    fun `image values expose their uri as text and are never empty or numeric`() {
        val image = Value.Image("content://com.shortcutalter.app.fileprovider/shortcut_images/qr_1.png")
        assertEquals(image.uri, image.asText())
        assertEquals(null, image.asNumber())
        assertEquals(listOf(image), image.asList())
        assertEquals(false, image.isEmpty())
    }

    @Test
    fun `codec round-trips shortcuts`() {
        val original = listOf(shortcut(step("text.text", "text" to "héllo ⚡")))
        assertEquals(original, ShortcutCodec.decode(ShortcutCodec.encode(original)))
        assertFailsWith<IllegalArgumentException> { ShortcutCodec.decode("""{"version":99,"shortcuts":[]}""") }
    }
}

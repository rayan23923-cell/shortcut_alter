package com.shortcutalter.core

import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunResultPresentationTest {
    private val runner = ShortcutRunner(registry)

    @Test
    fun `a result already shown by Show Result is not shown again at the end`() = runTest {
        val ui = FakeInteraction()
        val result = assertIs<RunResult.Success>(
            runner.run(shortcut(step("text.text", "text" to "hi"), step("interaction.show_result")), ui),
        )
        assertEquals(1, ui.shown.size)
        assertTrue(result.alreadyShown)
        assertNull(result.presentableOutput)
    }

    @Test
    fun `a different final value is still presented after Show Result`() = runTest {
        val result = assertIs<RunResult.Success>(
            runner.run(
                shortcut(
                    step("text.text", "text" to "hi"),
                    step("interaction.show_result"),
                    step("text.text", "text" to "bye"),
                ),
                FakeInteraction(),
            ),
        )
        assertFalse(result.alreadyShown)
        assertEquals("bye", result.presentableOutput?.asText())
    }

    @Test
    fun `blank outputs are not presentable`() {
        listOf(
            Value.Empty,
            Value.Text("  \n"),
            Value.ListValue(listOf(Value.Text(""), Value.Empty)),
            Value.Dictionary(mapOf("a" to Value.Text(" "))),
        ).forEach { assertNull(RunResult.Success(it, 1).presentableOutput, "$it") }
        listOf(Value.Number(0.0), Value.Bool(false), Value.Image("content://x"), Value.Text("ok"))
            .forEach { assertEquals(it, RunResult.Success(it, 1).presentableOutput) }
    }
}

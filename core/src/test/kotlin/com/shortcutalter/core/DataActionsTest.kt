package com.shortcutalter.core

import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DataActionsTest {
    private val runner = ShortcutRunner(registry)

    private suspend fun run(vararg steps: com.shortcutalter.core.model.ActionStep) =
        runner.run(shortcut(*steps), FakeInteraction())

    private fun RunResult.output(): Value = assertIs<RunResult.Success>(this).output

    @Test
    fun `get_dictionary parses JSON text from the previous step`() = runTest {
        val result = run(
            step("text.text", "text" to """{"user":{"name":"Ada"}}"""),
            step("data.parse_json"),
            step("data.get_value", "key" to "user.name"),
        )
        assertEquals("Ada", result.output().asText())
    }

    @Test
    fun `get_value indexes into a list by numeric segment`() = runTest {
        val result = run(
            step("text.text", "text" to """{"items":["a","b","c"]}"""),
            step("data.parse_json"),
            step("data.get_value", "key" to "items.1"),
        )
        assertEquals("b", result.output().asText())
    }

    @Test
    fun `get_value on a missing key is empty, not an error`() = runTest {
        val result = run(
            step("text.text", "text" to """{"a":1}"""),
            step("data.parse_json"),
            step("data.get_value", "key" to "missing.deeper"),
        )
        assertEquals(Value.Empty, result.output())
    }

    @Test
    fun `set_value builds a dictionary from key=value lines`() = runTest {
        val result = run(
            step("data.set_value", "entries" to "city=Riyadh\ncountry=SA"),
            step("data.get_value", "key" to "city"),
        )
        assertEquals("Riyadh", result.output().asText())
    }

    @Test
    fun `parse_json passes a typed Dictionary through unchanged via a single token`() = runTest {
        val result = run(
            step("data.set_value", "entries" to "k=v"),
            step("data.parse_json"),
            step("data.get_value", "key" to "k"),
        )
        assertEquals("v", result.output().asText())
    }
}

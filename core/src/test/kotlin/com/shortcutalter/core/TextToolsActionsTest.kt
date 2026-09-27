package com.shortcutalter.core

import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TextToolsActionsTest {
    private val runner = ShortcutRunner(registry)

    private suspend fun run(vararg steps: com.shortcutalter.core.model.ActionStep) =
        runner.run(shortcut(*steps), FakeInteraction())

    private fun RunResult.output(): Value = assertIs<RunResult.Success>(this).output

    @Test
    fun `match_regex finds every match as a list`() = runTest {
        val result = run(
            step("text.text", "text" to "cats, dogs, and cows"),
            step("text.match_regex", "pattern" to """\w+s\b"""),
        )
        assertEquals(
            Value.ListValue(listOf(Value.Text("cats"), Value.Text("dogs"), Value.Text("cows"))),
            result.output(),
        )
    }

    @Test
    fun `match_regex with an invalid pattern is a clear user-facing error`() = runTest {
        val result = run(step("text.match_regex", "text" to "x", "pattern" to "("))
        assertIs<RunResult.Failure>(result)
    }

    @Test
    fun `base64 round-trips text including unicode`() = runTest {
        val result = run(
            step("text.text", "text" to "héllo ⚡ world"),
            step("text.base64_encode"),
            step("text.base64_decode"),
        )
        assertEquals("héllo ⚡ world", result.output().asText())
    }

    @Test
    fun `base64_decode on invalid input is a clear error`() = runTest {
        val result = run(step("text.base64_decode", "text" to "not valid base64!!"))
        assertIs<RunResult.Failure>(result)
    }

    @Test
    fun `url encode and decode round-trip special characters`() = runTest {
        val result = run(
            step("text.text", "text" to "a b/c?d=e&f"),
            step("text.url_encode"),
            step("text.url_decode"),
        )
        assertEquals("a b/c?d=e&f", result.output().asText())
    }

    @Test
    fun `extract pulls URLs out of free text`() = runTest {
        val result = run(
            step("text.text", "text" to "see https://example.com/page and http://foo.bar too"),
            step("text.extract", "kind" to "URLs"),
        )
        assertEquals(
            Value.ListValue(listOf(Value.Text("https://example.com/page"), Value.Text("http://foo.bar"))),
            result.output(),
        )
    }

    @Test
    fun `extract pulls email addresses out of free text`() = runTest {
        val result = run(
            step("text.text", "text" to "contact ada@example.com or bob@test.org for help"),
            step("text.extract", "kind" to "Email Addresses"),
        )
        assertEquals(
            Value.ListValue(listOf(Value.Text("ada@example.com"), Value.Text("bob@test.org"))),
            result.output(),
        )
    }

    @Test
    fun `extract finds nothing gracefully when there are no matches`() = runTest {
        val result = run(
            step("text.text", "text" to "nothing to see here"),
            step("text.extract", "kind" to "Email Addresses"),
        )
        assertEquals(Value.ListValue(emptyList()), result.output())
    }
}

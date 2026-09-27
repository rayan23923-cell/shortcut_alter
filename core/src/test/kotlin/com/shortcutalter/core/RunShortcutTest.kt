package com.shortcutalter.core

import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RunShortcutTest {
    private fun runnerFor(vararg shortcuts: Shortcut): ShortcutRunner {
        val byId = shortcuts.associateBy { it.id }
        val byName = shortcuts.associateBy { it.name }
        return ShortcutRunner(registry, lookup = { key -> byId[key] ?: byName[key] })
    }

    @Test
    fun `runs another shortcut by name and returns its output`() = runTest {
        val target = shortcut(step("text.text", "text" to "hello from target"))
            .copy(id = "target", name = "Target")
        val caller = shortcut(step("scripting.run_shortcut", "shortcut" to "Target"))
            .copy(id = "caller", name = "Caller")

        val result = runnerFor(target, caller).run(caller, FakeInteraction())
        assertEquals("hello from target", assertIs<RunResult.Success>(result).output.asText())
    }

    @Test
    fun `runs another shortcut by id and passes an explicit input`() = runTest {
        // The very first step's {{input}} is still Empty (nothing has run yet in the
        // nested context) — the passed-in value shows up as {{shortcut_input}}, same
        // as any top-level run.
        val target = shortcut(step("text.text", "text" to "{{shortcut_input}}"))
            .copy(id = "target", name = "Target")
        val caller = shortcut(step("scripting.run_shortcut", "shortcut" to "target", "input" to "explicit"))
            .copy(id = "caller", name = "Caller")

        val result = runnerFor(target, caller).run(caller, FakeInteraction())
        assertEquals("explicit", assertIs<RunResult.Success>(result).output.asText())
    }

    @Test
    fun `a shortcut calling itself directly fails instead of looping forever`() = runTest {
        val selfCaller = shortcut(step("scripting.run_shortcut", "shortcut" to "loop"))
            .copy(id = "loop", name = "Loop")

        val result = runnerFor(selfCaller).run(selfCaller, FakeInteraction())
        val failure = assertIs<RunResult.Failure>(result)
        assertTrue(failure.message.contains("loop"), failure.message)
    }

    @Test
    fun `an indirect cycle through a second shortcut is also caught`() = runTest {
        val a = shortcut(step("scripting.run_shortcut", "shortcut" to "b")).copy(id = "a", name = "A")
        val b = shortcut(step("scripting.run_shortcut", "shortcut" to "a")).copy(id = "b", name = "B")

        val result = runnerFor(a, b).run(a, FakeInteraction())
        assertIs<RunResult.Failure>(result)
    }

    @Test
    fun `calling the same non-cyclic shortcut twice in sequence is fine`() = runTest {
        val target = shortcut(step("text.text", "text" to "ok")).copy(id = "target", name = "Target")
        val caller = shortcut(
            step("scripting.run_shortcut", "shortcut" to "target"),
            step("scripting.run_shortcut", "shortcut" to "target"),
        ).copy(id = "caller", name = "Caller")

        val result = runnerFor(target, caller).run(caller, FakeInteraction())
        assertEquals("ok", assertIs<RunResult.Success>(result).output.asText())
    }

    @Test
    fun `an unknown target name is a clear failure, not a crash`() = runTest {
        val caller = shortcut(step("scripting.run_shortcut", "shortcut" to "does-not-exist"))
            .copy(id = "caller", name = "Caller")

        val result = runnerFor(caller).run(caller, FakeInteraction())
        val failure = assertIs<RunResult.Failure>(result)
        assertTrue(failure.message.contains("does-not-exist"), failure.message)
    }

    @Test
    fun `a default ShortcutRunner with no lookup configured fails clearly rather than no-op`() = runTest {
        val caller = shortcut(step("scripting.run_shortcut", "shortcut" to "anything"))
            .copy(id = "caller", name = "Caller")

        val result = ShortcutRunner(registry).run(caller, FakeInteraction())
        assertIs<RunResult.Failure>(result)
    }
}

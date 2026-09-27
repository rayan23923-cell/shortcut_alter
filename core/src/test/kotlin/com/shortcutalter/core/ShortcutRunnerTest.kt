package com.shortcutalter.core

import com.shortcutalter.core.actions.CoreActions
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.ControlFlow
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ShortcutRunnerTest {
    private val runner = ShortcutRunner(registry)

    private suspend fun run(vararg steps: com.shortcutalter.core.model.ActionStep, ui: FakeInteraction = FakeInteraction()) =
        runner.run(shortcut(*steps), ui)

    private fun RunResult.output(): Value = assertIs<RunResult.Success>(this).output

    @Test
    fun `output of each step flows into the next as input`() = runTest {
        val result = run(
            step("text.text", "text" to "hello world"),
            step("text.case", "mode" to "UPPERCASE"),
            step("text.replace", "find" to "WORLD", "replace" to "ANDROID"),
        )
        assertEquals("HELLO ANDROID", result.output().asText())
    }

    @Test
    fun `variables are interpolated into parameters`() = runTest {
        val result = run(
            step("text.text", "text" to "5"),
            step("variable.set", "name" to "n"),
            step("math.calculate", "expression" to "{{n}} * 2 + 1"),
            step("text.text", "text" to "n={{n}}, result={{input}}"),
        )
        assertEquals("n=5, result=11", result.output().asText())
    }

    @Test
    fun `if runs the matching branch`() = runTest {
        suspend fun classify(n: String) = run(
            step("text.text", "text" to n),
            ifStep("{{input}}", "is greater than", "10"),
            step("text.text", "text" to "big"),
            step(ControlFlow.OTHERWISE),
            step("text.text", "text" to "small"),
            step(ControlFlow.END_IF),
        ).output().asText()

        assertEquals("big", classify("42"))
        assertEquals("small", classify("9"))
    }

    @Test
    fun `repeat collects results and exposes repeat_index`() = runTest {
        val result = run(
            step(ControlFlow.REPEAT, "count" to "3"),
            step("math.calculate", "expression" to "{{repeat_index}} * 10"),
            step(ControlFlow.END_REPEAT),
            step("text.combine", "separator" to ","),
        )
        assertEquals("10,20,30", result.output().asText())
    }

    @Test
    fun `repeat with each iterates list items`() = runTest {
        val result = run(
            step("text.text", "text" to "a b c"),
            step("text.split", "separator" to " "),
            step(ControlFlow.REPEAT_EACH),
            step("text.case", "text" to "{{repeat_item}}{{repeat_index}}"),
            step("variable.add", "name" to "out"),
            step(ControlFlow.END_REPEAT),
            step("text.combine", "items" to "{{out}}", "separator" to "-"),
        )
        assertEquals("A1-B2-C3", result.output().asText())
    }

    @Test
    fun `nested blocks work`() = runTest {
        val result = run(
            step(ControlFlow.REPEAT, "count" to "4"),
            ifStep("{{repeat_index}}", "is greater than", "2"),
            step("variable.add", "name" to "hits", "value" to "{{repeat_index}}"),
            step(ControlFlow.OTHERWISE),
            step(ControlFlow.END_IF),
            step(ControlFlow.END_REPEAT),
            step("list.count", "items" to "{{hits}}"),
        )
        assertEquals(2.0, result.output().asNumber())
    }

    @Test
    fun `stop ends the shortcut successfully`() = runTest {
        val ui = FakeInteraction()
        val result = run(
            step("text.text", "text" to "before"),
            step(ControlFlow.STOP),
            step("interaction.show_result"),
            ui = ui,
        )
        assertEquals("before", result.output().asText())
        assertTrue(ui.shown.isEmpty())
    }

    @Test
    fun `interaction results feed the shortcut and dismissal cancels it`() = runTest {
        val ui = FakeInteraction(answers = ArrayDeque(listOf("Rayan", null)), choices = ArrayDeque(listOf(1)))
        val steps = arrayOf(
            step("interaction.ask", "prompt" to "Name?"),
            step("variable.set", "name" to "who"),
            step("interaction.choose", "items" to "Hi\nHello"),
            step("interaction.show_result", "text" to "{{input}}, {{who}}!"),
        )
        assertEquals("Hello, Rayan!", run(*steps, ui = ui).output().asText())
        assertEquals(listOf("Hello, Rayan!"), ui.shown)
        assertEquals(RunResult.Cancelled, run(*steps, ui = ui))
    }

    @Test
    fun `failures report the step index and action title`() = runTest {
        val result = run(
            step("text.text", "text" to "x"),
            step("math.calculate", "expression" to "1 / 0"),
        )
        val failure = assertIs<RunResult.Failure>(result)
        assertEquals(1, failure.stepIndex)
        assertEquals("Calculate: Math: Division by zero", failure.message)
    }

    @Test
    fun `unknown actions fail instead of being skipped`() = runTest {
        val failure = assertIs<RunResult.Failure>(run(step("device.flashlight")))
        assertEquals(0, failure.stepIndex)
    }

    @Test
    fun `unbalanced blocks are rejected before running`() = runTest {
        val ui = FakeInteraction()
        val result = run(step("interaction.show_result", "text" to "x"), ifStep("a", "equals", "a"), ui = ui)
        val failure = assertIs<RunResult.Failure>(result)
        assertEquals(null, failure.stepIndex)
        assertTrue(ui.shown.isEmpty())
    }

    @Test
    fun `reserved variable names cannot be overwritten`() = runTest {
        assertIs<RunResult.Failure>(run(step("variable.set", "name" to "input", "value" to "x")))
    }

    @Test
    fun `runaway loops hit the step budget`() = runTest {
        val tight = ShortcutRunner(registry, maxSteps = 50)
        val result = tight.run(
            shortcut(step(ControlFlow.REPEAT, "count" to "100"), step("scripting.comment"), step(ControlFlow.END_REPEAT)),
            FakeInteraction(),
        )
        assertTrue(assertIs<RunResult.Failure>(result).message.contains("50 steps"))
    }

    @Test
    fun `cancelling the coroutine stops a waiting shortcut`() = runTest {
        val ui = FakeInteraction()
        val job = async {
            runner.run(shortcut(step("scripting.wait", "seconds" to "60"), step("interaction.show_result", "text" to "late")), ui)
        }
        advanceTimeBy(1_000)
        job.cancel()
        advanceTimeBy(120_000)
        assertTrue(job.isCancelled)
        assertTrue(ui.shown.isEmpty())
    }

    @Test
    fun `listener sees every executed step in order`() = runTest {
        val seen = mutableListOf<Int>()
        runner.run(
            shortcut(
                ifStep("x", "equals", "y"),
                step("text.text", "text" to "skipped"),
                step(ControlFlow.OTHERWISE),
                step("text.text", "text" to "taken"),
                step(ControlFlow.END_IF),
            ),
            FakeInteraction(),
        ) { index, _ -> seen += index }
        assertEquals(listOf(0, 3), seen)
    }

    @Test
    fun `a sensitive step asks for confirmation before running, and cancels the run if refused`() = runTest {
        val sensitiveAction = actionHandler(
            ActionDefinition(
                "test.sensitive", "Sensitive Thing", ActionCategory.DEVICE, "A step marked sensitive for this test.",
                sensitive = true,
            ),
        ) { _, _ -> Value.Text("ran") }
        val localRunner = ShortcutRunner(ActionRegistry(CoreActions.all + listOf(sensitiveAction)))

        val approved = FakeInteraction().apply { confirmAnswer = true }
        assertEquals("ran", localRunner.run(shortcut(step("test.sensitive")), approved).output().asText())

        val refused = FakeInteraction().apply { confirmAnswer = false }
        assertIs<RunResult.Cancelled>(localRunner.run(shortcut(step("test.sensitive")), refused))
    }
}

package com.shortcutalter.core

import com.shortcutalter.core.actions.CoreActions
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.ControlFlow
import com.shortcutalter.core.engine.UserInteraction
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut

class FakeInteraction(
    private val answers: ArrayDeque<String?> = ArrayDeque(),
    private val choices: ArrayDeque<Int?> = ArrayDeque(),
) : UserInteraction {
    /** Text form of everything shown, for tests that don't care about image vs. text. */
    val shown = mutableListOf<String>()
    val shownValues = mutableListOf<Value>()

    override suspend fun showResult(title: String, value: Value) {
        shownValues += value
        shown += value.asText()
    }

    override suspend fun askForInput(prompt: String, defaultValue: String) = answers.removeFirst()
    override suspend fun chooseFromList(prompt: String, items: List<String>) = choices.removeFirst()

    /** No `:core` action is ever `sensitive` (only a handful of `:app` platform actions
     * are), so no existing test exercises this — defaults to approving, overridable via
     * [confirmAnswer] for the one that will. */
    var confirmAnswer: Boolean = true
    override suspend fun confirm(title: String, detail: String) = confirmAnswer
}

val registry = ActionRegistry(CoreActions.all)

private var nextId = 0
fun step(type: String, vararg params: Pair<String, String>) = ActionStep("s${nextId++}", type, params.toMap())

fun shortcut(vararg steps: ActionStep) = Shortcut(id = "sc", name = "Test", actions = steps.toList())

fun ifStep(left: String, op: String, right: String = "") =
    step(ControlFlow.IF, "left" to left, "operator" to op, "right" to right)

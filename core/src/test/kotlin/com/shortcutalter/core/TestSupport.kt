package com.shortcutalter.core

import com.shortcutalter.core.actions.CoreActions
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.ControlFlow
import com.shortcutalter.core.engine.UserInteraction
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut

class FakeInteraction(
    private val answers: ArrayDeque<String?> = ArrayDeque(),
    private val choices: ArrayDeque<Int?> = ArrayDeque(),
) : UserInteraction {
    val shown = mutableListOf<String>()

    override suspend fun showResult(title: String, text: String) {
        shown += text
    }

    override suspend fun askForInput(prompt: String, defaultValue: String) = answers.removeFirst()
    override suspend fun chooseFromList(prompt: String, items: List<String>) = choices.removeFirst()
}

val registry = ActionRegistry(CoreActions.all)

private var nextId = 0
fun step(type: String, vararg params: Pair<String, String>) = ActionStep("s${nextId++}", type, params.toMap())

fun shortcut(vararg steps: ActionStep) = Shortcut(id = "sc", name = "Test", actions = steps.toList())

fun ifStep(left: String, op: String, right: String = "") =
    step(ControlFlow.IF, "left" to left, "operator" to op, "right" to right)

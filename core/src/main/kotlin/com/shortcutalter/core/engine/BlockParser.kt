package com.shortcutalter.core.engine

import com.shortcutalter.core.model.ActionStep

sealed interface Node {
    val step: ActionStep

    data class Leaf(override val step: ActionStep) : Node
    data class If(override val step: ActionStep, val then: List<Node>, val otherwise: List<Node>) : Node
    data class Repeat(override val step: ActionStep, val body: List<Node>) : Node
}

/** Turns the flat step list into a tree, validating that every block is balanced. */
object BlockParser {

    private class OpenBlock(val step: ActionStep, val index: Int) {
        val then = mutableListOf<Node>()
        val otherwise = mutableListOf<Node>()
        var inOtherwise = false
        val current get() = if (inOtherwise) otherwise else then
    }

    fun parse(steps: List<ActionStep>): List<Node> {
        val root = mutableListOf<Node>()
        val stack = ArrayDeque<OpenBlock>()
        fun sink() = stack.lastOrNull()?.current ?: root

        steps.forEachIndexed { index, step ->
            val position = "step ${index + 1}"
            when (step.type) {
                ControlFlow.IF, ControlFlow.REPEAT, ControlFlow.REPEAT_EACH -> stack.addLast(OpenBlock(step, index))

                ControlFlow.OTHERWISE -> {
                    val open = stack.lastOrNull()
                    if (open == null || open.step.type != ControlFlow.IF || open.inOtherwise) {
                        throw ShortcutException("'Otherwise' at $position has no matching 'If'")
                    }
                    open.inOtherwise = true
                }

                ControlFlow.END_IF -> {
                    val open = stack.removeLastOrNull()
                    if (open == null || open.step.type != ControlFlow.IF) {
                        throw ShortcutException("'End If' at $position has no matching 'If'")
                    }
                    sink().add(Node.If(open.step, open.then.toList(), open.otherwise.toList()))
                }

                ControlFlow.END_REPEAT -> {
                    val open = stack.removeLastOrNull()
                    if (open == null || open.step.type == ControlFlow.IF) {
                        throw ShortcutException("'End Repeat' at $position has no matching 'Repeat'")
                    }
                    sink().add(Node.Repeat(open.step, open.then.toList()))
                }

                else -> sink().add(Node.Leaf(step))
            }
        }

        stack.lastOrNull()?.let {
            throw ShortcutException("Block opened at step ${it.index + 1} is never closed")
        }
        return root
    }

    /**
     * Indentation depth for each step, for the editor. Never throws: unbalanced
     * markers are clamped so a half-edited shortcut still renders.
     */
    fun indentLevels(steps: List<ActionStep>): List<Int> {
        var depth = 0
        return steps.map { step ->
            when (step.type) {
                ControlFlow.IF, ControlFlow.REPEAT, ControlFlow.REPEAT_EACH -> depth++
                ControlFlow.OTHERWISE -> (depth - 1).coerceAtLeast(0)
                ControlFlow.END_IF, ControlFlow.END_REPEAT -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    depth
                }
                else -> depth
            }
        }
    }

    /**
     * Indices of the whole block starting at [index] (the opener plus everything up to its closer),
     * or just [index] for a plain step. Used so deleting/moving an If takes its markers with it.
     */
    fun blockRange(steps: List<ActionStep>, index: Int): IntRange {
        val type = steps[index].type
        val closer = when (type) {
            ControlFlow.IF -> ControlFlow.END_IF
            ControlFlow.REPEAT, ControlFlow.REPEAT_EACH -> ControlFlow.END_REPEAT
            else -> return index..index
        }
        var depth = 0
        for (i in index until steps.size) {
            when (steps[i].type) {
                ControlFlow.IF, ControlFlow.REPEAT, ControlFlow.REPEAT_EACH -> depth++
                ControlFlow.END_IF, ControlFlow.END_REPEAT -> {
                    depth--
                    if (depth == 0 && steps[i].type == closer) return index..i
                }
            }
        }
        return index..index
    }
}

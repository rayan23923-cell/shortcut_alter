package com.shortcutalter.core.engine

import kotlin.random.Random

/** Mutable state of a single run: variables, the previous step's output, and the interaction port. */
class ExecutionContext(
    val shortcutInput: Value,
    val interaction: UserInteraction,
    val random: Random = Random.Default,
    /** Runs another shortcut by name/id and returns its output — backs the
     * `scripting.run_shortcut` action. [ShortcutRunner] wires this to itself
     * recursively, with cycle detection; a runner with no lookup configured leaves
     * the default, which fails clearly rather than silently no-op-ing. */
    internal val runNested: suspend (nameOrId: String, input: Value) -> Value = { _, _ ->
        throw ShortcutException("Running another shortcut isn't supported here")
    },
) {
    private val variables = mutableMapOf<String, Value>()

    var lastResult: Value = Value.Empty
        internal set

    fun getVariable(name: String): Value? = when (name) {
        INPUT -> lastResult
        SHORTCUT_INPUT -> shortcutInput
        else -> variables[name]
    }

    fun setVariable(name: String, value: Value) {
        if (name.isBlank()) throw ShortcutException("Variable name is empty")
        if (name in RESERVED) throw ShortcutException("'$name' is a reserved variable name")
        variables[name] = value
    }

    internal fun setLoopVariable(name: String, value: Value) {
        variables[name] = value
    }

    val variableNames: Set<String> get() = variables.keys

    companion object {
        const val INPUT = "input"
        const val SHORTCUT_INPUT = "shortcut_input"
        const val REPEAT_INDEX = "repeat_index"
        const val REPEAT_ITEM = "repeat_item"
        val RESERVED = setOf(INPUT, SHORTCUT_INPUT, REPEAT_INDEX, REPEAT_ITEM)
    }
}

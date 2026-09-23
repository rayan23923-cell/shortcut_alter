package com.shortcutalter.core.engine

import com.shortcutalter.core.model.ActionDefinition

/** Executes one action type. Implementations live in `core` (pure) or in the Android app (platform). */
interface ActionHandler {
    val definition: ActionDefinition

    /** Returns the action's output, which becomes the `{{input}}` of the next step. */
    suspend fun execute(input: ActionInput, context: ExecutionContext): Value
}

fun actionHandler(
    definition: ActionDefinition,
    block: suspend (input: ActionInput, context: ExecutionContext) -> Value,
): ActionHandler = object : ActionHandler {
    override val definition = definition
    override suspend fun execute(input: ActionInput, context: ExecutionContext) = block(input, context)
}

/** Parameters of a step after `{{variable}}` resolution. */
class ActionInput(private val values: Map<String, Value>) {
    fun value(key: String): Value = values[key] ?: Value.Empty

    fun text(key: String): String = value(key).asText()

    fun number(key: String): Double =
        value(key).asNumber() ?: throw ShortcutException("'${text(key)}' is not a number")

    fun int(key: String): Int = number(key).toInt()
}

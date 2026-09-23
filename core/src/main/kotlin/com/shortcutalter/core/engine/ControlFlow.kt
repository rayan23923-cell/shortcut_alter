package com.shortcutalter.core.engine

import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/**
 * Block-structuring actions. Like iOS Shortcuts, blocks are stored as flat marker steps
 * (If … Otherwise … End If) and turned into a tree by [BlockParser] before running.
 */
object ControlFlow {
    const val IF = "control.if"
    const val OTHERWISE = "control.otherwise"
    const val END_IF = "control.end_if"
    const val REPEAT = "control.repeat"
    const val REPEAT_EACH = "control.repeat_each"
    const val END_REPEAT = "control.end_repeat"
    const val STOP = "control.stop"

    const val MAX_REPEAT = 10_000

    val operators = listOf(
        "equals", "does not equal", "contains", "does not contain",
        "is greater than", "is less than", "is empty", "is not empty",
    )

    private val ifDefinition = ActionDefinition(
        type = IF,
        title = "If",
        category = ActionCategory.SCRIPTING,
        description = "Runs the enclosed actions only when the condition holds.",
        params = listOf(
            ParamSpec("left", "Value", default = "{{input}}"),
            ParamSpec("operator", "Condition", ParamKind.CHOICE, default = "equals", choices = operators),
            ParamSpec("right", "Compare to"),
        ),
    )

    private val repeatDefinition = ActionDefinition(
        type = REPEAT,
        title = "Repeat",
        category = ActionCategory.SCRIPTING,
        description = "Runs the enclosed actions a number of times. {{repeat_index}} starts at 1.",
        params = listOf(ParamSpec("count", "Times", ParamKind.NUMBER, default = "3")),
    )

    private val repeatEachDefinition = ActionDefinition(
        type = REPEAT_EACH,
        title = "Repeat with Each",
        category = ActionCategory.SCRIPTING,
        description = "Runs the enclosed actions once per item. Use {{repeat_item}} and {{repeat_index}}.",
        params = listOf(ParamSpec("items", "Items", default = "{{input}}")),
    )

    private val stopDefinition = ActionDefinition(
        type = STOP,
        title = "Stop Shortcut",
        category = ActionCategory.SCRIPTING,
        description = "Ends the shortcut immediately.",
    )

    private val markerDefinitions = listOf(
        ActionDefinition(OTHERWISE, "Otherwise", ActionCategory.SCRIPTING, "Actions run when the If condition is false."),
        ActionDefinition(END_IF, "End If", ActionCategory.SCRIPTING, "Closes an If block."),
        ActionDefinition(END_REPEAT, "End Repeat", ActionCategory.SCRIPTING, "Closes a Repeat block."),
    )

    /** Definitions users can pick from the catalog (block markers are inserted automatically). */
    val catalog = listOf(ifDefinition, repeatDefinition, repeatEachDefinition, stopDefinition)

    val definitions: Map<String, ActionDefinition> = (catalog + markerDefinitions).associateBy { it.type }

    fun isControl(type: String) = type in definitions

    /** Steps to insert when the user adds [type] – block openers bring their closers along. */
    fun expand(type: String, newId: () -> String, params: Map<String, String> = emptyMap()): List<ActionStep> = when (type) {
        IF -> listOf(ActionStep(newId(), IF, params), ActionStep(newId(), OTHERWISE), ActionStep(newId(), END_IF))
        REPEAT, REPEAT_EACH -> listOf(ActionStep(newId(), type, params), ActionStep(newId(), END_REPEAT))
        else -> listOf(ActionStep(newId(), type, params))
    }

    fun evaluate(left: Value, operator: String, right: Value): Boolean {
        val l = left.asText()
        val r = right.asText()
        val ln = left.asNumber()
        val rn = right.asNumber()
        return when (operator) {
            "equals" -> if (ln != null && rn != null) ln == rn else l == r
            "does not equal" -> !evaluate(left, "equals", right)
            "contains" -> l.contains(r, ignoreCase = true)
            "does not contain" -> !l.contains(r, ignoreCase = true)
            "is greater than" -> compare(ln, rn, l, r) > 0
            "is less than" -> compare(ln, rn, l, r) < 0
            "is empty" -> left.isEmpty()
            "is not empty" -> !left.isEmpty()
            else -> throw ShortcutException("Unknown condition '$operator'")
        }
    }

    private fun compare(ln: Double?, rn: Double?, l: String, r: String): Int =
        if (ln != null && rn != null) ln.compareTo(rn) else l.compareTo(r)
}

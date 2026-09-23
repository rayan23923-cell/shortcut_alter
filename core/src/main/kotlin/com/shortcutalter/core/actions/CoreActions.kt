package com.shortcutalter.core.actions

import com.shortcutalter.core.engine.ActionHandler
import com.shortcutalter.core.engine.MathEvaluator
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.UserCancelledException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Platform-independent actions. Android-specific ones are registered by the app. */
object CoreActions {

    val text = actionHandler(
        ActionDefinition(
            "text.text", "Text", ActionCategory.TEXT, "Passes the text to the next action.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE)),
        ),
    ) { input, _ -> input.value("text") }

    val replace = actionHandler(
        ActionDefinition(
            "text.replace", "Replace Text", ActionCategory.TEXT, "Replaces every occurrence of a string.",
            listOf(
                ParamSpec("text", "In", default = "{{input}}"),
                ParamSpec("find", "Find"),
                ParamSpec("replace", "Replace with"),
            ),
        ),
    ) { input, _ ->
        val find = input.text("find")
        if (find.isEmpty()) input.value("text")
        else Value.Text(input.text("text").replace(find, input.text("replace")))
    }

    val changeCase = actionHandler(
        ActionDefinition(
            "text.case", "Change Case", ActionCategory.TEXT, "Converts text to upper, lower or title case.",
            listOf(
                ParamSpec("text", "Text", default = "{{input}}"),
                ParamSpec("mode", "Case", ParamKind.CHOICE, "UPPERCASE", listOf("UPPERCASE", "lowercase", "Title Case")),
            ),
        ),
    ) { input, _ ->
        val text = input.text("text")
        Value.Text(
            when (input.text("mode")) {
                "lowercase" -> text.lowercase()
                "Title Case" -> text.split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.titlecase() } }
                else -> text.uppercase()
            },
        )
    }

    val split = actionHandler(
        ActionDefinition(
            "text.split", "Split Text", ActionCategory.TEXT, "Splits text into a list. Leave separator empty for new lines.",
            listOf(ParamSpec("text", "Text", default = "{{input}}"), ParamSpec("separator", "Separator")),
        ),
    ) { input, _ ->
        val separator = input.text("separator").ifEmpty { "\n" }
        Value.ListValue(input.text("text").split(separator).map { Value.Text(it) })
    }

    val combine = actionHandler(
        ActionDefinition(
            "text.combine", "Combine Text", ActionCategory.TEXT, "Joins a list into one text.",
            listOf(ParamSpec("items", "List", default = "{{input}}"), ParamSpec("separator", "Separator", default = ", ")),
        ),
    ) { input, _ ->
        Value.Text(input.value("items").asList().joinToString(input.text("separator")) { it.asText() })
    }

    val setVariable = actionHandler(
        ActionDefinition(
            "variable.set", "Set Variable", ActionCategory.VARIABLES, "Stores a value; read it later with {{name}}.",
            listOf(ParamSpec("name", "Name"), ParamSpec("value", "Value", default = "{{input}}")),
        ),
    ) { input, ctx ->
        input.value("value").also { ctx.setVariable(input.text("name").trim(), it) }
    }

    val addToVariable = actionHandler(
        ActionDefinition(
            "variable.add", "Add to Variable", ActionCategory.VARIABLES, "Appends a value to a list variable.",
            listOf(ParamSpec("name", "Name"), ParamSpec("value", "Value", default = "{{input}}")),
        ),
    ) { input, ctx ->
        val name = input.text("name").trim()
        val list = Value.ListValue(ctx.getVariable(name)?.asList().orEmpty() + input.value("value"))
        ctx.setVariable(name, list)
        list
    }

    val getVariable = actionHandler(
        ActionDefinition(
            "variable.get", "Get Variable", ActionCategory.VARIABLES, "Outputs the value of a variable.",
            listOf(ParamSpec("name", "Name")),
        ),
    ) { input, ctx ->
        val name = input.text("name").trim()
        ctx.getVariable(name) ?: throw ShortcutException("Variable '$name' is not set")
    }

    val count = actionHandler(
        ActionDefinition(
            "list.count", "Count", ActionCategory.VARIABLES, "Counts the items in a list.",
            listOf(ParamSpec("items", "List", default = "{{input}}")),
        ),
    ) { input, _ -> Value.Number(input.value("items").asList().size.toDouble()) }

    val calculate = actionHandler(
        ActionDefinition(
            "math.calculate", "Calculate", ActionCategory.MATH, "Evaluates an expression such as ({{input}} + 2) * 3.",
            listOf(ParamSpec("expression", "Expression")),
        ),
    ) { input, _ -> Value.Number(MathEvaluator.evaluate(input.text("expression"))) }

    val randomNumber = actionHandler(
        ActionDefinition(
            "math.random", "Random Number", ActionCategory.MATH, "A random whole number between min and max (inclusive).",
            listOf(ParamSpec("min", "Min", ParamKind.NUMBER, "1"), ParamSpec("max", "Max", ParamKind.NUMBER, "100")),
        ),
    ) { input, ctx ->
        val min = input.number("min").toLong()
        val max = input.number("max").toLong()
        if (min > max) throw ShortcutException("Min is greater than max")
        Value.Number(ctx.random.nextLong(min, max + 1).toDouble())
    }

    val currentDate = actionHandler(
        ActionDefinition(
            "date.current", "Current Date", ActionCategory.SCRIPTING, "The current date/time, formatted.",
            listOf(ParamSpec("format", "Format", default = "yyyy-MM-dd HH:mm")),
        ),
    ) { input, _ ->
        val formatter = try {
            DateTimeFormatter.ofPattern(input.text("format"))
        } catch (e: IllegalArgumentException) {
            throw ShortcutException("Invalid date format: ${e.message}")
        }
        Value.Text(ZonedDateTime.now().format(formatter))
    }

    val wait = actionHandler(
        ActionDefinition(
            "scripting.wait", "Wait", ActionCategory.SCRIPTING, "Pauses the shortcut.",
            listOf(ParamSpec("seconds", "Seconds", ParamKind.NUMBER, "1")),
        ),
    ) { input, ctx ->
        val seconds = input.number("seconds")
        if (seconds < 0 || seconds > 3600) throw ShortcutException("Wait must be between 0 and 3600 seconds")
        delay((seconds * 1000).toLong())
        ctx.lastResult
    }

    val comment = actionHandler(
        ActionDefinition(
            "scripting.comment", "Comment", ActionCategory.SCRIPTING, "A note for yourself; does nothing.",
            listOf(ParamSpec("text", "Comment", ParamKind.MULTILINE)),
        ),
    ) { _, ctx -> ctx.lastResult }

    /** Recursion and cycle detection both live in [com.shortcutalter.core.engine.ShortcutRunner]
     * (via [com.shortcutalter.core.engine.ExecutionContext.runNested]) — this handler is just
     * the thin action wrapper around that port. */
    val runShortcut = actionHandler(
        ActionDefinition(
            "scripting.run_shortcut", "Run Shortcut", ActionCategory.SCRIPTING,
            "Runs another shortcut by name (or id) and returns its output.",
            listOf(
                ParamSpec("shortcut", "Shortcut name or ID"),
                ParamSpec("input", "Input (optional)", default = "{{input}}"),
            ),
        ),
    ) { input, ctx -> ctx.runNested(input.text("shortcut"), input.value("input")) }

    val showResult = actionHandler(
        ActionDefinition(
            "interaction.show_result", "Show Result", ActionCategory.INTERACTION, "Shows a value in a dialog.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, ctx ->
        ctx.interaction.showResult("Result", input.value("text"))
        input.value("text")
    }

    val askForInput = actionHandler(
        ActionDefinition(
            "interaction.ask", "Ask for Input", ActionCategory.INTERACTION, "Asks the user to type something.",
            listOf(ParamSpec("prompt", "Prompt", default = "Enter a value"), ParamSpec("default", "Default answer")),
        ),
    ) { input, ctx ->
        val answer = ctx.interaction.askForInput(input.text("prompt"), input.text("default"))
            ?: throw UserCancelledException()
        Value.Text(answer)
    }

    val chooseFromList = actionHandler(
        ActionDefinition(
            "interaction.choose", "Choose from List", ActionCategory.INTERACTION, "Lets the user pick one item.",
            listOf(ParamSpec("items", "Items (one per line)", ParamKind.MULTILINE, "{{input}}"), ParamSpec("prompt", "Prompt")),
        ),
    ) { input, ctx ->
        val raw = input.value("items")
        val items = if (raw is Value.ListValue) raw.items else raw.asText().lines().filter { it.isNotBlank() }.map { Value.Text(it) }
        if (items.isEmpty()) throw ShortcutException("There is nothing to choose from")
        val index = ctx.interaction.chooseFromList(input.text("prompt"), items.map { it.asText() })
            ?: throw UserCancelledException()
        items[index]
    }

    val all: List<ActionHandler> = listOf(
        currentDate, wait, comment, runShortcut,
        setVariable, addToVariable, getVariable, count,
        text, replace, changeCase, split, combine,
        calculate, randomNumber,
        showResult, askForInput, chooseFromList,
    ) + DataActions.all + TextToolsActions.all + LocationLinkActions.all
}

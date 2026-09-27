package com.shortcutalter.app.platform.actions

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec

/**
 * The highest-leverage single action in the whole roadmap (see docs/ROADMAP.md's
 * Phase 5): a generic explicit-Intent launcher. Every field is optional except that
 * at least a package or a component must resolve to *something* — this is the escape
 * hatch for calling into any other app without writing a dedicated action for it,
 * at the cost of the user needing to know that app's Intent contract themselves.
 *
 * Extras are the one field that can't be a fixed [ParamSpec] per key (there's no way
 * to know them ahead of time), so they're a single multiline "key=value per line"
 * text field instead — parsed by the pure, unit-testable [IntentExtras.parse] — the
 * same shape [ActionStep.params] already uses everywhere else, just one level deeper.
 * Every extra is put as a String; Android intents from other apps expecting a
 * different extra type are a known limitation of this approach, not a bug — there is
 * no generic way to guess an intended type from a text field.
 */
class RunIntentActions(private val context: Context) {

    val runIntent = actionHandler(
        ActionDefinition(
            "device.run_intent", "Run Intent", ActionCategory.APPS,
            "Starts another app via an explicit Android Intent — action, package/component, data, and extras.",
            listOf(
                ParamSpec("action", "Action (optional, e.g. android.intent.action.VIEW)"),
                ParamSpec("package_name", "Package name (optional)"),
                ParamSpec("component", "Component class (optional, needs Package name)"),
                ParamSpec("data_uri", "Data URI (optional)"),
                ParamSpec("mime_type", "MIME type (optional)"),
                ParamSpec("extras", "Extras — one per line, key=value", ParamKind.MULTILINE),
            ),
        ),
    ) { input, ctx ->
        val action = input.text("action")
        val packageName = input.text("package_name")
        val component = input.text("component")
        val dataUri = input.text("data_uri")
        val mimeType = input.text("mime_type")

        if (action.isBlank() && packageName.isBlank() && component.isBlank()) {
            throw ShortcutException("\"Run Intent\" needs at least an action, a package, or a component to run")
        }

        val intent = Intent().apply {
            if (action.isNotBlank()) this.action = action
            if (component.isNotBlank()) {
                setComponent(
                    ComponentName.unflattenFromString(component)
                        ?: ComponentName(packageName, component),
                )
            } else if (packageName.isNotBlank()) {
                setPackage(packageName)
            }
            when {
                dataUri.isNotBlank() && mimeType.isNotBlank() -> setDataAndType(Uri.parse(dataUri), mimeType)
                dataUri.isNotBlank() -> data = Uri.parse(dataUri)
                mimeType.isNotBlank() -> type = mimeType
            }
            IntentExtras.parse(input.text("extras")).forEach { (key, value) -> putExtra(key, value) }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            throw ShortcutException("No app on this device can handle that intent")
        }
        ctx.lastResult
    }

    val all = listOf(runIntent)
}

/** Pure logic split out so it's unit-testable without a Context, same as [PhoneNumbers.sanitize]. */
object IntentExtras {
    /** Blank lines and lines with no '=' are silently skipped; only the first '=' on a
     * line splits it, so a value may itself contain '='. */
    fun parse(text: String): List<Pair<String, String>> =
        text.lines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val index = line.indexOf('=')
                if (index <= 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
            }
}

package com.shortcutalter.core.model

/**
 * Static description of an action, used by the editor to render the catalog and parameter
 * fields. [sensitive] marks an action whose effect is hard to undo or easy to trigger by
 * accident (placing a call, blocking a number, sending a message, deleting something) —
 * [com.shortcutalter.core.engine.ShortcutRunner] asks [com.shortcutalter.core.engine.UserInteraction.confirm]
 * before running one, every time, regardless of who built the shortcut or how it was
 * triggered. `false` for everything by default; each `true` is a deliberate, reviewed
 * choice per action, not something inferred from the category or the permission it needs.
 */
data class ActionDefinition(
    val type: String,
    val title: String,
    val category: ActionCategory,
    val description: String,
    val params: List<ParamSpec> = emptyList(),
    val sensitive: Boolean = false,
)

data class ParamSpec(
    val key: String,
    val label: String,
    val kind: ParamKind = ParamKind.TEXT,
    val default: String = "",
    val choices: List<String> = emptyList(),
)

/** [APP_PICKER] is a plain text param whose value is an app name/package (same shape as
 * [TEXT]) — the distinct kind only tells the editor to offer a searchable installed-app
 * picker alongside the text field, purely a UI convenience with no effect on how the
 * action itself reads the value. */
enum class ParamKind { TEXT, MULTILINE, NUMBER, CHOICE, APP_PICKER }

enum class ActionCategory(val title: String) {
    SCRIPTING("Scripting"),
    VARIABLES("Variables"),
    DATA("Data"),
    TEXT("Text"),
    MATH("Math"),
    INTERACTION("Interaction"),
    WEB("Web"),
    APPS("Apps"),
    DEVICE("Device"),
    COMMUNICATION("Communication"),
}

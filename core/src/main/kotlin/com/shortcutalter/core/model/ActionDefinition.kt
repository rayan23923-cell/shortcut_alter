package com.shortcutalter.core.model

/** Static description of an action, used by the editor to render the catalog and parameter fields. */
data class ActionDefinition(
    val type: String,
    val title: String,
    val category: ActionCategory,
    val description: String,
    val params: List<ParamSpec> = emptyList(),
)

data class ParamSpec(
    val key: String,
    val label: String,
    val kind: ParamKind = ParamKind.TEXT,
    val default: String = "",
    val choices: List<String> = emptyList(),
)

enum class ParamKind { TEXT, MULTILINE, NUMBER, CHOICE }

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

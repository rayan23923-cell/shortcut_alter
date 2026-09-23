package com.shortcutalter.core.engine

import com.shortcutalter.core.model.ActionDefinition

/** Lookup of every action the app knows how to run, plus the editor catalog. */
class ActionRegistry(handlers: List<ActionHandler>) {
    private val byType: Map<String, ActionHandler>

    init {
        val duplicates = handlers.groupBy { it.definition.type }.filterValues { it.size > 1 }.keys
        require(duplicates.isEmpty()) { "Duplicate action types: $duplicates" }
        val clashes = handlers.map { it.definition.type }.filter(ControlFlow::isControl)
        require(clashes.isEmpty()) { "Handlers may not override control flow: $clashes" }
        byType = handlers.associateBy { it.definition.type }
    }

    fun handler(type: String): ActionHandler? = byType[type]

    fun definition(type: String): ActionDefinition? = ControlFlow.definitions[type] ?: byType[type]?.definition

    /** Everything the user can add, grouped by category in declaration order. */
    val catalog: List<ActionDefinition> =
        (ControlFlow.catalog + handlers.map { it.definition }).sortedBy { it.category.ordinal }

    operator fun plus(more: List<ActionHandler>) = ActionRegistry(byType.values.toList() + more)
}

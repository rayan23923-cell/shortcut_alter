package com.shortcutalter.app.platform.actions

import com.shortcutalter.app.data.TaskRepository
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec
import com.shortcutalter.core.model.Task
import java.util.UUID

/** Adds a to-do item to the app's own local store — same "no built-in Android equivalent"
 * reasoning as [NoteActions], see docs/SMART_AI_PLAN.md's Phase 1. */
class TaskActions(private val repository: TaskRepository) {
    val addTask = actionHandler(
        ActionDefinition(
            "tasks.add", "Add Task", ActionCategory.APPS, "Adds a to-do item.",
            listOf(ParamSpec("text", "Text", default = "{{input}}")),
        ),
    ) { input, ctx ->
        val text = input.text("text")
        repository.add(Task(id = UUID.randomUUID().toString(), text = text, createdAt = System.currentTimeMillis()))
        ctx.lastResult
    }

    val all = listOf(addTask)
}

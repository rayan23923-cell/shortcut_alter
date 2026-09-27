package com.shortcutalter.app.platform.actions

import com.shortcutalter.app.data.NoteRepository
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.Note
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import java.util.UUID

/**
 * Saves a plain text note into the app's own local store. Android has no single built-in
 * "Notes" API/app the way iOS has Notes, so this is a minimal in-app substitute rather than
 * integrating with one specific third-party notes app — see docs/SMART_AI_PLAN.md's Phase 1.
 */
class NoteActions(private val repository: NoteRepository) {
    val addNote = actionHandler(
        ActionDefinition(
            "notes.add", "Add Note", ActionCategory.APPS, "Saves a text note.",
            listOf(ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}")),
        ),
    ) { input, ctx ->
        val text = input.text("text")
        repository.add(Note(id = UUID.randomUUID().toString(), text = text, createdAt = System.currentTimeMillis()))
        ctx.lastResult
    }

    val all = listOf(addNote)
}

package com.shortcutalter.app.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.ui.ComposeUserInteraction
import com.shortcutalter.core.editing.StepReorder
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.BlockParser
import com.shortcutalter.core.engine.ControlFlow
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Holds one shortcut being edited. Block markers (If/Otherwise/End If, Repeat/End Repeat)
 * always move and delete together via [BlockParser.blockRange] so the tree can never
 * become unbalanced from the UI side; reordering goes through [StepReorder] for the
 * same reason — see its doc comment for why a naive "swap with index-1" isn't safe
 * once markers and nested blocks are in the picture.
 *
 * Undo/redo covers the *action list* only — every mutation to `shortcut.actions` goes
 * through [mutateActions], which snapshots the previous list first. [rename] is
 * deliberately excluded: it fires on every keystroke of the name field, so treating
 * it the same way would make undo useless (one step per character typed). Coalescing
 * text-field edits into a single undo entry is a real feature but a separate one —
 * not worth the complexity until someone actually asks for "undo my rename."
 */
class EditorViewModel(
    private val repository: ShortcutRepository,
    val registry: ActionRegistry,
    private val runner: ShortcutRunner,
    shortcutId: String,
    blank: Shortcut,
    /** Called with each saved shortcut — used to fill in its voice phrases in the
     * background when it has none (see [com.shortcutalter.app.ai.VoicePhraseGenerator]). */
    private val onSaved: (Shortcut) -> Unit = {},
) : ViewModel() {
    var shortcut by mutableStateOf(repository.get(shortcutId) ?: blank)
        private set

    var runningInteraction by mutableStateOf<ComposeUserInteraction?>(null)
        private set
    var lastRunOutcome by mutableStateOf<RunResult?>(null)
        private set

    private val undoStack = ArrayDeque<List<ActionStep>>()
    private val redoStack = ArrayDeque<List<ActionStep>>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    val indentLevels: List<Int> get() = BlockParser.indentLevels(shortcut.actions)
    val blockError: String?
        get() = runCatching { BlockParser.parse(shortcut.actions) }.exceptionOrNull()?.message

    /** False for a block marker (Otherwise/End If/End Repeat) — those never move or delete on their own. */
    fun canReorder(index: Int): Boolean = StepReorder.canMove(shortcut.actions, index)

    fun rename(name: String) { shortcut = shortcut.copy(name = name) }

    /** Same "not worth undo" reasoning as [rename] — a deliberate, infrequent pick, but
     * still not part of the action-list undo/redo history. */
    fun setIcon(glyph: String, color: Long) { shortcut = shortcut.copy(glyph = glyph, color = color) }

    fun addAction(type: String) {
        val newSteps = ControlFlow.expand(type, { UUID.randomUUID().toString() })
        mutateActions { it + newSteps }
    }

    fun updateParams(stepId: String, params: Map<String, String>) {
        mutateActions { actions -> actions.map { if (it.id == stepId) it.copy(params = params) else it } }
    }

    fun removeAt(index: Int) {
        if (!canReorder(index)) return
        val range = BlockParser.blockRange(shortcut.actions, index)
        mutateActions { actions -> actions.filterIndexed { i, _ -> i !in range } }
    }

    fun moveUp(index: Int) {
        mutateActions { actions -> StepReorder.moveUp(actions, index) }
    }

    fun moveDown(index: Int) {
        mutateActions { actions -> StepReorder.moveDown(actions, index) }
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(shortcut.actions)
        shortcut = shortcut.copy(actions = previous)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(shortcut.actions)
        shortcut = shortcut.copy(actions = next)
    }

    private fun mutateActions(transform: (List<ActionStep>) -> List<ActionStep>) {
        undoStack.addLast(shortcut.actions)
        redoStack.clear()
        shortcut = shortcut.copy(actions = transform(shortcut.actions))
    }

    fun save() = viewModelScope.launch {
        val saved = shortcut.copy(updatedAt = System.currentTimeMillis())
        repository.save(saved)
        onSaved(saved)
    }

    /** Test-runs the shortcut as it currently stands in the editor (unsaved edits
     * included) — same visible-run shape as LibraryViewModel.run, so params the user
     * just typed can be tried without leaving the editor to save first. */
    fun run() {
        val interaction = ComposeUserInteraction()
        runningInteraction = interaction
        viewModelScope.launch {
            lastRunOutcome = runner.run(shortcut, interaction, Value.Empty)
            runningInteraction = null
        }
    }

    fun dismissOutcome() { lastRunOutcome = null }

    class Factory(
        private val repository: ShortcutRepository,
        private val registry: ActionRegistry,
        private val runner: ShortcutRunner,
        private val shortcutId: String,
        private val blank: Shortcut,
        private val onSaved: (Shortcut) -> Unit = {},
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(repository, registry, runner, shortcutId, blank, onSaved) as T
    }
}

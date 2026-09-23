package com.shortcutalter.app.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.core.editing.StepReorder
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.BlockParser
import com.shortcutalter.core.engine.ControlFlow
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Holds one shortcut being edited. Block markers (If/Otherwise/End If, Repeat/End Repeat)
 * always move and delete together via [BlockParser.blockRange] so the tree can never
 * become unbalanced from the UI side; reordering goes through [StepReorder] for the
 * same reason — see its doc comment for why a naive "swap with index-1" isn't safe
 * once markers and nested blocks are in the picture.
 */
class EditorViewModel(
    private val repository: ShortcutRepository,
    val registry: ActionRegistry,
    shortcutId: String,
    blank: Shortcut,
) : ViewModel() {
    var shortcut by mutableStateOf(repository.get(shortcutId) ?: blank)
        private set

    val indentLevels: List<Int> get() = BlockParser.indentLevels(shortcut.actions)
    val blockError: String?
        get() = runCatching { BlockParser.parse(shortcut.actions) }.exceptionOrNull()?.message

    /** False for a block marker (Otherwise/End If/End Repeat) — those never move or delete on their own. */
    fun canReorder(index: Int): Boolean = StepReorder.canMove(shortcut.actions, index)

    fun rename(name: String) { shortcut = shortcut.copy(name = name) }

    fun addAction(type: String) {
        val newSteps = ControlFlow.expand(type, { UUID.randomUUID().toString() })
        shortcut = shortcut.copy(actions = shortcut.actions + newSteps)
    }

    fun updateParams(stepId: String, params: Map<String, String>) {
        shortcut = shortcut.copy(actions = shortcut.actions.map { if (it.id == stepId) it.copy(params = params) else it })
    }

    fun removeAt(index: Int) {
        if (!canReorder(index)) return
        val range = BlockParser.blockRange(shortcut.actions, index)
        shortcut = shortcut.copy(actions = shortcut.actions.filterIndexed { i, _ -> i !in range })
    }

    fun moveUp(index: Int) {
        shortcut = shortcut.copy(actions = StepReorder.moveUp(shortcut.actions, index))
    }

    fun moveDown(index: Int) {
        shortcut = shortcut.copy(actions = StepReorder.moveDown(shortcut.actions, index))
    }

    fun save() = viewModelScope.launch {
        repository.save(shortcut.copy(updatedAt = System.currentTimeMillis()))
    }

    class Factory(
        private val repository: ShortcutRepository,
        private val registry: ActionRegistry,
        private val shortcutId: String,
        private val blank: Shortcut,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(repository, registry, shortcutId, blank) as T
    }
}

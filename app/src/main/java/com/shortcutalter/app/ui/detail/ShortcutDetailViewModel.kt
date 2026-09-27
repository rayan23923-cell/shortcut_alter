package com.shortcutalter.app.ui.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.data.ShortcutExporter
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.ui.ComposeUserInteraction
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * UI Redesign Phase و (docs/UI_REDESIGN_PLAN.md) — backs the new "view/run" screen that's
 * separate from the editor: tapping a shortcut card in the library now opens this instead
 * of jumping straight into edit mode, matching the mockup's details screen (icon, name,
 * voice phrase, action list, a Run button, and Delete/Edit/Share below it).
 */
class ShortcutDetailViewModel(
    private val repository: ShortcutRepository,
    val actionRegistry: ActionRegistry,
    private val runner: ShortcutRunner,
    private val exporter: ShortcutExporter,
    shortcutId: String,
) : ViewModel() {
    val shortcut: StateFlow<Shortcut?> = repository.shortcuts
        .map { list -> list.find { it.id == shortcutId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.shortcuts.value.find { it.id == shortcutId })

    var runningInteraction by mutableStateOf<ComposeUserInteraction?>(null)
        private set
    var lastRunOutcome by mutableStateOf<RunResult?>(null)
        private set

    fun run() {
        val current = shortcut.value ?: return
        val interaction = ComposeUserInteraction()
        runningInteraction = interaction
        viewModelScope.launch {
            lastRunOutcome = runner.run(current, interaction, Value.Empty)
            runningInteraction = null
        }
    }

    fun dismissOutcome() { lastRunOutcome = null }

    fun delete(onDeleted: () -> Unit) = viewModelScope.launch {
        shortcut.value?.let { repository.delete(it.id) }
        onDeleted()
    }

    /** Fire-and-forget: hands off to the share sheet, no result to wait on — same as
     * [com.shortcutalter.app.ui.library.LibraryViewModel.export]. */
    fun share() {
        shortcut.value?.let { exporter.share(it) }
    }

    class Factory(
        private val repository: ShortcutRepository,
        private val actionRegistry: ActionRegistry,
        private val runner: ShortcutRunner,
        private val exporter: ShortcutExporter,
        private val shortcutId: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ShortcutDetailViewModel(repository, actionRegistry, runner, exporter, shortcutId) as T
    }
}

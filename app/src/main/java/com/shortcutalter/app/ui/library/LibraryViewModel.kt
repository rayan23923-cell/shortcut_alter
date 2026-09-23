package com.shortcutalter.app.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.ui.ComposeUserInteraction
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class LibraryViewModel(
    private val repository: ShortcutRepository,
    private val runner: ShortcutRunner,
) : ViewModel() {
    val shortcuts: StateFlow<List<Shortcut>> = repository.shortcuts

    var runningInteraction by mutableStateOf<ComposeUserInteraction?>(null)
        private set
    var lastRunOutcome by mutableStateOf<RunResult?>(null)
        private set

    fun createBlank(): Shortcut {
        val now = System.currentTimeMillis()
        return Shortcut(id = UUID.randomUUID().toString(), name = "New Shortcut", createdAt = now, updatedAt = now)
    }

    fun delete(id: String) = viewModelScope.launch { repository.delete(id) }

    fun run(shortcut: Shortcut) {
        val interaction = ComposeUserInteraction()
        runningInteraction = interaction
        viewModelScope.launch {
            lastRunOutcome = runner.run(shortcut, interaction, Value.Empty)
            runningInteraction = null
        }
    }

    fun dismissOutcome() { lastRunOutcome = null }

    class Factory(private val repository: ShortcutRepository, private val runner: ShortcutRunner) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LibraryViewModel(repository, runner) as T
    }
}

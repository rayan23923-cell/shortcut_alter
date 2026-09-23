package com.shortcutalter.app.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.data.ShortcutExporter
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.platform.DocumentImporter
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
    private val exporter: ShortcutExporter,
    private val importer: DocumentImporter,
) : ViewModel() {
    val shortcuts: StateFlow<List<Shortcut>> = repository.shortcuts

    var runningInteraction by mutableStateOf<ComposeUserInteraction?>(null)
        private set
    var lastRunOutcome by mutableStateOf<RunResult?>(null)
        private set
    var importError by mutableStateOf<String?>(null)
        private set

    fun createBlank(): Shortcut {
        val now = System.currentTimeMillis()
        return Shortcut(id = UUID.randomUUID().toString(), name = "New Shortcut", createdAt = now, updatedAt = now)
    }

    fun delete(id: String) = viewModelScope.launch { repository.delete(id) }

    fun duplicate(shortcut: Shortcut) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        repository.save(shortcut.copy(id = UUID.randomUUID().toString(), name = "${shortcut.name} Copy", createdAt = now, updatedAt = now))
    }

    fun run(shortcut: Shortcut) {
        val interaction = ComposeUserInteraction()
        runningInteraction = interaction
        viewModelScope.launch {
            lastRunOutcome = runner.run(shortcut, interaction, Value.Empty)
            runningInteraction = null
        }
    }

    fun dismissOutcome() { lastRunOutcome = null }

    /** Fire-and-forget: hands off to the share sheet, no result to wait on. */
    fun export(shortcut: Shortcut) = exporter.share(shortcut)

    /** Opens the file picker; empty result (including a user cancel) is silently a no-op. */
    fun import() = viewModelScope.launch {
        try {
            importer.importShortcuts().forEach { repository.save(it) }
        } catch (e: Exception) {
            importError = e.message ?: "Couldn't import that file"
        }
    }

    fun dismissImportError() { importError = null }

    class Factory(
        private val repository: ShortcutRepository,
        private val runner: ShortcutRunner,
        private val exporter: ShortcutExporter,
        private val importer: DocumentImporter,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(repository, runner, exporter, importer) as T
    }
}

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
import com.shortcutalter.app.trigger.BootTriggerStore
import com.shortcutalter.app.trigger.ChargerEventStore
import com.shortcutalter.app.trigger.TimeTriggerRepository
import com.shortcutalter.app.trigger.TimeTriggerScheduler
import com.shortcutalter.app.ui.ComposeUserInteraction
import com.shortcutalter.app.widget.TileShortcutController
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.ShortcutRunner
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.TimeTrigger
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class LibraryViewModel(
    private val repository: ShortcutRepository,
    private val runner: ShortcutRunner,
    private val exporter: ShortcutExporter,
    private val importer: DocumentImporter,
    private val timeTriggerRepository: TimeTriggerRepository,
    private val timeTriggerScheduler: TimeTriggerScheduler,
    private val tileShortcutController: TileShortcutController,
    private val chargerEventStore: ChargerEventStore,
    private val bootTriggerStore: BootTriggerStore,
) : ViewModel() {
    val shortcuts: StateFlow<List<Shortcut>> = repository.shortcuts
    val triggers: StateFlow<List<TimeTrigger>> = timeTriggerRepository.triggers

    var tileShortcutId by mutableStateOf(tileShortcutController.current())
        private set
    var chargerConnectedShortcutId by mutableStateOf(chargerEventStore.connectedShortcutId())
        private set
    var chargerDisconnectedShortcutId by mutableStateOf(chargerEventStore.disconnectedShortcutId())
        private set
    var bootShortcutId by mutableStateOf(bootTriggerStore.get())
        private set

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

    fun delete(id: String) = viewModelScope.launch {
        repository.delete(id)
        timeTriggerRepository.forShortcut(id)?.let { timeTriggerScheduler.cancel(it) }
        timeTriggerRepository.delete(id)
    }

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

    /** One time trigger per shortcut — setting a new time replaces any existing one. */
    fun setSchedule(shortcutId: String, hour: Int, minute: Int) = viewModelScope.launch {
        val trigger = TimeTrigger(id = shortcutId, shortcutId = shortcutId, hour = hour, minute = minute, enabled = true)
        timeTriggerRepository.save(trigger)
        timeTriggerScheduler.schedule(trigger)
    }

    fun clearSchedule(shortcutId: String) = viewModelScope.launch {
        timeTriggerRepository.forShortcut(shortcutId)?.let { timeTriggerScheduler.cancel(it) }
        timeTriggerRepository.delete(shortcutId)
    }

    /** There is exactly one Quick Settings tile — assigning a new shortcut replaces the last one. */
    fun setTileShortcut(shortcutId: String) {
        tileShortcutController.assign(shortcutId)
        tileShortcutId = shortcutId
    }

    /** One shortcut per charger event — assigning a new one replaces the last one. */
    fun setChargerConnectedShortcut(shortcutId: String) {
        chargerEventStore.setConnected(shortcutId)
        chargerConnectedShortcutId = shortcutId
    }

    fun setChargerDisconnectedShortcut(shortcutId: String) {
        chargerEventStore.setDisconnected(shortcutId)
        chargerDisconnectedShortcutId = shortcutId
    }

    /** One shortcut runs on boot — assigning a new one replaces the last one. */
    fun setBootShortcut(shortcutId: String) {
        bootTriggerStore.set(shortcutId)
        bootShortcutId = shortcutId
    }

    class Factory(
        private val repository: ShortcutRepository,
        private val runner: ShortcutRunner,
        private val exporter: ShortcutExporter,
        private val importer: DocumentImporter,
        private val timeTriggerRepository: TimeTriggerRepository,
        private val timeTriggerScheduler: TimeTriggerScheduler,
        private val tileShortcutController: TileShortcutController,
        private val chargerEventStore: ChargerEventStore,
        private val bootTriggerStore: BootTriggerStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(
                repository, runner, exporter, importer,
                timeTriggerRepository, timeTriggerScheduler, tileShortcutController,
                chargerEventStore, bootTriggerStore,
            ) as T
    }
}

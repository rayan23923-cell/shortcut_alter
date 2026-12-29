package com.shortcutalter.app.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.ai.AiGenerateResult
import com.shortcutalter.app.ai.AiShortcutGenerator
import com.shortcutalter.app.data.BackupManager
import com.shortcutalter.app.data.RecentRunsStore
import com.shortcutalter.app.data.ShortcutExporter
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.platform.DocumentImporter
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.trigger.AirplaneModeTriggerStore
import com.shortcutalter.app.trigger.BluetoothEventStore
import com.shortcutalter.app.trigger.BootTriggerStore
import com.shortcutalter.app.trigger.ChargerEventStore
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.ShakeTriggerStore
import com.shortcutalter.app.trigger.TimeTriggerRepository
import com.shortcutalter.app.trigger.TimeTriggerScheduler
import com.shortcutalter.app.trigger.WifiTriggerStore
import com.shortcutalter.app.ui.ComposeUserInteraction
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
    private val chargerEventStore: ChargerEventStore,
    private val bootTriggerStore: BootTriggerStore,
    private val wifiTriggerStore: WifiTriggerStore,
    private val permissionGate: PermissionGate,
    private val onStartNfcRegistration: (String) -> Unit,
    private val backupManager: BackupManager,
    private val bluetoothEventStore: BluetoothEventStore,
    private val airplaneModeTriggerStore: AirplaneModeTriggerStore,
    private val shakeTriggerStore: ShakeTriggerStore,
    private val onStartShakeService: () -> Unit,
    private val onStopShakeService: () -> Unit,
    private val quickRunStore: QuickRunStore,
    private val onPostQuickRunNotification: () -> Unit,
    private val onCancelQuickRunNotification: () -> Unit,
    private val aiShortcutGenerator: AiShortcutGenerator,
    private val recentRunsStore: RecentRunsStore,
) : ViewModel() {
    val shortcuts: StateFlow<List<Shortcut>> = repository.shortcuts
    val triggers: StateFlow<List<TimeTrigger>> = timeTriggerRepository.triggers
    val runCounts = recentRunsStore.runCounts

    var chargerConnectedShortcutId by mutableStateOf(chargerEventStore.connectedShortcutId())
        private set
    var chargerDisconnectedShortcutId by mutableStateOf(chargerEventStore.disconnectedShortcutId())
        private set
    var bootShortcutId by mutableStateOf(bootTriggerStore.get())
        private set
    var wifiTriggerShortcutId by mutableStateOf(wifiTriggerStore.shortcutId())
        private set
    var wifiTriggerSsid by mutableStateOf(wifiTriggerStore.ssid())
        private set
    var wifiPermissionError by mutableStateOf<String?>(null)
        private set
    var bluetoothConnectedShortcutId by mutableStateOf(bluetoothEventStore.connectedShortcutId())
        private set
    var bluetoothDisconnectedShortcutId by mutableStateOf(bluetoothEventStore.disconnectedShortcutId())
        private set
    var airplaneModeOnShortcutId by mutableStateOf(airplaneModeTriggerStore.onShortcutId())
        private set
    var airplaneModeOffShortcutId by mutableStateOf(airplaneModeTriggerStore.offShortcutId())
        private set
    var shakeTriggerShortcutId by mutableStateOf(shakeTriggerStore.get())
        private set
    var shakePermissionError by mutableStateOf<String?>(null)
        private set
    var quickRunEnabled by mutableStateOf(quickRunStore.enabled)
        private set
    var quickRunPermissionError by mutableStateOf<String?>(null)
        private set
    var runningInteraction by mutableStateOf<ComposeUserInteraction?>(null)
        private set
    var lastRunOutcome by mutableStateOf<RunResult?>(null)
        private set
    var importError by mutableStateOf<String?>(null)
        private set
    var backupError by mutableStateOf<String?>(null)
        private set
    var aiGenerating by mutableStateOf(false)
        private set
    var aiError by mutableStateOf<String?>(null)
        private set

    fun createBlank(): Shortcut {
        val now = System.currentTimeMillis()
        return Shortcut(id = UUID.randomUUID().toString(), name = "New Shortcut", createdAt = now, updatedAt = now)
    }

    /** Turns a shortcut's automatic runs (triggers, voice, automations) on or off. */
    fun setEnabled(shortcut: Shortcut, enabled: Boolean) = viewModelScope.launch {
        repository.save(shortcut.copy(enabled = enabled))
    }

    /** Adds a ready-made shortcut (from the store suggestions) to the library as-is. */
    fun add(shortcut: Shortcut) = viewModelScope.launch { repository.save(shortcut) }

    /** A flat folder label (no nesting, same shape as iOS Shortcuts' own folders);
     * `null`/blank moves the shortcut back to "no folder". */
    fun setFolder(shortcut: Shortcut, folder: String?) = viewModelScope.launch {
        repository.save(shortcut.copy(folder = folder?.trim()?.ifBlank { null }))
    }

    /** A custom voice-command alias, unrelated to the shortcut's real name if the user
     * wants — [QuickRunMatcher] matches either one. `null`/blank clears it (the real
     * name keeps working either way). */
    fun setVoicePhrase(shortcut: Shortcut, phrase: String?) = viewModelScope.launch {
        repository.save(shortcut.copy(voicePhrase = phrase?.trim()?.ifBlank { null }))
    }

    /** A shortcut just deleted, with the daily time it had, until its "undo" is gone. */
    class Deleted(val shortcut: Shortcut, val time: TimeTrigger?)

    var deleted by mutableStateOf<Deleted?>(null)
        private set

    fun delete(shortcut: Shortcut) = viewModelScope.launch {
        val time = timeTriggerRepository.forShortcut(shortcut.id)
        repository.delete(shortcut.id)
        time?.let { timeTriggerScheduler.cancel(it) }
        timeTriggerRepository.delete(shortcut.id)
        deleted = Deleted(shortcut, time)
    }

    fun undoDelete(gone: Deleted) = viewModelScope.launch {
        repository.save(gone.shortcut)
        gone.time?.let { timeTriggerRepository.save(it); if (it.enabled) timeTriggerScheduler.schedule(it) }
    }

    fun deletedSeen(gone: Deleted) { if (deleted === gone) deleted = null }

    fun duplicate(shortcut: Shortcut) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        repository.save(shortcut.copy(id = UUID.randomUUID().toString(), name = "${shortcut.name} Copy", createdAt = now, updatedAt = now))
    }

    fun run(shortcut: Shortcut) {
        val interaction = ComposeUserInteraction()
        runningInteraction = interaction
        viewModelScope.launch {
            recentRunsStore.recordRun(shortcut.id)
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

    /** One shortcut per charger event — assigning a new one replaces the last one. */
    fun setChargerConnectedShortcut(shortcutId: String) {
        chargerEventStore.setConnected(shortcutId)
        chargerConnectedShortcutId = shortcutId
    }

    fun setChargerDisconnectedShortcut(shortcutId: String) {
        chargerEventStore.setDisconnected(shortcutId)
        chargerDisconnectedShortcutId = shortcutId
    }

    fun clearChargerConnectedShortcut() {
        chargerEventStore.clearConnected()
        chargerConnectedShortcutId = null
    }

    fun clearChargerDisconnectedShortcut() {
        chargerEventStore.clearDisconnected()
        chargerDisconnectedShortcutId = null
    }

    /** One shortcut runs on boot — assigning a new one replaces the last one. */
    fun setBootShortcut(shortcutId: String) {
        bootTriggerStore.set(shortcutId)
        bootShortcutId = shortcutId
    }

    fun clearBootShortcut() {
        bootTriggerStore.clear()
        bootShortcutId = null
    }

    /** One Wi-Fi trigger — assigning a new SSID/shortcut replaces the last one. Needs
     * ACCESS_FINE_LOCATION (see trigger.wifi_connect's PlatformCapability) to read the
     * connected SSID later, so it's requested up front here while an Activity exists. */
    fun setWifiTrigger(shortcutId: String, ssid: String) = viewModelScope.launch {
        try {
            permissionGate.ensure("trigger.wifi_connect")
            wifiTriggerStore.set(ssid, shortcutId)
            wifiTriggerShortcutId = shortcutId
            wifiTriggerSsid = ssid
        } catch (e: Exception) {
            wifiPermissionError = e.message ?: "Couldn't set up the Wi-Fi trigger"
        }
    }

    fun dismissWifiPermissionError() { wifiPermissionError = null }

    fun clearWifiTrigger() {
        wifiTriggerStore.clear()
        wifiTriggerShortcutId = null
        wifiTriggerSsid = null
    }

    /** Arms MainActivity to bind the next scanned NFC tag to this shortcut instead of
     * running whatever tag it already knows about — see AppContainer.pendingNfcRegistration. */
    fun startNfcRegistration(shortcutId: String) = onStartNfcRegistration(shortcutId)

    /** Writes the whole library to a location the user picks. A no-op if they cancel. */
    fun backup() = viewModelScope.launch {
        try {
            backupManager.backup()
        } catch (e: Exception) {
            backupError = e.message ?: "Couldn't create the backup"
        }
    }

    /** Replaces the whole library from a backup file the user picks — the caller must
     * confirm with the user first, since this overwrites everything. A no-op if they
     * cancel the file picker. */
    fun restore() = viewModelScope.launch {
        try {
            backupManager.restore()
        } catch (e: Exception) {
            backupError = e.message ?: "Couldn't restore that backup"
        }
    }

    fun dismissBackupError() { backupError = null }

    /** One shortcut per Bluetooth event — assigning a new one replaces the last one.
     * No permission needed: the trigger never reads which device connected. */
    fun setBluetoothConnectedShortcut(shortcutId: String) {
        bluetoothEventStore.setConnected(shortcutId)
        bluetoothConnectedShortcutId = shortcutId
    }

    fun setBluetoothDisconnectedShortcut(shortcutId: String) {
        bluetoothEventStore.setDisconnected(shortcutId)
        bluetoothDisconnectedShortcutId = shortcutId
    }

    fun clearBluetoothConnectedShortcut() {
        bluetoothEventStore.clearConnected()
        bluetoothConnectedShortcutId = null
    }

    fun clearBluetoothDisconnectedShortcut() {
        bluetoothEventStore.clearDisconnected()
        bluetoothDisconnectedShortcutId = null
    }

    /** One shortcut per airplane-mode event — assigning a new one replaces the last one. */
    fun setAirplaneModeOnShortcut(shortcutId: String) {
        airplaneModeTriggerStore.setOn(shortcutId)
        airplaneModeOnShortcutId = shortcutId
    }

    fun setAirplaneModeOffShortcut(shortcutId: String) {
        airplaneModeTriggerStore.setOff(shortcutId)
        airplaneModeOffShortcutId = shortcutId
    }

    fun clearAirplaneModeOnShortcut() {
        airplaneModeTriggerStore.clearOn()
        airplaneModeOnShortcutId = null
    }

    fun clearAirplaneModeOffShortcut() {
        airplaneModeTriggerStore.clearOff()
        airplaneModeOffShortcutId = null
    }

    /** One shortcut runs on a physical shake — needs POST_NOTIFICATIONS (same
     * PlatformCapability as interaction.notify) since ShakeDetectorService is a
     * foreground service and those require a visible notification while running. */
    fun setShakeTriggerShortcut(shortcutId: String) = viewModelScope.launch {
        try {
            permissionGate.ensure("interaction.notify")
            shakeTriggerStore.set(shortcutId)
            shakeTriggerShortcutId = shortcutId
            onStartShakeService()
        } catch (e: Exception) {
            shakePermissionError = e.message ?: "Couldn't set up the shake trigger"
        }
    }

    fun clearShakeTriggerShortcut() {
        shakeTriggerStore.clear()
        shakeTriggerShortcutId = null
        // Shake may still be opening the voice assistant.
        if (!shakeTriggerStore.isActive) onStopShakeService()
    }

    fun dismissShakePermissionError() { shakePermissionError = null }

    /** The library-wide "type or say a shortcut's name" notification — off by default,
     * same "never start anything silently" rule as shake above. Needs POST_NOTIFICATIONS
     * (same PlatformCapability as interaction.notify) since without it there would be
     * nothing to show the outcome of a match in at all. */
    fun setQuickRunEnabled(enabled: Boolean) = viewModelScope.launch {
        if (!enabled) {
            quickRunStore.enabled = false
            quickRunEnabled = false
            onCancelQuickRunNotification()
            return@launch
        }
        try {
            permissionGate.ensure("interaction.notify")
            quickRunStore.enabled = true
            quickRunEnabled = true
            onPostQuickRunNotification()
        } catch (e: Exception) {
            quickRunPermissionError = e.message ?: "Couldn't turn on Quick Run"
        }
    }

    fun dismissQuickRunPermissionError() { quickRunPermissionError = null }

    /** Phase 3 of docs/SMART_AI_PLAN.md. The generated actions are never saved or run
     * here — `onDraftReady` only navigates to the editor with them prefilled, same as
     * [createBlank] does for a plain "New Shortcut"; the user still reviews and saves. */
    fun generateWithAi(prompt: String, onDraftReady: (Shortcut) -> Unit) {
        aiGenerating = true
        viewModelScope.launch {
            when (val result = aiShortcutGenerator.generate(prompt)) {
                is AiGenerateResult.Success -> {
                    val now = System.currentTimeMillis()
                    val name = result.name.take(40).ifBlank { prompt.trim().take(40).ifBlank { "AI Shortcut" } }
                    onDraftReady(
                        Shortcut(
                            id = UUID.randomUUID().toString(), name = name, actions = result.steps,
                            createdAt = now, updatedAt = now, voicePhrases = result.voicePhrases,
                        ),
                    )
                }
                is AiGenerateResult.Failure -> aiError = result.message
            }
            aiGenerating = false
        }
    }

    fun dismissAiError() { aiError = null }

    class Factory(
        private val repository: ShortcutRepository,
        private val runner: ShortcutRunner,
        private val exporter: ShortcutExporter,
        private val importer: DocumentImporter,
        private val timeTriggerRepository: TimeTriggerRepository,
        private val timeTriggerScheduler: TimeTriggerScheduler,
        private val chargerEventStore: ChargerEventStore,
        private val bootTriggerStore: BootTriggerStore,
        private val wifiTriggerStore: WifiTriggerStore,
        private val permissionGate: PermissionGate,
        private val onStartNfcRegistration: (String) -> Unit,
        private val backupManager: BackupManager,
        private val bluetoothEventStore: BluetoothEventStore,
        private val airplaneModeTriggerStore: AirplaneModeTriggerStore,
        private val shakeTriggerStore: ShakeTriggerStore,
        private val onStartShakeService: () -> Unit,
        private val onStopShakeService: () -> Unit,
        private val quickRunStore: QuickRunStore,
        private val onPostQuickRunNotification: () -> Unit,
        private val onCancelQuickRunNotification: () -> Unit,
        private val aiShortcutGenerator: AiShortcutGenerator,
        private val recentRunsStore: RecentRunsStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(
                repository, runner, exporter, importer,
                timeTriggerRepository, timeTriggerScheduler,
                chargerEventStore, bootTriggerStore, wifiTriggerStore, permissionGate,
                onStartNfcRegistration, backupManager, bluetoothEventStore, airplaneModeTriggerStore,
                shakeTriggerStore, onStartShakeService, onStopShakeService,
                quickRunStore, onPostQuickRunNotification, onCancelQuickRunNotification,
                aiShortcutGenerator, recentRunsStore,
            ) as T
    }
}

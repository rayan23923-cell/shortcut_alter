package com.shortcutalter.app.ui.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.speech.SpeechEngineKind
import com.shortcutalter.app.speech.SpeechEngineStore
import com.shortcutalter.app.speech.VoskModelCache
import com.shortcutalter.app.speech.VoskModelCatalog
import com.shortcutalter.app.speech.VoskModelInfo
import com.shortcutalter.app.speech.VoskModelManager
import com.shortcutalter.app.speech.WhisperModelCatalog
import com.shortcutalter.app.speech.WhisperModelInfo
import com.shortcutalter.app.speech.WhisperModelManager
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.platform.permissions.PlatformCapabilities
import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.trigger.AiSettingsStore
import com.shortcutalter.app.trigger.EmergencySettingsStore
import com.shortcutalter.app.trigger.FloatingButtonStore
import com.shortcutalter.app.trigger.HeadsetButtonStore
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.ShakeTriggerStore
import com.shortcutalter.app.trigger.ThemeStore
import com.shortcutalter.app.trigger.VoiceCommandLogStore
import com.shortcutalter.app.trigger.VolumeWakeStore
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.ListeningIndicator
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.trigger.VoiceLanguageStore
import com.shortcutalter.app.ui.voice.VoiceSpectrumStyle
import com.shortcutalter.app.widget.RobotStyle
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import com.shortcutalter.core.engine.ShortcutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One offline model's download state, as shown in Settings — shared shape for both
 * [VoskModelInfo] and [WhisperModelInfo], the two independent model catalogs this app
 * offers. [error] holds the last download failure's message, if any — cleared on the next
 * attempt. */
data class OfflineModelUiState(
    val isDownloaded: Boolean,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val error: String? = null,
)

class SettingsViewModel(
    private val appContext: Context,
    private val speechEngineStore: SpeechEngineStore,
    private val floatingButtonStore: FloatingButtonStore,
    private val voiceBorderStore: VoiceBorderStore,
    private val shakeTriggerStore: ShakeTriggerStore,
    private val quickRunStore: QuickRunStore,
    private val ttsStore: TtsStore,
    private val headsetButtonStore: HeadsetButtonStore,
    private val volumeWakeStore: VolumeWakeStore,
    private val ensureOverlayPermission: suspend () -> Boolean,
    private val onStartFloatingButton: () -> Unit,
    private val onStopFloatingButton: () -> Unit,
    private val onStartHeadsetButtonService: () -> Unit,
    private val onStopHeadsetButtonService: () -> Unit,
    private val onStartShakeService: () -> Unit,
    private val onStopShakeService: () -> Unit,
    private val isScreenshotAccessEnabled: () -> Boolean,
    private val onOpenAccessibilitySettings: () -> Unit,
    private val isVolumeWakeAccessEnabled: () -> Boolean,
    private val isRingerAccessEnabled: () -> Boolean,
    private val onOpenRingerAccessSettings: () -> Unit,
    private val aiSettingsStore: AiSettingsStore,
    private val voiceLanguageStore: VoiceLanguageStore,
    private val themeStore: ThemeStore,
    private val emergencySettingsStore: EmergencySettingsStore,
    private val permissionGate: PermissionGate,
    private val voiceCommandLogStore: VoiceCommandLogStore,
) : ViewModel() {
    var floatingButtonEnabled by mutableStateOf(floatingButtonStore.enabled)
        private set
    var overlayPermissionError by mutableStateOf<String?>(null)
        private set

    var robotStyle by mutableStateOf(floatingButtonStore.robotStyle)
        private set

    var listeningIndicator by mutableStateOf(voiceBorderStore.indicator)
        private set
    var spectrumStyle by mutableStateOf(voiceBorderStore.spectrumStyle)
        private set

    var voiceBorderStyle by mutableStateOf(voiceBorderStore.style)
        private set
    var voiceBorderThicknessCm by mutableStateOf(voiceBorderStore.maxThicknessCm)
        private set

    var shakeThresholdG by mutableStateOf(shakeTriggerStore.thresholdG)
        private set

    var fuzzySensitivity by mutableStateOf(quickRunStore.fuzzySensitivity)
        private set

    var ttsVoiceGender by mutableStateOf(ttsStore.voiceGender)
        private set
    var ttsSpeechRate by mutableStateOf(ttsStore.speechRate)
        private set
    var ttsPitch by mutableStateOf(ttsStore.pitch)
        private set

    var headsetButtonEnabled by mutableStateOf(headsetButtonStore.enabled)
        private set

    var wakeOnShakeEnabled by mutableStateOf(shakeTriggerStore.wakeRobotEnabled)
        private set
    var volumeWakeEnabled by mutableStateOf(volumeWakeStore.enabled)
        private set

    var voiceCommandLogEnabled by mutableStateOf(voiceCommandLogStore.saveLogEnabled)
        private set

    /** Phase 15 of docs/SMART_AI_PLAN.md — which [AiProvider] backs "Create with AI"/the
     * dialect fallback/image description, Anthropic (default) or the free-tier Gemini. */
    var aiProvider by mutableStateOf(aiSettingsStore.provider)
        private set

    /** Only whether a key is set is kept in Compose state — the key itself is written
     * straight through to [AiSettingsStore]'s encrypted storage and never held here.
     * Reflects whichever [aiProvider] is currently selected. */
    var aiApiKeySet by mutableStateOf(aiSettingsStore.hasApiKey())
        private set

    /** Phase 7 of docs/SMART_AI_PLAN.md — which registered voice-language/dialect packs
     * (see [VoiceLanguageRegistry]) are considered when matching a spoken/typed command. */
    var enabledVoicePacks by mutableStateOf(voiceLanguageStore.enabledCodes)
        private set

    /** Deferred UI redesign gap — manual light/dark/auto override, backed by [ThemeStore]. */
    var themeMode by mutableStateOf(themeStore.mode.value)
        private set

    /** Phase 10/12 of docs/SMART_AI_PLAN.md — [SpeechEngineKind.SYSTEM] (Android's built-in
     * recognizer) vs [SpeechEngineKind.VOSK_OFFLINE]/[SpeechEngineKind.WHISPER_OFFLINE] (a
     * downloaded local model, no network needed once it's downloaded). */
    var speechEngineKind by mutableStateOf(speechEngineStore.engineKind)
        private set
    var voskModelId by mutableStateOf(speechEngineStore.voskModelId)
        private set
    var voskModelStates by mutableStateOf(
        VoskModelCatalog.models.associate { model ->
            model.id to OfflineModelUiState(isDownloaded = VoskModelManager.isDownloaded(appContext, model))
        },
    )
        private set

    var whisperModelId by mutableStateOf(speechEngineStore.whisperModelId)
        private set
    var whisperModelStates by mutableStateOf(
        WhisperModelCatalog.models.associate { model ->
            model.id to OfflineModelUiState(isDownloaded = WhisperModelManager.isDownloaded(appContext, model))
        },
    )
        private set

    /** Phase 14 of docs/SMART_AI_PLAN.md — Emergency SOS: who
     * [com.shortcutalter.app.nlu.EmergencySosExecutor] calls/messages, and what it sends.
     * Blank/off by default — see [EmergencySettingsStore]'s own doc comment on why this
     * feature ships with nothing pre-configured. */
    var emergencyNumber by mutableStateOf(emergencySettingsStore.emergencyNumber)
        private set
    var emergencyMessage by mutableStateOf(emergencySettingsStore.message)
        private set
    var emergencyCallEnabled by mutableStateOf(emergencySettingsStore.callEnabled)
        private set
    var emergencyMessageEnabled by mutableStateOf(emergencySettingsStore.messageEnabled)
        private set
    var emergencyNotifyFavoritesEnabled by mutableStateOf(emergencySettingsStore.notifyFavoritesEnabled)
        private set
    var emergencyIncludeLocationEnabled by mutableStateOf(emergencySettingsStore.includeLocationEnabled)
        private set
    var emergencyPermissionsGranted by mutableStateOf(checkEmergencyPermissionsGranted())
        private set

    /** No request-and-result flow exists for this either (special, Settings-only
     * permission) — just re-checks the live state on demand, e.g. right before rendering. */
    fun screenshotAccessEnabled(): Boolean = isScreenshotAccessEnabled()

    fun openAccessibilitySettings() = onOpenAccessibilitySettings()

    /** Same special-permission shape again — "Volume button wake" needs its own
     * Accessibility toggle, checked separately from [volumeWakeEnabled] (this app's own
     * Settings switch): both must be on for a volume press to actually wake the robot. */
    fun volumeWakeAccessEnabled(): Boolean = isVolumeWakeAccessEnabled()

    /** Same shape as [screenshotAccessEnabled]/[openAccessibilitySettings] — "Do Not
     * Disturb access" for "Set Ringer Mode" instead of the accessibility service. */
    fun ringerAccessEnabled(): Boolean = isRingerAccessEnabled()

    fun openRingerAccessSettings() = onOpenRingerAccessSettings()

    /** "Display over other apps" is a *special* permission (same shape as
     * `PermissionGate.ensureWriteSettings`) — Android grants it only through a Settings
     * screen, never a runtime dialog, so [ensureOverlayPermission] is a plain suspend
     * check-then-maybe-launch-Settings function rather than going through
     * `PlatformCapabilities`, which is only for normal runtime-dialog permissions. */
    fun setFloatingButtonEnabled(enabled: Boolean) = viewModelScope.launch {
        if (!enabled) {
            floatingButtonStore.enabled = false
            floatingButtonEnabled = false
            onStopFloatingButton()
            return@launch
        }
        if (ensureOverlayPermission()) {
            floatingButtonStore.enabled = true
            floatingButtonEnabled = true
            onStartFloatingButton()
        } else {
            overlayPermissionError = "Shortcut Alter needs the \"Display over other apps\" " +
                "permission for the floating button — turn it on in the screen that just " +
                "opened, then try again."
        }
    }

    fun dismissOverlayPermissionError() { overlayPermissionError = null }

    /** No special permission to gate on (a media session, unlike an overlay, needs no
     * runtime grant), so this just flips the store and the service straight away. Named
     * `toggle...` rather than `set...` to avoid a JVM signature clash with
     * `headsetButtonEnabled`'s own compiler-generated (if private) setter. */
    fun toggleHeadsetButtonEnabled(enabled: Boolean) {
        headsetButtonStore.enabled = enabled
        headsetButtonEnabled = enabled
        if (enabled) onStartHeadsetButtonService() else onStopHeadsetButtonService()
    }

    /** Turns off future entries being appended to
     * [com.shortcutalter.app.nlu.VoicePipelineLog]'s on-device log — doesn't clear what's
     * already stored (see [com.shortcutalter.app.ui.voice.VoiceCommandLogScreen]'s own
     * "امسح السجل" action for that). */
    fun toggleVoiceCommandLogEnabled(enabled: Boolean) {
        voiceCommandLogStore.saveLogEnabled = enabled
        voiceCommandLogEnabled = enabled
    }

    /** Independent of any shortcut assigned to shake (see `LibraryViewModel.setShakeTriggerShortcut`)
     * — either one alone, or both together, should keep [com.shortcutalter.app.trigger.ShakeDetectorService]
     * running, so this only stops it when neither is set. */
    fun toggleWakeOnShake(enabled: Boolean) {
        shakeTriggerStore.wakeRobotEnabled = enabled
        wakeOnShakeEnabled = enabled
        if (enabled) {
            onStartShakeService()
        } else if (shakeTriggerStore.get() == null) {
            onStopShakeService()
        }
    }

    /** No foreground service of this app's own to start/stop — [VolumeWakeAccessibilityService]
     * is already running (or not) per the system Accessibility toggle; this just flips
     * whether it acts on a volume press once it's running. */
    fun toggleVolumeWake(enabled: Boolean) {
        volumeWakeStore.enabled = enabled
        volumeWakeEnabled = enabled
    }

    /** All of the setters below take effect the next time the relevant feature runs — read
     * once when that voice session/shake service/etc. starts, not observed live — and are
     * named `choose`/`change` rather than `set...` to avoid a JVM signature clash with their
     * properties' own compiler-generated (if private) setters. */
    fun chooseRobotStyle(style: RobotStyle) {
        floatingButtonStore.robotStyle = style
        robotStyle = style
    }

    fun chooseListeningIndicator(indicator: ListeningIndicator) {
        voiceBorderStore.indicator = indicator
        listeningIndicator = indicator
    }

    fun chooseSpectrumStyle(style: VoiceSpectrumStyle) {
        voiceBorderStore.spectrumStyle = style
        spectrumStyle = style
    }

    fun chooseVoiceBorderStyle(style: VoiceBorderStyle) {
        voiceBorderStore.style = style
        voiceBorderStyle = style
    }

    fun changeVoiceBorderThicknessCm(cm: Float) {
        voiceBorderStore.maxThicknessCm = cm
        voiceBorderThicknessCm = cm
    }

    fun changeShakeThresholdG(g: Float) {
        shakeTriggerStore.thresholdG = g
        shakeThresholdG = g
    }

    fun changeFuzzySensitivity(level: Int) {
        quickRunStore.fuzzySensitivity = level
        fuzzySensitivity = level
    }

    fun chooseTtsVoiceGender(gender: TtsVoiceGender) {
        ttsStore.voiceGender = gender
        ttsVoiceGender = gender
    }

    fun changeTtsSpeechRate(rate: Float) {
        ttsStore.speechRate = rate
        ttsSpeechRate = rate
    }

    fun changeTtsPitch(pitch: Float) {
        ttsStore.pitch = pitch
        ttsPitch = pitch
    }

    /** Phase 15 of docs/SMART_AI_PLAN.md — switches which provider [setAiApiKey]/
     * [clearAiApiKey] write to and [aiApiKeySet] reflects; each provider keeps its own key
     * (see [AiSettingsStore]'s own doc comment), so switching back and forth never loses one. */
    fun chooseAiProvider(provider: AiProvider) {
        aiSettingsStore.provider = provider
        aiProvider = provider
        aiApiKeySet = aiSettingsStore.hasApiKey()
    }

    /** Phase 3/15 of docs/SMART_AI_PLAN.md — "bring your own key" for the AI shortcut
     * generator, written to whichever [aiProvider] is currently selected. A blank key is
     * treated the same as clearing it. */
    fun setAiApiKey(key: String) {
        aiSettingsStore.activeApiKey = key.trim()
        aiApiKeySet = key.isNotBlank()
    }

    fun clearAiApiKey() {
        aiSettingsStore.activeApiKey = ""
        aiApiKeySet = false
    }

    fun toggleVoicePack(code: String, enabled: Boolean) {
        val updated = if (enabled) enabledVoicePacks + code else enabledVoicePacks - code
        voiceLanguageStore.enabledCodes = updated
        enabledVoicePacks = updated
    }

    fun chooseThemeMode(mode: AppThemeMode) {
        themeStore.setMode(mode)
        themeMode = mode
    }

    fun chooseSpeechEngine(kind: SpeechEngineKind) {
        speechEngineStore.engineKind = kind
        speechEngineKind = kind
    }

    fun chooseVoskModel(id: String) {
        speechEngineStore.voskModelId = id
        voskModelId = id
    }

    /** No-ops if [model] is already downloading — [VoiceRunActivity] itself checks
     * [VoskModelManager.isDownloaded] before ever starting a listening session, so a
     * half-downloaded model is never picked up mid-download. */
    fun downloadVoskModel(model: VoskModelInfo) {
        if (voskModelStates[model.id]?.isDownloading == true) return
        setVoskState(model.id) { it.copy(isDownloading = true, progress = 0f, error = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // Evicts a stale cached Model before download() wipes and rewrites this
                    // model's files, so VoskModelCache never hands a later session a Model
                    // instance pointing at data that's since changed underneath it.
                    VoskModelCache.evict(model.id)
                    VoskModelManager.download(appContext, model) { progress ->
                        setVoskState(model.id) { it.copy(progress = progress) }
                    }
                }
                setVoskState(model.id) { it.copy(isDownloading = false, progress = 1f, isDownloaded = true) }
            } catch (e: Exception) {
                setVoskState(model.id) {
                    it.copy(isDownloading = false, progress = 0f, error = e.message ?: "Download failed")
                }
            }
        }
    }

    fun deleteVoskModel(model: VoskModelInfo) {
        VoskModelManager.delete(appContext, model)
        VoskModelCache.evict(model.id)
        setVoskState(model.id) { it.copy(isDownloaded = false, progress = 0f, error = null) }
    }

    private fun setVoskState(modelId: String, update: (OfflineModelUiState) -> OfflineModelUiState) {
        val current = voskModelStates[modelId] ?: OfflineModelUiState(isDownloaded = false)
        voskModelStates = voskModelStates + (modelId to update(current))
    }

    fun chooseWhisperModel(id: String) {
        speechEngineStore.whisperModelId = id
        whisperModelId = id
    }

    /** No-ops if [model] is already downloading — same rationale as [downloadVoskModel]. */
    fun downloadWhisperModel(model: WhisperModelInfo) {
        if (whisperModelStates[model.id]?.isDownloading == true) return
        setWhisperState(model.id) { it.copy(isDownloading = true, progress = 0f, error = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    WhisperModelManager.download(appContext, model) { progress ->
                        setWhisperState(model.id) { it.copy(progress = progress) }
                    }
                }
                setWhisperState(model.id) { it.copy(isDownloading = false, progress = 1f, isDownloaded = true) }
            } catch (e: Exception) {
                setWhisperState(model.id) {
                    it.copy(isDownloading = false, progress = 0f, error = e.message ?: "Download failed")
                }
            }
        }
    }

    fun deleteWhisperModel(model: WhisperModelInfo) {
        WhisperModelManager.delete(appContext, model)
        setWhisperState(model.id) { it.copy(isDownloaded = false, progress = 0f, error = null) }
    }

    private fun setWhisperState(modelId: String, update: (OfflineModelUiState) -> OfflineModelUiState) {
        val current = whisperModelStates[modelId] ?: OfflineModelUiState(isDownloaded = false)
        whisperModelStates = whisperModelStates + (modelId to update(current))
    }

    fun changeEmergencyNumber(number: String) {
        emergencySettingsStore.emergencyNumber = number
        emergencyNumber = number
    }

    fun changeEmergencyMessage(message: String) {
        emergencySettingsStore.message = message
        emergencyMessage = message
    }

    fun toggleEmergencyCall(enabled: Boolean) {
        emergencySettingsStore.callEnabled = enabled
        emergencyCallEnabled = enabled
    }

    fun toggleEmergencyMessageEnabled(enabled: Boolean) {
        emergencySettingsStore.messageEnabled = enabled
        emergencyMessageEnabled = enabled
    }

    fun toggleEmergencyNotifyFavorites(enabled: Boolean) {
        emergencySettingsStore.notifyFavoritesEnabled = enabled
        emergencyNotifyFavoritesEnabled = enabled
    }

    fun toggleEmergencyIncludeLocation(enabled: Boolean) {
        emergencySettingsStore.includeLocationEnabled = enabled
        emergencyIncludeLocationEnabled = enabled
    }

    /** Requests every runtime permission an enabled Emergency SOS capability needs —
     * `CALL_PHONE`/`READ_CONTACTS`/`ACCESS_FINE_LOCATION` — reusing the exact
     * `PlatformCapability` entries `communication.call`/`communication.get_contact`/
     * `device.get_location` already declare for the identical permissions, rather than
     * inventing separate "emergency.*" capabilities for the same three permissions. Each is
     * requested independently so one denial doesn't stop the others from being asked. */
    fun grantEmergencyPermissions() = viewModelScope.launch {
        for (actionType in EMERGENCY_PERMISSION_ACTION_TYPES) {
            try {
                permissionGate.ensure(actionType)
            } catch (e: ShortcutException) {
                // Reflected in emergencyPermissionsGranted below, not re-thrown — the user
                // sees which permissions are still missing rather than a crash.
            }
        }
        emergencyPermissionsGranted = checkEmergencyPermissionsGranted()
    }

    private fun checkEmergencyPermissionsGranted(): Boolean =
        EMERGENCY_PERMISSION_ACTION_TYPES.all { actionType ->
            val permission = PlatformCapabilities.requiredBy(actionType)?.permission
            permission == null || permissionGate.isGranted(permission)
        }

    private companion object {
        val EMERGENCY_PERMISSION_ACTION_TYPES =
            listOf("communication.call", "communication.get_contact", "device.get_location")
    }

    class Factory(
        private val appContext: Context,
        private val speechEngineStore: SpeechEngineStore,
        private val floatingButtonStore: FloatingButtonStore,
        private val voiceBorderStore: VoiceBorderStore,
        private val shakeTriggerStore: ShakeTriggerStore,
        private val quickRunStore: QuickRunStore,
        private val ttsStore: TtsStore,
        private val headsetButtonStore: HeadsetButtonStore,
        private val volumeWakeStore: VolumeWakeStore,
        private val ensureOverlayPermission: suspend () -> Boolean,
        private val onStartFloatingButton: () -> Unit,
        private val onStopFloatingButton: () -> Unit,
        private val onStartHeadsetButtonService: () -> Unit,
        private val onStopHeadsetButtonService: () -> Unit,
        private val onStartShakeService: () -> Unit,
        private val onStopShakeService: () -> Unit,
        private val isScreenshotAccessEnabled: () -> Boolean,
        private val onOpenAccessibilitySettings: () -> Unit,
        private val isVolumeWakeAccessEnabled: () -> Boolean,
        private val isRingerAccessEnabled: () -> Boolean,
        private val onOpenRingerAccessSettings: () -> Unit,
        private val aiSettingsStore: AiSettingsStore,
        private val voiceLanguageStore: VoiceLanguageStore,
        private val themeStore: ThemeStore,
        private val emergencySettingsStore: EmergencySettingsStore,
        private val permissionGate: PermissionGate,
        private val voiceCommandLogStore: VoiceCommandLogStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                appContext,
                speechEngineStore,
                floatingButtonStore,
                voiceBorderStore,
                shakeTriggerStore,
                quickRunStore,
                ttsStore,
                headsetButtonStore,
                volumeWakeStore,
                ensureOverlayPermission,
                onStartFloatingButton,
                onStopFloatingButton,
                onStartHeadsetButtonService,
                onStopHeadsetButtonService,
                onStartShakeService,
                onStopShakeService,
                isScreenshotAccessEnabled,
                onOpenAccessibilitySettings,
                isVolumeWakeAccessEnabled,
                isRingerAccessEnabled,
                onOpenRingerAccessSettings,
                aiSettingsStore,
                voiceLanguageStore,
                themeStore,
                emergencySettingsStore,
                permissionGate,
                voiceCommandLogStore,
            ) as T
    }
}

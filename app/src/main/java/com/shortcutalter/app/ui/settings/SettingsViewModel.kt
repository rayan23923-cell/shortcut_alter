package com.shortcutalter.app.ui.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.trigger.VoiceLanguageStore
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import com.shortcutalter.core.engine.ShortcutException
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val appContext: Context,
    private val floatingButtonStore: FloatingButtonStore,
    private val voiceBorderStore: VoiceBorderStore,
    private val shakeTriggerStore: ShakeTriggerStore,
    private val quickRunStore: QuickRunStore,
    private val ttsStore: TtsStore,
    private val headsetButtonStore: HeadsetButtonStore,
    private val ensureOverlayPermission: suspend () -> Boolean,
    private val onStartFloatingButton: () -> Unit,
    private val onStopFloatingButton: () -> Unit,
    private val onStartHeadsetButtonService: () -> Unit,
    private val onStopHeadsetButtonService: () -> Unit,
    private val isRingerAccessEnabled: () -> Boolean,
    private val onOpenRingerAccessSettings: () -> Unit,
    private val aiSettingsStore: AiSettingsStore,
    private val voiceLanguageStore: VoiceLanguageStore,
    private val themeStore: ThemeStore,
    private val emergencySettingsStore: EmergencySettingsStore,
    private val permissionGate: PermissionGate,
) : ViewModel() {
    var floatingButtonEnabled by mutableStateOf(floatingButtonStore.enabled)
        private set
    var overlayPermissionError by mutableStateOf<String?>(null)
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

    /** Settings › Permissions: one row per kind of access (label res id to granted). */
    var permissionStatus by mutableStateOf(computePermissionStatus())
        private set

    fun refreshPermissions() {
        permissionStatus = computePermissionStatus()
        emergencyPermissionsGranted = checkEmergencyPermissionsGranted()
    }

    fun grantAllPermissions() = viewModelScope.launch {
        runCatching { permissionGate.ensureAll() }
        refreshPermissions()
    }

    private fun computePermissionStatus(): List<Pair<Int, Boolean>> =
        PlatformCapabilities.all.flatMap { it.permissions }.distinct()
            .filter { com.shortcutalter.app.platform.permissions.PermissionGate.appliesOnThisDevice(it) }
            .groupBy { com.shortcutalter.app.platform.permissions.PermissionGate.labelRes(it) }
            .map { (label, perms) -> label to perms.all { permissionGate.isGranted(it) } }

    /** No request-and-result flow exists for this (special, Settings-only permission) —
     * just re-checks the live state on demand, e.g. right before rendering. "Do Not
     * Disturb access" for "Set Ringer Mode". */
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
            overlayPermissionError = "Wamid needs the \"Display over other apps\" " +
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

    /** All of the setters below take effect the next time the relevant feature runs — read
     * once when that voice session/shake service/etc. starts, not observed live — and are
     * named `choose`/`change` rather than `set...` to avoid a JVM signature clash with their
     * properties' own compiler-generated (if private) setters. */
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
        private val floatingButtonStore: FloatingButtonStore,
        private val voiceBorderStore: VoiceBorderStore,
        private val shakeTriggerStore: ShakeTriggerStore,
        private val quickRunStore: QuickRunStore,
        private val ttsStore: TtsStore,
        private val headsetButtonStore: HeadsetButtonStore,
        private val ensureOverlayPermission: suspend () -> Boolean,
        private val onStartFloatingButton: () -> Unit,
        private val onStopFloatingButton: () -> Unit,
        private val onStartHeadsetButtonService: () -> Unit,
        private val onStopHeadsetButtonService: () -> Unit,
        private val isRingerAccessEnabled: () -> Boolean,
        private val onOpenRingerAccessSettings: () -> Unit,
        private val aiSettingsStore: AiSettingsStore,
        private val voiceLanguageStore: VoiceLanguageStore,
        private val themeStore: ThemeStore,
        private val emergencySettingsStore: EmergencySettingsStore,
        private val permissionGate: PermissionGate,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                appContext,
                floatingButtonStore,
                voiceBorderStore,
                shakeTriggerStore,
                quickRunStore,
                ttsStore,
                headsetButtonStore,
                ensureOverlayPermission,
                onStartFloatingButton,
                onStopFloatingButton,
                onStartHeadsetButtonService,
                onStopHeadsetButtonService,
                isRingerAccessEnabled,
                onOpenRingerAccessSettings,
                aiSettingsStore,
                voiceLanguageStore,
                themeStore,
                emergencySettingsStore,
                permissionGate,
            ) as T
    }
}

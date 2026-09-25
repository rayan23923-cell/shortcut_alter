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
import com.shortcutalter.app.speech.VoskModelCatalog
import com.shortcutalter.app.speech.VoskModelInfo
import com.shortcutalter.app.speech.VoskModelManager
import com.shortcutalter.app.trigger.AiSettingsStore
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One [VoskModelInfo]'s download state, as shown in Settings. [error] holds the last
 * download failure's message, if any — cleared on the next attempt. */
data class VoskModelUiState(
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
    private val ensureOverlayPermission: suspend () -> Boolean,
    private val onStartFloatingButton: () -> Unit,
    private val onStopFloatingButton: () -> Unit,
    private val onStartHeadsetButtonService: () -> Unit,
    private val onStopHeadsetButtonService: () -> Unit,
    private val isScreenshotAccessEnabled: () -> Boolean,
    private val onOpenAccessibilitySettings: () -> Unit,
    private val isRingerAccessEnabled: () -> Boolean,
    private val onOpenRingerAccessSettings: () -> Unit,
    private val aiSettingsStore: AiSettingsStore,
    private val voiceLanguageStore: VoiceLanguageStore,
    private val themeStore: ThemeStore,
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

    /** Only whether a key is set is kept in Compose state — the key itself is written
     * straight through to [AiSettingsStore]'s encrypted storage and never held here. */
    var aiApiKeySet by mutableStateOf(aiSettingsStore.hasApiKey())
        private set

    /** Phase 7 of docs/SMART_AI_PLAN.md — which registered voice-language/dialect packs
     * (see [VoiceLanguageRegistry]) are considered when matching a spoken/typed command. */
    var enabledVoicePacks by mutableStateOf(voiceLanguageStore.enabledCodes)
        private set

    /** Deferred UI redesign gap — manual light/dark/auto override, backed by [ThemeStore]. */
    var themeMode by mutableStateOf(themeStore.mode.value)
        private set

    /** Phase 10 of docs/SMART_AI_PLAN.md — [SpeechEngineKind.SYSTEM] (Android's built-in
     * recognizer) vs [SpeechEngineKind.VOSK_OFFLINE] (a downloaded local model, no network
     * needed once it's downloaded). */
    var speechEngineKind by mutableStateOf(speechEngineStore.engineKind)
        private set
    var voskLanguageCode by mutableStateOf(speechEngineStore.voskLanguageCode)
        private set
    var voskModelStates by mutableStateOf(
        VoskModelCatalog.models.associate { model ->
            model.languageCode to VoskModelUiState(isDownloaded = VoskModelManager.isDownloaded(appContext, model))
        },
    )
        private set

    /** No request-and-result flow exists for this either (special, Settings-only
     * permission) — just re-checks the live state on demand, e.g. right before rendering. */
    fun screenshotAccessEnabled(): Boolean = isScreenshotAccessEnabled()

    fun openAccessibilitySettings() = onOpenAccessibilitySettings()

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

    /** Phase 3 of docs/SMART_AI_PLAN.md — "bring your own key" for the AI shortcut
     * generator. A blank key is treated the same as clearing it. */
    fun setAiApiKey(key: String) {
        aiSettingsStore.apiKey = key.trim()
        aiApiKeySet = key.isNotBlank()
    }

    fun clearAiApiKey() {
        aiSettingsStore.apiKey = ""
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

    fun chooseVoskLanguage(code: String) {
        speechEngineStore.voskLanguageCode = code
        voskLanguageCode = code
    }

    /** No-ops if [model] is already downloading — [VoiceRunActivity] itself checks
     * [VoskModelManager.isDownloaded] before ever starting a listening session, so a
     * half-downloaded model is never picked up mid-download. */
    fun downloadVoskModel(model: VoskModelInfo) {
        if (voskModelStates[model.languageCode]?.isDownloading == true) return
        setVoskState(model.languageCode) { it.copy(isDownloading = true, progress = 0f, error = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    VoskModelManager.download(appContext, model) { progress ->
                        setVoskState(model.languageCode) { it.copy(progress = progress) }
                    }
                }
                setVoskState(model.languageCode) { it.copy(isDownloading = false, progress = 1f, isDownloaded = true) }
            } catch (e: Exception) {
                setVoskState(model.languageCode) {
                    it.copy(isDownloading = false, progress = 0f, error = e.message ?: "Download failed")
                }
            }
        }
    }

    fun deleteVoskModel(model: VoskModelInfo) {
        VoskModelManager.delete(appContext, model)
        setVoskState(model.languageCode) { it.copy(isDownloaded = false, progress = 0f, error = null) }
    }

    private fun setVoskState(languageCode: String, update: (VoskModelUiState) -> VoskModelUiState) {
        val current = voskModelStates[languageCode] ?: VoskModelUiState(isDownloaded = false)
        voskModelStates = voskModelStates + (languageCode to update(current))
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
        private val ensureOverlayPermission: suspend () -> Boolean,
        private val onStartFloatingButton: () -> Unit,
        private val onStopFloatingButton: () -> Unit,
        private val onStartHeadsetButtonService: () -> Unit,
        private val onStopHeadsetButtonService: () -> Unit,
        private val isScreenshotAccessEnabled: () -> Boolean,
        private val onOpenAccessibilitySettings: () -> Unit,
        private val isRingerAccessEnabled: () -> Boolean,
        private val onOpenRingerAccessSettings: () -> Unit,
        private val aiSettingsStore: AiSettingsStore,
        private val voiceLanguageStore: VoiceLanguageStore,
        private val themeStore: ThemeStore,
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
                ensureOverlayPermission,
                onStartFloatingButton,
                onStopFloatingButton,
                onStartHeadsetButtonService,
                onStopHeadsetButtonService,
                isScreenshotAccessEnabled,
                onOpenAccessibilitySettings,
                isRingerAccessEnabled,
                onOpenRingerAccessSettings,
                aiSettingsStore,
                voiceLanguageStore,
                themeStore,
            ) as T
    }
}

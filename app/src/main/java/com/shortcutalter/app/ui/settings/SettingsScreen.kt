package com.shortcutalter.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedLabel
import com.shortcutalter.app.speech.SpeechEngineKind
import com.shortcutalter.app.speech.VoskModelCatalog
import com.shortcutalter.app.speech.WhisperModelCatalog
import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.ShakeTriggerStore
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.trigger.ListeningIndicator
import com.shortcutalter.app.ui.voice.VoiceSpectrum
import com.shortcutalter.app.ui.voice.VoiceSpectrumStyle
import com.shortcutalter.app.ui.voice.rememberDemoVoiceLevel
import com.shortcutalter.app.widget.RobotStyle
import com.shortcutalter.app.widget.RobotView
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import kotlin.math.round
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenVoiceCommandsCatalog: () -> Unit,
    onOpenVoiceCommandLog: () -> Unit,
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            SectionHeader(stringResource(R.string.settings_section_voice_language))

            ListItem(
                headlineContent = { Text(stringResource(R.string.voice_catalog_title)) },
                supportingContent = { Text(stringResource(R.string.settings_voice_catalog_desc)) },
                modifier = Modifier.clickable(onClick = onOpenVoiceCommandsCatalog),
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_voice_command_log_title)) },
                supportingContent = { Text(stringResource(R.string.settings_voice_command_log_desc)) },
                trailingContent = {
                    Switch(checked = viewModel.voiceCommandLogEnabled, onCheckedChange = viewModel::toggleVoiceCommandLogEnabled)
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.voice_command_log_title)) },
                supportingContent = { Text(stringResource(R.string.settings_voice_command_log_open_desc)) },
                modifier = Modifier.clickable(onClick = onOpenVoiceCommandLog),
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_listening_indicator_title)) },
                supportingContent = { Text(stringResource(R.string.settings_listening_indicator_desc)) },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(ListeningIndicator.entries) { indicator ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.listeningIndicator == indicator,
                        onClick = { viewModel.chooseListeningIndicator(indicator) },
                        label = { Text(indicator.localizedLabel(context)) },
                    )
                }
            }

            if (viewModel.listeningIndicator == ListeningIndicator.SPECTRUM) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_spectrum_style_title)) },
                    supportingContent = { Text(stringResource(R.string.settings_spectrum_style_desc)) },
                )
                SpectrumStylePicker(selected = viewModel.spectrumStyle, onSelect = viewModel::chooseSpectrumStyle)
            } else {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_border_style_title)) },
                    supportingContent = { Text(stringResource(R.string.settings_border_style_desc)) },
                )
                LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                    items(VoiceBorderStyle.entries) { style ->
                        FilterChip(
                            modifier = Modifier.padding(end = 8.dp),
                            selected = viewModel.voiceBorderStyle == style,
                            onClick = { viewModel.chooseVoiceBorderStyle(style) },
                            label = { Text(style.localizedLabel(context)) },
                        )
                    }
                }

                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_border_width_title)) },
                    supportingContent = {
                        Text(stringResource(R.string.settings_border_width_desc, formatOneDecimal(viewModel.voiceBorderThicknessCm)))
                    },
                )
                SliderRow(
                    value = viewModel.voiceBorderThicknessCm,
                    onValueChange = viewModel::changeVoiceBorderThicknessCm,
                    valueRange = VoiceBorderStore.MIN_THICKNESS_CM..VoiceBorderStore.MAX_THICKNESS_CM,
                )
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_shake_title)) },
                supportingContent = {
                    Text(stringResource(R.string.settings_shake_desc, formatOneDecimal(viewModel.shakeThresholdG)))
                },
            )
            SliderRow(
                value = viewModel.shakeThresholdG,
                onValueChange = viewModel::changeShakeThresholdG,
                valueRange = ShakeTriggerStore.MIN_THRESHOLD_G..ShakeTriggerStore.MAX_THRESHOLD_G,
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_fuzzy_title)) },
                supportingContent = {
                    Text(stringResource(R.string.settings_fuzzy_desc, fuzzySensitivityLabel(viewModel.fuzzySensitivity)))
                },
            )
            SliderRow(
                value = viewModel.fuzzySensitivity.toFloat(),
                onValueChange = { viewModel.changeFuzzySensitivity(it.roundToInt()) },
                valueRange = QuickRunStore.MIN_FUZZY_SENSITIVITY.toFloat()..QuickRunStore.MAX_FUZZY_SENSITIVITY.toFloat(),
                steps = QuickRunStore.MAX_FUZZY_SENSITIVITY - QuickRunStore.MIN_FUZZY_SENSITIVITY - 1,
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_tts_voice_title)) },
                supportingContent = { Text(stringResource(R.string.settings_tts_voice_desc)) },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(TtsVoiceGender.entries) { gender ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.ttsVoiceGender == gender,
                        onClick = { viewModel.chooseTtsVoiceGender(gender) },
                        label = { Text(gender.localizedLabel(context)) },
                    )
                }
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_tts_rate_title)) },
                supportingContent = { Text(stringResource(R.string.settings_tts_rate_desc, formatOneDecimal(viewModel.ttsSpeechRate))) },
            )
            SliderRow(
                value = viewModel.ttsSpeechRate,
                onValueChange = viewModel::changeTtsSpeechRate,
                valueRange = TtsStore.MIN_RATE..TtsStore.MAX_RATE,
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_tts_pitch_title)) },
                supportingContent = { Text(stringResource(R.string.settings_tts_pitch_desc, formatOneDecimal(viewModel.ttsPitch))) },
            )
            SliderRow(
                value = viewModel.ttsPitch,
                onValueChange = viewModel::changeTtsPitch,
                valueRange = TtsStore.MIN_PITCH..TtsStore.MAX_PITCH,
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_headset_title)) },
                supportingContent = { Text(stringResource(R.string.settings_headset_desc)) },
                trailingContent = {
                    Switch(checked = viewModel.headsetButtonEnabled, onCheckedChange = viewModel::toggleHeadsetButtonEnabled)
                },
            )

            SectionHeader(stringResource(R.string.settings_section_robot_wake))

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_wake_shake_title)) },
                supportingContent = { Text(stringResource(R.string.settings_wake_shake_desc)) },
                trailingContent = {
                    Switch(checked = viewModel.wakeOnShakeEnabled, onCheckedChange = viewModel::toggleWakeOnShake)
                },
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_wake_volume_title)) },
                supportingContent = { Text(stringResource(R.string.settings_wake_volume_desc)) },
                trailingContent = {
                    Switch(checked = viewModel.volumeWakeEnabled, onCheckedChange = viewModel::toggleVolumeWake)
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_wake_volume_access_title)) },
                supportingContent = {
                    Column {
                        Text(stringResource(R.string.settings_wake_volume_access_desc))
                        if (!viewModel.volumeWakeAccessEnabled()) {
                            Text(
                                stringResource(R.string.settings_not_enabled_yet),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                trailingContent = {
                    TextButton(onClick = viewModel::openAccessibilitySettings) { Text(stringResource(R.string.settings_open_settings)) }
                },
            )

            Text(
                stringResource(R.string.settings_wake_power_button_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_voice_packs_title)) },
                supportingContent = { Text(stringResource(R.string.settings_voice_packs_desc)) },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(VoiceLanguageRegistry.packs) { pack ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = pack.code in viewModel.enabledVoicePacks,
                        onClick = { viewModel.toggleVoicePack(pack.code, pack.code !in viewModel.enabledVoicePacks) },
                        label = { Text(pack.displayName) },
                    )
                }
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_speech_engine_title)) },
                supportingContent = { Text(stringResource(R.string.settings_speech_engine_desc)) },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(listOf(SpeechEngineKind.SYSTEM, SpeechEngineKind.VOSK_OFFLINE, SpeechEngineKind.WHISPER_OFFLINE)) { kind ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.speechEngineKind == kind,
                        onClick = { viewModel.chooseSpeechEngine(kind) },
                        label = {
                            Text(
                                stringResource(
                                    when (kind) {
                                        SpeechEngineKind.SYSTEM -> R.string.speech_engine_system
                                        SpeechEngineKind.VOSK_OFFLINE -> R.string.speech_engine_vosk_offline
                                        SpeechEngineKind.WHISPER_OFFLINE -> R.string.speech_engine_whisper_offline
                                    },
                                ),
                            )
                        },
                    )
                }
            }

            if (viewModel.speechEngineKind == SpeechEngineKind.VOSK_OFFLINE) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_vosk_language_title)) },
                    supportingContent = { Text(stringResource(R.string.settings_vosk_language_desc)) },
                )
                LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp)) {
                    items(VoskModelCatalog.models) { model ->
                        FilterChip(
                            modifier = Modifier.padding(end = 8.dp),
                            selected = viewModel.voskModelId == model.id,
                            onClick = { viewModel.chooseVoskModel(model.id) },
                            label = { Text(model.displayName) },
                        )
                    }
                }
                VoskModelCatalog.byId(viewModel.voskModelId)?.let { model ->
                    OfflineModelDownloadRow(
                        qualityNote = model.qualityNote,
                        state = viewModel.voskModelStates[model.id],
                        approxSizeMb = model.approxSizeMb,
                        onDownload = { viewModel.downloadVoskModel(model) },
                        onDelete = { viewModel.deleteVoskModel(model) },
                    )
                }
            }

            if (viewModel.speechEngineKind == SpeechEngineKind.WHISPER_OFFLINE) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_whisper_model_title)) },
                    supportingContent = { Text(stringResource(R.string.settings_whisper_model_desc)) },
                )
                LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp)) {
                    items(WhisperModelCatalog.models) { model ->
                        FilterChip(
                            modifier = Modifier.padding(end = 8.dp),
                            selected = viewModel.whisperModelId == model.id,
                            onClick = { viewModel.chooseWhisperModel(model.id) },
                            label = { Text(model.displayName) },
                        )
                    }
                }
                WhisperModelCatalog.byId(viewModel.whisperModelId)?.let { model ->
                    OfflineModelDownloadRow(
                        qualityNote = model.qualityNote,
                        state = viewModel.whisperModelStates[model.id],
                        approxSizeMb = model.approxSizeMb,
                        onDownload = { viewModel.downloadWhisperModel(model) },
                        onDelete = { viewModel.deleteWhisperModel(model) },
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_section_appearance))

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_theme_title)) },
                supportingContent = { Text(stringResource(R.string.settings_theme_desc)) },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(AppThemeMode.entries) { mode ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.themeMode == mode,
                        onClick = { viewModel.chooseThemeMode(mode) },
                        label = { Text(mode.localizedLabel(context)) },
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_section_general))

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_floating_button_title)) },
                supportingContent = { Text(stringResource(R.string.settings_floating_button_desc)) },
                trailingContent = {
                    Switch(checked = viewModel.floatingButtonEnabled, onCheckedChange = viewModel::setFloatingButtonEnabled)
                },
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_robot_style_title)) },
                supportingContent = { Text(stringResource(R.string.settings_robot_style_desc)) },
            )
            RobotStylePicker(selected = viewModel.robotStyle, onSelect = viewModel::chooseRobotStyle)

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_screenshot_title)) },
                supportingContent = {
                    Column {
                        Text(stringResource(R.string.settings_screenshot_desc))
                        if (!viewModel.screenshotAccessEnabled()) {
                            Text(
                                stringResource(R.string.settings_not_enabled_yet),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                trailingContent = {
                    TextButton(onClick = viewModel::openAccessibilitySettings) { Text(stringResource(R.string.settings_open_settings)) }
                },
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_ringer_title)) },
                supportingContent = {
                    Column {
                        Text(stringResource(R.string.settings_ringer_desc))
                        if (!viewModel.ringerAccessEnabled()) {
                            Text(
                                stringResource(R.string.settings_not_enabled_yet),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                trailingContent = {
                    TextButton(onClick = viewModel::openRingerAccessSettings) { Text(stringResource(R.string.settings_open_settings)) }
                },
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_ai_provider_title)) },
                supportingContent = {
                    Text(
                        stringResource(
                            if (viewModel.aiProvider == AiProvider.GEMINI) R.string.settings_ai_provider_gemini_desc
                            else R.string.settings_ai_provider_anthropic_desc,
                        ),
                    )
                },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(AiProvider.entries) { provider ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.aiProvider == provider,
                        onClick = { viewModel.chooseAiProvider(provider) },
                        label = {
                            Text(
                                stringResource(
                                    if (provider == AiProvider.GEMINI) R.string.settings_ai_provider_gemini
                                    else R.string.settings_ai_provider_anthropic,
                                ),
                            )
                        },
                    )
                }
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_ai_key_title)) },
                supportingContent = { Text(stringResource(R.string.settings_ai_key_desc)) },
            )
            var apiKeyInput by remember(viewModel.aiProvider) { mutableStateOf("") }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = {
                        Text(stringResource(if (viewModel.aiApiKeySet) R.string.settings_ai_key_label_new else R.string.settings_ai_key_label))
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { viewModel.setAiApiKey(apiKeyInput); apiKeyInput = "" },
                    enabled = apiKeyInput.isNotBlank(),
                ) { Text(stringResource(R.string.settings_save)) }
            }
            if (viewModel.aiApiKeySet) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.settings_key_saved), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = viewModel::clearAiApiKey) { Text(stringResource(R.string.common_remove)) }
                }
            }

            SectionHeader(stringResource(R.string.settings_section_emergency))
            EmergencySection(viewModel)
        }
    }

    viewModel.overlayPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissOverlayPermissionError,
            title = { Text(stringResource(R.string.settings_floating_button_error_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissOverlayPermissionError) { Text(stringResource(R.string.common_ok)) } },
        )
    }
}

/** UI Redesign Phase ي (docs/UI_REDESIGN_PLAN.md) — a plain section label, not a navigable
 * sub-screen: grouping every existing setting under "Voice & Language"/"General" headers
 * matches the mockup's visual organization without the risk of restructuring navigation or
 * moving state around sub-screens for ~15 real settings accumulated across Phases 1-8. */
/** Phase 14 of docs/SMART_AI_PLAN.md — Emergency SOS setup: the number to call/message, the
 * message text, which of the four capabilities are on, and a way to grant the runtime
 * permissions they need up front (rather than mid-emergency, when a permission dialog would
 * just be one more thing standing in the way). */
@Composable
private fun EmergencySection(viewModel: SettingsViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_emergency_desc)) },
        supportingContent = { Text(stringResource(R.string.settings_emergency_message_caveat)) },
    )

    var numberInput by remember(viewModel.emergencyNumber) { mutableStateOf(viewModel.emergencyNumber) }
    OutlinedTextField(
        value = numberInput,
        onValueChange = { numberInput = it; viewModel.changeEmergencyNumber(it) },
        label = { Text(stringResource(R.string.settings_emergency_number_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )

    var messageInput by remember(viewModel.emergencyMessage) { mutableStateOf(viewModel.emergencyMessage) }
    OutlinedTextField(
        value = messageInput,
        onValueChange = { messageInput = it; viewModel.changeEmergencyMessage(it) },
        label = { Text(stringResource(R.string.settings_emergency_message_label)) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )

    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_emergency_call_title)) },
        trailingContent = { Switch(checked = viewModel.emergencyCallEnabled, onCheckedChange = viewModel::toggleEmergencyCall) },
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_emergency_message_toggle_title)) },
        trailingContent = { Switch(checked = viewModel.emergencyMessageEnabled, onCheckedChange = viewModel::toggleEmergencyMessageEnabled) },
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_emergency_favorites_title)) },
        supportingContent = { Text(stringResource(R.string.settings_emergency_favorites_desc)) },
        trailingContent = {
            Switch(checked = viewModel.emergencyNotifyFavoritesEnabled, onCheckedChange = viewModel::toggleEmergencyNotifyFavorites)
        },
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_emergency_location_title)) },
        trailingContent = {
            Switch(checked = viewModel.emergencyIncludeLocationEnabled, onCheckedChange = viewModel::toggleEmergencyIncludeLocation)
        },
    )

    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_emergency_permissions_title)) },
        supportingContent = {
            if (!viewModel.emergencyPermissionsGranted) {
                Text(
                    stringResource(R.string.settings_not_enabled_yet),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        trailingContent = {
            TextButton(onClick = viewModel::grantEmergencyPermissions) { Text(stringResource(R.string.settings_emergency_grant_permissions)) }
        },
    )
}

/** The qualityNote/progress/download-or-delete block shared by the Vosk and Whisper model
 * pickers above — same shape ([OfflineModelUiState]) for both, just a different catalog. */
@Composable
private fun OfflineModelDownloadRow(
    qualityNote: String?,
    state: OfflineModelUiState?,
    approxSizeMb: Int,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        qualityNote?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp))
        }
        when {
            state?.isDownloading == true -> {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                )
                Text(stringResource(R.string.offline_model_downloading), style = MaterialTheme.typography.bodySmall)
            }
            state?.isDownloaded == true -> {
                Row {
                    Text(
                        stringResource(R.string.offline_model_downloaded),
                        modifier = Modifier.padding(top = 12.dp, end = 8.dp),
                    )
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.offline_model_delete))
                    }
                }
            }
            else -> {
                Row {
                    Button(onClick = onDownload) {
                        Text(stringResource(R.string.offline_model_download))
                    }
                    Text(
                        stringResource(R.string.offline_model_size_hint, approxSizeMb),
                        modifier = Modifier.padding(start = 8.dp, top = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        state?.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange, steps = steps)
    }
}

@Composable
private fun fuzzySensitivityLabel(level: Int): String = when (level) {
    0 -> stringResource(R.string.settings_fuzzy_strict)
    1 -> stringResource(R.string.settings_fuzzy_balanced)
    2 -> stringResource(R.string.settings_fuzzy_loose)
    else -> stringResource(R.string.settings_fuzzy_very_loose)
}

private fun formatOneDecimal(value: Float): String = (round(value * 10) / 10).toString()

/** A card per [RobotStyle], each showing the live (animated) robot in that look — the same
 * view the floating button uses, so what you pick is exactly what floats on screen. */
@Composable
private fun RobotStylePicker(selected: RobotStyle, onSelect: (RobotStyle) -> Unit) {
    val context = LocalContext.current
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(RobotStyle.entries) { style ->
            ChoiceCard(isSelected = style == selected, onClick = { onSelect(style) }) {
                AndroidView(
                    factory = { RobotView(it) },
                    update = { it.style = style },
                    modifier = Modifier.size(width = 56.dp, height = 64.dp),
                )
                Text(
                    style.localizedLabel(context),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** A card per [VoiceSpectrumStyle], each animating on a demo voice level so the choices can
 * be compared without speaking. */
@Composable
private fun SpectrumStylePicker(selected: VoiceSpectrumStyle, onSelect: (VoiceSpectrumStyle) -> Unit) {
    val context = LocalContext.current
    val demoLevel = rememberDemoVoiceLevel()
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(VoiceSpectrumStyle.entries) { style ->
            ChoiceCard(isSelected = style == selected, onClick = { onSelect(style) }) {
                VoiceSpectrum(level = demoLevel, style = style, modifier = Modifier.size(width = 96.dp, height = 56.dp))
                Text(
                    style.localizedLabel(context),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceCard(isSelected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { content() }
    }
}

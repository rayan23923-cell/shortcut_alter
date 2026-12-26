package com.shortcutalter.app.ui.settings

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.google.mlkit.genai.common.FeatureStatus
import com.shortcutalter.app.speech.MlKitSpeech
import com.shortcutalter.app.speech.OfflineSpeech
import kotlinx.coroutines.launch
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.ui.more.HairlineDivider

/**
 * Settings > Voice > Assistant: how the voice assistant is opened (as the phone's assistant
 * by holding power/home, by shaking, by the Quick Settings tile), its signature look and
 * feel, and the remembered phrases that make repeated commands instant.
 */
@Composable
fun AssistantSettingsGroups() {
    val context = LocalContext.current
    val container = (context.applicationContext as ShortcutAlterApp).container
    var isAssistant by remember { mutableStateOf(isDefaultAssistant(context)) }
    LaunchedEffect(Unit) { isAssistant = isDefaultAssistant(context) }
    var shakeOpens by remember { mutableStateOf(container.shakeTriggerStore.opensAssistant) }
    val border = remember { VoiceBorderStore(context) }
    var haptics by remember { mutableStateOf(border.haptics) }
    val quickRun = remember { QuickRunStore(context) }
    var learning by remember { mutableStateOf(quickRun.learningEnabled) }
    var learnedCount by remember { mutableIntStateOf(quickRun.learnedCount()) }

    SettingsGroup(stringResource(R.string.assistant_group), footer = stringResource(R.string.assistant_group_footer)) {
        SettingsRow(
            Icons.Default.PowerSettingsNew, Color(0xFF6F8FAF),
            stringResource(R.string.assistant_default_title),
            stringResource(if (isAssistant) R.string.assistant_default_on else R.string.assistant_default_desc),
            onClick = { openAssistantSettings(context) },
        )
        if (com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) {
            HairlineDivider()
            SettingsRow(
                Icons.Default.ScreenRotation, Color(0xFF7E9F86),
                stringResource(R.string.assistant_shake_title), stringResource(R.string.assistant_shake_desc),
                trailing = {
                    Switch(checked = shakeOpens, onCheckedChange = { on ->
                        container.shakeTriggerStore.opensAssistant = on
                        shakeOpens = on
                        if (container.shakeTriggerStore.isActive) container.startShakeService() else container.stopShakeService()
                    })
                },
            )
        }
        HairlineDivider()
        SettingsRow(
            Icons.Default.TouchApp, Color(0xFFB98A6E),
            stringResource(R.string.assistant_haptics_title), stringResource(R.string.assistant_haptics_desc),
            trailing = { Switch(checked = haptics, onCheckedChange = { border.haptics = it; haptics = it }) },
        )
    }

    SettingsGroup(stringResource(R.string.predict_group)) {
        SettingsRow(
            Icons.Default.History, Color(0xFF5F9A9A),
            stringResource(R.string.predict_learn_title), stringResource(R.string.predict_learn_desc),
            trailing = { Switch(checked = learning, onCheckedChange = { quickRun.learningEnabled = it; learning = it }) },
        )
        HairlineDivider()
        // The user's own sentences and what Wamid made of them, shared on request to improve it.
        var logOn by remember { mutableStateOf(com.shortcutalter.app.brain.CommandLog.enabled(context)) }
        SettingsRow(
            Icons.Default.History, Color(0xFF8E8E93),
            stringResource(R.string.command_log_title),
            stringResource(R.string.command_log_desc, com.shortcutalter.app.brain.CommandLog.count(context)),
            onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_SUBJECT, "Wamid commands")
                    .putExtra(android.content.Intent.EXTRA_TEXT, com.shortcutalter.app.brain.CommandLog.report(context))
                context.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            trailing = {
                Switch(checked = logOn, onCheckedChange = { com.shortcutalter.app.brain.CommandLog.setEnabled(context, it); logOn = it })
            },
        )
        if (learnedCount > 0) {
            HairlineDivider()
            SettingsRow(
                Icons.Default.DeleteSweep, Color(0xFFC0615A),
                stringResource(R.string.predict_clear_title), stringResource(R.string.predict_clear_desc, learnedCount),
                trailing = {
                    TextButton(onClick = { quickRun.clearLearned(); com.shortcutalter.app.nlu.VoiceHabits(context).clear(); learnedCount = 0 }) { Text(stringResource(R.string.predict_clear_action)) }
                },
            )
        }
    }

    WakeWordGroup()
    ConversationGroup()
    AiBrainGroup()
    OfflineSpeechGroup()
}

/** "Hey Siri" for Wamid: the assistant answers to its name. */
@Composable
private fun WakeWordGroup() {
    val context = LocalContext.current
    val store = remember { com.shortcutalter.app.wake.WakeWordStore(context) }
    val name = store.assistantName
    val on = store.enabled && store.hasModel
    SettingsGroup {
        SettingsRow(
            Icons.Default.AutoAwesome, Color(0xFF4F8FEF),
            stringResource(R.string.wake_settings_title, name),
            stringResource(if (on) R.string.wake_settings_on else R.string.wake_settings_off, name),
            onClick = { context.startActivity(android.content.Intent(context, com.shortcutalter.app.wake.WakeWordSetupActivity::class.java)) },
        )
        SettingsRow(
            Icons.Default.Mic, Color(0xFF8B7CF6),
            stringResource(R.string.mycmd_settings_title), stringResource(R.string.mycmd_settings_desc),
            onClick = { context.startActivity(android.content.Intent(context, com.shortcutalter.app.wake.PersonalCommandsActivity::class.java)) },
        )
    }
}

/** Siri-style back-and-forth: confirm sensitive requests, cancel or correct after running. */
@Composable
private fun ConversationGroup() {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(com.shortcutalter.app.brain.ConversationSettings.confirmSensitive(context)) }
    var follow by remember { mutableStateOf(com.shortcutalter.app.brain.ConversationSettings.followUp(context)) }
    SettingsGroup(stringResource(R.string.convo_group), footer = stringResource(R.string.convo_footer)) {
        SettingsRow(
            Icons.Default.History, Color(0xFF8F7F5F),
            stringResource(R.string.convo_confirm_title), stringResource(R.string.convo_confirm_desc),
            trailing = { Switch(checked = confirm, onCheckedChange = { com.shortcutalter.app.brain.ConversationSettings.setConfirmSensitive(context, it); confirm = it }) },
        )
        HairlineDivider()
        SettingsRow(
            Icons.Default.AutoAwesome, Color(0xFF5F8F7F),
            stringResource(R.string.convo_follow_title), stringResource(R.string.convo_follow_desc),
            trailing = { Switch(checked = follow, onCheckedChange = { com.shortcutalter.app.brain.ConversationSettings.setFollowUp(context, it); follow = it }) },
        )
    }
}

/** Whole-language understanding by the user's AI model (Gemini / Claude key). */
@Composable
private fun AiBrainGroup() {
    val context = LocalContext.current
    val hasKey = remember { (context.applicationContext as ShortcutAlterApp).container.aiCommandBrain.available() }
    var on by remember { mutableStateOf(com.shortcutalter.app.ai.AiBrainSettings.enabled(context)) }
    var always by remember { mutableStateOf(com.shortcutalter.app.ai.AiBrainSettings.always(context)) }
    SettingsGroup(stringResource(R.string.ai_brain_group), footer = stringResource(R.string.ai_brain_footer)) {
        SettingsRow(
            Icons.Default.AutoAwesome, Color(0xFF7F6FAF),
            stringResource(R.string.ai_brain_title),
            stringResource(if (hasKey) R.string.ai_brain_desc else R.string.ai_brain_needs_key),
            trailing = { Switch(checked = on, onCheckedChange = { com.shortcutalter.app.ai.AiBrainSettings.setEnabled(context, it); on = it }) },
        )
        if (on) {
            HairlineDivider()
            SettingsRow(
                Icons.Default.History, Color(0xFF6F8F9F),
                stringResource(R.string.ai_brain_always_title), stringResource(R.string.ai_brain_always_desc),
                trailing = { Switch(checked = always, onCheckedChange = { com.shortcutalter.app.ai.AiBrainSettings.setAlways(context, it); always = it }) },
            )
        }
    }
}

/** Arabic voice commands without internet: the phone's own offline Arabic speech pack. */
@Composable
private fun OfflineSpeechGroup() {
    val context = LocalContext.current
    var preferOffline by remember { mutableStateOf(OfflineSpeech.preferOffline(context)) }
    var status by remember { mutableStateOf<OfflineSpeech.Status?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { status = OfflineSpeech.arabicStatus(context) }

    SettingsGroup(stringResource(R.string.offline_group), footer = stringResource(R.string.offline_footer)) {
        val s = status
        val subtitle = when (s?.state) {
            null -> stringResource(R.string.offline_checking)
            OfflineSpeech.State.INSTALLED -> stringResource(R.string.offline_installed, s.languageTag.orEmpty())
            OfflineSpeech.State.DOWNLOADING -> stringResource(R.string.offline_downloading)
            OfflineSpeech.State.DOWNLOADABLE -> stringResource(R.string.offline_downloadable, s.languageTag.orEmpty())
            OfflineSpeech.State.UNSUPPORTED, OfflineSpeech.State.UNKNOWN -> stringResource(R.string.offline_unsupported)
        }
        SettingsRow(
            Icons.Default.Download, Color(0xFF6F9F8F),
            stringResource(R.string.offline_arabic_title), subtitle,
            trailing = {
                when (s?.state) {
                    OfflineSpeech.State.DOWNLOADABLE -> TextButton(onClick = {
                        OfflineSpeech.download(context, s.languageTag ?: "ar")
                        refresh++
                    }) { Text(stringResource(R.string.offline_download_action)) }
                    OfflineSpeech.State.DOWNLOADING -> TextButton(onClick = { refresh++ }) { Text(stringResource(R.string.offline_refresh_action)) }
                    OfflineSpeech.State.UNSUPPORTED, OfflineSpeech.State.UNKNOWN -> TextButton(onClick = { openAssistantSettings(context, voiceFirst = true) }) {
                        Text(stringResource(R.string.offline_open_settings))
                    }
                    else -> Unit
                }
            },
        )
        HairlineDivider()
        MlKitRow()
        HairlineDivider()
        SettingsRow(
            Icons.Default.CloudOff, Color(0xFF7F8FAF),
            stringResource(R.string.offline_prefer_title), stringResource(R.string.offline_prefer_desc),
            trailing = { Switch(checked = preferOffline, onCheckedChange = { OfflineSpeech.setPreferOffline(context, it); preferOffline = it }) },
        )
    }
}

/** Google's on-device Arabic model (ML Kit GenAI, Gemini Nano phones only). */
@Composable
private fun MlKitRow() {
    var status by remember { mutableStateOf<Int?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(refresh) { status = MlKitSpeech.status() }
    val subtitle = when {
        downloading -> stringResource(R.string.offline_downloading)
        status == null -> stringResource(R.string.offline_checking)
        status == FeatureStatus.AVAILABLE -> stringResource(R.string.mlkit_ready)
        status == FeatureStatus.DOWNLOADABLE -> stringResource(R.string.mlkit_downloadable)
        status == FeatureStatus.DOWNLOADING -> stringResource(R.string.offline_downloading)
        else -> stringResource(R.string.mlkit_unavailable)
    }
    SettingsRow(
        Icons.Default.AutoAwesome, Color(0xFF8F7FAF),
        stringResource(R.string.mlkit_title), subtitle,
        trailing = {
            if (status == FeatureStatus.DOWNLOADABLE && !downloading) {
                TextButton(onClick = {
                    downloading = true
                    scope.launch {
                        MlKitSpeech.download()
                        downloading = false
                        refresh++
                    }
                }) { Text(stringResource(R.string.offline_download_action)) }
            }
        },
    )
}

internal fun isDefaultAssistant(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT) }.getOrDefault(false)
    } else {
        false
    }

/** "Digital assistant app" lives under Default apps on most phones, or under Assist & voice input. */
internal fun openAssistantSettings(context: Context, voiceFirst: Boolean = false) {
    val candidates = if (voiceFirst) {
        listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
    } else listOf(
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    candidates.any { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false) }
}

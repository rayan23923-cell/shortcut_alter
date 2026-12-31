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
import androidx.compose.runtime.collectAsState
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
import com.shortcutalter.app.speech.TinyAsrModel
import kotlinx.coroutines.launch
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.VoiceBorderStore

/**
 * The top of Settings > Voice: how to call the assistant. Its name, the user's own recorded
 * commands, and the phone's assistant button.
 */
@Composable
internal fun AssistantBasics() {
    val context = LocalContext.current
    var isAssistant by remember { mutableStateOf(isDefaultAssistant(context)) }
    LaunchedEffect(Unit) { isAssistant = isDefaultAssistant(context) }
    val wake = remember { com.shortcutalter.app.wake.WakeWordStore(context) }
    val name = wake.assistantName
    SettingsRow(
        Icons.Default.AutoAwesome, TileBlue,
        stringResource(R.string.wake_settings_title, name),
        stringResource(if (wake.enabled) R.string.wake_settings_on else R.string.wake_settings_off, name),
        onClick = { context.startActivity(Intent(context, com.shortcutalter.app.wake.WakeWordSetupActivity::class.java)) },
    )
    RowDivider()
    SpeechRow()
    RowDivider()
    SettingsRow(
        Icons.Default.PowerSettingsNew, TileSage,
        stringResource(R.string.assistant_default_title),
        stringResource(if (isAssistant) R.string.assistant_default_on else R.string.assistant_default_desc),
        onClick = { openAssistantSettings(context) },
    )
    RowDivider()
    SettingsRow(
        Icons.Default.AutoAwesome, TileTeal,
        stringResource(R.string.gemini_title), stringResource(R.string.gemini_settings_desc),
        onClick = { context.startActivity(Intent(context, com.shortcutalter.app.gemini.GeminiActivity::class.java)) },
    )
}

/** The user's own sentences and what Wamid made of them, shared on request to improve it. */
@Composable
internal fun CommandLogRow() {
    val context = LocalContext.current
    var logOn by remember { mutableStateOf(com.shortcutalter.app.brain.CommandLog.enabled(context)) }
    SettingsRow(
        Icons.Default.History, TileGray,
        stringResource(R.string.command_log_title),
        stringResource(R.string.command_log_desc, com.shortcutalter.app.brain.CommandLog.count(context)),
        onClick = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Wamid commands")
                .putExtra(Intent.EXTRA_TEXT, com.shortcutalter.app.brain.CommandLog.report(context))
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        },
        trailing = {
            Switch(checked = logOn, onCheckedChange = { com.shortcutalter.app.brain.CommandLog.setEnabled(context, it); logOn = it })
        },
    )
}

/** The assistant's fine tuning, under Advanced: feel, learning, conversation, AI and offline speech. */
@Composable
internal fun AssistantAdvanced() {
    val context = LocalContext.current
    val container = (context.applicationContext as ShortcutAlterApp).container
    var shakeOpens by remember { mutableStateOf(container.shakeTriggerStore.opensAssistant) }
    val border = remember { VoiceBorderStore(context) }
    var haptics by remember { mutableStateOf(border.haptics) }
    val quickRun = remember { QuickRunStore(context) }
    var learning by remember { mutableStateOf(quickRun.learningEnabled) }
    var learnedCount by remember { mutableIntStateOf(quickRun.learnedCount()) }

    SettingsGroup(stringResource(R.string.assistant_group), footer = stringResource(R.string.assistant_group_footer)) {
        if (com.shortcutalter.app.ReleaseFeatures.SPECIAL_FGS) {
            SettingsRow(
                Icons.Default.ScreenRotation, TileSage,
                stringResource(R.string.assistant_shake_title), stringResource(R.string.assistant_shake_desc),
                trailing = {
                    Switch(checked = shakeOpens, onCheckedChange = { on ->
                        container.shakeTriggerStore.opensAssistant = on
                        shakeOpens = on
                        if (container.shakeTriggerStore.isActive) container.startShakeService() else container.stopShakeService()
                    })
                },
            )
            RowDivider()
        }
        SettingsRow(
            Icons.Default.TouchApp, TileClay,
            stringResource(R.string.assistant_haptics_title), stringResource(R.string.assistant_haptics_desc),
            trailing = { Switch(checked = haptics, onCheckedChange = { border.haptics = it; haptics = it }) },
        )
        RowDivider()
        SettingsRow(
            Icons.Default.History, TileTeal,
            stringResource(R.string.predict_learn_title), stringResource(R.string.predict_learn_desc),
            trailing = { Switch(checked = learning, onCheckedChange = { quickRun.learningEnabled = it; learning = it }) },
        )
        if (learnedCount > 0) {
            RowDivider()
            SettingsRow(
                Icons.Default.DeleteSweep, TileRed,
                stringResource(R.string.predict_clear_title), stringResource(R.string.predict_clear_desc, learnedCount),
                trailing = {
                    TextButton(onClick = { quickRun.clearLearned(); com.shortcutalter.app.nlu.VoiceHabits(context).clear(); learnedCount = 0 }) { Text(stringResource(R.string.predict_clear_action)) }
                },
            )
        }
    }
    ConversationGroup()
    AiBrainGroup()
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
        RowDivider()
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
            RowDivider()
            SettingsRow(
                Icons.Default.History, Color(0xFF6F8F9F),
                stringResource(R.string.ai_brain_always_title), stringResource(R.string.ai_brain_always_desc),
                trailing = { Switch(checked = always, onCheckedChange = { com.shortcutalter.app.ai.AiBrainSettings.setAlways(context, it); always = it }) },
            )
        }
    }
}

/** Speech recognition: TinyASR on the phone, its language and models (SpeechLanguagesActivity). */
@Composable
private fun SpeechRow() {
    val context = LocalContext.current
    val states by remember { TinyAsrModel.states(context) }.collectAsState()
    val downloading = states.values.filterIsInstance<TinyAsrModel.State.Downloading>().firstOrNull()
    val language = TinyAsrModel.language(context)
    val pack = TinyAsrModel.packFor(language)
    SettingsRow(
        Icons.Default.Mic, TileMauve,
        stringResource(R.string.speech_title),
        when {
            states.values.any { it == TinyAsrModel.State.Unsupported } -> stringResource(R.string.tinyasr_unsupported)
            downloading != null -> stringResource(R.string.tinyasr_downloading, downloading.percent)
            com.shortcutalter.app.speech.SpeechEngines.useOnline(context) -> stringResource(R.string.speech_row_online)
            TinyAsrModel.isReady(context) -> stringResource(R.string.speech_row_ready, TinyAsrModel.displayName(language))
            else -> stringResource(R.string.speech_row_missing, TinyAsrModel.displayName(language), pack?.megabytes ?: 32)
        },
        onClick = { context.startActivity(Intent(context, com.shortcutalter.app.speech.SpeechLanguagesActivity::class.java)) },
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

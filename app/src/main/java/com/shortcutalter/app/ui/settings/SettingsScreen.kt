package com.shortcutalter.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.trigger.QuickRunStore
import com.shortcutalter.app.trigger.ShakeTriggerStore
import com.shortcutalter.app.trigger.TtsStore
import com.shortcutalter.app.trigger.TtsVoiceGender
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.AppThemeMode
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.voice.VoiceLanguageRegistry
import kotlin.math.round
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            SectionHeader("Voice & Language")

            ListItem(
                headlineContent = { Text("Listening border style") },
                supportingContent = { Text("The color of the ring shown around the screen edge while listening.") },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(VoiceBorderStyle.entries) { style ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.voiceBorderStyle == style,
                        onClick = { viewModel.chooseVoiceBorderStyle(style) },
                        label = { Text(style.label) },
                    )
                }
            }

            ListItem(
                headlineContent = { Text("Listening border width") },
                supportingContent = {
                    Text("How thick the ring gets at full voice volume — up to ${formatOneDecimal(viewModel.voiceBorderThicknessCm)} cm.")
                },
            )
            SliderRow(
                value = viewModel.voiceBorderThicknessCm,
                onValueChange = viewModel::changeVoiceBorderThicknessCm,
                valueRange = VoiceBorderStore.MIN_THICKNESS_CM..VoiceBorderStore.MAX_THICKNESS_CM,
            )

            ListItem(
                headlineContent = { Text("Shake sensitivity") },
                supportingContent = {
                    Text(
                        "How hard the device needs to be shaken to run its assigned shortcut — " +
                            "lower is more sensitive. Currently ${formatOneDecimal(viewModel.shakeThresholdG)}G.",
                    )
                },
            )
            SliderRow(
                value = viewModel.shakeThresholdG,
                onValueChange = viewModel::changeShakeThresholdG,
                valueRange = ShakeTriggerStore.MIN_THRESHOLD_G..ShakeTriggerStore.MAX_THRESHOLD_G,
            )

            ListItem(
                headlineContent = { Text("Predictive text detection level") },
                supportingContent = {
                    Text(
                        "How loosely a spoken or typed name has to match a shortcut's real name — " +
                            "higher forgives more mis-transcription, at the cost of more mistaken matches. " +
                            "Currently: ${fuzzySensitivityLabel(viewModel.fuzzySensitivity)}.",
                    )
                },
            )
            SliderRow(
                value = viewModel.fuzzySensitivity.toFloat(),
                onValueChange = { viewModel.changeFuzzySensitivity(it.roundToInt()) },
                valueRange = QuickRunStore.MIN_FUZZY_SENSITIVITY.toFloat()..QuickRunStore.MAX_FUZZY_SENSITIVITY.toFloat(),
                steps = QuickRunStore.MAX_FUZZY_SENSITIVITY - QuickRunStore.MIN_FUZZY_SENSITIVITY - 1,
            )

            ListItem(
                headlineContent = { Text("Spoken feedback voice") },
                supportingContent = { Text("The voice used to speak a voice command's result out loud.") },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(TtsVoiceGender.entries) { gender ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.ttsVoiceGender == gender,
                        onClick = { viewModel.chooseTtsVoiceGender(gender) },
                        label = { Text(gender.label) },
                    )
                }
            }

            ListItem(
                headlineContent = { Text("Speech rate") },
                supportingContent = { Text("How fast the spoken feedback talks — ${formatOneDecimal(viewModel.ttsSpeechRate)}x.") },
            )
            SliderRow(
                value = viewModel.ttsSpeechRate,
                onValueChange = viewModel::changeTtsSpeechRate,
                valueRange = TtsStore.MIN_RATE..TtsStore.MAX_RATE,
            )

            ListItem(
                headlineContent = { Text("Speech pitch") },
                supportingContent = { Text("How high or low the spoken feedback sounds — ${formatOneDecimal(viewModel.ttsPitch)}x.") },
            )
            SliderRow(
                value = viewModel.ttsPitch,
                onValueChange = viewModel::changeTtsPitch,
                valueRange = TtsStore.MIN_PITCH..TtsStore.MAX_PITCH,
            )

            ListItem(
                headlineContent = { Text("Voice command via headset button") },
                supportingContent = {
                    Text(
                        "Hold the headset's play/pause or hook button to run a shortcut by voice, " +
                            "the same as long-pressing the floating button. Only catches the button " +
                            "reliably when nothing else is actively playing audio.",
                    )
                },
                trailingContent = {
                    Switch(checked = viewModel.headsetButtonEnabled, onCheckedChange = viewModel::toggleHeadsetButtonEnabled)
                },
            )

            ListItem(
                headlineContent = { Text("Voice command language packs") },
                supportingContent = {
                    Text("Which languages/dialects a typed or spoken shortcut name is matched against.")
                },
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

            SectionHeader("Appearance")

            ListItem(
                headlineContent = { Text("Theme") },
                supportingContent = { Text("Follow the system setting, or force light/dark mode.") },
            )
            LazyRow(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                items(AppThemeMode.entries) { mode ->
                    FilterChip(
                        modifier = Modifier.padding(end = 8.dp),
                        selected = viewModel.themeMode == mode,
                        onClick = { viewModel.chooseThemeMode(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            SectionHeader("General")

            ListItem(
                headlineContent = { Text("Floating shortcut button") },
                supportingContent = {
                    Text(
                        "A draggable bubble you can put anywhere on screen, in any app — like " +
                            "iPhone's AssistiveTouch — to type or say a shortcut's name.",
                    )
                },
                trailingContent = {
                    Switch(checked = viewModel.floatingButtonEnabled, onCheckedChange = viewModel::setFloatingButtonEnabled)
                },
            )

            ListItem(
                headlineContent = { Text("Screenshot access") },
                supportingContent = {
                    Column {
                        Text("Lets the \"Take Screenshot\" action capture the screen.")
                        if (!viewModel.screenshotAccessEnabled()) {
                            Text(
                                "Not turned on yet.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                trailingContent = {
                    TextButton(onClick = viewModel::openAccessibilitySettings) { Text("Open Settings") }
                },
            )

            ListItem(
                headlineContent = { Text("Ringer access") },
                supportingContent = {
                    Column {
                        Text("Lets the \"Set Ringer Mode\" action switch between silent/vibrate/normal.")
                        if (!viewModel.ringerAccessEnabled()) {
                            Text(
                                "Not turned on yet.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                trailingContent = {
                    TextButton(onClick = viewModel::openRingerAccessSettings) { Text("Open Settings") }
                },
            )

            ListItem(
                headlineContent = { Text("Anthropic API key") },
                supportingContent = {
                    Text(
                        "Needed for \"Create with AI\" on the shortcuts screen. There's no server " +
                            "for this app, so your request text is sent directly to Anthropic using " +
                            "this key, at your own API usage cost.",
                    )
                },
            )
            var apiKeyInput by remember { mutableStateOf("") }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text(if (viewModel.aiApiKeySet) "New key (leave blank to keep current)" else "API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { viewModel.setAiApiKey(apiKeyInput); apiKeyInput = "" },
                    enabled = apiKeyInput.isNotBlank(),
                ) { Text("Save") }
            }
            if (viewModel.aiApiKeySet) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text("A key is saved.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = viewModel::clearAiApiKey) { Text("Remove") }
                }
            }
        }
    }

    viewModel.overlayPermissionError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissOverlayPermissionError,
            title = { Text("Couldn't turn on the floating button") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissOverlayPermissionError) { Text("OK") } },
        )
    }
}

/** UI Redesign Phase ي (docs/UI_REDESIGN_PLAN.md) — a plain section label, not a navigable
 * sub-screen: grouping every existing setting under "Voice & Language"/"General" headers
 * matches the mockup's visual organization without the risk of restructuring navigation or
 * moving state around sub-screens for ~15 real settings accumulated across Phases 1-8. */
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

private fun fuzzySensitivityLabel(level: Int): String = when (level) {
    0 -> "Strict"
    1 -> "Balanced"
    2 -> "Loose"
    else -> "Very loose"
}

private fun formatOneDecimal(value: Float): String = (round(value * 10) / 10).toString()

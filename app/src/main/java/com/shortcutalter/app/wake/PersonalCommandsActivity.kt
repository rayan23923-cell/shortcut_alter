package com.shortcutalter.app.wake

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AssistChip
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.settings.SettingsGroup
import com.shortcutalter.app.ui.settings.SettingsRow
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.wake.CommandTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * "أوامري بصوتي": the user types a command ("شغل الفلاش") and says it twice; from then on the
 * assistant recognises it by the sound of their voice, offline, before asking Google. See
 * [PersonalCommands] and core/wake/CommandTemplates.
 */
class PersonalCommandsActivity : ScaledActivity() {
    private var level by mutableFloatStateOf(0f)
    private var micGranted by mutableStateOf(false)
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        micGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) askMic.launch(Manifest.permission.RECORD_AUDIO)
        val themeMode = (application as ShortcutAlterApp).container.themeStore.mode.value
        setContent { ShortcutAlterTheme(mode = themeMode) { Screen() } }
    }

    override fun onResume() {
        super.onResume()
        WakeWordService.pause()
    }

    override fun onPause() {
        super.onPause()
        WakeWordService.resume()
    }

    private suspend fun takeOnce(): Array<FloatArray>? {
        WakeWordService.pauseAndWait()
        runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 50).startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 90) }
        kotlinx.coroutines.delay(220)
        val pcm = PersonalCommands.record(onLevel = { level = it }) ?: return null
        return PersonalCommands.embed(this, pcm)
    }

    @Composable
    private fun Screen() {
        val scope = rememberCoroutineScope()
        var templates by remember { mutableStateOf(PersonalCommands.load(this)) }
        var on by remember { mutableStateOf(PersonalCommands.enabled(this)) }
        var learn by remember { mutableStateOf(PersonalCommands.learn(this)) }
        var phrase by remember { mutableStateOf("") }
        val takes = remember { mutableStateListOf<Array<FloatArray>>() }
        var busy by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }

        val nothing = stringResource(R.string.wake_nothing_heard)
        val again = stringResource(R.string.mycmd_again)
        val savedFmt = stringResource(R.string.mycmd_saved)
        val likeFmt = stringResource(R.string.mycmd_too_close)
        val heardFmt = stringResource(R.string.mycmd_test_heard)
        val notMine = stringResource(R.string.mycmd_test_none)
        val sayFmt = stringResource(R.string.mycmd_say)

        fun record() {
            if (!micGranted) return askMic.launch(Manifest.permission.RECORD_AUDIO)
            val text = phrase.trim()
            if (text.isEmpty() || busy) return
            busy = true
            message = sayFmt.format(text, takes.size + 1, TAKES)
            scope.launch {
                val frames = takeOnce()
                busy = false
                if (frames == null) {
                    message = nothing
                    return@launch
                }
                takes.add(frames)
                if (takes.size < TAKES) {
                    message = sayFmt.format(text, takes.size + 1, TAKES)
                    return@launch
                }
                val agree = withContext(Dispatchers.Default) { CommandTemplates.takesAgree(takes.toList(), templates.mean) }
                if (!agree) {
                    WakeLog.add("my commands: new \"$text\" takes differ ${"%.3f".format(java.util.Locale.US, CommandTemplates.selfDistance(takes.toList()))}")
                    takes.clear()
                    message = again
                    return@launch
                }
                // Too much like another recorded command: it would run the wrong one.
                val self = CommandTemplates.selfDistance(takes.toList())
                val clash = withContext(Dispatchers.Default) { CommandTemplates.clash(templates.without(text), takes.toList()) }
                WakeLog.add("my commands: new \"$text\" self=${"%.3f".format(java.util.Locale.US, self)} nearest=${clash?.let { "${it.phrase} ${"%.3f".format(java.util.Locale.US, it.distance)}" } ?: "-"}")
                if (clash != null) {
                    takes.clear()
                    message = likeFmt.format(clash.phrase)
                    return@launch
                }
                templates = templates.with(CommandTemplates.Command(text, takes.toList()))
                PersonalCommands.save(this@PersonalCommandsActivity, templates)
                takes.clear()
                phrase = ""
                message = savedFmt.format(text)
            }
        }

        fun test() {
            if (!micGranted) return askMic.launch(Manifest.permission.RECORD_AUDIO)
            if (busy) return
            busy = true
            message = stringResource0(R.string.mycmd_test_say)
            scope.launch {
                val frames = takeOnce()
                busy = false
                val m = frames?.let { withContext(Dispatchers.Default) { templates.closest(it) } }
                message = when {
                    frames == null -> nothing
                    m != null && CommandTemplates.accepts(m) -> heardFmt.format(m.phrase)
                    else -> notMine
                }
                WakeLog.add("my commands test: ${m?.phrase ?: "-"} d=${m?.distance?.let { "%.3f".format(java.util.Locale.US, it) }} next=${m?.nextDistance?.let { "%.3f".format(java.util.Locale.US, it) }}")
            }
        }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
                Text(stringResource(R.string.mycmd_title), style = MaterialTheme.typography.titleLarge)
            }
            Text(stringResource(R.string.mycmd_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SettingsGroup {
                SettingsRow(
                    Icons.Default.RecordVoiceOver, Color(0xFF4F8FEF),
                    stringResource(R.string.mycmd_on_title), stringResource(R.string.mycmd_on_desc),
                    trailing = { Switch(checked = on, onCheckedChange = { PersonalCommands.setEnabled(this@PersonalCommandsActivity, it); on = it }) },
                )
                SettingsRow(
                    Icons.Default.Hearing, Color(0xFF6F9F8F),
                    stringResource(R.string.mycmd_learn_title), stringResource(R.string.mycmd_learn_desc),
                    trailing = { Switch(checked = learn, onCheckedChange = { PersonalCommands.setLearn(this@PersonalCommandsActivity, it); learn = it }) },
                )
            }

            OutlinedTextField(
                value = phrase,
                onValueChange = { phrase = it.take(60); takes.clear() },
                label = { Text(stringResource(R.string.mycmd_phrase_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                stringArrayResource(R.array.mycmd_suggestions).filter { s -> templates.commands.none { it.phrase == s } }.forEach { s ->
                    AssistChip(onClick = { phrase = s; takes.clear() }, label = { Text(s) })
                }
            }

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val pulse by animateFloatAsState(1f + 0.35f * level, label = "level")
                Box(
                    Modifier.size((80 * pulse).dp).clip(CircleShape).background(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (phrase.isBlank()) 0.35f else if (busy) 0.9f else 0.75f),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = { record() }, enabled = phrase.isNotBlank() && !busy, modifier = Modifier.size(80.dp)) {
                        Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    message ?: stringResource(if (phrase.isBlank()) R.string.mycmd_type_first else R.string.mycmd_tap_to_record),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            if (templates.commands.isNotEmpty()) {
                SettingsGroup(stringResource(R.string.mycmd_list_group)) {
                    SettingsRow(Icons.Default.Hearing, Color(0xFF6F9F8F), stringResource(R.string.mycmd_test), null, onClick = { test() })
                    templates.commands.forEach { c ->
                        SettingsRow(
                            Icons.Default.Mic, Color(0xFF8B7CF6), c.phrase, null,
                            trailing = {
                                IconButton(onClick = {
                                    templates = templates.without(c.phrase)
                                    PersonalCommands.save(this@PersonalCommandsActivity, templates)
                                }) { Icon(Icons.Default.Delete, stringResource(R.string.mycmd_delete)) }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    private fun stringResource0(id: Int) = getString(id)

    private companion object {
        const val TAKES = 2
    }
}

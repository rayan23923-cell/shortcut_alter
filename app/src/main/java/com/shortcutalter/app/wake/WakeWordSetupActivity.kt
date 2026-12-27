package com.shortcutalter.app.wake

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.settings.SettingsGroup
import com.shortcutalter.app.ui.settings.SettingsRow
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.wake.Mfcc
import com.shortcutalter.core.wake.WakeWordDetector
import com.shortcutalter.core.wake.WakeWordModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * Teaches Wamid the assistant's name the way Siri learns "Hey Siri": the user says it three
 * times, then can try it live, set how easily it wakes, and turn always-listening on.
 * Recordings stay on the phone (only their MFCC features are kept).
 */
class WakeWordSetupActivity : ScaledActivity() {
    private val store by lazy { WakeWordStore(this) }
    private var level by mutableFloatStateOf(0f)
    private var micGranted by mutableStateOf(false)
    private var canOverlay by mutableStateOf(true)
    private var batteryFree by mutableStateOf(true)
    private var isAssistant by mutableStateOf(true)

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        micGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) askMic.launch(Manifest.permission.RECORD_AUDIO)
        val themeMode = (application as ShortcutAlterApp).container.themeStore.mode.value
        setContent { ShortcutAlterTheme(mode = themeMode) { Screen() } }
    }

    override fun onResume() {
        super.onResume()
        // The setup screen records too: the background listener steps aside meanwhile.
        WakeWordService.pause()
        canOverlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
        isAssistant = com.shortcutalter.app.ui.settings.isDefaultAssistant(this)
        batteryFree = getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) != false
    }

    override fun onPause() {
        super.onPause()
        // Never keep the mic after leaving this screen (the "try it" loop included).
        testJob?.cancel()
        testJob = null
        WakeWordService.resume()
    }

    private var testJob: Job? = null

    /** Records one utterance: stops 0.6 s after speech ends, or after 3 s. Null if nothing was said. */
    @SuppressLint("MissingPermission")
    private suspend fun recordOnce(): ShortArray? = withContext(Dispatchers.IO) {
        WakeWordService.pauseAndWait()
        testJob?.cancelAndJoin()
        // A short tone says "now": speaking starts after it, so the first moments measure the room.
        runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 50).startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 90) }
        kotlinx.coroutines.delay(220)
        val rate = Mfcc.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, MIC_BUFFER_BYTES))
        if (rec.state != AudioRecord.STATE_INITIALIZED) return@withContext null.also { rec.release() }
        val all = ShortArray(rate * 4)
        var total = 0
        val hop = Mfcc.hopSamples()
        val buf = ShortArray(hop)
        var floor = Float.MAX_VALUE
        var spoke = false
        var quiet = 0
        rec.startRecording()
        try {
            while (isActive && total + hop <= all.size) {
                val n = rec.read(buf, 0, hop)
                if (n <= 0) continue
                System.arraycopy(buf, 0, all, total, n)
                total += n
                val db = WakeWordDetector.levelDb(buf)
                level = ((db - 30f) / 50f).coerceIn(0f, 1f)
                if (total < hop * 12) floor = minOf(floor, db) // first 120 ms: the room
                if (total >= hop * 12 && db > floor + 9f) {
                    spoke = true
                    quiet = 0
                } else if (spoke && ++quiet > 60) {
                    break
                }
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
            level = 0f
        }
        if (!spoke) null else WakeWordDetector.trimRecording(all.copyOf(total))
    }

    @SuppressLint("MissingPermission")
    private fun testLoop(model: WakeWordModel, sensitivity: Float, onHeard: (Float) -> Unit): Job = lifecycleScope.launch(Dispatchers.IO) {
        WakeWordService.pauseAndWait()
        val rate = Mfcc.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, MIC_BUFFER_BYTES))
        if (rec.state != AudioRecord.STATE_INITIALIZED) return@launch rec.release()
        val embedder = TfliteSpeechEmbedder.create(this@WakeWordSetupActivity)
        val detector = WakeWordDetector(model, sensitivity, names = store.names(), embedder = embedder, minNameDb = store.quietestNameDb())
        val buf = ShortArray(1024)
        rec.startRecording()
        try {
            while (isActive) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                level = ((WakeWordDetector.levelDb(buf) - 30f) / 50f).coerceIn(0f, 1f)
                if (detector.feed(buf, n)) withContext(Dispatchers.Main) { onHeard(detector.lastScore) }
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
            embedder?.close()
            level = 0f
        }
    }

    @Composable
    private fun Screen() {
        val scope = rememberCoroutineScope()
        var name by remember { mutableStateOf(store.assistantName) }
        val takes = remember { mutableStateListOf<ShortArray>() }
        var recording by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        var hasModel by remember { mutableStateOf(store.hasModel) }
        var enabled by remember { mutableStateOf(store.enabled && WakeWordService.isRunning) }
        var sensitivity by remember { mutableFloatStateOf(store.sensitivity) }
        var testing by remember { mutableStateOf<Job?>(null) }
        var heardCount by remember { mutableStateOf(0) }

        val sayIt = stringResource(R.string.wake_say_it, name)
        val nothing = stringResource(R.string.wake_nothing_heard)
        val redoFmt = stringResource(R.string.wake_redo)
        val badLen = stringResource(R.string.wake_bad_length)
        val ready = stringResource(R.string.wake_ready, name)

        fun record() {
            if (!micGranted) return askMic.launch(Manifest.permission.RECORD_AUDIO)
            testing?.cancel()
            testing = null
            recording = true
            message = sayIt
            scope.launch {
                val pcm = recordOnce()
                recording = false
                if (pcm == null) {
                    message = nothing
                    return@launch
                }
                takes.add(pcm)
                message = null
                if (takes.size >= TAKES) {
                    when (val e = withContext(Dispatchers.Default) { WakeWordModel.enroll(takes.toList()) }) {
                        is WakeWordModel.Companion.Enrollment.Ready -> {
                            // The neural matcher learns from the same takes; it can still send one back.
                            val neural = withContext(Dispatchers.Default) { enrollNames(this@WakeWordSetupActivity, takes.toList()) }
                            if (neural is com.shortcutalter.core.wake.NameEmbeddings.Companion.Enrollment.Redo) {
                                takes.removeAt(neural.index)
                                message = redoFmt.format(neural.index + 1)
                                return@launch
                            }
                            store.save(e.model)
                            (neural as? com.shortcutalter.core.wake.NameEmbeddings.Companion.Enrollment.Ready)?.let { store.saveNames(it.model) }
                            store.saveTakes(takes.toList())
                            store.assistantName = name
                            hasModel = true
                            takes.clear()
                            message = ready
                            if (store.enabled) {
                                WakeWordService.stop(this@WakeWordSetupActivity)
                                WakeWordService.start(this@WakeWordSetupActivity)
                            }
                        }
                        is WakeWordModel.Companion.Enrollment.Redo -> {
                            takes.removeAt(e.index)
                            message = redoFmt.format(e.index + 1)
                        }
                        is WakeWordModel.Companion.Enrollment.BadLength -> {
                            takes.removeAt(e.index)
                            message = badLen
                        }
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
                Text(stringResource(R.string.wake_title, name), style = MaterialTheme.typography.titleLarge)
            }
            Text(stringResource(R.string.wake_intro, name), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(20) },
                label = { Text(stringResource(R.string.wake_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Three dots for the three takes, a breathing mic button and the level.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(TAKES) { i ->
                        Box(
                            Modifier.size(12.dp).clip(CircleShape).background(
                                if (i < takes.size || hasModel && takes.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                val pulse by animateFloatAsState(1f + 0.35f * level, label = "level")
                Box(
                    Modifier.size((88 * pulse).dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = if (recording) 0.9f else 0.75f)),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = { if (!recording) record() }, modifier = Modifier.size(88.dp)) {
                        Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    message ?: if (hasModel && !store.hasNames) stringResource(R.string.wake_upgrade, name) else if (hasModel) stringResource(R.string.wake_retrain, name) else stringResource(R.string.wake_take, takes.size + 1, TAKES, name) + "\n" + stringArrayResource(R.array.wake_take_style)[takes.size.coerceAtMost(TAKES - 1)],
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            if (hasModel) {
                SettingsGroup(stringResource(R.string.wake_try_group)) {
                    SettingsRow(
                        Icons.Default.Hearing, Color(0xFF4F8FEF),
                        stringResource(if (testing != null) R.string.wake_testing else R.string.wake_try, name),
                        if (heardCount > 0) stringResource(R.string.wake_heard_count, heardCount) else null,
                        onClick = {
                            if (testing != null) {
                                testing?.cancel()
                                testing = null
                            } else {
                                val m = store.model() ?: return@SettingsRow
                                testing = testLoop(m, sensitivity) { heardCount++ }
                                testJob = testing
                            }
                        },
                    )
                    SettingsRow(
                        Icons.Default.Layers, Color(0xFF8B7CF6),
                        stringResource(R.string.wake_sensitivity),
                        stringResource(R.string.wake_sensitivity_desc),
                        below = {
                            Slider(value = sensitivity, onValueChange = { sensitivity = it }, onValueChangeFinished = { store.sensitivity = sensitivity })
                        },
                    )
                }

                SettingsGroup(footer = stringResource(R.string.wake_privacy)) {
                    SettingsRow(
                        Icons.Default.Hearing, Color(0xFF3FC6A8),
                        stringResource(R.string.wake_always, name),
                        stringResource(R.string.wake_always_desc),
                        trailing = {
                            Switch(checked = enabled, onCheckedChange = { on ->
                                store.enabled = on
                                store.assistantName = name
                                enabled = on
                                if (on) {
                                    if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    WakeWordService.start(this@WakeWordSetupActivity)
                                } else {
                                    WakeWordService.stop(this@WakeWordSetupActivity)
                                }
                            })
                        },
                    )
                    if (!isAssistant) {
                        // The steadiest way to call the assistant on any phone: holding the power
                        // (or home) button, like Siri's side button. Works locked too.
                        SettingsRow(
                            Icons.Default.PowerSettingsNew, Color(0xFF5E5CE6),
                            stringResource(R.string.wake_power_title, name),
                            stringResource(R.string.wake_power_desc, name),
                            onClick = { com.shortcutalter.app.ui.settings.openAssistantSettings(this@WakeWordSetupActivity) },
                        )
                    }
                    if (!canOverlay) {
                        SettingsRow(
                            Icons.Default.Layers, Color(0xFFE0A040),
                            stringResource(R.string.wake_overlay_title),
                            stringResource(R.string.wake_overlay_desc, name),
                            onClick = {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            },
                        )
                    }
                    if (!batteryFree) {
                        // Battery savers (Tecno HiOS, Xiaomi, Oppo...) pause the listener's mic in the
                        // background: letting Wamid run unrestricted keeps the name heard.
                        SettingsRow(
                            Icons.Default.BatteryChargingFull, Color(0xFF34C759),
                            stringResource(R.string.wake_battery_title),
                            stringResource(R.string.wake_battery_desc, name),
                            onClick = {
                                runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                                    .onFailure { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
                            },
                        )
                    }
                    SettingsRow(
                        Icons.Default.BugReport, Color(0xFF8E8E93),
                        stringResource(R.string.wake_diagnostics_title),
                        stringResource(R.string.wake_diagnostics_desc),
                        onClick = {
                            WakeLog.init(this@WakeWordSetupActivity)
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "Wamid diagnostics")
                                .putExtra(Intent.EXTRA_TEXT, WakeLog.report(this@WakeWordSetupActivity))
                            startActivity(Intent.createChooser(send, null))
                        },
                    )
                    SettingsRow(
                        Icons.Default.Delete, Color(0xFFE5484D),
                        stringResource(R.string.wake_forget),
                        onClick = {
                            WakeWordService.stop(this@WakeWordSetupActivity)
                            store.forget()
                            hasModel = false
                            enabled = false
                            takes.clear()
                            message = null
                        },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    companion object {
        // Six takes in different ways of saying it: on the owner's real recording, 3 takes
        // missed about 1 call in 10, 6 missed none, and side talk stayed far below.
        private const val TAKES = 6
    }
}

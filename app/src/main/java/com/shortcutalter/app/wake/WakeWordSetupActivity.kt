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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PowerSettingsNew
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.speech.SpeechLanguagesActivity
import com.shortcutalter.app.speech.TinyAsrModel
import com.shortcutalter.app.ui.settings.SettingsGroup
import com.shortcutalter.app.ui.settings.SettingsRow
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * Calling the assistant by name, Hey-Siri style. TinyASR hears the name as a word ([NameEar]),
 * so there is nothing to teach: pick the name, try it, turn always-listening on. Needs the
 * TinyASR model of the user's language on the phone.
 */
class WakeWordSetupActivity : ScaledActivity() {
    private val store by lazy { WakeWordStore(this) }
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
        canOverlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
        isAssistant = com.shortcutalter.app.ui.settings.isDefaultAssistant(this)
        batteryFree = getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) != false
    }

    override fun onPause() {
        super.onPause()
        // Never keep the mic after leaving this screen.
        testJob?.cancel()
        testJob = null
        WakeWordService.resume()
    }

    private var testJob: Job? = null

    /** "Try it": the same ear as the listener, until the user stops it or leaves. */
    @SuppressLint("MissingPermission")
    private fun testLoop(name: String, onHeard: () -> Unit): Job = lifecycleScope.launch(Dispatchers.IO) {
        WakeWordService.pauseAndWait()
        val rate = NameEar.RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, MIC_BUFFER_BYTES))
        if (rec.state != AudioRecord.STATE_INITIALIZED) return@launch rec.release()
        val ear = NameEar(this@WakeWordSetupActivity, name)
        val buf = ShortArray(1024)
        rec.startRecording()
        try {
            while (isActive) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                if (ear.feed(buf, n) != null) withContext(Dispatchers.Main) { onHeard() }
            }
        } finally {
            ear.reset()
            runCatching { rec.stop() }
            rec.release()
        }
    }

    @Composable
    private fun Screen() {
        var name by remember { mutableStateOf(store.assistantName) }
        var enabled by remember { mutableStateOf(store.enabled && WakeWordService.isRunning) }
        var testing by remember { mutableStateOf<Job?>(null) }
        var heardCount by remember { mutableStateOf(0) }
        val states by remember { TinyAsrModel.states(this) }.collectAsState()
        val ready = states.isNotEmpty() && TinyAsrModel.isReady(this)

        fun stopTest() {
            testing?.cancel()
            testing = null
            testJob = null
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
                onValueChange = {
                    name = it.take(20)
                    if (name.isNotBlank()) store.assistantName = name
                    stopTest()
                },
                label = { Text(stringResource(R.string.wake_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!ready) {
                SettingsGroup {
                    SettingsRow(
                        Icons.Default.Download, Color(0xFF6F9F8F),
                        stringResource(R.string.wake_needs_model_title), stringResource(R.string.wake_needs_model_desc, name),
                        onClick = { startActivity(Intent(this@WakeWordSetupActivity, SpeechLanguagesActivity::class.java)) },
                    )
                }
            } else {
                SettingsGroup(stringResource(R.string.wake_try_group)) {
                    SettingsRow(
                        Icons.Default.Hearing, Color(0xFF4F8FEF),
                        stringResource(if (testing != null) R.string.wake_testing else R.string.wake_try, name),
                        if (heardCount > 0) stringResource(R.string.wake_heard_count, heardCount) else null,
                        onClick = {
                            if (!micGranted) return@SettingsRow askMic.launch(Manifest.permission.RECORD_AUDIO)
                            if (testing != null) {
                                stopTest()
                            } else {
                                testing = testLoop(name) { heardCount++ }
                                testJob = testing
                            }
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
                                if (on && !micGranted) return@Switch askMic.launch(Manifest.permission.RECORD_AUDIO)
                                stopTest()
                                store.enabled = on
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
                }
            }

            SettingsGroup {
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
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

package com.shortcutalter.app.speech

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.settings.RowDivider
import com.shortcutalter.app.ui.settings.SettingsGroup
import com.shortcutalter.app.ui.settings.SettingsRow
import com.shortcutalter.app.ui.theme.Icon
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme

/**
 * Settings > Voice > Speech recognition: TinyASR, on the phone. The language the assistant
 * listens in, every TinyASR model to download (one by one or all at once) or delete, and the
 * one switch that hands listening to Google online instead.
 */
class SpeechLanguagesActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val themeMode = (application as ShortcutAlterApp).container.themeStore.mode.value
        setContent { ShortcutAlterTheme(mode = themeMode) { Screen() } }
    }

    @Composable
    private fun Screen() {
        val context = this
        val states by remember { TinyAsrModel.states(context) }.collectAsState()
        var language by remember { mutableStateOf(TinyAsrModel.language(context)) }
        var online by remember { mutableStateOf(SpeechEngines.useOnline(context)) }
        val unsupported = states.values.any { it == TinyAsrModel.State.Unsupported }
        val ready = TinyAsrModel.packs.filter { states[it.id] == TinyAsrModel.State.Ready }
        val missingMb = TinyAsrModel.packs.filter { states[it.id] != TinyAsrModel.State.Ready }.sumOf { it.megabytes }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
                Text(stringResource(R.string.speech_title), style = MaterialTheme.typography.titleLarge)
            }
            Text(
                stringResource(if (unsupported) R.string.tinyasr_unsupported else R.string.speech_intro),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (ready.isNotEmpty()) {
                SettingsGroup(stringResource(R.string.speech_listen_group), footer = stringResource(R.string.speech_listen_footer)) {
                    ready.flatMap { it.languages }.forEachIndexed { i, code ->
                        if (i > 0) RowDivider()
                        SettingsRow(
                            Icons.Default.Language, Color(0xFF5F8FAF),
                            TinyAsrModel.displayName(code), null,
                            onClick = { TinyAsrModel.setLanguage(context, code); language = code },
                            trailing = { RadioButton(selected = language.equals(code, true), onClick = { TinyAsrModel.setLanguage(context, code); language = code }) },
                        )
                    }
                }
            } else if (!unsupported) {
                Text(stringResource(R.string.speech_none_yet), style = MaterialTheme.typography.bodyLarge)
            }

            SettingsGroup {
                SettingsRow(
                    Icons.Default.Cloud, Color(0xFF7F8FAF),
                    stringResource(R.string.speech_online_title), stringResource(R.string.speech_online_desc),
                    trailing = { Switch(checked = online, onCheckedChange = { SpeechEngines.setUseOnline(context, it); online = it }) },
                )
            }

            if (!unsupported) {
                SettingsGroup(stringResource(R.string.speech_models_group), footer = stringResource(R.string.speech_models_footer)) {
                    if (missingMb > 0) {
                        SettingsRow(
                            Icons.Default.Download, Color(0xFF6F9F8F),
                            stringResource(R.string.speech_download_all), stringResource(R.string.speech_download_all_desc, missingMb),
                            onClick = { TinyAsrModel.downloadAll(context) },
                        )
                        RowDivider()
                    }
                    TinyAsrModel.packs.forEachIndexed { i, pack ->
                        if (i > 0) RowDivider()
                        val s = states[pack.id] ?: TinyAsrModel.State.Missing
                        SettingsRow(
                            Icons.Default.Mic, Color(0xFF5F8FAF),
                            pack.languages.map { TinyAsrModel.displayName(it) }.distinct().joinToString("، "),
                            when (s) {
                                is TinyAsrModel.State.Downloading -> stringResource(R.string.tinyasr_downloading, s.percent)
                                TinyAsrModel.State.Ready -> stringResource(R.string.speech_model_ready)
                                TinyAsrModel.State.Failed -> stringResource(R.string.tinyasr_failed)
                                else -> stringResource(R.string.speech_model_size, pack.megabytes)
                            },
                            trailing = {
                                when (s) {
                                    TinyAsrModel.State.Missing, TinyAsrModel.State.Failed ->
                                        TextButton(onClick = { TinyAsrModel.download(context, pack) }) { Text(stringResource(R.string.offline_download_action)) }
                                    TinyAsrModel.State.Ready ->
                                        TextButton(onClick = { TinyAsrModel.delete(context, pack) }) { Text(stringResource(R.string.tinyasr_delete_action)) }
                                    else -> Unit
                                }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

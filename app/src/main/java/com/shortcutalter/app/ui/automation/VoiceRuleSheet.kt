package com.shortcutalter.app.ui.automation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.speech.SpeechErrorKind
import com.shortcutalter.app.speech.SpeechSessionListener
import com.shortcutalter.app.speech.SystemSpeechSession
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.core.automation.RuleVoiceParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Say the rule": listens once with the system recognizer, shows the words as they come,
 * then hands what it understood to the editor. Five thin bars follow the voice level,
 * nothing more.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRuleSheet(onResult: (RuleVoiceParser.Draft) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var transcript by remember { mutableStateOf("") }
    var level by remember { mutableFloatStateOf(0f) }
    var listening by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<Int?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) failed = R.string.auto_voice_no_mic
    }
    LaunchedEffect(Unit) { if (!granted) askMic.launch(Manifest.permission.RECORD_AUDIO) }

    val session = remember { SystemSpeechSession(context, longPauses = true) }
    DisposableEffect(Unit) { onDispose { session.release() } }

    LaunchedEffect(granted, attempt) {
        if (!granted) return@LaunchedEffect
        val apps = withContext(Dispatchers.Default) { InstalledApps.load(context) }
        val parser = RuleVoiceParser(InstalledApps.resolver(apps))
        failed = null
        transcript = ""
        session.release()
        listening = true
        session.start(object : SpeechSessionListener {
            override fun onPartialText(text: String) { transcript = text }
            override fun onFinalText(text: String) {
                transcript = text
                listening = false
                val draft = parser.parse(text)
                if (draft.isEmpty) failed = R.string.auto_voice_not_understood else onResult(draft)
            }
            override fun onLevelChanged(level: Float) { setLevel(level) }
            override fun onError(kind: SpeechErrorKind, detail: String?) {
                listening = false
                failed = when (kind) {
                    SpeechErrorKind.NETWORK -> R.string.auto_voice_network
                    SpeechErrorKind.PERMISSION -> R.string.auto_voice_no_mic
                    else -> R.string.auto_voice_not_heard
                }
            }
            private fun setLevel(v: Float) { level = v }
        })
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.auto_voice_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(20.dp))
            LevelBars(if (listening) level else 0f)
            Spacer(Modifier.height(20.dp))
            Text(
                when {
                    transcript.isNotBlank() -> stringResource(R.string.quoted, transcript)
                    failed != null -> stringResource(failed!!)
                    else -> stringResource(R.string.auto_voice_listening)
                },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.heightIn(min = 48.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.auto_voice_examples),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            if (failed != null && granted) {
                PrimaryCapsule(stringResource(R.string.auto_voice_retry), Modifier.fillMaxWidth(), leading = Icons.Default.Mic) { attempt++ }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.padding(vertical = 6.dp)) {
                Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LevelBars(level: Float) {
    val accent = LocalGlass.current.accent
    Row(Modifier.height(40.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(0.45f, 0.8f, 1f, 0.8f, 0.45f).forEach { weight ->
            val h by animateFloatAsState(6f + 34f * (level * weight).coerceIn(0f, 1f), spring(dampingRatio = 0.6f, stiffness = 500f), label = "bar")
            Box(Modifier.width(5.dp).height(h.dp).clip(RoundedCornerShape(50)).background(accent))
        }
    }
}

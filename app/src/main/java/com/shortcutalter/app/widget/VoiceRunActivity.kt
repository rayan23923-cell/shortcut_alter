package com.shortcutalter.app.widget

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.speech.SpeechErrorKind
import com.shortcutalter.app.speech.SpeechEngineKind
import com.shortcutalter.app.speech.SpeechEngineStore
import com.shortcutalter.app.speech.SpeechSession
import com.shortcutalter.app.speech.SpeechSessionListener
import com.shortcutalter.app.speech.SystemSpeechSession
import com.shortcutalter.app.speech.VoskModelCatalog
import com.shortcutalter.app.speech.VoskModelManager
import com.shortcutalter.app.speech.VoskSpeechSession
import com.shortcutalter.app.speech.WhisperModelCatalog
import com.shortcutalter.app.speech.WhisperModelManager
import com.shortcutalter.app.speech.WhisperSpeechSession
import com.shortcutalter.app.trigger.FloatingButtonStore
import com.shortcutalter.app.trigger.ListeningIndicator
import com.shortcutalter.app.trigger.QuickRunExecutor
import com.shortcutalter.app.trigger.QuickRunOutcome
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.ui.voice.VoiceSpectrum
import com.shortcutalter.app.ui.voice.VoiceSpectrumStyle
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * No system UI of its own to hand the screen over to: instead of firing an implicit
 * `ACTION_RECOGNIZE_SPEECH` intent (which hands the whole screen to the Google app's own
 * recognizer dialog, hiding whatever was there), this drives [SpeechRecognizer] directly so
 * it can paint its own listening indicator — a colorful ring hugging the screen edge (see
 * [ListeningBorder]) — and own the rest of the flow, Siri-style: show what it heard, then
 * what it resolved that to (a matched shortcut, or "no match"), speak the outcome out loud,
 * and only then dismiss itself. [QuickRunExecutor] (shared with [QuickRunReceiver]'s
 * notification path) does the actual matching and running/queuing.
 */
class VoiceRunActivity : ComponentActivity() {
    private var session: SpeechSession? = null
    private var level by mutableFloatStateOf(0f)
    private var heardText by mutableStateOf("")
    private var isListening by mutableStateOf(false)
    private var isSpeaking by mutableStateOf(false)
    // Guards against a second onFinalText/onError callback after the first one already
    // resolved and started tearing the session down. Needed for two real, observed cases:
    // (1) Vosk's SpeechService can call onResult() more than once for one utterance (its
    // own doc comment already notes this); each call used to re-run resolveAndFinish, i.e.
    // re-execute the matched shortcut a second time. (2) session?.stop() doesn't cancel a
    // callback the engine already had in flight — a trailing onError (e.g. from the mic
    // closing) could still land *after* onFinalText's success message had already been
    // shown/spoken, overwriting it with an error the user never actually hit. @Volatile
    // since WhisperSpeechSession's callbacks arrive from its own IO-dispatcher coroutine,
    // not the main thread the other two engines use.
    @Volatile private var resultHandled = false
    private val feedback by lazy { VoiceFeedback(this) }
    private val speechEngineStore by lazy { SpeechEngineStore(this) }

    /** Set from [EXTRA_ANNOUNCE_READY] — true when this was launched by a physical wake
     * trigger (shake, volume button, headset button) rather than a direct tap, so it's
     * worth confirming out loud that the robot actually woke up before the mic starts. A
     * plain tap on the floating bubble/notification needs no such announcement — the user
     * already knows they just triggered it. */
    private var announceReady = false

    private val requestMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            beginListening()
        } else {
            Toast.makeText(this, getString(R.string.voice_needs_mic), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only the system engine depends on Android's own recognizer service being present
        // at all — the offline engines bring their own model, so that check would wrongly
        // block offline mode on a device/ROM with no Google/system recognizer installed.
        val engineKind = speechEngineStore.engineKind
        if (engineKind == SpeechEngineKind.SYSTEM && !SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, getString(R.string.voice_no_recognizer), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val offlineModelReady = when (engineKind) {
            SpeechEngineKind.SYSTEM -> true
            SpeechEngineKind.VOSK_OFFLINE -> VoskModelCatalog.byId(speechEngineStore.voskModelId)
                ?.let { VoskModelManager.isDownloaded(this, it) } ?: false
            SpeechEngineKind.WHISPER_OFFLINE -> WhisperModelCatalog.byId(speechEngineStore.whisperModelId)
                ?.let { WhisperModelManager.isDownloaded(this, it) } ?: false
        }
        if (!offlineModelReady) {
            Toast.makeText(this, getString(R.string.voice_offline_model_missing), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        announceReady = intent.getBooleanExtra(EXTRA_ANNOUNCE_READY, false)
        val borderStore = VoiceBorderStore(this)
        val floatingButtonStore = FloatingButtonStore(this)
        setContent {
            ShortcutAlterTheme {
                ListeningOverlay(
                    level = level,
                    heardText = heardText,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    style = borderStore.style,
                    maxThicknessCm = borderStore.maxThicknessCm,
                    indicator = borderStore.indicator,
                    spectrumStyle = borderStore.spectrumStyle,
                    robotStyle = floatingButtonStore.robotStyle,
                    onCancel = { finish() },
                )
            }
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginListening()
        } else {
            requestMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /** Speaks the wake greeting first (if this was launched by a physical trigger), then
     * starts the mic — greeting before listening, not over it, so the mic doesn't pick up
     * the robot's own voice as the start of a command. */
    private fun beginListening() = lifecycleScope.launch {
        if (announceReady) {
            feedback.speakAndAwait(VoiceMessages.readyGreeting(Locale.getDefault()), Locale.getDefault())
        }
        startListening()
    }

    /** Builds whichever [SpeechSession] Settings has selected (see [SpeechEngineStore])
     * and starts it — the engine choice is read fresh here rather than cached in
     * `onCreate`, so a session always reflects whatever was picked most recently. */
    private fun startListening() = lifecycleScope.launch {
        val newSession = when (speechEngineStore.engineKind) {
            SpeechEngineKind.SYSTEM -> SystemSpeechSession(this@VoiceRunActivity)
            SpeechEngineKind.VOSK_OFFLINE -> {
                val model = VoskModelCatalog.byId(speechEngineStore.voskModelId)
                    ?: VoskModelCatalog.models.first()
                VoskSpeechSession(this@VoiceRunActivity, model)
            }
            SpeechEngineKind.WHISPER_OFFLINE -> {
                val model = WhisperModelCatalog.byId(speechEngineStore.whisperModelId)
                    ?: WhisperModelCatalog.models.first()
                WhisperSpeechSession(this@VoiceRunActivity, model)
            }
        }
        session = newSession
        // The offline engines' start() suspends through their (sometimes multi-second)
        // model-load before returning — see SpeechSession.start's own doc comment. Until
        // it returns, the mic isn't actually capturing yet, so the overlay showed "Speak
        // now" while anything the user said that early was simply never heard. isListening
        // flips only once start() actually returns, i.e. once the mic is genuinely live.
        newSession.start(object : SpeechSessionListener {
            override fun onPartialText(text: String) {
                heardText = text
            }

            override fun onFinalText(text: String) {
                if (resultHandled) return
                resultHandled = true
                // Android's SpeechRecognizer auto-stops itself once it delivers a final
                // result, but Vosk's SpeechService keeps the mic open (it's built for
                // continuous listening) — stopped explicitly here so it doesn't keep
                // capturing audio through the "resolve the match, speak the outcome"
                // phase that follows, for both engines alike.
                session?.stop()
                heardText = text
                resolveAndFinish(text)
            }

            override fun onLevelChanged(level: Float) {
                this@VoiceRunActivity.level = level
            }

            override fun onError(kind: SpeechErrorKind, detail: String?) {
                if (resultHandled) return
                resultHandled = true
                session?.stop()
                // Detects language from whatever was heard before the error, if anything
                // (e.g. speech started then a network blip cut it off) — falls back to the
                // device's own language for a "nothing was heard at all" error, which is the
                // best guess available with no spoken text to go by.
                val locale = if (heardText.isNotBlank()) VoiceMessages.detectLanguage(heardText) else Locale.getDefault()
                finishWithFeedback(errorMessage(kind, locale), locale)
            }
        })
        isListening = true
    }

    private fun errorMessage(kind: SpeechErrorKind, locale: Locale): String = when (kind) {
        SpeechErrorKind.NO_MATCH -> VoiceMessages.didNotCatch(locale)
        SpeechErrorKind.NETWORK -> VoiceMessages.networkError(locale)
        SpeechErrorKind.AUDIO -> VoiceMessages.microphoneError(locale)
        SpeechErrorKind.PERMISSION -> VoiceMessages.needsMicPermission(locale)
        SpeechErrorKind.OTHER -> VoiceMessages.recognitionError(locale)
    }

    /** Holds the raw transcription on screen briefly before switching to the resolved
     * outcome — "show what I heard, then what I understood it to mean" — then runs (or
     * queues) the match exactly like [QuickRunReceiver]'s notification path does, speaks
     * the outcome, and only then dismisses itself, so the result isn't a flash the user
     * has to have been staring at the right moment to catch. */
    private fun resolveAndFinish(text: String) = lifecycleScope.launch {
        // The language of the command itself decides the language of the answer — see
        // [VoiceMessages] — not the device's own configured language, so "شغل اختصار
        // الطقس" is confirmed in Arabic even on an English-locale device and vice versa.
        val locale = VoiceMessages.detectLanguage(text)
        delay(RAW_TEXT_HOLD_MS)
        val outcome = QuickRunExecutor.execute(this@VoiceRunActivity, text)
        val message = when (outcome) {
            is QuickRunOutcome.Ran -> outcome.resultText ?: VoiceMessages.ran(locale, outcome.shortcut.name)
            is QuickRunOutcome.QueuedForUnlock -> VoiceMessages.queuedForUnlock(locale, outcome.shortcut.name)
            is QuickRunOutcome.SmartHandled -> outcome.resultText ?: VoiceMessages.smartHandled(locale)
            QuickRunOutcome.NoMatch -> VoiceMessages.noMatch(locale, text)
            is QuickRunOutcome.Blocked -> outcome.message
        }
        finishWithFeedback(message, locale)
    }

    /** Shows [message] (replacing whatever was there), speaks it in [locale], updates the
     * always-on Quick Run notification the same way [QuickRunReceiver] does so it reflects
     * the latest action regardless of which path triggered it, and only finishes once the
     * speech is done — so the visible/spoken result and the activity's lifetime line up. */
    private fun finishWithFeedback(message: String, locale: Locale = Locale.getDefault()) = lifecycleScope.launch {
        heardText = message
        QuickRunNotification.post(this@VoiceRunActivity, message)
        FloatingButtonService.showReply(this@VoiceRunActivity, message)
        isSpeaking = true
        feedback.speakAndAwait(message, locale)
        isSpeaking = false
        finish()
    }

    override fun onDestroy() {
        session?.release()
        feedback.release()
        super.onDestroy()
    }

    companion object {
        private const val RAW_TEXT_HOLD_MS = 550L

        /** Boolean extra: when true, this launch speaks [VoiceMessages.readyGreeting]
         * before starting the mic — set by every physical wake trigger (shake, volume
         * button, headset button), left unset by a direct tap on the bubble/notification. */
        const val EXTRA_ANNOUNCE_READY = "announce_ready"
    }
}

/** UI Redesign Phase ط (docs/UI_REDESIGN_PLAN.md) — a fixed dark background (independent
 * of system light/dark theme, same intentional choice as [com.shortcutalter.app.ui.onboarding.OnboardingScreen])
 * plus the mockup's "Listening…" / "Speak now clearly" copy and an explicit Cancel button,
 * layered on top of the existing [ListeningBorder]/[VoiceSpectrum] without touching their own
 * logic — [indicator] picks which one is shown, per the user's Settings choice. The robot
 * (the same [RobotView] the floating button shows) sits above the heard/reply text, which is
 * drawn as a speech bubble with its tail pointing at the robot, so the reply visibly comes
 * from it, not from a generic banner. */
@Composable
private fun ListeningOverlay(
    level: Float,
    heardText: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    style: VoiceBorderStyle,
    maxThicknessCm: Float,
    indicator: ListeningIndicator,
    spectrumStyle: VoiceSpectrumStyle,
    robotStyle: RobotStyle,
    onCancel: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0xFF0F0F1A))) {
        if (indicator == ListeningIndicator.FRAME) {
            ListeningBorder(level = level, style = style, maxThicknessCm = maxThicknessCm)
        }

        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (heardText.isBlank()) {
                // Before isListening, the offline engines are still loading their model
                // off the mic thread — a distinct message, not "Speak now", since talking
                // now would go unheard (see the isListening flip in startListening()).
                Text(
                    stringResource(if (isListening) R.string.voice_listening else R.string.voice_preparing),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (isListening) {
                    Text(
                        stringResource(R.string.voice_speak_now),
                        color = Color(0xFFB4B2FF),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                RobotSpeechBubble(text = heardText)
            }

            Spacer(Modifier.height(20.dp))

            AndroidView(
                factory = { context -> RobotView(context) },
                update = { view ->
                    view.style = robotStyle
                    view.attentive = isListening
                    view.talking = isSpeaking
                    view.level = level
                },
                modifier = Modifier.width(96.dp).height(108.dp),
            )

            if (indicator == ListeningIndicator.SPECTRUM) {
                Spacer(Modifier.height(20.dp))
                VoiceSpectrum(
                    level = level,
                    style = spectrumStyle,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                )
            }
        }

        Button(
            onClick = onCancel,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A40), contentColor = Color.White),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp),
        ) {
            Icon(Icons.Default.Close, null, modifier = Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.common_cancel))
        }
    }
}

/**
 * A colorful ring hugging the screen edge, thickness driven by [level] (0f..1f, silence to
 * loud) and capped at [maxThicknessCm] *physical* centimeters — computed from the device's
 * real DPI, not approximated with dp, since a dp is only a nominal 1/160in and drifts from
 * a true centimeter across devices. The ring is drawn as many thin concentric strokes with
 * decreasing alpha, so it fades from fully opaque at the screen edge to fully transparent
 * at its inner edge, rather than a hard-edged band.
 */
@Composable
private fun ListeningBorder(level: Float, style: VoiceBorderStyle, maxThicknessCm: Float) {
    val metrics = LocalContext.current.resources.displayMetrics
    val pxPerCm = (metrics.xdpi + metrics.ydpi) / 2f / 2.54f
    val minPx = pxPerCm * 0.12f
    val maxPx = pxPerCm * maxThicknessCm
    val thickness by animateFloatAsState(
        targetValue = (minPx + (maxPx - minPx) * level).coerceAtLeast(1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "voiceBorderThickness",
    )
    val colors = remember(style) { colorsFor(style) }
    Canvas(Modifier.fillMaxSize()) {
        val baseCornerPx = 24.dp.toPx()
        val brush = Brush.sweepGradient(colors = colors, center = Offset(size.width / 2f, size.height / 2f))
        for (step in 0 until FADE_STEPS) {
            val stepFrac = step / (FADE_STEPS - 1f) // 0f at the screen edge .. 1f at the ring's inner edge
            val subThickness = thickness / FADE_STEPS
            val inset = subThickness * step + subThickness / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2f).coerceAtLeast(0f), (size.height - inset * 2f).coerceAtLeast(0f)),
                cornerRadius = CornerRadius((baseCornerPx - inset).coerceAtLeast(0f)),
                style = Stroke(width = subThickness),
                alpha = 1f - stepFrac,
            )
        }
    }
}

private fun colorsFor(style: VoiceBorderStyle): List<Color> = when (style) {
    VoiceBorderStyle.RAINBOW -> listOf(
        Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853), Color(0xFF4285F4),
    )
    VoiceBorderStyle.PURPLE -> listOf(Color(0xFF9C27B0), Color(0xFF5E5CE6), Color(0xFFD500F9), Color(0xFF9C27B0))
    VoiceBorderStyle.OCEAN -> listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF00E5FF), Color(0xFF00C6FF))
}

private const val FADE_STEPS = 14

/** The heard/reply text shown as a speech bubble with a small tail pointing down at the
 * robot drawn right below it, so the words visibly come from the robot rather than from a
 * plain floating banner. */
@Composable
private fun RobotSpeechBubble(text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = text,
            color = Color.White,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
        Canvas(Modifier.width(16.dp).height(8.dp)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path, color = Color.Black.copy(alpha = 0.6f))
        }
    }
}

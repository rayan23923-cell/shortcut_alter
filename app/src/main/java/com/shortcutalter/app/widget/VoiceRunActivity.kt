package com.shortcutalter.app.widget

import android.Manifest
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.text.style.TextAlign
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.themes.ThemeApplier
import com.shortcutalter.app.themes.WamidTheme
import com.shortcutalter.app.themes.WamidThemes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
import com.shortcutalter.app.speech.SpeechSession
import com.shortcutalter.app.speech.SpeechSessionListener
import com.shortcutalter.app.speech.SystemSpeechSession
import com.shortcutalter.app.trigger.QuickRunExecutor
import com.shortcutalter.app.trigger.QuickRunOutcome
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.shortcutalter.app.nlu.VoiceInterpreter
import com.shortcutalter.app.brain.Actuator
import com.shortcutalter.app.brain.Brain
import com.shortcutalter.app.brain.Decision
import com.shortcutalter.app.brain.Conversation
import com.shortcutalter.app.brain.ConversationSettings
import com.shortcutalter.app.brain.Proposal
import com.shortcutalter.app.brain.Source
import com.shortcutalter.app.brain.Utterance
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    /** The tail of [heardText] the recogniser may still revise, drawn dimmer. */
    private var unstableText by mutableStateOf("")
    private var isListening by mutableStateOf(false)
    /** What the sentence is understood to mean, updated live while speaking. */
    private var understood by mutableStateOf<VoiceInterpreter.Interpretation?>(null)
    private var understoodFinal by mutableStateOf(false)
    /** "Did you mean ...?" choices when nothing matched for sure. */
    private var choices by mutableStateOf<List<VoiceInterpreter.Interpretation>>(emptyList())
    private var choicePicked: CompletableDeferred<VoiceInterpreter.Interpretation?>? = null
    private lateinit var interpreter: VoiceInterpreter.Session
    /** While the mic is open for an answer: which kind, and where a button's answer goes. */
    private var replyMode by mutableStateOf<ReplyMode?>(null)
    private var replyAnswer: CompletableDeferred<String?>? = null
    private var canUndo by mutableStateOf(false)
    private val partials = MutableStateFlow("")
    // Guards against a second onFinalText/onError callback after the first one already
    // resolved: session?.stop() doesn't cancel a callback the recognizer already had in
    // flight, so a trailing onError (e.g. from the mic closing) could otherwise land after
    // onFinalText's success message and overwrite it with an error the user never hit.
    @Volatile private var resultHandled = false
    private val feedback by lazy { VoiceFeedback(this) }

    private val requestMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startListening()
        } else {
            Toast.makeText(this, getString(R.string.voice_needs_mic), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The wake-word listener hands the mic over while the assistant is open.
        openCount++
        com.shortcutalter.app.wake.WakeWordService.pause()
        // Voice commands use Google's (the system's) speech recognizer only.
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, getString(R.string.voice_no_recognizer), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        // Opened as the phone's assistant (holding power/home), from the Quick Settings tile
        // or from the lock-screen icons: show over the lock screen like Siri does. Anything
        // that must not run while locked is still queued for unlock by QuickRunExecutor.
        val source = intent?.getStringExtra(EXTRA_SOURCE)
        val overLock = intent?.action == Intent.ACTION_ASSIST || intent?.action == Intent.ACTION_VOICE_COMMAND ||
            intent?.getBooleanExtra(EXTRA_OVER_LOCK, false) == true || source != null
        if (overLock && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        val assistantName = com.shortcutalter.app.wake.WakeWordStore(this).assistantName
        val borderStore = VoiceBorderStore(this)
        haptics = borderStore.haptics
        val themeMode = (application as ShortcutAlterApp).container.themeStore.mode.value
        val wamidTheme = WamidThemes.byKey(ThemeApplier.activeKey(this))
        setContent {
            ShortcutAlterTheme(mode = themeMode, backdrop = false) {
                ListeningOverlay(
                    level = level,
                    heardText = heardText,
                    unstableText = unstableText,
                    understood = understood,
                    understoodFinal = understoodFinal,
                    choices = choices,
                    onChoice = { choicePicked?.complete(it) },
                    assistantName = assistantName,
                    replyHint = when (replyMode) {
                        ReplyMode.CONFIRM -> stringResource(R.string.convo_hint_confirm)
                        ReplyMode.FOLLOW_UP -> stringResource(R.string.convo_hint_follow)
                        null -> null
                    },
                    replyButtons = when (replyMode) {
                        ReplyMode.CONFIRM -> listOf(stringResource(R.string.convo_do_it) to "اي", stringResource(R.string.common_cancel) to "لا")
                        ReplyMode.FOLLOW_UP -> listOfNotNull(
                            (stringResource(R.string.convo_undo) to "الغي").takeIf { canUndo },
                            stringResource(R.string.convo_done) to null,
                        )
                        null -> emptyList()
                    },
                    onReply = { answer -> replyAnswer?.complete(answer); session?.stop() },
                    isListening = isListening,
                    style = borderStore.style,
                    maxThicknessCm = borderStore.maxThicknessCm,
                    showOrb = borderStore.orb,
                    wamidTheme = wamidTheme,
                    onCancel = { finish() },
                )
            }
        }
        interpreter = VoiceInterpreter.Session(this)
        lifecycleScope.launch(Dispatchers.Default) { runCatching { interpreter.prepare() } }
        livePreview()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else {
            requestMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /** Starts a listening session on the system (Google) speech recognizer. */
    private fun startListening() = lifecycleScope.launch {
        // The "ريان" listener must have let go of the mic before Google's recogniser starts.
        com.shortcutalter.app.wake.WakeWordService.pauseAndWait()
        val newSession = newSpeechSession()
        session = newSession
        // isListening flips only once start() returns, i.e. once the mic is genuinely live.
        newSession.start(object : SpeechSessionListener {
            override fun onPartialText(text: String) {
                heardText = text
                unstableText = ""
                partials.value = text
            }

            override fun onPartial(stable: String, unstable: String) {
                if (resultHandled) return
                heardText = stable
                unstableText = unstable
                partials.value = if (unstable.isBlank()) stable else "$stable $unstable".trim()
            }

            override fun onFinalText(text: String) = onFinalResults(listOf(text), emptyList())

            override fun onFinalResults(alternatives: List<String>, confidences: List<Float>) {
                if (resultHandled) return
                resultHandled = true
                // Stopped explicitly so the mic is closed through the "resolve the
                // match, speak the outcome" phase that follows.
                session?.stop()
                heardText = alternatives.first()
                unstableText = ""
                resolveAndFinish(alternatives, confidences)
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
                // The recogniser's error number, so a screenshot says exactly what failed.
                val code = detail?.takeIf { kind == SpeechErrorKind.OTHER || kind == SpeechErrorKind.AUDIO }?.let { " ($it)" }.orEmpty()
                finishWithFeedback(errorMessage(kind, locale) + code, locale)
            }
        })
        isListening = true
        signature(HapticFeedbackConstants.CONFIRM)
    }

    private var haptics = true

    /** Wamid's haptic signature: a crisp tick when the mic opens and when it answers. */
    private fun signature(constant: Int) {
        if (!haptics) return
        val c = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) constant else HapticFeedbackConstants.VIRTUAL_KEY
        window?.decorView?.performHapticFeedback(c)
    }

    private fun errorMessage(kind: SpeechErrorKind, locale: Locale): String = when (kind) {
        SpeechErrorKind.NO_MATCH -> VoiceMessages.didNotCatch(locale)
        SpeechErrorKind.NETWORK -> VoiceMessages.networkError(locale)
        SpeechErrorKind.AUDIO -> VoiceMessages.microphoneError(locale)
        SpeechErrorKind.PERMISSION -> VoiceMessages.needsMicPermission(locale)
        SpeechErrorKind.OTHER -> VoiceMessages.recognitionError(locale)
    }

    /** Holds the raw transcription on screen briefly, shows what it was understood to
     * mean, then holds a short Siri-style conversation about it ([converse]). */
    private fun resolveAndFinish(alternatives: List<String>, confidences: List<Float>) = lifecycleScope.launch {
        // Of the recogniser's guesses, the one that means something wins, and what it is
        // understood to mean is shown (with a tick) before it runs.
        val (text, meaning) = withContext(Dispatchers.Default) {
            val best = interpreter.pickBest(alternatives, confidences)
            best to interpreter.interpret(best)
        }
        heardText = text
        understood = meaning?.takeIf { it.score >= CONFIDENT_SCORE }
        understoodFinal = understood != null
        // The language of the command itself decides the language of the answer — see
        // [VoiceMessages] — not the device's own configured language.
        val locale = VoiceMessages.detectLanguage(text)
        delay(RAW_TEXT_HOLD_MS)
        converse(text, alternatives, locale)
        finish()
    }

    /**
     * One request and what the user says around it, like Siri:
     * - a sensitive request (a call, a message) is shown and confirmed first; the answer can
     *   be yes, no, or a correction;
     * - after running, the mic stays open a few seconds: "الغي" undoes it (when it can be
     *   undone), "لا قصدي ..." undoes it and runs the correction, another command just runs.
     * The decisions themselves come from [Brain] and [Conversation]; this only drives the screen.
     */
    private suspend fun converse(firstText: String, firstAlternatives: List<String>, locale: Locale) {
        var text = firstText
        var alternatives = firstAlternatives
        repeat(MAX_TURNS) {
            val trace = runCatching {
                Brain.think(this@VoiceRunActivity, Utterance(text, alternatives), interpreter.prepare())
            }.getOrNull()
            val proposal: Proposal = when (val d = trace?.decision) {
                is Decision.Run -> d.proposal
                is Decision.Ask -> askWhichOne(text, locale, d.options.map(interpreter::describe)) ?: run {
                    say(VoiceMessages.noMatch(locale, text), locale)
                    return
                }
                is Decision.Blocked -> return say(d.message, locale)
                else -> return say(VoiceMessages.noMatch(locale, text), locale)
            }
            understood = interpreter.describe(proposal)
            understoodFinal = true

            if (ConversationSettings.confirmSensitive(this) && Conversation.needsConfirmation(proposal)) {
                val meaning = understood!!
                val question = getString(R.string.convo_ask_confirm, listOf(meaning.title, meaning.detail).filter { it.isNotBlank() }.joinToString(" "))
                feedback.speakAndAwait(question, locale)
                when (val r = listenForReply(ReplyMode.CONFIRM)) {
                    Conversation.Reply.Confirm -> Unit
                    is Conversation.Reply.Replace -> { text = r.text; alternatives = emptyList(); heardText = r.text; return@repeat }
                    is Conversation.Reply.Other -> if (r.text.isNotBlank()) {
                        text = r.text; alternatives = emptyList(); heardText = r.text; return@repeat
                    } else {
                        return say(getString(R.string.convo_cancelled), locale)
                    }
                    else -> return say(getString(R.string.convo_cancelled), locale)
                }
            }

            val outcome = Actuator.runProposal(this, text, proposal)
            say(messageFor(outcome, locale, text), locale)
            if (outcome == QuickRunOutcome.NoMatch || outcome is QuickRunOutcome.Blocked || !ConversationSettings.followUp(this)) return
            // Never listen unseen: if the command opened another app, the conversation ends.
            delay(FOREGROUND_SETTLE_MS)
            if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return

            val undo = Conversation.undoOf(proposal)
            canUndo = undo != null
            when (val r = listenForReply(ReplyMode.FOLLOW_UP)) {
                Conversation.Reply.Cancel -> {
                    if (undo == null) return say(getString(R.string.convo_cant_undo), locale)
                    Actuator.runProposal(this, text, undo)
                    return say(getString(R.string.convo_undone), locale)
                }
                is Conversation.Reply.Replace -> {
                    if (undo != null) Actuator.runProposal(this, text, undo)
                    text = r.text; alternatives = emptyList(); heardText = r.text
                }
                is Conversation.Reply.Other -> if (r.text.isNotBlank()) {
                    // Straight into the next command, no need to call the assistant again.
                    text = r.text; alternatives = emptyList(); heardText = r.text
                } else {
                    return
                }
                else -> return
            }
        }
    }

    private fun messageFor(outcome: QuickRunOutcome, locale: Locale, text: String): String = when (outcome) {
        is QuickRunOutcome.Ran -> VoiceMessages.ran(locale, outcome.shortcut.name)
        is QuickRunOutcome.QueuedForUnlock -> VoiceMessages.queuedForUnlock(locale, outcome.shortcut.name)
        QuickRunOutcome.SmartHandled -> VoiceMessages.smartHandled(locale)
        QuickRunOutcome.NoMatch -> VoiceMessages.noMatch(locale, text)
        is QuickRunOutcome.Blocked -> outcome.message
    }

    private enum class ReplyMode { CONFIRM, FOLLOW_UP }

    /**
     * Opens the mic once more for the user's answer, with buttons for the same answers.
     * Null when nothing was said (silence, error or timeout).
     */
    private suspend fun listenForReply(mode: ReplyMode): Conversation.Reply? {
        com.shortcutalter.app.wake.WakeWordService.pauseAndWait()
        val answer = CompletableDeferred<String?>()
        replyAnswer = answer
        replyMode = mode
        heardText = ""
        unstableText = ""
        val s = newSpeechSession()
        session?.release()
        session = s
        runCatching {
            s.start(object : SpeechSessionListener {
                override fun onPartialText(text: String) {
                    heardText = text
                }

                override fun onPartial(stable: String, unstable: String) {
                    heardText = stable
                    unstableText = unstable
                }

                override fun onFinalText(text: String) {
                    answer.complete(text)
                }

                override fun onLevelChanged(level: Float) {
                    this@VoiceRunActivity.level = level
                }

                override fun onError(kind: SpeechErrorKind, detail: String?) {
                    answer.complete(null)
                }
            })
            isListening = true
            signature(HapticFeedbackConstants.CONFIRM)
        }.onFailure { answer.complete(null) }
        val said = withTimeoutOrNull(if (mode == ReplyMode.CONFIRM) CONFIRM_LISTEN_MS else FOLLOW_UP_LISTEN_MS) { answer.await() }
        s.stop()
        isListening = false
        replyMode = null
        replyAnswer = null
        canUndo = false
        unstableText = ""
        if (!said.isNullOrBlank()) heardText = said
        return said?.takeIf { it.isNotBlank() }?.let { Conversation.read(it) }
    }

    private suspend fun newSpeechSession(): SpeechSession {
        // No connection: Google's on-device Arabic (ML Kit, Gemini Nano phones) if this
        // phone has it; otherwise the system recogniser (which uses its own offline pack
        // when one is installed).
        val offlineMlKit = !com.shortcutalter.app.speech.MlKitSpeech.isOnline(this) &&
            com.shortcutalter.app.speech.MlKitSpeech.status() == com.google.mlkit.genai.common.FeatureStatus.AVAILABLE
        return if (offlineMlKit) {
            com.shortcutalter.app.speech.MlKitSpeechSession(this)
        } else {
            SystemSpeechSession(this, biasing = interpreter.vocabulary())
        }
    }

    /** Updates [understood] from the live partial text, a beat after the words settle. */
    @OptIn(FlowPreview::class)
    private fun livePreview() = lifecycleScope.launch {
        partials.collectLatest { text ->
            if (text.isBlank() || resultHandled) return@collectLatest
            delay(PREVIEW_DEBOUNCE_MS)
            val meaning = withContext(Dispatchers.Default) { runCatching { interpreter.interpret(text, partial = true) }.getOrNull() }
            if (!resultHandled) understood = meaning
        }
    }

    /** Close readings: offer them, Siri-style. The pick comes back as the user's own
     * choice ([Source.REMEMBERED]), so the Actuator pins it to these words. Null if nothing
     * was picked. */
    private suspend fun askWhichOne(
        text: String,
        locale: Locale,
        options: List<VoiceInterpreter.Interpretation>,
    ): Proposal? {
        if (options.isEmpty()) return null
        val picked = CompletableDeferred<VoiceInterpreter.Interpretation?>()
        choicePicked = picked
        understood = null
        choices = options
        signature(HapticFeedbackConstants.CONFIRM)
        lifecycleScope.launch { feedback.speakAndAwait(getString(R.string.voice_did_you_mean_spoken, options.first().title), locale) }
        val choice = withTimeoutOrNull(CHOICE_TIMEOUT_MS) { picked.await() }
        choices = emptyList()
        return choice?.proposal?.copy(source = Source.REMEMBERED)
    }

    /** Shows [message], posts it to the Quick Run notification and speaks it in [locale]. */
    private suspend fun say(message: String, locale: Locale) {
        heardText = message
        unstableText = ""
        choices = emptyList()
        isListening = false
        signature(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.GESTURE_END else HapticFeedbackConstants.VIRTUAL_KEY)
        QuickRunNotification.post(this, message)
        feedback.speakAndAwait(message, locale)
    }

    /** Speaks [message] and closes: errors before anything was understood. */
    private fun finishWithFeedback(message: String, locale: Locale = Locale.getDefault()) = lifecycleScope.launch {
        say(message, locale)
        finish()
    }

    override fun onPause() {
        super.onPause()
        // The mic is only ever open while this screen is in front.
        replyAnswer?.complete(null)
    }

    override fun onDestroy() {
        openCount = (openCount - 1).coerceAtLeast(0)
        if (openCount == 0) com.shortcutalter.app.wake.WakeWordService.resume()
        session?.release()
        feedback.release()
        super.onDestroy()
    }

    companion object {
        private const val RAW_TEXT_HOLD_MS = 650L
        private const val PREVIEW_DEBOUNCE_MS = 90L
        private const val CONFIDENT_SCORE = 0.7
        private const val CHOICE_TIMEOUT_MS = 9000L
        private const val CONFIRM_LISTEN_MS = 8000L
        private const val FOLLOW_UP_LISTEN_MS = 6000L
        private const val FOREGROUND_SETTLE_MS = 350L
        /** A request plus at most this many corrections / follow-up commands per opening. */
        private const val MAX_TURNS = 4

        /** Where it was opened from (an [com.shortcutalter.app.trigger.AssistantLauncher.Source] name). */
        const val EXTRA_SOURCE = "assistant_source"

        /** Listening screens open now (the wake word listens again only when none is). */
        @Volatile var openCount = 0

        /** Show over the lock screen. */
        const val EXTRA_OVER_LOCK = "over_lock"
    }
}

/**
 * Wamid's listening screen. The app underneath stays visible through a soft scrim (the
 * activity window is translucent), a glowing ring hugs the screen edge ([ListeningBorder])
 * and a living orb at the bottom ([SignatureOrb]) breathes with the voice: Wamid's own
 * signature look. Both take their colours from the app theme (or the applied Wamid theme)
 * unless another style is picked in Settings.
 */
@Composable
private fun ListeningOverlay(
    level: Float,
    heardText: String,
    unstableText: String,
    understood: VoiceInterpreter.Interpretation?,
    understoodFinal: Boolean,
    choices: List<VoiceInterpreter.Interpretation>,
    onChoice: (VoiceInterpreter.Interpretation) -> Unit,
    assistantName: String,
    replyHint: String?,
    replyButtons: List<Pair<String, String?>>,
    onReply: (String?) -> Unit,
    isListening: Boolean,
    style: VoiceBorderStyle,
    maxThicknessCm: Float,
    showOrb: Boolean,
    wamidTheme: WamidTheme?,
    onCancel: () -> Unit,
) {
    val colors = paletteFor(style, wamidTheme)
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0x660A0A12), Color(0xB30A0A12), Color(0xE60A0A12))),
        ),
    ) {
        ListeningBorder(level = level, colors = colors, maxThicknessCm = maxThicknessCm)

        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (heardText.isBlank()) {
                // Before isListening the recognizer is still starting — a distinct
                // message, not "Speak now", since talking now would go unheard.
                Text(
                    if (isListening) stringResource(R.string.voice_listening_named, assistantName) else stringResource(R.string.voice_preparing),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (isListening) {
                    Text(
                        stringResource(R.string.voice_speak_now),
                        color = colors.first().copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                Text(
                    text = buildAnnotatedString {
                        append(heardText)
                        if (unstableText.isNotBlank()) {
                            if (heardText.isNotBlank()) append(' ')
                            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.5f))) { append(unstableText) }
                        }
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .animateContentSize()
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
            AnimatedVisibility(visible = understood != null && choices.isEmpty(), enter = fadeIn(), exit = fadeOut()) {
                understood?.let { UnderstoodPill(it, understoodFinal, colors.first()) }
            }
            if (choices.isNotEmpty()) {
                Text(
                    stringResource(R.string.voice_did_you_mean),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    choices.forEach { choice ->
                        Box(
                            Modifier
                                .widthIn(min = 200.dp)
                                .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                                .clickable { onChoice(choice) }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { MeaningText(choice, Color.White) }
                    }
                }
            }
            AnimatedVisibility(visible = replyHint != null, enter = fadeIn(), exit = fadeOut()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 18.dp)) {
                    Text(
                        replyHint.orEmpty(),
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                        replyButtons.forEachIndexed { i, (label, answer) ->
                            Box(
                                Modifier
                                    .background(
                                        if (i == 0) colors.first().copy(alpha = 0.38f) else Color.White.copy(alpha = 0.14f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable { onReply(answer) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) { Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (showOrb) {
                SignatureOrb(level = level, active = isListening, colors = colors, modifier = Modifier.size(132.dp))
                Spacer(Modifier.height(18.dp))
            }
            Button(
                onClick = onCancel,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = Color.White),
            ) {
                Icon(Icons.Default.Close, null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.common_cancel))
            }
        }
    }
}

/** "منبّه · 7:00 ص": what the words are understood to mean, shown under them while
 * speaking (a soft sparkle) and confirmed with a tick once final. */
@Composable
private fun UnderstoodPill(meaning: VoiceInterpreter.Interpretation, final: Boolean, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 14.dp)
            .animateContentSize()
            .background(accent.copy(alpha = if (final) 0.32f else 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            if (final) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        MeaningText(meaning, Color.White)
    }
}

@Composable
private fun MeaningText(meaning: VoiceInterpreter.Interpretation, color: Color) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(meaning.title) }
            if (meaning.detail.isNotBlank()) {
                withStyle(SpanStyle(color = color.copy(alpha = 0.75f))) { append("  ·  ${meaning.detail}") }
            }
        },
        color = color,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The signature orb: three soft colour blobs circling inside a glassy sphere. They drift
 * slowly while waiting and swell and speed up with the voice [level], like a living light.
 */
@Composable
private fun SignatureOrb(level: Float, active: Boolean, colors: List<Color>, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (active) 4200 else 9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbSpin",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "orbBreathe",
    )
    val voice by animateFloatAsState(
        targetValue = if (active) level else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "orbVoice",
    )
    Canvas(modifier) {
        val r = size.minDimension / 2f * (0.78f + 0.22f * voice) * breathe
        val center = Offset(size.width / 2f, size.height / 2f)
        // Halo.
        drawCircle(
            brush = Brush.radialGradient(listOf(colors[0].copy(alpha = 0.45f), Color.Transparent), center, r * 1.5f),
            radius = r * 1.5f,
            center = center,
        )
        // Dark glass body.
        drawCircle(Color(0xFF0E0E16), r, center)
        // Three blobs orbiting at different speeds and radii.
        for (i in 0 until 3) {
            val a = spin * (1f + i * 0.35f) + i * 2.1f
            val orbit = r * (0.28f + 0.12f * voice)
            val p = Offset(center.x + cos(a) * orbit, center.y + sin(a) * orbit)
            val blob = r * (0.72f + 0.2f * voice)
            drawCircle(
                brush = Brush.radialGradient(listOf(colors[(i + 1) % colors.size].copy(alpha = 0.95f), Color.Transparent), p, blob),
                radius = blob,
                center = p,
                blendMode = BlendMode.Screen,
            )
        }
        // Rim light and a small specular highlight: the glass sphere.
        drawCircle(Color.White.copy(alpha = 0.22f), r, center, style = Stroke(width = r * 0.04f))
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), Offset(center.x - r * 0.35f, center.y - r * 0.4f), r * 0.45f),
            radius = r * 0.45f,
            center = Offset(center.x - r * 0.35f, center.y - r * 0.4f),
        )
    }
}

/**
 * A colorful ring hugging the screen edge, thickness driven by [level] (0f..1f, silence to
 * loud) and capped at [maxThicknessCm] *physical* centimeters — computed from the device's
 * real DPI, not approximated with dp, since a dp is only a nominal 1/160in and drifts from
 * a true centimeter across devices. The ring is drawn as many thin concentric strokes with
 * decreasing alpha, so it fades from fully opaque at the screen edge to fully transparent
 * at its inner edge, rather than a hard-edged band. The bands shimmer gently while it listens.
 */
@Composable
private fun ListeningBorder(level: Float, colors: List<Color>, maxThicknessCm: Float) {
    val metrics = LocalContext.current.resources.displayMetrics
    val pxPerCm = (metrics.xdpi + metrics.ydpi) / 2f / 2.54f
    val minPx = pxPerCm * 0.12f
    val maxPx = pxPerCm * maxThicknessCm
    val thickness by animateFloatAsState(
        targetValue = (minPx + (maxPx - minPx) * level).coerceAtLeast(1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "voiceBorderThickness",
    )
    val turn by rememberInfiniteTransition(label = "border").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "borderTurn",
    )
    Canvas(Modifier.fillMaxSize()) {
        val baseCornerPx = 24.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val brush = Brush.sweepGradient(colors = colors + colors.first(), center = center)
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
                alpha = (1f - stepFrac) * (0.85f + 0.15f * sin(Math.toRadians(turn.toDouble() + step * 12)).toFloat()),
            )
        }
    }
}

/** The ring/orb colours for [style]. THEME follows the applied Wamid theme, else the app's own colours. */
@Composable
private fun paletteFor(style: VoiceBorderStyle, wamidTheme: WamidTheme?): List<Color> = when (style) {
    VoiceBorderStyle.THEME -> {
        val scheme = MaterialTheme.colorScheme
        if (wamidTheme != null) {
            listOf(
                Color(wamidTheme.icon.glyph),
                Color(wamidTheme.glow.first()).copy(alpha = 1f),
                Color(wamidTheme.wall.last()),
                scheme.primary,
            )
        } else {
            listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primaryContainer)
        }
    }
    VoiceBorderStyle.RAINBOW -> listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853))
    VoiceBorderStyle.PURPLE -> listOf(Color(0xFF9C27B0), Color(0xFF5E5CE6), Color(0xFFD500F9), Color(0xFF7C4DFF))
    VoiceBorderStyle.OCEAN -> listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF00E5FF), Color(0xFF26C6DA))
}

private const val FADE_STEPS = 14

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
import android.widget.Toast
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
import com.shortcutalter.app.ui.theme.Icon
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.shortcutalter.app.island.IslandController
import com.shortcutalter.app.island.IslandVoice
import kotlinx.coroutines.flow.takeWhile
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
import com.shortcutalter.app.brain.CommandLog as LOG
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
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * No system UI of its own to hand the screen over to: instead of firing an implicit
 * `ACTION_RECOGNIZE_SPEECH` intent (which hands the whole screen to the Google app's own
 * recognizer dialog, hiding whatever was there), this drives the recogniser directly so
 * it can paint its own listening indicator — a colorful ring hugging the screen edge (see
 * [ListeningBorder]) — and own the rest of the flow, Siri-style: show what it heard, then
 * what it resolved that to (a matched shortcut, or "no match"), speak the outcome out loud,
 * and only then dismiss itself. [QuickRunExecutor] (shared with [QuickRunReceiver]'s
 * notification path) does the actual matching and running/queuing.
 */
class VoiceRunActivity : ScaledActivity() {
    private var session: SpeechSession? = null
    private var level by mutableFloatStateOf(0f)
    private var heardText by mutableStateOf("")
    /** Opened by the wake word, and whether the user then said something (see WakeWordService.learnFromWake). */
    private var fromWake = false
    private var userSpoke = false
    private var duplicate = false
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
    /** The island shows the conversation ([IslandVoice]); this screen stays empty and only listens. */
    private var inIsland by mutableStateOf(false)
    private val feedback by lazy { VoiceFeedback(this) }

    private val requestMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startListening()
        } else {
            Toast.makeText(this, getString(R.string.voice_needs_mic), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        // In front now: the wake-word service gets its mic back if Android had muted it.
        com.shortcutalter.app.wake.WakeWordService.ensureRunning(this, fromForeground = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // One listening screen at a time: a second launch (a late start plus the tapped
        // notification) would stack another screen on top of it.
        duplicate = openCount > 0
        // The wake-word listener hands the mic over while the assistant is open.
        openCount++
        if (duplicate) {
            finish()
            return
        }
        getSystemService(android.app.NotificationManager::class.java)?.cancel(com.shortcutalter.app.wake.WakeWordService.HEARD_ID)
        com.shortcutalter.app.wake.WakeWordService.pause()
        // Google's (the system's) recogniser, or the downloaded offline model.
        if (!com.shortcutalter.app.speech.SpeechEngines.canListen(this)) {
            Toast.makeText(this, getString(R.string.voice_no_recognizer), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        // Opened as the phone's assistant (holding power/home), from the Quick Settings tile
        // or from the lock-screen icons: show over the lock screen like Siri does. Anything
        // that must not run while locked is still queued for unlock by QuickRunExecutor.
        val source = intent?.getStringExtra(EXTRA_SOURCE)
        fromWake = source == com.shortcutalter.app.wake.WakeWordService.SOURCE
        com.shortcutalter.app.wake.WakeLog.init(this)
        if (fromWake) {
            com.shortcutalter.app.wake.WakeWordService.screenShownAt = android.os.SystemClock.elapsedRealtime()
            val waited = com.shortcutalter.app.wake.WakeWordService.screenShownAt - com.shortcutalter.app.wake.WakeWordService.heardAt
            com.shortcutalter.app.wake.WakeLog.add("assistant screen up ${waited}ms after the wake")
        }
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
        showInIsland(assistantName)
        setContent {
            ShortcutAlterTheme(mode = themeMode, backdrop = false) {
                if (inIsland) {
                    // A tap anywhere outside the island closes the assistant.
                    Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { finish() })
                } else ListeningOverlay(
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
                    replyButtons = replyButtons().map { (label, answer) -> stringResource(label) to answer },
                    onReply = ::reply,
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

    /** Hands the picture to Wamid Island for as long as this screen is in front, when the
     * island can show it. Decided before the first frame, so the full screen never flashes. */
    private fun showInIsland(assistantName: String) {
        if (getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true) return
        fun send(): Boolean = IslandController.showVoice(islandVoice(assistantName)) { finish() }
        inIsland = send()
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                try {
                    // Refused once (island off or hidden) means our own screen until the end.
                    snapshotFlow { islandVoice(assistantName) }.takeWhile { inIsland }.collect { inIsland = send() }
                } finally {
                    IslandController.endVoice()
                }
            }
        }
    }

    private fun islandVoice(assistantName: String): IslandVoice {
        val heard = listOf(heardText, unstableText).filter { it.isNotBlank() }.joinToString(" ")
        val meaning = understood?.takeIf { choices.isEmpty() }
        return IslandVoice(
            name = assistantName,
            text = heard.ifBlank { if (isListening) getString(R.string.voice_listening_named, assistantName) else getString(R.string.voice_preparing) },
            heard = heard.isNotBlank(),
            listening = isListening,
            meaning = meaning?.let { m -> listOf(m.title, m.detail).filter { it.isNotBlank() }.joinToString(" · ") }.orEmpty(),
            sure = understoodFinal,
            hint = when {
                choices.isNotEmpty() -> getString(R.string.voice_did_you_mean)
                replyMode == ReplyMode.CONFIRM -> getString(R.string.convo_hint_confirm)
                replyMode == ReplyMode.FOLLOW_UP -> getString(R.string.convo_hint_follow)
                else -> ""
            },
            choices = choices.map { c -> IslandVoice.Button(listOf(c.title, c.detail).filter { it.isNotBlank() }.joinToString(" · ")) { choicePicked?.complete(c) } },
            replies = replyButtons().map { (label, answer) -> IslandVoice.Button(getString(label)) { reply(answer) } },
        )
    }

    /** The buttons for the current question: label and the answer it stands for. */
    private fun replyButtons(): List<Pair<Int, String?>> = when (replyMode) {
        ReplyMode.CONFIRM -> listOf(R.string.convo_do_it to "اي", R.string.common_cancel to "لا")
        ReplyMode.FOLLOW_UP -> listOfNotNull((R.string.convo_undo to "الغي").takeIf { canUndo }, R.string.convo_done to null)
        null -> emptyList()
    }

    private fun reply(answer: String?) {
        replyAnswer?.complete(answer)
        session?.stop()
    }

    /** Starts a listening session on the system (Google) speech recognizer. */
    private fun startListening() = lifecycleScope.launch {
        // The "ريان" listener must have let go of the mic before Google's recogniser starts.
        com.shortcutalter.app.wake.WakeWordService.pauseAndWait()
        // "أوامري بصوتي": the user's recorded commands are tried first, by sound, offline.
        if (!triedMine && com.shortcutalter.app.wake.PersonalCommands.active(this@VoiceRunActivity)) {
            triedMine = true
            if (tryMyCommands()) return@launch
        }
        val newSession = newSpeechSession()
        session = newSession
        // The user's idea: while Google listens, Wamid keeps the sound too (when this phone
        // allows two listeners), so a command Google understood can later run by voice alone.
        if (heardPcm == null && newSession !is com.shortcutalter.app.speech.TinyAsrSession && com.shortcutalter.app.wake.PersonalCommands.mayRecordAlongside(this@VoiceRunActivity)) {
            sideStop = false
            sideRecording = lifecycleScope.async { com.shortcutalter.app.wake.PersonalCommands.recordUntil { sideStop } }
            delay(SIDE_HEAD_START_MS)
        }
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
                if (alternatives.any { it.isNotBlank() }) userSpoke = true
                com.shortcutalter.app.wake.WakeLog.add("recognised ${alternatives.size} guesses")
                unstableText = ""
                lifecycleScope.launch {
                    endSideRecording(googleHeard = alternatives.any { it.isNotBlank() })
                    resolveAndFinish(alternatives, confidences)
                }
            }

            override fun onLevelChanged(level: Float) {
                this@VoiceRunActivity.level = level
                IslandVoice.level = level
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
                com.shortcutalter.app.wake.WakeLog.add("recognition error: $kind ${detail.orEmpty()}")
                lifecycleScope.launch { endSideRecording(googleHeard = kind != SpeechErrorKind.NO_MATCH) }
                finishWithFeedback(errorMessage(kind, locale) + code, locale)
            }
        })
        isListening = true
        signature(HapticFeedbackConstants.CONFIRM)
    }

    private var haptics = true
    private var triedMine = false
    /** This request's own sound, for learning it as a recorded command once it ran well. */
    private var heardPcm: ShortArray? = null
    private var sideRecording: kotlinx.coroutines.Deferred<ShortArray?>? = null
    @Volatile private var sideStop = false
    /** The first request ran and wasn't undone or corrected: its text and sound can be learned. */
    private var learnPhrase: String? = null
    /** What [learnPhrase] did (intent and its details): Google may write the same request differently each time. */
    private var learnMeaning: String = ""

    /** Ends the side recording and keeps its sound (or records why there was none). */
    private suspend fun endSideRecording(googleHeard: Boolean) {
        val side = sideRecording ?: return
        sideRecording = null
        sideStop = true
        val pcm = side.await() ?: return
        val mine = com.shortcutalter.app.wake.PersonalCommands
        when {
            mine.isSilent(pcm) -> mine.setAlongside(this, "silent")
            !googleHeard && mine.trimPadded(pcm) != null -> mine.setAlongside(this, "breaks")
            else -> {
                if (mine.alongside(this) == "unknown") mine.setAlongside(this, "works")
                if (heardPcm == null) heardPcm = pcm
            }
        }
    }

    /** After the conversation: learn the request's sound under the text that ran. */
    private suspend fun learnIfGood() {
        val phrase = learnPhrase ?: return
        val pcm = heardPcm?.let { com.shortcutalter.app.wake.PersonalCommands.trimPadded(it) }
        if (pcm == null) {
            com.shortcutalter.app.wake.WakeLog.add("my commands: \"$phrase\" ran, but no recording of it (side recording ${com.shortcutalter.app.wake.PersonalCommands.alongside(this)})")
            return
        }
        if (!com.shortcutalter.app.wake.PersonalCommands.learn(this)) return
        val frames = com.shortcutalter.app.wake.PersonalCommands.embed(this, pcm) ?: return
        withContext(Dispatchers.Default) { com.shortcutalter.app.wake.PersonalCommands.offerTake(this@VoiceRunActivity, phrase, frames, learnMeaning) }
    }

    /**
     * Listens once for a recorded command. True when one matched (and is now running) or
     * nothing was said (the screen closes); false hands over to Google, after asking the
     * user to say it again (the recording can't be passed on to Google's recogniser).
     */
    private suspend fun tryMyCommands(): Boolean {
        isListening = true
        signature(HapticFeedbackConstants.CONFIRM)
        val pcm = com.shortcutalter.app.wake.PersonalCommands.record(onLevel = { level = it; IslandVoice.level = it })
        isListening = false
        if (pcm == null) {
            com.shortcutalter.app.wake.WakeLog.add("my commands: nothing heard")
            finishWithFeedback(errorMessage(SpeechErrorKind.NO_MATCH, Locale.getDefault()))
            return true
        }
        userSpoke = true
        val frames = com.shortcutalter.app.wake.PersonalCommands.embed(this, pcm)
        val closest = frames?.let { f -> withContext(Dispatchers.Default) { com.shortcutalter.app.wake.PersonalCommands.load(this@VoiceRunActivity).closest(f) } }
        val us = Locale.US
        com.shortcutalter.app.wake.WakeLog.add(
            "my commands: ${closest?.phrase ?: "-"} d=${closest?.distance?.let { "%.3f".format(us, it) }} next=${closest?.nextDistance?.let { "%.3f".format(us, it) }} median=${closest?.othersMedian?.let { "%.3f".format(us, it) }}",
        )
        if (closest != null && com.shortcutalter.core.wake.CommandTemplates.accepts(closest)) {
            resultHandled = true
            heardText = closest.phrase
            resolveAndFinish(listOf(closest.phrase), emptyList())
            return true
        }
        heardPcm = pcm
        heardText = getString(R.string.mycmd_say_again)
        feedback.speakAndAwait(getString(R.string.mycmd_say_again), Locale.getDefault(), timeoutMs = 2500)
        heardText = ""
        return false
    }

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
        runCatching { learnIfGood() }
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
        // The sentence the user corrected ("لا قصدي ..."): it gets pinned to what they meant.
        var correctedFrom: String? = null
        fun log(heard: String, others: List<String>, decision: String, result: String) = LOG.add(this, heard, others, decision, result)
        repeat(MAX_TURNS) {
            val ctx = interpreter.prepare()
            // Several requests in one sentence run one after the other.
            val parts = runCatching {
                withContext(Dispatchers.Default) { Brain.split(Utterance(text, alternatives), ctx.withLast(com.shortcutalter.app.brain.ConversationMemory.last())) }
            }.getOrNull()
            if (parts != null && parts.none { Conversation.needsConfirmation(it.second) }) {
                val said = mutableListOf<String>()
                for ((partText, p) in parts) {
                    understood = interpreter.describe(p)
                    understoodFinal = true
                    val outcome = Actuator.runProposal(this, partText, p)
                    log(partText, emptyList(), LOG.label(p), "part of: $text -> ${outcome.javaClass.simpleName}")
                    said += when (outcome) {
                        is QuickRunOutcome.Answered -> outcome.text
                        QuickRunOutcome.NoMatch -> getString(R.string.voice_understood_failed, interpreter.describe(p).title)
                        else -> interpreter.describe(p).title
                    }
                }
                return say(getString(R.string.voice_did_all, said.joinToString("، ")), locale)
            }
            val trace = runCatching {
                Brain.think(this@VoiceRunActivity, Utterance(text, alternatives), ctx)
            }.getOrNull()
            val proposal: Proposal = when (val d = trace?.decision) {
                is Decision.Run -> d.proposal
                is Decision.Ask -> askWhichOne(text, locale, d.options.map(interpreter::describe)) ?: run {
                    log(text, alternatives, LOG.label(d), "asked, nothing picked")
                    say(VoiceMessages.noMatch(locale, text), locale)
                    return
                }
                is Decision.Blocked -> return say(d.message, locale)
                else -> {
                    // Not a command: a question for ريان's AI, when the user set a key.
                    val answer = (Actuator.run(this@VoiceRunActivity, text, Decision.Nothing) as? QuickRunOutcome.Answered)?.text
                    if (answer != null) {
                        log(text, alternatives, "ai answer", "answered")
                        return say(answer, locale)
                    }
                    log(text, alternatives, "nothing", "not understood")
                    return say(VoiceMessages.noMatch(locale, text), locale)
                }
            }
            correctedFrom?.let { wrong ->
                // Learn from the correction: next time these words mean this.
                (proposal.target as? com.shortcutalter.app.brain.Target.Intent)?.let { com.shortcutalter.app.nlu.VoiceHabits(this).record(wrong, it.id, pin = true) }
                log(wrong, emptyList(), "corrected", "user meant ${LOG.label(proposal)}")
                correctedFrom = null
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
            log(text, alternatives, LOG.label(proposal), outcome.javaClass.simpleName)
            // The talk screen is answering now; two voices at once would be a mess.
            if ((proposal.target as? com.shortcutalter.app.brain.Target.Design)?.let { it.kind != com.shortcutalter.app.brain.DesignKind.WIDGET } == true) return
            if (text == firstText && proposal.target !is com.shortcutalter.app.brain.Target.Design && outcome != QuickRunOutcome.NoMatch && outcome !is QuickRunOutcome.Blocked) learnPhrase = text.also { learnMeaning = LOG.label(proposal) }
            say(if (outcome == QuickRunOutcome.NoMatch) getString(R.string.voice_understood_failed, understood!!.title) else messageFor(outcome, locale, text), locale)
            if (outcome == QuickRunOutcome.NoMatch || outcome is QuickRunOutcome.Blocked || !ConversationSettings.followUp(this)) return
            // Never listen unseen: if the command opened another app, the conversation ends.
            delay(FOREGROUND_SETTLE_MS)
            if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return

            val undo = Conversation.undoOf(proposal)
            canUndo = undo != null
            when (val r = listenForReply(ReplyMode.FOLLOW_UP)) {
                Conversation.Reply.Cancel -> {
                    learnPhrase = null
                    log(text, alternatives, LOG.label(proposal), "user cancelled it right after")
                    if (undo == null) return say(getString(R.string.convo_cant_undo), locale)
                    Actuator.runProposal(this, text, undo)
                    return say(getString(R.string.convo_undone), locale)
                }
                is Conversation.Reply.Replace -> {
                    learnPhrase = null
                    if (undo != null) Actuator.runProposal(this, text, undo)
                    correctedFrom = text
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
        is QuickRunOutcome.Answered -> outcome.text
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
                    IslandVoice.level = level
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
        // No connection (or offline preferred) and the offline Arabic model is downloaded: that one.
        if (com.shortcutalter.app.speech.SpeechEngines.usesTinyAsr(this)) {
            return com.shortcutalter.app.speech.TinyAsrSession(this, biasing = interpreter.vocabulary())
        }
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

    override fun onStop() {
        super.onStop()
        // Out of sight (home pressed, screen off, another app): the screen may stay alive in the
        // background for a long time, and the listener must not wait for it to be destroyed.
        if (openCount <= 1) com.shortcutalter.app.wake.WakeWordService.resume()
    }

    override fun onDestroy() {
        if (!duplicate) IslandController.endVoice()
        if (fromWake && !duplicate) com.shortcutalter.app.wake.WakeWordService.learnFromWake(this, userSpoke)
        openCount = (openCount - 1).coerceAtLeast(0)
        if (openCount == 0) com.shortcutalter.app.wake.WakeWordService.resume()
        session?.release()
        feedback.release()
        super.onDestroy()
    }

    companion object {
        private const val RAW_TEXT_HOLD_MS = 650L
        /** The side recording opens just before Google's, so Google is the newest listener. */
        private const val SIDE_HEAD_START_MS = 150L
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
            run { // the orb is the assistant's face: always shown
                SignatureOrb(level = level, active = isListening, colors = colors, modifier = Modifier.size(170.dp))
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
internal fun SignatureOrb(level: Float, active: Boolean, colors: List<Color>, modifier: Modifier = Modifier) {
    // Wamid's orb, macOS-inspired: an Aqua-style glass bead (soft shadow, glossy crescent,
    // hairline rim) holding a slowly turning aurora in Big Sur colours. The voice makes the
    // aurora glow brighter and sends soft ripples out of the bead, like a voice in water.
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (active) 6000 else 14000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbSpin",
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbDrift",
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "orbRipple",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
        label = "orbBreathe",
    )
    val voice by animateFloatAsState(
        targetValue = if (active) level else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "orbVoice",
    )
    Canvas(modifier) { drawWamidOrb(voice, active, spin, drift, ripple, breathe) }
}

/** Draws the orb for one moment of its animation (pure drawing, so it can be rendered in tests). */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWamidOrb(
    voice: Float,
    active: Boolean,
    spin: Float,
    drift: Float,
    ripple: Float,
    breathe: Float,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension / 2f * 0.62f * breathe * (1f + 0.08f * voice)

    // Ripples while speaking: thin rings leaving the bead and fading out.
    if (active) {
        for (k in 0 until 3) {
            val t = (ripple + k / 3f) % 1f
            val rr = r * (1.02f + 0.55f * t)
            drawCircle(
                color = MAC_AURORA[k % MAC_AURORA.size].copy(alpha = (1f - t) * (0.12f + 0.45f * voice)),
                radius = rr,
                center = center,
                style = Stroke(width = r * 0.025f * (1f + voice)),
            )
        }
    }

    // Soft contact shadow under the bead: a round glow pressed flat, so it has no hard edge.
    val floor = Offset(center.x, center.y + r * 1.02f)
    scale(1f, 0.23f, floor) {
        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent), floor, r * 0.95f), r * 0.95f, floor)
    }

    // The aurora: a turning conic sweep, softened towards the rim.
    rotate(spin, center) {
        drawCircle(brush = Brush.sweepGradient(MAC_AURORA + MAC_AURORA.first(), center), radius = r, center = center)
    }
    // A second sweep turning the other way, half see-through: the colours flow, no pinwheel.
    rotate(-spin * 1.6f + 140f, center) {
        drawCircle(
            brush = Brush.sweepGradient(MAC_AURORA.reversed().map { it.copy(alpha = 0.55f) } + MAC_AURORA.last().copy(alpha = 0.55f), center),
            radius = r,
            center = center,
        )
    }
    // Soft mist in the middle hides where the sweeps meet.
    drawCircle(
        brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.12f), Color.Transparent), center, r * 0.62f),
        radius = r * 0.62f,
        center = center,
    )
    // Two drifting light pools give it depth, brighter with the voice.
    for (i in 0 until 2) {
        val a = drift * (if (i == 0) 1f else -1.3f) + i * 2.4f
        val p = Offset(center.x + cos(a) * r * 0.32f, center.y + sin(a) * r * 0.28f)
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.18f + 0.35f * voice), Color.Transparent), p, r * 0.75f),
            radius = r * 0.75f,
            center = p,
            blendMode = BlendMode.Screen,
        )
    }
    // Frosted depth: darker towards the edge, like light through a glass bead.
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color.Transparent, 0.62f to Color.Transparent, 1f to Color(0xFF0A0A1A).copy(alpha = 0.55f),
            center = center, radius = r,
        ),
        radius = r,
        center = center,
    )
    // Aqua gloss: a bright crescent on the top half.
    drawOval(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.0f)),
            startY = center.y - r * 0.9f, endY = center.y - r * 0.12f,
        ),
        topLeft = Offset(center.x - r * 0.6f, center.y - r * 0.9f),
        size = androidx.compose.ui.geometry.Size(r * 1.2f, r * 0.72f),
    )
    // A small warm glint at the bottom, where light leaves the glass.
    drawCircle(
        brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), Offset(center.x, center.y + r * 0.7f), r * 0.32f),
        radius = r * 0.32f,
        center = Offset(center.x, center.y + r * 0.7f),
    )
    // Hairline rim.
    drawCircle(Color.White.copy(alpha = 0.35f), r, center, style = Stroke(width = r * 0.018f))
}

/** Big Sur aurora: violet, pink, amber, cyan, blue. */
internal val MAC_AURORA = listOf(
    Color(0xFF7B61FF), Color(0xFFFF5FA2), Color(0xFFFFA94D), Color(0xFF3EC6FF), Color(0xFF4F7BFF),
)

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

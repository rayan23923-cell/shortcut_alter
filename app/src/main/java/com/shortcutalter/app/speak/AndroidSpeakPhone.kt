package com.shortcutalter.app.speak

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.SpeechRecognizer
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ai.AiRouter
import com.shortcutalter.app.automation.AutomationStore
import com.shortcutalter.app.automation.AutomationText
import com.shortcutalter.app.brain.Actuator
import com.shortcutalter.app.brain.Brain
import com.shortcutalter.app.brain.CommandLog
import com.shortcutalter.app.brain.Conversation
import com.shortcutalter.app.brain.ConversationMemory
import com.shortcutalter.app.brain.ConversationSettings
import com.shortcutalter.app.brain.Decision
import com.shortcutalter.app.brain.Proposal
import com.shortcutalter.app.brain.Source
import com.shortcutalter.app.brain.Target
import com.shortcutalter.app.brain.Utterance
import com.shortcutalter.app.gemini.GeminiActivity
import com.shortcutalter.app.gemini.GeminiDesign
import com.shortcutalter.app.gemini.LocalDesign
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.nlu.VoiceInterpreter
import com.shortcutalter.app.speech.SpeechErrorKind
import com.shortcutalter.app.speech.SpeechSessionListener
import com.shortcutalter.app.speech.SystemSpeechSession
import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.trigger.QuickRunOutcome
import com.shortcutalter.app.ui.automation.InstalledApps
import com.shortcutalter.app.wake.WakeWordService
import com.shortcutalter.app.widget.VoiceFeedback
import com.shortcutalter.app.widget.VoiceMessages
import com.shortcutalter.app.widget.VoiceRunActivity
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.automation.RuleVoiceParser
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.voice.ArabicFold
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * [SpeakPhone] on a real phone. Speech is Google's recogniser only (the owner tried every
 * on-device one and found them not good enough). [screen] is the activity on show, needed to
 * open other apps and ask for the unlock; [onRun] runs a shortcut with its prompts on screen.
 */
class AndroidSpeakPhone(private val app: ShortcutAlterApp) : SpeakPhone {
    var screen: Context? = null
    var onRun: (Shortcut) -> Unit = {}

    private val container get() = app.container
    private val context get() = screen ?: app
    private var session: SystemSpeechSession? = null
    private var hearing: CompletableDeferred<Heard>? = null
    private val main = Handler(Looper.getMainLooper())
    private val matcher by lazy { runCatching { IraqiIntentMatcher.load(app) }.getOrNull() }

    override fun text(id: Int, vararg args: Any): String = context.getString(id, *args)
    override fun shortcuts(): List<Shortcut> = container.repository.shortcuts.value
    override fun title(p: Proposal) = VoiceInterpreter.Session(context).describe(p).let { it.title to it.detail }
    override fun describe(trigger: AutoTrigger) = AutomationText.trigger(context, trigger)
    override fun describe(action: AutoAction) = AutomationText.action(context, action)
    override fun describe(step: ActionStep): String {
        StepWords.of(context, step)?.let { return it }
        val title = container.actionRegistry.definition(step.type)?.localizedTitle(context) ?: step.type
        // "{{input}}" means the step before; it tells the user nothing.
        val values = step.params.values.filter { it.isNotBlank() && !it.startsWith("{{") }.joinToString("، ")
        return if (values.isEmpty()) title else "$title: $values"
    }

    override suspend fun listen(onWords: (String) -> Unit, onLevel: (Float) -> Unit): Heard {
        if (!SpeechRecognizer.isRecognitionAvailable(app)) return Heard(emptyList(), problem = text(R.string.voice_no_recognizer))
        val done = CompletableDeferred<Heard>()
        hearing = done
        // The "ريان" listener must have let go of the mic before Google's recogniser starts.
        WakeWordService.pauseAndWait()
        val s = SystemSpeechSession(context, biasing = shortcuts().map { it.name })
        session = s
        try {
            s.start(object : SpeechSessionListener {
                override fun onPartialText(text: String) = onWords(text)
                override fun onFinalText(text: String) { done.complete(Heard(listOf(text))) }
                override fun onFinalResults(alternatives: List<String>, confidences: List<Float>) { done.complete(Heard(alternatives, confidences)) }
                override fun onLevelChanged(level: Float) = onLevel(level)
                override fun onError(kind: SpeechErrorKind, detail: String?) {
                    done.complete(Heard(emptyList(), problem = problem(kind, detail)))
                }
            })
            return done.await()
        } finally {
            s.release()
            session = null
            if (VoiceRunActivity.openCount == 0) WakeWordService.resume()
        }
    }

    private fun problem(kind: SpeechErrorKind, detail: String?): String {
        val l = Locale.getDefault()
        return when (kind) {
            SpeechErrorKind.NO_MATCH -> VoiceMessages.didNotCatch(l)
            SpeechErrorKind.NETWORK -> VoiceMessages.networkError(l)
            SpeechErrorKind.AUDIO -> VoiceMessages.microphoneError(l)
            SpeechErrorKind.PERMISSION -> VoiceMessages.needsMicPermission(l)
            SpeechErrorKind.OTHER -> VoiceMessages.recognitionError(l)
        } + if (kind == SpeechErrorKind.OTHER && detail != null) " ($detail)" else ""
    }

    override fun finishListening() {
        val s = session ?: return
        val waiting = hearing
        s.stop()
        // Some recognisers never answer after being told to stop.
        main.postDelayed({ waiting?.complete(Heard(emptyList(), problem = problem(SpeechErrorKind.NO_MATCH, null))) }, STOP_WAIT_MS)
    }

    override suspend fun best(heard: Heard): String = withContext(Dispatchers.Default) {
        VoiceInterpreter.Session(context).apply { prepare() }.pickBest(heard.guesses, heard.confidences)
    }

    override suspend fun say(text: String) {
        val voice = VoiceFeedback(app)
        try {
            voice.speakAndAwait(text, VoiceMessages.detectLanguage(text), timeoutMs = 12_000)
        } finally {
            voice.release()
        }
    }

    override fun log(heard: String, others: List<String>, decision: String, result: String) =
        CommandLog.add(app, heard, others, decision, "talk screen: $result")

    // ---------------------------------------------------------------- designing

    override suspend fun steps(body: String): List<ActionStep>? = withContext(Dispatchers.Default) {
        LocalDesign.steps(body, matcher) { container.actionRegistry.definition(it) != null }
    }

    override suspend fun simpleAction(body: String): AutoAction? = withContext(Dispatchers.Default) {
        val steps = steps(body)
        RuleActions.simple(body, steps, RuleVoiceParser(InstalledApps.resolver(InstalledApps.load(app))))
    }

    override suspend fun design(request: String) = gemini(request)
    override suspend fun change(shortcut: Shortcut, change: String) = gemini(GeminiDesign.changeRequest(shortcut, change))

    private suspend fun gemini(request: String): Made {
        val settings = container.aiSettingsStore
        if (settings.geminiApiKey.isBlank()) return Made.NoKey
        val lesson = GeminiDesign.lesson(container.actionRegistry.catalog, shortcuts().map { it.name })
        val reply = withContext(Dispatchers.IO) {
            runCatching { AiRouter.sendMessageVia(AiProvider.GEMINI, settings, lesson, request, maxTokens = 8192) }
        }.getOrElse { e ->
            val offline = (e as? AiRouter.AiRouterException)?.offline == true
            return Made.Failed(if (offline) text(R.string.speak_offline) else text(R.string.speak_gemini_failed, e.message.orEmpty()))
        }
        val result = GeminiDesign.parse(reply, container.actionRegistry::definition)
        val shortcut = result.shortcuts.firstOrNull()
            // Nothing usable: Gemini usually says why in words ("ما أكدر ...").
            ?: return Made.Failed(GeminiDesign.comment(reply).ifBlank { text(R.string.gemini_unusable) })
        return Made.Design(shortcut, GeminiDesign.comment(reply), result.skipped)
    }

    // ---------------------------------------------------------------- commands

    override suspend fun command(text: String, others: List<String>): Command {
        val ctx = Brain.contextFor(context)
        val said = Utterance(text, others)
        withContext(Dispatchers.Default) { Brain.split(said, ctx.withLast(ConversationMemory.last())) }?.let { return Command.Run(it) }
        return when (val d = Brain.think(context, said, ctx).decision) {
            is Decision.Run -> Command.Run(listOf(text to d.proposal))
            is Decision.Ask -> Command.Ask(d.options)
            is Decision.Blocked -> Command.Say(d.message)
            // Not a command: a question for the user's own AI key, if there is one.
            Decision.Nothing -> (Actuator.run(context, text, d) as? QuickRunOutcome.Answered)?.let { Command.Say(it.text) } ?: Command.Unknown
        }
    }

    override fun needsConfirmation(p: Proposal) = ConversationSettings.confirmSensitive(app) && Conversation.needsConfirmation(p)

    override suspend fun run(text: String, p: Proposal): String? {
        // A saved shortcut runs on this screen, so it can ask and show its result here.
        (p.target as? Target.Shortcut)?.let { t ->
            val shortcut = container.repository.get(t.id) ?: return null
            log(text, emptyList(), "shortcut", "started")
            onRun(shortcut)
            return text(R.string.speak_running, shortcut.name)
        }
        val outcome = Actuator.runProposal(context, text, p)
        log(text, emptyList(), CommandLog.label(p), outcome.javaClass.simpleName)
        return when (outcome) {
            is QuickRunOutcome.Answered -> outcome.text
            is QuickRunOutcome.Blocked -> outcome.message
            QuickRunOutcome.NoMatch -> null
            else -> text(R.string.voice_did_all, title(p).let { (t, d) -> "$t $d".trim() })
        }
    }

    override fun tryOut(shortcut: Shortcut) = onRun(shortcut)
    override fun designWidget(request: String) = context.startActivity(GeminiActivity.designIntent(context, request))

    override suspend fun save(shortcut: Shortcut) = container.repository.save(shortcut)
    override suspend fun delete(shortcut: Shortcut) = container.repository.delete(shortcut.id)
    override fun addRule(rule: AutomationRule) = AutomationStore.get(app).add(rule)

    private companion object {
        const val STOP_WAIT_MS = 4000L
    }
}

/** Chooses between a built-in automation action and a shortcut for the "do" half of a rule. */
object RuleActions {
    private val JOINED = listOf("خلي", "ذكرني", "نبهني")

    /**
     * [body] as one built-in action, or null when it is more than that. The rule parser looks
     * for single words, so alone it would quietly drop the rest of a longer sentence.
     */
    fun simple(body: String, steps: List<ActionStep>?, parser: RuleVoiceParser): AutoAction? {
        val action = parser.parse(body).action ?: return null
        if (action is AutoAction.Remind) return action
        val words = ArabicFold.tokens(body)
        val joined = words.drop(1).any { w ->
            val verb = w.removePrefix("و")
            w.startsWith("و") && verb.length >= 3 && !isVerb(w) && (isVerb(verb) || isVerb(verb.removePrefix("ي")) || JOINED.any(verb::startsWith)) || w == "و"
        }
        if (joined || (steps?.size ?: 0) > 1) return null
        return when (action) {
            // "شغل اغنية فلان بيوتيوب" is more than "play".
            AutoAction.ResumeMusic, AutoAction.PauseMusic -> action.takeIf { words.count { !ArabicFold.isSoft(it) } <= 2 }
            is AutoAction.OpenApp -> action.takeIf { steps == null || steps.single().type.startsWith("app") }
            else -> action
        }
    }

    private fun isVerb(word: String) = ArabicFold.concept(ArabicFold.stem(word)) in setOf("ON", "OFF", "UP", "DOWN", "SEND", "CALL", "MAKE", "SHOW", "TELL")
}

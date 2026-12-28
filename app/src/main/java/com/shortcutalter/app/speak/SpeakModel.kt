package com.shortcutalter.app.speak

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.R
import com.shortcutalter.app.brain.Conversation
import com.shortcutalter.app.brain.Proposal
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.automation.RuleRequest
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.voice.DesignRequest
import com.shortcutalter.core.voice.DraftChange
import com.shortcutalter.core.voice.SavedShortcutRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import java.util.UUID

/** What was heard: the recogniser's guesses, best first, or why there are none. */
data class Heard(val guesses: List<String>, val confidences: List<Float> = emptyList(), val problem: String? = null)

/** What an ordinary command (not a design) turned out to be. */
sealed interface Command {
    data class Run(val parts: List<Pair<String, Proposal>>) : Command
    data class Ask(val options: List<Proposal>) : Command
    data class Say(val text: String) : Command
    data object Unknown : Command
}

/** What Gemini made of a request. */
sealed interface Made {
    data class Design(val shortcut: Shortcut, val comment: String, val leftOut: List<String>) : Made
    data object NoKey : Made
    data class Failed(val why: String) : Made
}

/** Everything [SpeakModel] needs from the phone, so the conversation itself runs in plain tests. */
interface SpeakPhone {
    fun text(@StringRes id: Int, vararg args: Any): String
    fun shortcuts(): List<Shortcut>
    fun title(p: Proposal): Pair<String, String>
    fun describe(step: ActionStep): String
    fun describe(trigger: AutoTrigger): String
    fun describe(action: AutoAction): String

    /** Opens the mic for one sentence. Cancelling closes it. */
    suspend fun listen(onWords: (String) -> Unit, onLevel: (Float) -> Unit): Heard

    /** The user is done talking: take what was heard so far. */
    fun finishListening()

    /** Which guess means something. */
    suspend fun best(heard: Heard): String
    suspend fun say(text: String)
    fun log(heard: String, others: List<String>, decision: String, result: String)

    /** The steps that do [body], only when all of it is understood on the phone. */
    suspend fun steps(body: String): List<ActionStep>?

    /** [body] as one of the built-in automation actions, when it is exactly one. */
    suspend fun simpleAction(body: String): AutoAction?
    suspend fun design(request: String): Made
    suspend fun change(shortcut: Shortcut, change: String): Made

    suspend fun command(text: String, others: List<String>): Command
    fun needsConfirmation(p: Proposal): Boolean

    /** Runs it; what to tell the user, or null when nothing ran. */
    suspend fun run(text: String, p: Proposal): String?
    fun tryOut(shortcut: Shortcut)
    fun designWidget(request: String)

    suspend fun save(shortcut: Shortcut)
    suspend fun delete(shortcut: Shortcut)
    fun addRule(rule: AutomationRule)
}

/**
 * A shortcut, an automation, or both, on the table and not saved yet. An automation does either
 * one built-in [action] or a whole [shortcut].
 */
data class Draft(
    val shortcut: Shortcut? = null,
    val trigger: AutoTrigger? = null,
    val action: AutoAction? = null,
    /** Already in the user's library: saving replaces it. */
    val saved: Boolean = false,
    val byGemini: Boolean = false,
    val note: String = "",
)

/** What the next sentence answers. */
sealed interface Question {
    /** "What should it do?", for a new shortcut or for [trigger]. */
    data class Do(val trigger: AutoTrigger?) : Question
    data class Delete(val shortcut: Shortcut) : Question
    data class Run(val text: String, val proposal: Proposal) : Question
}

enum class Mic { OFF, LISTENING, THINKING }

/**
 * The conversation of the talk screen ([SpeakScreen]): one sentence in, one answer out. A
 * sentence is a new shortcut, an automation, a change to a saved shortcut or to the draft on
 * screen, an answer to a question, or a plain command for the [com.shortcutalter.app.brain.Brain].
 * Nothing is saved or deleted before the user says so. After a spoken sentence that leaves a
 * draft or a question open, the mic opens once more by itself; silence ends it.
 */
class SpeakModel(internal val phone: SpeakPhone) : ViewModel() {
    var mic by mutableStateOf(Mic.OFF)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var heard by mutableStateOf("")
        private set
    var answer by mutableStateOf("")
        private set
    var draft by mutableStateOf<Draft?>(null)
        private set
    var question by mutableStateOf<Question?>(null)
        private set
    var choices by mutableStateOf<List<Proposal>>(emptyList())
        private set

    /** The request that only Gemini can do, while no key is set. */
    var needsGemini by mutableStateOf<String?>(null)
        private set

    /** The automation just saved, until its permissions have been asked for. */
    var savedRule by mutableStateOf<AutomationRule?>(null)
        private set

    private var job: Job? = null

    /** The sentence came by voice: answer out loud and listen for what follows. */
    private var aloud = false

    // ---------------------------------------------------------------- what the screen calls

    fun press() {
        when (mic) {
            Mic.LISTENING -> phone.finishListening()
            Mic.THINKING -> stop()
            Mic.OFF -> start(spoken = true) { talk() }
        }
    }

    fun write(text: String) {
        if (text.isBlank()) return
        start(spoken = false) { heard = text.trim(); handle(text.trim(), emptyList()) }
    }

    /** A design sentence from outside (the assistant, another app). Never runs a plain command. */
    fun hand(text: String) {
        if (com.shortcutalter.app.brain.designKind(text, names()) == null) return
        start(spoken = true) {
            heard = text.trim()
            if (handle(heard, emptyList())) talk(first = false)
        }
    }

    /** Whether the talk screen is in front. Out of sight the mic closes and never opens by itself. */
    var visible = true
        set(value) {
            field = value
            if (!value && mic == Mic.LISTENING) stop()
        }

    fun stop() {
        job?.cancel()
        mic = Mic.OFF
    }

    fun save() = start(spoken = false) { saveDraft() }
    fun tryOut() { draft?.shortcut?.let { stop(); phone.tryOut(it) } }
    fun discard() = start(spoken = false) { drop() }
    fun removeStep(index: Int) = start(spoken = false) { draft?.let { remove(it, index) } }
    fun confirm(yes: Boolean) = start(spoken = false) { if (yes) agree() else drop() }
    fun choose(p: Proposal) = start(spoken = false) { choices = emptyList(); run(heard, p) }
    fun permissionsAsked() { savedRule = null }

    override fun onCleared() = stop()

    // ---------------------------------------------------------------- the conversation

    private fun start(spoken: Boolean, block: suspend () -> Unit) {
        val before = job
        job = viewModelScope.launch {
            before?.cancelAndJoin()
            aloud = spoken
            mic = Mic.THINKING
            try {
                block()
            } finally {
                mic = Mic.OFF
                level = 0f
            }
        }
    }

    private suspend fun talk(first: Boolean = true) {
        var opening = first
        repeat(MAX_TURNS) {
            if (!visible) return
            if (opening) { heard = ""; answer = "" }
            mic = Mic.LISTENING
            val got = phone.listen({ heard = it }, { level = it })
            mic = Mic.THINKING
            level = 0f
            if (got.guesses.isEmpty()) {
                // Silence after a question is fine: what is on screen stays, with its buttons.
                if (opening) got.problem?.let { answer = it }
                return
            }
            opening = false
            val text = phone.best(got)
            heard = text
            if (!handle(text, got.guesses - text)) return
        }
    }

    /** Deals with one sentence. True when the user is expected to say something back. */
    private suspend fun handle(text: String, others: List<String>): Boolean {
        choices = emptyList()
        needsGemini = null
        question?.let { q ->
            question = null
            val fresh = isNewRequest(text)
            if (!fresh) when (q) {
                is Question.Do -> return if (Conversation.read(text) == Conversation.Reply.Cancel) drop() else build(text, q.trigger)
                is Question.Delete, is Question.Run -> when (Conversation.read(text)) {
                    Conversation.Reply.Confirm -> { question = q; return agree() }
                    Conversation.Reply.Cancel -> return drop()
                    else -> Unit
                }
            }
        }
        draft?.let { d -> if (!isNewRequest(text)) return change(d, text, others) }

        SavedShortcutRequest.parse(text, names())?.let { return aboutSaved(it, text) }
        automation(text)?.let { return it }
        DesignRequest.parse(text)?.let { r ->
            if (r.widget) {
                phone.log(text, others, "design:widget", "opened")
                phone.designWidget(DesignRequest.corrected(text))
                return false
            }
            if (r.body.isBlank()) return ask(Question.Do(null), R.string.speak_ask_do)
            return build(tail(text, r.body), null)
        }
        return command(text, others)
    }

    /** Clearly about something other than the draft or question on screen. */
    private fun isNewRequest(text: String): Boolean {
        if (SavedShortcutRequest.parse(text, names()) != null || DesignRequest.parse(text) != null) return true
        return when (val r = RuleRequest.read(text)) {
            is RuleRequest.Rule -> r.sure && r.halves.isNotEmpty() && RuleRequest.onlyWhen(text) == null
            else -> false
        }
    }

    private suspend fun aboutSaved(r: SavedShortcutRequest, text: String): Boolean {
        val shortcut = phone.shortcuts().firstOrNull { it.name == r.name }
        if (shortcut == null) {
            phone.log(text, emptyList(), "design:${r.kind.name.lowercase()}", "no such shortcut")
            return reply(if (r.said.isBlank()) phone.text(R.string.speak_which_shortcut) else phone.text(R.string.speak_no_such, r.said))
        }
        if (r.kind == SavedShortcutRequest.Kind.DELETE) return ask(Question.Delete(shortcut), R.string.speak_ask_delete, shortcut.name)
        val d = Draft(shortcut, saved = true)
        draft = d
        if (r.change.isBlank()) return ask(null, R.string.speak_ask_change, shortcut.name)
        return change(d, r.change, emptyList())
    }

    /** Null when [text] isn't an automation. */
    private suspend fun automation(text: String): Boolean? {
        val rule = when (val r = RuleRequest.read(text) ?: return null) {
            RuleRequest.UnknownWhen -> {
                phone.log(text, emptyList(), "design:automation", "unknown condition")
                return reply(phone.text(R.string.speak_unknown_when))
            }
            is RuleRequest.Rule -> r
        }
        for (half in rule.halves) {
            understood(half.action, half.trigger)?.let { return show(it, text) }
        }
        if (!rule.sure) return null
        val half = rule.halves.firstOrNull { it.trigger == rule.trigger } ?: rule.halves.firstOrNull()
            ?: return ask(Question.Do(rule.trigger), R.string.speak_ask_rule_do, phone.describe(rule.trigger))
        return build(half.action, half.trigger)
    }

    /** [body] done on the phone alone, or null. */
    private suspend fun understood(body: String, trigger: AutoTrigger?): Draft? {
        if (trigger != null) phone.simpleAction(body)?.let { return Draft(trigger = trigger, action = it) }
        val steps = phone.steps(body) ?: return null
        return Draft(newShortcut(body, steps), trigger)
    }

    /** A new shortcut that does [body]; with [trigger], one that starts by itself. */
    private suspend fun build(body: String, trigger: AutoTrigger?): Boolean {
        understood(body, trigger)?.let { return show(it, body) }
        answer = phone.text(R.string.speak_designing)
        return when (val made = phone.design(phone.text(R.string.speak_design_request, body))) {
            is Made.Design -> show(Draft(made.shortcut, trigger, byGemini = true, note = noteOf(made)), body)
            else -> failed(made, body)
        }
    }

    private suspend fun show(d: Draft, text: String): Boolean {
        draft = d
        phone.log(text, emptyList(), if (d.trigger != null) "design:automation" else "design:shortcut", if (d.byGemini) "gemini draft" else "draft")
        return reply(readBack(d), more = true)
    }

    private suspend fun change(d: Draft, text: String, others: List<String>): Boolean {
        val shortcut = d.shortcut
        when (val c = DraftChange.parse(text)) {
            DraftChange.Save -> return saveDraft()
            DraftChange.Try -> {
                if (shortcut == null) return reply(phone.text(R.string.speak_try_rule), more = true)
                phone.tryOut(shortcut)
                return false
            }
            is DraftChange.RemoveStep -> if (shortcut != null) return remove(d, if (c.index < 0) shortcut.actions.lastIndex else c.index)
            is DraftChange.Rename -> if (shortcut != null) return changed(d.copy(shortcut = shortcut.copy(name = c.name)))
            is DraftChange.Add -> if (shortcut != null) phone.steps(c.what)?.let { return changed(d.copy(shortcut = shortcut.copy(actions = shortcut.actions + it))) }
            is DraftChange.Other -> when (Conversation.read(text)) {
                Conversation.Reply.Confirm -> return saveDraft()
                Conversation.Reply.Cancel -> return drop()
                else -> Unit
            }
        }
        RuleRequest.onlyWhen(text)?.let { return changed(d.copy(trigger = it)) }
        if (RuleRequest.read(text) == RuleRequest.UnknownWhen) return reply(phone.text(R.string.speak_unknown_when), more = true)
        if (shortcut == null) {
            // A built-in action: the sentence replaces it, or adds nothing that could be read.
            val said = (Conversation.read(text) as? Conversation.Reply.Replace)?.text ?: text
            understood(said, d.trigger)?.let { return changed(it) }
            return reply(phone.text(R.string.speak_not_changed), more = true)
        }
        answer = phone.text(R.string.speak_designing)
        val made = phone.change(shortcut, text)
        if (made is Made.Design) {
            val new = made.shortcut
            return changed(
                d.copy(
                    shortcut = shortcut.copy(name = new.name, glyph = new.glyph, actions = new.actions, voicePhrases = new.voicePhrases.ifEmpty { shortcut.voicePhrases }),
                    byGemini = true, note = noteOf(made),
                ),
            )
        }
        // Without Gemini a sentence that is plainly something to do is added at the end.
        phone.steps(text.trim().removePrefix("خليه ").removePrefix("خليها "))?.let {
            return changed(d.copy(shortcut = shortcut.copy(actions = shortcut.actions + it)))
        }
        phone.log(text, others, "design:edit", "not changed")
        return failed(made, text)
    }

    private suspend fun remove(d: Draft, index: Int): Boolean {
        val s = d.shortcut ?: return false
        if (index !in s.actions.indices) return reply(phone.text(R.string.speak_no_such_step, s.actions.size), more = true)
        if (s.actions.size == 1) return reply(phone.text(R.string.speak_last_step), more = true)
        return changed(d.copy(shortcut = s.copy(actions = s.actions.filterIndexed { i, _ -> i != index })))
    }

    private suspend fun changed(d: Draft): Boolean {
        draft = d
        return reply(phone.text(R.string.speak_changed, readBack(d)), more = true)
    }

    private suspend fun saveDraft(): Boolean {
        val d = draft ?: return false
        val now = System.currentTimeMillis()
        val shortcut = d.shortcut?.copy(updatedAt = now)
        shortcut?.let { phone.save(it) }
        val rule = d.trigger?.let { t ->
            AutomationRule(UUID.randomUUID().toString(), t, d.action ?: AutoAction.RunShortcut(shortcut!!.id, shortcut.name))
        }
        rule?.let { phone.addRule(it) }
        draft = null
        savedRule = rule
        phone.log(heard, emptyList(), "design", "saved")
        return reply(if (rule != null) phone.text(R.string.speak_saved_rule, phone.describe(rule.trigger)) else phone.text(R.string.speak_saved, shortcut?.name.orEmpty()))
    }

    private suspend fun agree(): Boolean {
        val q = question
        question = null
        return when (q) {
            is Question.Delete -> { phone.delete(q.shortcut); reply(phone.text(R.string.speak_deleted, q.shortcut.name)) }
            is Question.Run -> run(q.text, q.proposal)
            else -> false
        }
    }

    private suspend fun drop(): Boolean {
        draft = null
        question = null
        choices = emptyList()
        needsGemini = null
        return reply(phone.text(R.string.convo_cancelled))
    }

    // ---------------------------------------------------------------- plain commands

    private suspend fun command(text: String, others: List<String>): Boolean = when (val c = phone.command(text, others)) {
        is Command.Say -> reply(c.text)
        Command.Unknown -> {
            phone.log(text, others, "nothing", "not understood")
            reply(phone.text(R.string.speak_not_understood))
        }
        is Command.Ask -> {
            choices = c.options
            reply(phone.text(R.string.voice_did_you_mean_spoken, phone.title(c.options.first()).first))
        }
        is Command.Run -> {
            val risky = c.parts.firstOrNull { phone.needsConfirmation(it.second) }
            when {
                risky != null && c.parts.size == 1 -> {
                    val (title, detail) = phone.title(risky.second)
                    ask(Question.Run(text, risky.second), R.string.convo_ask_confirm, "$title $detail".trim())
                }
                // A call or message inside a longer sentence: one at a time.
                risky != null -> reply(phone.text(R.string.speak_one_by_one))
                c.parts.size == 1 -> run(text, c.parts.single().second)
                else -> {
                    val done = c.parts.map { (part, p) -> phone.run(part, p) ?: phone.text(R.string.voice_understood_failed, phone.title(p).first) }
                    reply(done.joinToString("، "))
                }
            }
        }
    }

    private suspend fun run(text: String, p: Proposal): Boolean =
        reply(phone.run(text, p) ?: phone.text(R.string.voice_understood_failed, phone.title(p).first))

    // ---------------------------------------------------------------- answers

    private suspend fun ask(q: Question?, @StringRes id: Int, vararg args: Any): Boolean {
        question = q
        return reply(phone.text(id, *args), more = true)
    }

    private suspend fun reply(text: String, more: Boolean = false): Boolean {
        answer = text
        if (aloud && text.isNotBlank()) phone.say(text)
        return more && aloud
    }

    private suspend fun failed(made: Made, request: String): Boolean {
        if (made == Made.NoKey) needsGemini = request
        return reply(if (made is Made.Failed) made.why else phone.text(R.string.speak_needs_gemini))
    }

    /** The draft in one plain sentence, so a wrong word is caught before saving. */
    private fun readBack(d: Draft): String {
        val what = d.action?.let(phone::describe) ?: d.shortcut!!.actions.let { steps ->
            if (steps.size <= READ_STEPS) steps.joinToString("، ") { phone.describe(it) }
            else steps.take(READ_STEPS).joinToString("، ") { phone.describe(it) } + phone.text(R.string.speak_and_more, steps.size - READ_STEPS)
        }
        return if (d.trigger != null) phone.text(R.string.speak_read_rule, phone.describe(d.trigger), what) else phone.text(R.string.speak_read_shortcut, what)
    }

    private fun noteOf(made: Made.Design) = listOf(
        made.comment, if (made.leftOut.isEmpty()) "" else phone.text(R.string.gemini_left_out, made.leftOut.joinToString("، ")),
    ).filter { it.isNotBlank() }.joinToString("\n")

    private fun newShortcut(body: String, steps: List<ActionStep>): Shortcut {
        val now = System.currentTimeMillis()
        return Shortcut(id = UUID.randomUUID().toString(), name = body.trim().take(40), actions = steps, createdAt = now, updatedAt = now)
    }

    private fun names() = phone.shortcuts().map { it.name }

    /** [body] as the user wrote it: the parser's own copy has its spelling folded. */
    private fun tail(text: String, body: String): String {
        val words = text.trim().split(Regex("\\s+"))
        val count = body.split(' ').size
        return if (count < words.size) words.takeLast(count).joinToString(" ") else body
    }

    private companion object {
        const val MAX_TURNS = 12
        const val READ_STEPS = 4
    }
}

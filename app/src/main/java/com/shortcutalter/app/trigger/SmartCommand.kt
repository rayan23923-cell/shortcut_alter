package com.shortcutalter.app.trigger

import android.app.KeyguardManager
import android.content.Context
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.app.widget.QuickRunNotification
import com.shortcutalter.core.engine.MathEvaluator
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut

/**
 * A handful of commands answered directly, without needing a saved shortcut at all —
 * "اجمعلي 1+1" (compute an arithmetic expression) and "اتصل بأحمد"/"call Ahmed" (look up a
 * contact and place the call) — tried by [QuickRunReceiver] only *after* [QuickRunMatcher]
 * finds no saved shortcut, so a real shortcut whose name happens to look like one of these
 * always wins. Each one is built as a tiny, never-saved [Shortcut] run through the same
 * [com.shortcutalter.core.engine.ShortcutRunner] pipeline as everything else — permission
 * checks, error messages and the headless result notification (for the math case, via the
 * "Show Result" step) all come for free that way, instead of duplicating call/contact/math
 * logic here.
 */
object SmartCommand {
    private val CALL_PREFIXES = listOf("اتصل على", "اتصل ب", "كلم", "call ", "phone ")

    /** True if this was recognized and handled (successfully or not) — the caller should
     * stop, rather than falling through to "no shortcut matches". */
    suspend fun tryHandle(context: Context, query: String): Boolean {
        val callee = parseCallCommand(query)
        if (callee != null) {
            runEphemeral(
                context,
                listOf(
                    ActionStep("1", "communication.get_contact", mapOf("name" to callee)),
                    ActionStep("2", "communication.call", mapOf("number" to "{{input}}")),
                ),
            )
            return true
        }

        val expression = extractMathExpression(query) ?: return false
        runEphemeral(
            context,
            listOf(
                ActionStep("1", "math.calculate", mapOf("expression" to expression)),
                ActionStep("2", "interaction.show_result", mapOf("text" to "{{input}}")),
            ),
        )
        return true
    }

    /** "اتصل على أحمد", "اتصل بأحمد" (the "ب" attaches directly, no space, and may carry a
     * trailing tatweel from some keyboards/recognizers — stripped from the extracted name),
     * "كلم أحمد", "call Ahmed"/"phone Ahmed". Internal (not private) so it's unit-testable
     * without a Context, same idea as [QuickRunMatcher]. */
    internal fun parseCallCommand(query: String): String? {
        val trimmed = query.trim()
        for (prefix in CALL_PREFIXES) {
            if (trimmed.startsWith(prefix, ignoreCase = true)) {
                val name = trimmed.substring(prefix.length).replace("ـ", "").trim()
                if (name.isNotEmpty()) return name
            }
        }
        return null
    }

    /** Pulls out the longest run of digits/operators/parentheses in the query and tries to
     * evaluate it — works whichever verb (جمع/اضرب/اقسم/اطرح/add/multiply/…) surrounds it,
     * since by the time it's spoken the actual numbers and symbols are unambiguous. Requires
     * both a digit *and* an operator in the same run, so a bare number (or a code like
     * "12345678") is never mistaken for a computable expression. Internal for the same
     * testability reason as [parseCallCommand]. */
    internal fun extractMathExpression(query: String): String? {
        val candidates = Regex("[0-9+\\-*/x×÷^().,\\s]+").findAll(query).map { it.value.trim() }
        for (candidate in candidates) {
            if (candidate.isBlank()) continue
            if (candidate.none { it.isDigit() }) continue
            if (candidate.none { it in "+-*/x×÷^" }) continue
            val normalized = candidate.replace(',', '.').replace('×', '*').replace('x', '*').replace('X', '*').replace('÷', '/')
            if (runCatching { MathEvaluator.evaluate(normalized) }.isSuccess) return normalized
        }
        return null
    }

    private suspend fun runEphemeral(context: Context, actions: List<ActionStep>) {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            QuickRunNotification.post(context, "Unlock your phone first to run this")
            return
        }
        val shortcut = Shortcut(id = "smart-command", name = "Smart Command", actions = actions)
        val container = (context.applicationContext as ShortcutAlterApp).container
        container.runner.run(shortcut, HeadlessUserInteraction(context), Value.Empty)
    }
}

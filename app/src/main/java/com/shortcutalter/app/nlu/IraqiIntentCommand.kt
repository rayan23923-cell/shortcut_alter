package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.app.trigger.EmergencySettingsStore
import com.shortcutalter.app.trigger.runEphemeralShortcut
import com.shortcutalter.app.widget.QuickRunNotification

/**
 * Bridges [IraqiIntentMatcher]/[IraqiIntentActionMapper] into
 * [com.shortcutalter.app.trigger.QuickRunExecutor]'s resolution chain — same shape as
 * [com.shortcutalter.app.trigger.SmartCommand.tryHandle], tried right after it so a phrasing
 * [com.shortcutalter.app.trigger.SmartCommand]'s own narrower regexes already handle (its
 * feminine-ordinal alarm times, its call/math patterns) keeps working exactly as before —
 * this only gets a turn once that's already declined the query.
 */
object IraqiIntentCommand {
    /** True if this was recognized and handled (successfully or not) — the caller should
     * stop, rather than falling through to the AI fallback or "no match". */
    suspend fun tryHandle(context: Context, query: String): Boolean {
        val habits = VoiceHabits(context)
        val match = IraqiIntentMatcher.load(context).match(query, habits.priorFor(query), habits.rememberedIntent(query)) ?: return false
        val handled = run(context, match.intent.id, match.remainder)
        if (handled) habits.record(query, match.intent.id)
        return handled
    }

    /** Runs an intent the AI model chose, whose entity follows its fixed shapes (alarm
     * "HH:MM", timer seconds, percent, plain math); other entities go through the same
     * parsers as on-device matches. */
    suspend fun runFromAi(context: Context, intentId: String, entity: String): Boolean {
        fun step(type: String, vararg p: Pair<String, String>) = com.shortcutalter.core.model.ActionStep("1", type, p.toMap())
        val number = Regex("""\d+""").find(entity)?.value?.toIntOrNull()
        val steps = when (intentId) {
            "SET_ALARM" -> Regex("""(\d{1,2})[:.](\d{2})""").find(entity)?.let { m ->
                val h = m.groupValues[1].toInt()
                val min = m.groupValues[2].toInt()
                if (h in 0..23 && min in 0..59) listOf(step("device.set_alarm", "hour" to h.toString(), "minute" to min.toString())) else null
            }
            "SET_TIMER" -> number?.takeIf { it > 0 }?.let { listOf(step("device.set_timer", "seconds" to it.toString())) }
            "SET_VOLUME" -> number?.coerceIn(0, 100)?.let { listOf(step("device.set_volume", "percent" to it.toString())) }
            "SET_BRIGHTNESS" -> number?.coerceIn(0, 100)?.let { listOf(step("device.set_brightness", "percent" to it.toString())) }
            "CALCULATE_MATH" -> entity.takeIf { it.any(Char::isDigit) }?.let {
                listOf(
                    step("math.calculate", "expression" to it),
                    com.shortcutalter.core.model.ActionStep("2", "interaction.show_result", mapOf("text" to "{{input}}")),
                )
            }
            else -> null
        }
        val ok = if (steps != null) {
            runEphemeralShortcut(context, "Wamid", steps)
            true
        } else {
            val matcher = IraqiIntentMatcher.load(context)
            run(context, intentId, matcher.entityText(intentId, entity))
        }
        if (ok) VoiceHabits(context).record(entity, intentId)
        return ok
    }

    /** Whether [intentId] can be carried out with [remainder] as its entity — used to offer
     * only runnable choices in "did you mean ...?". */
    fun canRun(intentId: String, remainder: String): Boolean =
        intentId == "EMERGENCY_SOS" || intentId.startsWith("WAMID_") || SystemIntentCommands.canRun(intentId, remainder) ||
            IraqiIntentActionMapper.buildSteps(intentId, remainder) != null

    /** Runs one catalog intent with its entity text. True if it was carried out. */
    suspend fun run(context: Context, intentId: String, remainder: String): Boolean {
        // EMERGENCY_SOS deliberately never goes through IraqiIntentActionMapper/
        // runEphemeralShortcut like every other intent here — see EmergencySosExecutor's
        // own doc comment for exactly why (sensitive-step confirmation must not gate an
        // emergency trigger, and the headless interaction that'd otherwise handle it
        // always declines a sensitive step by design).
        if (intentId == "EMERGENCY_SOS") {
            val result = EmergencySosExecutor.run(context, EmergencySettingsStore(context))
            QuickRunNotification.post(context, emergencyResultMessage(result))
            return true
        }

        when (val outcome = WamidVoiceIntents.handle(context, intentId)) {
            is WamidVoiceIntents.Outcome.Say -> {
                runEphemeralShortcut(
                    context, "Wamid",
                    listOf(com.shortcutalter.core.model.ActionStep(id = "1", type = "interaction.show_result", params = mapOf("text" to outcome.text))),
                )
                return true
            }
            is WamidVoiceIntents.Outcome.Open -> {
                runCatching { context.startActivity(outcome.intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return true
            }
            null -> Unit
        }

        when (val outcome = SystemIntentCommands.handle(context, intentId, remainder)) {
            is SystemIntentCommands.Outcome.Say -> {
                runEphemeralShortcut(
                    context, "Wamid",
                    listOf(com.shortcutalter.core.model.ActionStep(id = "1", type = "interaction.show_result", params = mapOf("text" to outcome.text))),
                )
                return true
            }
            is SystemIntentCommands.Outcome.Open -> {
                // The first one this phone can open (no package-visibility query needed).
                return outcome.intents.any { i ->
                    runCatching { context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
                }
            }
            SystemIntentCommands.Outcome.Done -> return true
            null -> Unit
        }

        val steps = IraqiIntentActionMapper.buildSteps(intentId, remainder) ?: return false
        runEphemeralShortcut(context, "Iraqi Voice Command", steps)
        return true
    }

    /** A truthful status, not a canned "done" — the one intent in this catalog where the
     * user genuinely needs to know whether help was actually reached, not just that
     * "something happened" (which is all [com.shortcutalter.app.trigger.QuickRunOutcome.SmartHandled]'s
     * own spoken feedback conveys for every other intent). `internal`, not `private`, purely
     * so this pure formatting logic is unit-testable without a [Context][android.content.Context]. */
    internal fun emergencyResultMessage(result: EmergencySosExecutor.Result): String {
        if (result.nothingConfigured) {
            return "لم يتم إعداد رقم طوارئ أو تفعيل تنبيه الجهات المفضلة بعد — افتح الإعدادات > الطوارئ لتهيئتها أولاً."
        }
        val parts = mutableListOf<String>()
        if (result.called) parts += "تم الاتصال بجهة الطوارئ"
        if (result.messagedCount > 0) {
            val locationNote = if (result.locationIncluded) " مع موقعك الحالي" else ""
            parts += "فُتحت رسالة طوارئ$locationNote لِـ${result.messagedCount} ${if (result.messagedCount == 1) "جهة" else "جهات"} — اضغط إرسال لتأكيدها"
        }
        return if (parts.isEmpty()) {
            "تعذّر تنفيذ إجراءات الطوارئ — تحقّق من أذونات الاتصال والرسائل والموقع بالإعدادات."
        } else {
            parts.joinToString("، ") + "."
        }
    }
}

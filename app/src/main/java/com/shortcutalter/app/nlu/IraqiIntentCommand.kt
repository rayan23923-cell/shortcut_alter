package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.app.trigger.EmergencySettingsStore
import com.shortcutalter.app.trigger.QuickCommandResult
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
    /** [QuickCommandResult.NotMatched] if this wasn't recognized at all — the caller should
     * fall through to the AI fallback or "no match" in that case, but stop (whether or not
     * the ephemeral shortcut itself actually succeeded) for [QuickCommandResult.Matched]. */
    suspend fun tryHandle(context: Context, query: String): QuickCommandResult {
        val matcher = IraqiIntentMatcher.load(context)
        val normalized = matcher.normalize(query)
        val match = matcher.match(query) ?: run {
            VoicePipelineLog.logNoMatch(context, query, normalized)
            return QuickCommandResult.NotMatched
        }
        VoicePipelineLog.logMatch(query, normalized, match)

        // EMERGENCY_SOS deliberately never goes through IraqiIntentActionMapper/
        // runEphemeralShortcut like every other intent here — see EmergencySosExecutor's
        // own doc comment for exactly why (sensitive-step confirmation must not gate an
        // emergency trigger, and the headless interaction that'd otherwise handle it
        // always declines a sensitive step by design).
        if (match.intent.id == "EMERGENCY_SOS") {
            val result = EmergencySosExecutor.run(context, EmergencySettingsStore(context))
            val message = emergencyResultMessage(result)
            QuickRunNotification.post(context, message)
            VoicePipelineLog.logExecution(match.intent.id, message)
            return QuickCommandResult.Matched(message)
        }

        val steps = IraqiIntentActionMapper.buildSteps(match.intent.id, match.remainder) ?: return QuickCommandResult.NotMatched
        val resultText = runEphemeralShortcut(context, "Iraqi Voice Command", steps)
        VoicePipelineLog.logExecution(match.intent.id, resultText)
        return QuickCommandResult.Matched(resultText)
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

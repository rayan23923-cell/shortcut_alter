package com.shortcutalter.app.ai

import com.shortcutalter.app.trigger.AiSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Phase 8 of docs/SMART_AI_PLAN.md — the last-resort fallback for dialect speech no
 * registered [com.shortcutalter.app.voice.VoiceLanguagePack] (Phase 6/7) can cover. Tried
 * only after `QuickRunMatcher` and `SmartCommand` have both already found nothing — a
 * manual word list (Phase 7) can never enumerate every way a dialect says "run", but a
 * language model that already saw the sentence just needs to be asked which of the user's
 * *real* shortcuts it means.
 *
 * Reuses the exact same "bring your own API key" setup as [AiShortcutGenerator] (Phase 3,
 * whichever [com.shortcutalter.app.trigger.AiProvider] is configured — Phase 15 added a
 * second, free-tier one) — no new settings field, no new infrastructure. The reply is
 * validated against the real shortcut name list before [resolve] ever returns non-null, the
 * same "never trust a hallucinated identifier" rule [AiShortcutGenerator] applies to action
 * types: a name the model invents or paraphrases is treated exactly like "no match", never
 * run blindly.
 *
 * Silently returns `null` (same as "no match") whenever no API key is set or the network
 * call fails — this is an optional enhancement layer, not a required one, so a user who
 * never configured an API key sees no behavior change and no error from this at all.
 */
class AiCommandFallback(private val settingsStore: AiSettingsStore) {
    suspend fun resolve(query: String, shortcutNames: List<String>): String? = withContext(Dispatchers.IO) {
        if (shortcutNames.isEmpty() || query.isBlank()) return@withContext null

        val reply = try {
            AiRouter.sendMessage(settingsStore, systemPrompt(shortcutNames), query, maxTokens = 64)
        } catch (e: AiRouter.AiRouterException) {
            return@withContext null
        }.trim()

        shortcutNames.firstOrNull { it.equals(reply, ignoreCase = true) }
    }

    private fun systemPrompt(shortcutNames: List<String>): String {
        val names = shortcutNames.joinToString("\n") { "- \"$it\"" }
        return """
            The user is speaking or typing a command to an Android automation app, in a
            dialect or slang that couldn't be matched locally. Given their sentence, decide
            which one of these shortcut names (if any) they mean:
            $names

            Reply with ONLY the exact shortcut name from the list above, copied character
            for character, or the single word NONE if none of them match. No explanation,
            no punctuation, nothing else.
        """.trimIndent()
    }
}

package com.shortcutalter.app.ai

import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.trigger.AiSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Builds [com.shortcutalter.core.model.Shortcut.voicePhrases] — the spoken variants (Iraqi
 * first, then other Arabic dialects, then English) that run a shortcut by voice — as its
 * own small AI request. [AiShortcutGenerator] asks for phrases inside its main reply, but a
 * model doesn't always include them, and a shortcut built by hand never had any; this is
 * what fills them in for both. Gemini is used whenever its key is set, same rule as
 * [AiShortcutGenerator]. Never throws: no key, no network or an unreadable reply all
 * just mean "no phrases".
 */
class VoicePhraseGenerator(
    private val settingsStore: AiSettingsStore,
    private val repository: ShortcutRepository,
    private val scope: CoroutineScope,
) {
    val isAvailable: Boolean
        get() = settingsStore.geminiApiKey.isNotBlank() || settingsStore.activeApiKey.isNotBlank()

    suspend fun generate(name: String, stepTitles: List<String>): List<String> = withContext(Dispatchers.IO) {
        val provider = when {
            settingsStore.geminiApiKey.isNotBlank() -> AiProvider.GEMINI
            settingsStore.activeApiKey.isNotBlank() -> settingsStore.provider
            else -> return@withContext emptyList()
        }
        val request = buildString {
            append("Shortcut name: ").append(name.trim())
            if (stepTitles.isNotEmpty()) append("\nWhat it does: ").append(stepTitles.joinToString(", "))
        }
        val reply = try {
            AiRouter.sendMessageVia(provider, settingsStore, SYSTEM_PROMPT, request, maxTokens = 8192)
        } catch (e: AiRouter.AiRouterException) {
            return@withContext emptyList()
        }
        parsePhrases(reply)
    }

    /** Fills in phrases for a saved shortcut that has none, in the background, then saves
     * them onto whatever the shortcut looks like by then (so an edit made meanwhile isn't
     * lost). A no-op when phrases already exist or no key is set. */
    fun fillInBackground(shortcutId: String, stepTitles: List<String>) {
        val current = repository.get(shortcutId) ?: return
        if (current.voicePhrases.isNotEmpty() || current.name.isBlank() || !isAvailable) return
        scope.launch {
            val phrases = generate(current.name, stepTitles)
            if (phrases.isEmpty()) return@launch
            val latest = repository.get(shortcutId) ?: return@launch
            if (latest.voicePhrases.isEmpty()) repository.save(latest.copy(voicePhrases = phrases))
        }
    }

    companion object {
        const val MAX_PHRASES = 40

        /** Accepts a bare JSON array of strings or an object with a "phrases" array, with
         * anything the model wrapped around it (fences, a sentence) ignored. */
        internal fun parsePhrases(reply: String): List<String> {
            val objStart = reply.indexOf('{')
            val arrStart = reply.indexOf('[')
            val array: JsonArray? = if (objStart != -1 && (arrStart == -1 || objStart < arrStart)) {
                runCatching { Json.parseToJsonElement(reply.substring(objStart, reply.lastIndexOf('}') + 1)) as? JsonObject }
                    .getOrNull()?.get("phrases") as? JsonArray
            } else if (arrStart != -1) {
                runCatching { Json.parseToJsonElement(reply.substring(arrStart, reply.lastIndexOf(']') + 1)) as? JsonArray }
                    .getOrNull()
            } else {
                null
            }
            return clean(array.orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content })
        }

        internal fun clean(phrases: List<String>): List<String> =
            phrases.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX_PHRASES)

        private val SYSTEM_PROMPT = """
            You write the spoken voice commands that run one shortcut in an Android automation app.
            Given the shortcut's name and what it does, reply with ONLY a JSON array of 20 to $MAX_PHRASES
            different ways a person would SAY this command out loud, nothing else — no explanation,
            no markdown fences. Cover Iraqi Arabic first and most (Baghdadi, southern/Basrawi,
            Moslawi — e.g. "افتحلي", "شغللي", "سويلي", "ابي/اريد", "شوفلي", "دزلي"), then Gulf,
            Levantine, Egyptian, Maghrebi and Modern Standard Arabic, then a few English ones.
            Include polite and short forms, with and without "لي/إلي". Write them the way a speech
            recognizer would transcribe them (Arabic script, no tashkeel), each 1-6 words, no duplicates.
        """.trimIndent()
    }
}

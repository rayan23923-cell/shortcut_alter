package com.shortcutalter.app.nlu

import android.content.Context
import com.shortcutalter.app.trigger.QuickRunStore
import kotlin.math.ln

/**
 * What this user tends to ask for, kept on the phone only: how often each voice intent ran,
 * and which intent a given phrase turned out to mean (including a "did you mean" choice).
 * [IntentEngine][com.shortcutalter.core.voice.IntentEngine] reads it as a small prior, so a
 * sentence that could mean two things leans towards the one this person actually uses,
 * and a phrase they confirmed once is understood straight away next time.
 *
 * Follows the same switch as learned shortcut phrases (Settings > Voice), and is wiped with
 * them.
 */
class VoiceHabits(context: Context) {
    private val prefs = context.getSharedPreferences("voice_habits", Context.MODE_PRIVATE)
    private val enabled = QuickRunStore(context).learningEnabled

    /** Counts a run of [intentId]; [pin] (a "did you mean" choice) also ties these exact
     * words to it. A plain run never pins, so a wrong guess is never made permanent. */
    fun record(phrase: String, intentId: String, pin: Boolean = false) {
        if (!enabled) return
        val counts = counts().toMutableMap()
        counts[intentId] = (counts[intentId] ?: 0) + 1
        val phrases = LinkedHashMap(phrases())
        val key = QuickRunStore.phraseKey(phrase)
        if (pin && key.isNotBlank()) {
            phrases.remove(key)
            phrases[key] = intentId
            while (phrases.size > MAX_PHRASES) phrases.remove(phrases.keys.first())
        }
        prefs.edit()
            .putString(KEY_COUNTS, org.json.JSONObject(counts as Map<*, *>).toString())
            .putString(KEY_PHRASES, org.json.JSONObject(phrases as Map<*, *>).toString())
            .apply()
    }

    /** The prior for [phrase]: a strong push towards the intent this exact phrase meant
     * before, plus a gentle one (at most [MAX_HABIT]) towards often-used intents. */
    fun priorFor(phrase: String): (String) -> Double {
        if (!enabled) return { 0.0 }
        val counts = counts()
        val max = counts.values.maxOrNull() ?: 0
        val remembered = phrases()[QuickRunStore.phraseKey(phrase)]
        return { id ->
            val habit = if (max > 0) MAX_HABIT * ln(1.0 + (counts[id] ?: 0)) / ln(1.0 + max) else 0.0
            habit + if (id == remembered) REMEMBERED else 0.0
        }
    }

    /** The intent the user confirmed for exactly this phrase ("did you mean" choice or a
     * command that ran), so the same words go straight to it from now on. */
    fun rememberedIntent(phrase: String): String? =
        if (!enabled) null else phrases()[QuickRunStore.phraseKey(phrase)]?.takeIf { it.isNotBlank() }

    fun clear() = prefs.edit().clear().apply()

    private fun counts(): Map<String, Int> = read(KEY_COUNTS) { json, k -> json.optInt(k) }

    private fun phrases(): Map<String, String> = read(KEY_PHRASES) { json, k -> json.optString(k) }

    private fun <T> read(key: String, get: (org.json.JSONObject, String) -> T): Map<String, T> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val json = org.json.JSONObject(raw)
            val out = LinkedHashMap<String, T>()
            json.keys().forEach { k -> out[k] = get(json, k) }
            out
        }.getOrDefault(emptyMap())
    }

    private companion object {
        const val KEY_COUNTS = "counts"
        const val KEY_PHRASES = "phrases"
        const val MAX_PHRASES = 300
        const val MAX_HABIT = 0.06
        const val REMEMBERED = 0.3
    }
}

package com.shortcutalter.app.trigger

import android.content.Context

/**
 * Whether the always-available "type or say a shortcut's name" notification (see
 * `QuickRunNotification`) is turned on, and the one shortcut queued to run as soon as
 * the device unlocks (see [UnlockPendingRunReceiver]) — set only when a match arrived
 * while the screen was locked, since running an arbitrary shortcut sight-unseen from a
 * locked screen is the one thing this feature must never do.
 */
class QuickRunStore(context: Context) {
    private val prefs = context.getSharedPreferences("quick_run", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        }

    fun pendingShortcutId(): String? = prefs.getString(KEY_PENDING, null)

    fun setPending(shortcutId: String) {
        prefs.edit().putString(KEY_PENDING, shortcutId).apply()
    }

    fun clearPending() {
        prefs.edit().remove(KEY_PENDING).apply()
    }

    /** How much extra edit-distance [QuickRunMatcher]'s fuzzy step tolerates, on top of its
     * own length-based budget — 0 keeps the built-in budget as-is, higher values forgive
     * more mis-transcription at the cost of more false positives. User-configurable from
     * Settings since "how loose should this be" depends on how well the device's speech
     * recognizer tends to do with the user's voice/accent. */
    var fuzzySensitivity: Int
        get() = prefs.getInt(KEY_FUZZY_SENSITIVITY, DEFAULT_FUZZY_SENSITIVITY)
        set(value) {
            prefs.edit().putInt(KEY_FUZZY_SENSITIVITY, value).apply()
        }

    /** Phrases the user said that ran a shortcut, folded (see [phraseKey]) -> shortcut id.
     * Saying the same thing again goes straight to that shortcut. Capped at [MAX_LEARNED]. */
    fun learnedShortcutId(key: String): String? =
        if (key.isBlank() || !learningEnabled) null else learned()[key]

    fun learn(key: String, shortcutId: String) {
        if (key.isBlank() || !learningEnabled) return
        val map = LinkedHashMap(learned())
        map.remove(key)
        map[key] = shortcutId
        while (map.size > MAX_LEARNED) map.remove(map.keys.first())
        val json = org.json.JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        prefs.edit().putString(KEY_LEARNED, json.toString()).apply()
    }

    fun learnedCount(): Int = learned().size

    fun clearLearned() {
        prefs.edit().remove(KEY_LEARNED).apply()
    }

    /** Whether repeated phrases are remembered at all (Settings > Voice). */
    var learningEnabled: Boolean
        get() = prefs.getBoolean(KEY_LEARNING, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LEARNING, value).apply()
        }

    private fun learned(): Map<String, String> {
        val raw = prefs.getString(KEY_LEARNED, null) ?: return emptyMap()
        return runCatching {
            val json = org.json.JSONObject(raw)
            val out = LinkedHashMap<String, String>()
            json.keys().forEach { k -> out[k] = json.getString(k) }
            out
        }.getOrDefault(emptyMap())
    }

    companion object {
        const val MAX_LEARNED = 200
        private const val KEY_LEARNED = "learned_phrases"
        private const val KEY_LEARNING = "learning_enabled"

        /** The folded form a phrase is remembered under: repeats collapsed, spelling
         * variants and spaces folded, so "الطقس الطقس" and "الطقس" share one entry. */
        fun phraseKey(text: String): String =
            com.shortcutalter.app.voice.VoiceLanguageRegistry.normalizeForFuzzyMatch(
                com.shortcutalter.core.voice.PhraseCleanup.collapseRepeats(
                    text,
                    fold = com.shortcutalter.app.voice.VoiceLanguageRegistry::normalizeForFuzzyMatch,
                ),
            )

        const val MIN_FUZZY_SENSITIVITY = 0
        const val MAX_FUZZY_SENSITIVITY = 3
        const val DEFAULT_FUZZY_SENSITIVITY = 0

        private const val KEY_ENABLED = "enabled"
        private const val KEY_PENDING = "pending_shortcut_id"
        private const val KEY_FUZZY_SENSITIVITY = "fuzzy_sensitivity"
    }
}

package com.shortcutalter.app.nlu

import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.voice.IntentEngine

/**
 * Stops a *loosely* matched shortcut from running when the sentence clearly means a
 * different command. Name matching is spelling-based: "نزل الصوت" is a couple of letters
 * away from a shortcut called "ارفع الصوت", and "شغل الصوت" contains "الصوت". If the intent
 * engine reads the sentence confidently and none of the shortcut's names mean the same
 * thing, the built-in command wins. Exact names and learned phrases are never second-guessed.
 */
object ShortcutMeaningGuard {
    fun conflicts(matcher: IraqiIntentMatcher, query: String, shortcut: Shortcut): Boolean {
        val asked = matcher.understand(query).confident ?: return false
        val names = (listOf(shortcut.name, shortcut.voicePhrase.orEmpty()) + shortcut.voicePhrases).filter { it.isNotBlank() }
        val meant = names.mapNotNull { matcher.understand(it).confident?.id }
        return meant.none { same(it, asked.id) }
    }

    private fun same(a: String, b: String): Boolean =
        a == b || IntentEngine.CATALOG_EQUIVALENTS.any { a in it && b in it }
}

package com.shortcutalter.app.ai

import com.shortcutalter.app.trigger.AiSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ريان's answer to a question that isn't a phone command ("شنو عاصمة اليابان", "شلون اسوي
 * شاي كرك"): asked of the user's own AI key (Gemini's free tier first) only after the
 * on-device brain found no command in the sentence. Phone commands never come here, so
 * they stay offline and instant. No key, no network or a slow reply: null, and ريان says
 * it didn't understand, exactly as before.
 */
class AiAnswer(private val settings: AiSettingsStore) {
    fun available(): Boolean = settings.hasApiKey()

    suspend fun answer(question: String): String? = withContext(Dispatchers.IO) {
        if (!available() || question.isBlank()) return@withContext null
        val reply = withTimeoutOrNull(TIMEOUT_MS) {
            runCatching { AiRouter.sendBest(settings, SYSTEM, question.trim(), maxTokens = 300) }.getOrNull()
        } ?: return@withContext null
        clean(reply).takeIf { it.isNotBlank() && it != "NONE" }
    }

    internal companion object {
        const val TIMEOUT_MS = 12_000L

        val SYSTEM = """
            You are ريان (Rayan), a voice assistant on an Android phone. The user speaks Iraqi
            Arabic; the text comes from speech recognition, so it may have small spelling
            mistakes: read it for what they meant. Answer in short, natural Iraqi Arabic (or
            English if they spoke English), one to three sentences, to be read aloud: no
            markdown, no lists, no emoji, no links. If you don't know or it needs live data
            you don't have, say so in one short sentence. Never claim to have done something
            on the phone.
        """.trimIndent()

        /** Speakable text: no markdown marks, one line. */
        fun clean(reply: String): String = reply
            .replace(Regex("[*#`_>|]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

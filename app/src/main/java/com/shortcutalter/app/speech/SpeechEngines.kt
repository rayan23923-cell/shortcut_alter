package com.shortcutalter.app.speech

import android.content.Context
import android.speech.SpeechRecognizer

/**
 * Which recogniser listens. Every screen that takes speech starts here.
 *
 * TinyASR ([TinyAsrModel], on the phone) always, once the language is downloaded: the owner's
 * choice (2026-12-31). Google's online recogniser only when the user turns "online
 * recognition" on, or while no TinyASR model for the language is on the phone yet.
 */
object SpeechEngines {
    private const val PREFS = "speech_engines"
    private const val KEY_ONLINE = "use_google_online"

    /** The user chose Google's online recogniser over TinyASR. Off by default. */
    fun useOnline(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ONLINE, false)

    fun setUseOnline(context: Context, on: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ONLINE, on).apply()

    /**
     * [languageTag] null means "the user's language" (the one chosen for TinyASR). A screen with
     * a language of its own (dictation) gets TinyASR when that language is downloaded.
     */
    fun usesTinyAsr(context: Context, languageTag: String? = null): Boolean {
        if (TinyAsrModel.codeFor(context, languageTag) == null) return false
        return !useOnline(context) || !SpeechRecognizer.isRecognitionAvailable(context) || !MlKitSpeech.isOnline(context)
    }

    /** Whether anything on this phone can listen. */
    fun canListen(context: Context): Boolean = SpeechRecognizer.isRecognitionAvailable(context) || TinyAsrModel.isReady(context)

    fun create(
        context: Context,
        languageTag: String? = null,
        longPauses: Boolean = false,
        biasing: List<String> = emptyList(),
    ): SpeechSession =
        if (usesTinyAsr(context, languageTag)) {
            TinyAsrSession(context, longPauses, biasing, TinyAsrModel.codeFor(context, languageTag))
        } else {
            SystemSpeechSession(context, languageTag, longPauses, biasing)
        }
}

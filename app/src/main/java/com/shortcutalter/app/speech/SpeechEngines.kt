package com.shortcutalter.app.speech

import android.content.Context
import android.speech.SpeechRecognizer

/** Which recogniser listens. Every screen that takes speech starts here. */
object SpeechEngines {
    /**
     * The downloaded offline Arabic model ([TinyAsrModel]) when there is no internet, when the
     * user prefers offline, or when the phone has no recogniser at all. Google otherwise: it is
     * better at dialect and gives several guesses.
     *
     * [languageTag] null means "the user's language", which the model takes as Arabic: it is
     * only there because the user downloaded it.
     */
    fun usesTinyAsr(context: Context, languageTag: String? = null): Boolean =
        (languageTag == null || languageTag.startsWith("ar", ignoreCase = true)) &&
            TinyAsrModel.isReady(context) &&
            (OfflineSpeech.preferOffline(context) || !SpeechRecognizer.isRecognitionAvailable(context) || !MlKitSpeech.isOnline(context))

    /** Whether anything on this phone can listen. */
    fun canListen(context: Context): Boolean = SpeechRecognizer.isRecognitionAvailable(context) || TinyAsrModel.isReady(context)

    fun create(
        context: Context,
        languageTag: String? = null,
        longPauses: Boolean = false,
        biasing: List<String> = emptyList(),
    ): SpeechSession =
        if (usesTinyAsr(context, languageTag)) {
            TinyAsrSession(context, longPauses, biasing)
        } else {
            SystemSpeechSession(context, languageTag, longPauses, biasing)
        }
}

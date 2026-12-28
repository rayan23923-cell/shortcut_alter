package com.shortcutalter.app.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * [SpeechSession] wrapping Android's built-in [SpeechRecognizer], driven directly (not via
 * the implicit `ACTION_RECOGNIZE_SPEECH` dialog) exactly as
 * [com.shortcutalter.app.widget.VoiceRunActivity] always did before [SpeechSession] existed
 * — this is that same logic, moved behind the [SpeechSession] interface.
 *
 * [languageTag] (a BCP-47 tag like "ar-IQ" or "en-US") overrides the device locale when
 * the caller knows which language the user is about to speak — e.g. the "Create with AI"
 * dialog's language toggle. Null keeps the old behavior of listening in the device locale.
 *
 * [longPauses] asks the recognizer to wait longer through silence before ending the take,
 * for dictating a whole request rather than a short command. It's only a hint (many
 * recognizers ignore it), so callers that need listening to continue past pauses must
 * still start a new session when one ends.
 */
class SystemSpeechSession(
    private val context: Context,
    private val languageTag: String? = null,
    private val longPauses: Boolean = false,
    /** Words the user is likely to say (their shortcut names), to steer recognition towards
     * them on Android 13+ recognisers that support it. */
    private val biasing: List<String> = emptyList(),
) : SpeechSession {
    private var recognizer: SpeechRecognizer? = null
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var stopped = false
    private val beeps = RecognizerBeeps(context)

    override suspend fun start(listener: SpeechSessionListener) = begin(listener, attempt = 0, tag = languageTag ?: deviceSpeechTag())

    /**
     * [attempt] 0 uses every option; if Google refuses straight away (before hearing any words:
     * busy, the offline pack or the dialect not available, a client error), one more try runs
     * with plain settings: no "prefer offline", plain "ar" instead of a region. Many phones
     * have no offline Arabic pack, and "prefer offline" then fails at once on Android 12+.
     *
     * A "language not available" answer (12, 13: the offline pack is for another region, e.g.
     * en-US installed and the phone set to en-GB) first retries, still offline, with the
     * installed pack of that language (asked from the recogniser on Android 13+, otherwise
     * its usual region), and only then falls back to plain settings.
     */
    private fun begin(listener: SpeechSessionListener, attempt: Int, tag: String, plain: Boolean = false) {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        var heardWords = false
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        val request = recognizerIntent(tag, plain)
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // SpeechRecognizer's own indicator level, not a calibrated scale — roughly
                // -2 (near-silence) to 10+ (loud) in practice on real devices/mics.
                listener.onLevelChanged((rmsdB / 10f).coerceIn(0f, 1f))
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() = listener.onLevelChanged(0f)

            override fun onError(error: Int) {
                val early = !heardWords && android.os.SystemClock.elapsedRealtime() - startedAt < RETRY_WINDOW_MS
                if (attempt < MAX_RETRIES && early && !stopped && error in RETRYABLE && !plain) {
                    if (attempt == 0 && error in LANGUAGE_ERRORS && languageTag == null) {
                        // Same language, the region the phone actually has offline.
                        installedRegionOf(r, request, tag) { other ->
                            main.postDelayed({ if (!stopped) begin(listener, attempt + 1, other ?: tag, plain = other == null) }, RETRY_DELAY_MS)
                        }
                        return
                    }
                    // Give the mic a moment (another listener may just be letting go), then retry plainly.
                    main.postDelayed({ if (!stopped) begin(listener, attempt + 1, tag, plain = true) }, RETRY_DELAY_MS)
                    return
                }
                beeps.restore()
                val kind = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechErrorKind.NO_MATCH
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> SpeechErrorKind.NETWORK
                    SpeechRecognizer.ERROR_AUDIO -> SpeechErrorKind.AUDIO
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechErrorKind.PERMISSION
                    else -> SpeechErrorKind.OTHER
                }
                listener.onError(kind, error.toString())
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val stable = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                val unstable = partialResults?.getStringArrayList(UNSTABLE_TEXT)?.firstOrNull().orEmpty()
                if (stable.isNotBlank() || unstable.isNotBlank()) {
                    heardWords = true
                    listener.onPartial(stable, unstable)
                }
            }

            override fun onResults(results: Bundle?) {
                val alternatives = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.filter { it.isNotBlank() }.orEmpty()
                beeps.restore()
                if (alternatives.isEmpty()) {
                    listener.onError(SpeechErrorKind.NO_MATCH)
                } else {
                    val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.toList().orEmpty()
                    listener.onFinalResults(alternatives, scores)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        beeps.mute()
        r.startListening(request)
    }

    private fun recognizerIntent(tag: String, plain: Boolean) =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (plain) tag.substringBefore('-') else tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                if (!plain && OfflineSpeech.preferOffline(context)) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                // Several guesses instead of one: the app picks the one that makes sense.
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                if (biasing.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(biasing.take(MAX_BIASING)))
                }
                if (longPauses) {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, LONG_PAUSE_MS)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, LONG_PAUSE_MS)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, LONG_PAUSE_MS)
                }
            }

    /**
     * The installed offline pack of [tag]'s language in another region (Android 13+ asks the
     * recogniser; older phones get that language's usual region). Null when there is none.
     */
    private fun installedRegionOf(r: SpeechRecognizer, request: Intent, tag: String, done: (String?) -> Unit) {
        val lang = tag.substringBefore('-')
        val fallback = USUAL_REGION[lang]?.takeIf { !it.equals(tag, ignoreCase = true) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return done(fallback)
        val asked = runCatching {
            r.checkRecognitionSupport(request, { main.post(it) }, object : android.speech.RecognitionSupportCallback {
                override fun onSupportResult(support: android.speech.RecognitionSupport) {
                    val packs = support.installedOnDeviceLanguages + support.supportedOnDeviceLanguages
                    done(packs.firstOrNull { it.substringBefore('-').equals(lang, true) && !it.equals(tag, true) } ?: fallback)
                }
                override fun onError(error: Int) = done(fallback)
            })
        }.isSuccess
        if (!asked) done(fallback)
    }

    override fun stop() {
        stopped = true
        main.removeCallbacksAndMessages(null)
        recognizer?.stopListening()
    }

    override fun release() {
        stopped = true
        beeps.restore(0)
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
    }
}

private const val LONG_PAUSE_MS = 5000L
private const val RETRY_WINDOW_MS = 2500L
private const val RETRY_DELAY_MS = 450L

/** Errors worth one plain retry when they come before any words were heard. */
private val RETRYABLE = setOf(
    SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_SERVER,
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, 11 /* SERVER_DISCONNECTED */, 12 /* LANGUAGE_NOT_SUPPORTED */,
    13 /* LANGUAGE_UNAVAILABLE */, 14 /* CANNOT_CHECK_SUPPORT */,
)
private const val MAX_BIASING = 100
private const val MAX_RETRIES = 2

/** "This language isn't available here" (12 LANGUAGE_NOT_SUPPORTED, 13 LANGUAGE_UNAVAILABLE). */
private val LANGUAGE_ERRORS = setOf(12, 13)

/** The region an offline pack usually comes in, per language. */
private val USUAL_REGION = mapOf("en" to "en-US", "ar" to "ar-SA", "fr" to "fr-FR", "es" to "es-ES", "de" to "de-DE", "tr" to "tr-TR")

/** Google's recogniser puts the still-changing tail of a partial result here. */
private const val UNSTABLE_TEXT = "android.speech.extra.UNSTABLE_TEXT"

/** The device language, with Arabic given a region (Iraqi) when the phone names none, so
 * the recogniser expects the dialect most users here speak rather than generic Arabic. */
private fun deviceSpeechTag(): String {
    val locale = Locale.getDefault()
    return if (locale.language == "ar" && locale.country.isNullOrEmpty()) "ar-IQ" else locale.toLanguageTag()
}

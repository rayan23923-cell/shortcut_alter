package com.shortcutalter.app.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Arabic speech recognition without internet, through the phone's own on-device
 * recogniser (Google's offline speech packs). Wamid bundles no speech model: it asks the
 * system which Arabic pack is installed or downloadable, asks it to download one, and then
 * tells the recogniser to prefer offline.
 *
 * Needs Android 13+ for the support check and download request; older phones manage
 * offline packs in the Google app / Gboard settings only.
 */
object OfflineSpeech {
    enum class State { INSTALLED, DOWNLOADING, DOWNLOADABLE, UNSUPPORTED, UNKNOWN }

    data class Status(val state: State, val languageTag: String? = null)

    private const val PREFS = "offline_speech"
    private const val KEY_PREFER = "prefer_offline"

    /** Ask the recogniser to work without internet when it can. */
    fun preferOffline(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PREFER, false)

    fun setPreferOffline(context: Context, on: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PREFER, on).apply()

    val canManage: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** Whether an Arabic on-device pack is installed, downloading, or available. Call on
     * the main thread (SpeechRecognizer's rule). */
    suspend fun arabicStatus(context: Context): Status {
        if (!canManage || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return Status(State.UNSUPPORTED)
        val support = querySupport(context) ?: return Status(State.UNKNOWN)
        pickArabic(support.installedOnDeviceLanguages)?.let { return Status(State.INSTALLED, it) }
        pickArabic(support.pendingOnDeviceLanguages)?.let { return Status(State.DOWNLOADING, it) }
        pickArabic(support.supportedOnDeviceLanguages)?.let { return Status(State.DOWNLOADABLE, it) }
        return Status(State.UNSUPPORTED)
    }

    /** Asks the system to download the Arabic pack [languageTag] (it shows its own prompt
     * or downloads in the background, over Wi-Fi when the phone is set that way). */
    fun download(context: Context, languageTag: String): Boolean {
        if (!canManage) return false
        return runCatching {
            val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            r.triggerModelDownload(recognizeIntent(languageTag))
            r.destroy()
        }.isSuccess
    }

    /** Iraqi first, then any other Arabic the recogniser offers. */
    private fun pickArabic(tags: List<String>): String? {
        val arabic = tags.filter { it.lowercase().startsWith("ar") }
        return arabic.firstOrNull { it.equals("ar-IQ", true) } ?: arabic.firstOrNull()
    }

    private fun recognizeIntent(tag: String?) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        if (tag != null) putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
    }

    private suspend fun querySupport(context: Context): RecognitionSupport? {
        if (!canManage) return null
        val r = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull() ?: return null
        return try {
            suspendCancellableCoroutine { cont ->
                r.checkRecognitionSupport(
                    recognizeIntent("ar"),
                    context.mainExecutor,
                    object : RecognitionSupportCallback {
                        override fun onSupportResult(support: RecognitionSupport) {
                            if (cont.isActive) cont.resume(support)
                        }

                        override fun onError(error: Int) {
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            }
        } catch (_: Exception) {
            null
        } finally {
            r.destroy()
        }
    }
}

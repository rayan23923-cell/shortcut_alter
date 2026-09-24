package com.shortcutalter.app.platform.actions

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Translates text on-device via ML Kit — no API key, no server, matches this app's
 * "everything local" shape. Only the target language is asked for (same UX as iOS
 * Shortcuts' own "Translate Text"); the source is auto-detected via `language-id` rather
 * than making the user say it, since they're translating *from* whatever they typed/spoke,
 * not from a language they'd have to name themselves.
 *
 * The first use of any language pair downloads that language's model (needs internet
 * that once — an empty [DownloadConditions] allows any network, not Wi-Fi-only, since a
 * shortcut run has no UI to ask which one); every run after that is fully offline.
 */
class TranslateActions {
    private val languageIdentifier = LanguageIdentification.getClient()

    val translate = actionHandler(
        ActionDefinition(
            "text.translate", "Translate Text", ActionCategory.TEXT,
            "Translates text to another language, on-device.",
            listOf(
                ParamSpec("text", "Text", default = "{{input}}"),
                ParamSpec("to", "To language (e.g. English, Arabic, fr, es)", default = "English"),
            ),
        ),
    ) { input, _ ->
        val text = input.text("text")
        if (text.isBlank()) throw ShortcutException("Nothing to translate")
        val targetCode = LanguageCodes.resolve(input.text("to"))

        val sourceTag = identifyLanguage(text)
        if (sourceTag == "und") throw ShortcutException("Couldn't tell what language that text is in")
        val sourceCode = TranslateLanguage.fromLanguageTag(sourceTag)
            ?: throw ShortcutException("Translating from \"$sourceTag\" isn't supported")

        if (sourceCode == targetCode) return@actionHandler Value.Text(text)

        val translator = Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(sourceCode).setTargetLanguage(targetCode).build(),
        )
        try {
            downloadModelIfNeeded(translator)
            Value.Text(runTranslation(translator, text))
        } finally {
            translator.close()
        }
    }

    private suspend fun identifyLanguage(text: String): String = suspendCancellableCoroutine { continuation ->
        languageIdentifier.identifyLanguage(text)
            .addOnSuccessListener { tag -> continuation.resume(tag) }
            .addOnFailureListener { e -> continuation.resumeWithException(ShortcutException("Couldn't detect the language: ${e.message}")) }
    }

    private suspend fun downloadModelIfNeeded(translator: Translator) =
        suspendCancellableCoroutine { continuation ->
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener { continuation.resume(Unit) }
                .addOnFailureListener { e -> continuation.resumeWithException(ShortcutException("Couldn't download the language model: ${e.message}")) }
        }

    private suspend fun runTranslation(translator: Translator, text: String): String =
        suspendCancellableCoroutine { continuation ->
            translator.translate(text)
                .addOnSuccessListener { result -> continuation.resume(result) }
                .addOnFailureListener { e -> continuation.resumeWithException(ShortcutException("Translation failed: ${e.message}")) }
        }

    val all = listOf(translate)
}

package com.shortcutalter.app.platform.actions

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Extracts text from an already-captured [Value.Image] using on-device ML Kit —
 * same shape as [BarcodeActions]: chain this after Take Photo rather than driving
 * a live camera preview, so it needs no permission.
 */
class OcrActions(private val context: Context) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    val recognizeText = actionHandler(
        ActionDefinition(
            "media.recognize_text", "Extract Text from Image", ActionCategory.DEVICE,
            "Reads text out of an image (OCR) — chain this after Take Photo.",
            listOf(ParamSpec("image", "Image", default = "{{input}}")),
        ),
    ) { input, _ ->
        val image = input.value("image") as? Value.Image
            ?: throw ShortcutException("Extract Text from Image needs an image as input — chain it after Take Photo")
        val text = recognize(Uri.parse(image.uri))
        if (text.isBlank()) throw ShortcutException("No text found in the image")
        Value.Text(text)
    }

    private suspend fun recognize(uri: Uri): String = suspendCancellableCoroutine { continuation ->
        val input = try {
            InputImage.fromFilePath(context, uri)
        } catch (e: Exception) {
            continuation.resumeWithException(ShortcutException("Couldn't read the image: ${e.message}"))
            return@suspendCancellableCoroutine
        }
        recognizer.process(input)
            .addOnSuccessListener { result -> continuation.resume(result.text) }
            .addOnFailureListener { e -> continuation.resumeWithException(ShortcutException("Text recognition failed: ${e.message}")) }
    }

    val all = listOf(recognizeText)
}

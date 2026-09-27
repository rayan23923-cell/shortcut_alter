package com.shortcutalter.app.platform.actions

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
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
 * Decodes a QR code/barcode from an already-captured [Value.Image] using on-device
 * ML Kit — no live camera preview, so unlike a "scan" UI this needs no CAMERA
 * permission: it only ever reads a file `Take Photo` (or a prior step) already
 * produced. Chain it after `Take Photo` to build a "scan a code" shortcut.
 */
class BarcodeActions(private val context: Context) {

    val scan = actionHandler(
        ActionDefinition(
            "media.scan_barcode", "Scan QR/Barcode", ActionCategory.DEVICE,
            "Decodes a QR code or barcode from an image — chain this after Take Photo.",
            listOf(ParamSpec("image", "Image", default = "{{input}}")),
        ),
    ) { input, _ ->
        val image = input.value("image") as? Value.Image
            ?: throw ShortcutException("Scan QR/Barcode needs an image as input — chain it after Take Photo")
        val text = decode(Uri.parse(image.uri))
            ?: throw ShortcutException("No QR code or barcode found in the image")
        Value.Text(text)
    }

    private suspend fun decode(uri: Uri): String? = suspendCancellableCoroutine { continuation ->
        val input = try {
            InputImage.fromFilePath(context, uri)
        } catch (e: Exception) {
            continuation.resumeWithException(ShortcutException("Couldn't read the image: ${e.message}"))
            return@suspendCancellableCoroutine
        }
        BarcodeScanning.getClient().process(input)
            .addOnSuccessListener { barcodes -> continuation.resume(barcodes.firstOrNull()?.rawValue) }
            .addOnFailureListener { e -> continuation.resumeWithException(ShortcutException("Scan failed: ${e.message}")) }
    }

    val all = listOf(scan)
}

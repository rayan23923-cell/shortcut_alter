package com.shortcutalter.app.platform.actions

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import java.io.File
import java.io.FileOutputStream

/**
 * Renders text as a QR code PNG. zxing-core builds the pixel matrix (a pure Kotlin/Java
 * library — no Android dependency of its own); this class does the Android-only part,
 * turning that matrix into a Bitmap and exposing it as a `content://` URI via
 * FileProvider (see AndroidManifest.xml + res/xml/file_paths.xml) so it survives as a
 * [Value.Image] without ever holding raw pixel bytes in a Value.
 */
class QrCodeActions(private val context: Context) {

    val generate = actionHandler(
        ActionDefinition(
            "media.generate_qr_code", "Generate QR Code", ActionCategory.DEVICE,
            "Encodes text as a QR code image.",
            listOf(
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
                ParamSpec("size", "Size (px)", ParamKind.NUMBER, "512"),
            ),
        ),
    ) { input, _ ->
        val text = input.text("text")
        if (text.isEmpty()) throw ShortcutException("No text to encode")
        val size = input.number("size").toInt().coerceIn(64, 2048)
        val bitmap = try {
            renderQrCode(text, size)
        } catch (e: Exception) {
            throw ShortcutException("Couldn't generate the QR code: ${e.message}")
        }
        Value.Image(saveToCache(bitmap).toString())
    }

    private fun renderQrCode(text: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        return Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).apply {
            for (x in 0 until size) {
                for (y in 0 until size) {
                    setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
        }
    }

    private fun saveToCache(bitmap: Bitmap): android.net.Uri {
        val dir = File(context.cacheDir, "shortcut_images").apply { mkdirs() }
        val file = File(dir, "qr_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    val all = listOf(generate)
}

package com.shortcutalter.app.platform.actions

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.shortcutalter.app.platform.PhotoPicker
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.trigger.ScreenshotAccessibilityService
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Phase 8 of docs/IOS_SHORTCUTS_PARITY.md: deeper photo actions, all working on a
 * [Value.Image] (a `content://` URI, never raw bytes in a Value). Every "produces a
 * new image" action writes into the same cache dir/FileProvider authority
 * [QrCodeActions] already established (`res/xml/file_paths.xml`'s `shortcut_images`
 * entry already covers it — no manifest change needed for that part).
 */
class PhotoActions(
    private val context: Context,
    private val photoPicker: PhotoPicker,
    private val permissions: PermissionGate,
) {

    val pick = actionHandler(
        ActionDefinition(
            "media.pick_photo", "Choose Photo", ActionCategory.DEVICE,
            "Lets the user pick a photo from their library.",
        ),
    ) { _, _ -> photoPicker.pickPhoto() }

    /** `WRITE_EXTERNAL_STORAGE` is only requested pre-Android 10: scoped storage
     * (API 29+) lets an app insert its own media into `MediaStore` with no
     * permission at all, and the manifest entry itself is `maxSdkVersion="28"`. */
    val saveToGallery = actionHandler(
        ActionDefinition(
            "media.save_to_gallery", "Save to Photos", ActionCategory.DEVICE,
            "Saves an image into the device's Photos gallery.",
            listOf(ParamSpec("image", "Image", default = "{{input}}")),
        ),
    ) { input, ctx ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            permissions.ensure("media.save_to_gallery")
        }
        saveToGallery(loadBitmap(input.text("image")))
        ctx.lastResult
    }

    val resize = actionHandler(
        ActionDefinition(
            "media.resize_image", "Resize Image", ActionCategory.DEVICE,
            "Resizes an image to the given width and height, in pixels.",
            listOf(
                ParamSpec("image", "Image", default = "{{input}}"),
                ParamSpec("width", "Width (px)", ParamKind.NUMBER, "512"),
                ParamSpec("height", "Height (px)", ParamKind.NUMBER, "512"),
            ),
        ),
    ) { input, _ ->
        val bitmap = loadBitmap(input.text("image"))
        val width = input.int("width").coerceIn(1, 8192)
        val height = input.int("height").coerceIn(1, 8192)
        val resized = Bitmap.createScaledBitmap(bitmap, width, height, true)
        Value.Image(saveToCache(resized, "png", Bitmap.CompressFormat.PNG).toString())
    }

    val rotate = actionHandler(
        ActionDefinition(
            "media.rotate_image", "Rotate Image", ActionCategory.DEVICE,
            "Rotates an image clockwise by the given number of degrees.",
            listOf(
                ParamSpec("image", "Image", default = "{{input}}"),
                ParamSpec("degrees", "Degrees", ParamKind.NUMBER, "90"),
            ),
        ),
    ) { input, _ ->
        val bitmap = loadBitmap(input.text("image"))
        val matrix = Matrix().apply { postRotate(input.number("degrees").toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        Value.Image(saveToCache(rotated, "png", Bitmap.CompressFormat.PNG).toString())
    }

    val crop = actionHandler(
        ActionDefinition(
            "media.crop_image", "Crop Image", ActionCategory.DEVICE,
            "Crops an image to a box given as fractions (0-1) of its width/height.",
            listOf(
                ParamSpec("image", "Image", default = "{{input}}"),
                ParamSpec("left", "Left", ParamKind.NUMBER, "0"),
                ParamSpec("top", "Top", ParamKind.NUMBER, "0"),
                ParamSpec("right", "Right", ParamKind.NUMBER, "1"),
                ParamSpec("bottom", "Bottom", ParamKind.NUMBER, "1"),
            ),
        ),
    ) { input, _ ->
        val bitmap = loadBitmap(input.text("image"))
        val left = (input.number("left").coerceIn(0.0, 1.0) * bitmap.width).toInt()
        val top = (input.number("top").coerceIn(0.0, 1.0) * bitmap.height).toInt()
        val right = (input.number("right").coerceIn(0.0, 1.0) * bitmap.width).toInt()
        val bottom = (input.number("bottom").coerceIn(0.0, 1.0) * bitmap.height).toInt()
        val width = (right - left).coerceAtLeast(1).coerceAtMost(bitmap.width - left)
        val height = (bottom - top).coerceAtLeast(1).coerceAtMost(bitmap.height - top)
        val cropped = Bitmap.createBitmap(bitmap, left, top, width, height)
        Value.Image(saveToCache(cropped, "png", Bitmap.CompressFormat.PNG).toString())
    }

    val convertFormat = actionHandler(
        ActionDefinition(
            "media.convert_image_format", "Convert Image", ActionCategory.DEVICE,
            "Converts an image to PNG, JPEG, or WEBP.",
            listOf(
                ParamSpec("image", "Image", default = "{{input}}"),
                ParamSpec("format", "Format", ParamKind.CHOICE, "PNG", listOf("PNG", "JPEG", "WEBP")),
            ),
        ),
    ) { input, _ ->
        val bitmap = loadBitmap(input.text("image"))
        val (extension, compressFormat) = when (input.text("format")) {
            "JPEG" -> "jpg" to Bitmap.CompressFormat.JPEG
            "WEBP" -> "webp" to legacyWebp
            else -> "png" to Bitmap.CompressFormat.PNG
        }
        Value.Image(saveToCache(bitmap, extension, compressFormat).toString())
    }

    /** Decoding/compressing/writing a real photo can take a real amount of time —
     * `ShortcutRunner` executes actions on `viewModelScope`'s main dispatcher unless
     * an action explicitly moves off it, so every one of these (decode, compress,
     * disk/MediaStore write) must run under `Dispatchers.IO` or a large-enough image
     * freezes the UI (or triggers an ANR) for however long it takes. */
    private suspend fun loadBitmap(uriString: String): Bitmap = withContext(Dispatchers.IO) {
        val uri = try {
            Uri.parse(uriString)
        } catch (e: Exception) {
            throw ShortcutException("\"$uriString\" isn't a valid image")
        }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: throw ShortcutException("Couldn't read that image")
    }

    private suspend fun saveToCache(bitmap: Bitmap, extension: String, format: Bitmap.CompressFormat): Uri =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shortcut_images").apply { mkdirs() }
            val file = File(dir, "img_${System.currentTimeMillis()}.$extension")
            FileOutputStream(file).use { bitmap.compress(format, 90, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }

    private suspend fun saveToGallery(bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "shortcut_alter_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw ShortcutException("Couldn't save to Photos")
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            ?: throw ShortcutException("Couldn't save to Photos")
    }

    /** `WEBP_LOSSY` only exists on API 30+'s `Bitmap.CompressFormat`; guarding it
     * behind an SDK_INT check is the standard, safe Android pattern for referencing
     * a newer enum constant without crashing on older devices (ART only verifies the
     * branch it actually runs). */
    @Suppress("DEPRECATION")
    private val legacyWebp: Bitmap.CompressFormat
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP

    /** Needs the "Shortcut Alter Screenshots" accessibility service turned on in
     * Settings > Accessibility — a special permission with no runtime dialog, same shape
     * as [saveToGallery]'s pre-Q `WRITE_EXTERNAL_STORAGE` check has no equivalent for.
     * See [ScreenshotAccessibilityService]'s doc comment for why an accessibility
     * service, not `MediaProjection`, is what backs this. */
    val takeScreenshot = actionHandler(
        ActionDefinition(
            "device.take_screenshot", "Take Screenshot", ActionCategory.DEVICE,
            "Captures the current screen.",
        ),
    ) { _, _ ->
        if (!ScreenshotAccessibilityService.isEnabled()) {
            throw ShortcutException(
                "Taking a screenshot needs the \"Shortcut Alter Screenshots\" accessibility " +
                    "service turned on — turn it on in Settings > Accessibility, then run this again.",
            )
        }
        val bitmap = ScreenshotAccessibilityService.capture() ?: throw ShortcutException("Couldn't take a screenshot")
        Value.Image(saveToCache(bitmap, "png", Bitmap.CompressFormat.PNG).toString())
    }

    val all = listOf(pick, saveToGallery, resize, rotate, crop, convertFormat, takeScreenshot)
}

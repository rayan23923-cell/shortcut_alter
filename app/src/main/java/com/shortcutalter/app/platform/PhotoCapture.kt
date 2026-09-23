package com.shortcutalter.app.platform

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import java.io.File

/**
 * Runs the system Camera app and returns the photo it took, the same way
 * [com.shortcutalter.app.platform.permissions.PermissionGate] bridges a runtime
 * permission dialog: a suspending call here launches an ActivityResultLauncher
 * registered once in MainActivity, so platform actions never touch Activity APIs.
 */
class PhotoCapture(
    private val context: Context,
    private val capture: suspend (outputUri: Uri) -> Boolean,
) {
    suspend fun takePhoto(): Value {
        val dir = File(context.cacheDir, "shortcut_images").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        if (!capture(uri)) throw ShortcutException("No photo was taken")
        return Value.Image(uri.toString())
    }
}

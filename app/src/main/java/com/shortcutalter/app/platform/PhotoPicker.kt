package com.shortcutalter.app.platform

import android.net.Uri
import com.shortcutalter.core.engine.UserCancelledException
import com.shortcutalter.core.engine.Value

/**
 * Bridges Android's Photo Picker (`ActivityResultContracts.PickVisualMedia`) to a
 * suspend fun — same MainActivity-owns-the-launcher shape as [PhotoCapture]. Needs no
 * runtime permission at all: the Photo Picker runs as a separate system UI process
 * the app is never granted broad gallery access from, only the one photo picked.
 */
class PhotoPicker(private val pick: suspend () -> Uri?) {
    suspend fun pickPhoto(): Value.Image {
        val uri = pick() ?: throw UserCancelledException()
        return Value.Image(uri.toString())
    }
}

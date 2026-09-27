package com.shortcutalter.app.platform

import android.content.Context
import android.net.Uri
import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.ShortcutCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Bridges `ACTION_OPEN_DOCUMENT` to a suspend fun — same MainActivity-owns-the-
 * launcher shape as [PhotoCapture] — and reads a shared `.json` export (see
 * [com.shortcutalter.app.data.ShortcutExporter]) back into [Shortcut]s. Every
 * imported shortcut gets a fresh id: the file is an interchange format, not a
 * database record, so importing must never silently overwrite an existing
 * shortcut that happens to share an id (e.g. re-importing your own export).
 */
class DocumentImporter(
    private val context: Context,
    private val pickDocument: suspend () -> Uri?,
) {
    /** Empty if the user cancelled the file picker — not an error. */
    suspend fun importShortcuts(): List<Shortcut> {
        val uri = pickDocument() ?: return emptyList()
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: throw IOException("Couldn't open that file")
        }
        return try {
            ShortcutCodec.decode(text).map { it.copy(id = java.util.UUID.randomUUID().toString()) }
        } catch (e: Exception) {
            throw IOException("That file isn't a Shortcut Alter export", e)
        }
    }
}

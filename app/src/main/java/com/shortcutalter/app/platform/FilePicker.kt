package com.shortcutalter.app.platform

import android.content.Context
import android.net.Uri
import com.shortcutalter.core.engine.ShortcutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generic (not backup/import-specific) SAF file pick & create — backs the
 * `file.*` actions. Same MainActivity-owns-the-launcher shape as
 * [DocumentImporter]/[com.shortcutalter.app.data.BackupManager], but with its own
 * dedicated launchers/requesters rather than reusing theirs: those are already
 * committed to their own specific purpose (JSON shortcut import, whole-library
 * backup), and a shortcut step picking/saving an arbitrary file is a distinct,
 * general-purpose concern that shouldn't collide with them on the same in-flight
 * request.
 */
class FilePicker(
    private val context: Context,
    private val pickFile: suspend () -> Uri?,
    private val createFile: suspend (suggestedName: String) -> Uri?,
) {
    /** Null if the user cancelled the picker — not an error. Throws if the picked
     * file can't be decoded as text (this action is text-only, no generic binary
     * Value type exists yet). */
    suspend fun pickText(): String? {
        val uri = pickFile() ?: return null
        return readText(uri)
    }

    suspend fun pickBytes(): ByteArray? {
        val uri = pickFile() ?: return null
        return withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw ShortcutException("Couldn't open that file")
        }
    }

    /** Returns false if the user cancelled the save-location picker — not an error. */
    suspend fun saveText(suggestedName: String, text: String): Boolean = saveBytes(suggestedName, text.toByteArray())

    suspend fun saveBytes(suggestedName: String, bytes: ByteArray): Boolean {
        val uri = createFile(suggestedName) ?: return false
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw ShortcutException("Couldn't write that file")
        }
        return true
    }

    /** A SAF read/write can be genuinely slow (a cloud-backed document provider
     * doing network I/O under the hood, not just local disk), so — like every other
     * blocking call this file makes — this must never run on the caller's dispatcher
     * directly: `ShortcutRunner` executes actions on `viewModelScope`'s main
     * dispatcher unless an action explicitly switches off it, so skipping this would
     * freeze the UI (or trigger an ANR) for however long the read takes. */
    private suspend fun readText(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: throw ShortcutException("Couldn't open that file")
        } catch (e: ShortcutException) {
            throw e
        } catch (e: Exception) {
            throw ShortcutException("Couldn't read that file as text: ${e.message}")
        }
    }
}

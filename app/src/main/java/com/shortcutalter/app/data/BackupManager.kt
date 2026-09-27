package com.shortcutalter.app.data

import android.content.Context
import android.net.Uri
import com.shortcutalter.core.model.ShortcutCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Whole-library backup/restore via the Storage Access Framework — the "simpler first
 * cut" from docs/ROADMAP.md's Phase 4 (no Drive API/OAuth needed, the user just picks
 * a file location). Same MainActivity-owns-the-launcher shape as [DocumentImporter]:
 * [createBackupFile]/[pickBackupFile] wrap `ActivityResultContracts.CreateDocument`/
 * `OpenDocument`, set up in `MainActivity`, so this class never touches Activity APIs.
 */
class BackupManager(
    private val context: Context,
    private val repository: ShortcutRepository,
    private val createBackupFile: suspend () -> Uri?,
    private val pickBackupFile: suspend () -> Uri?,
) {
    /** No-op (not an error) if the user cancels the save-location picker. */
    suspend fun backup() {
        val uri = createBackupFile() ?: return
        val json = ShortcutCodec.encode(repository.shortcuts.value)
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                ?: throw IOException("Couldn't write the backup file")
        }
    }

    /**
     * Replaces the *entire* library with the backup's contents, ids included — unlike
     * [DocumentImporter]'s single-shortcut import (which mints fresh ids to merge
     * safely alongside existing shortcuts), a restore is meant to reproduce a prior
     * state exactly, so the caller must confirm with the user before calling this.
     * Empty (a no-op) if the user cancels the file picker.
     */
    suspend fun restore() {
        val uri = pickBackupFile() ?: return
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: throw IOException("Couldn't open that file")
        }
        val shortcuts = try {
            ShortcutCodec.decode(text)
        } catch (e: Exception) {
            throw IOException("That file isn't a Shortcut Alter backup", e)
        }
        repository.replaceAll(shortcuts)
    }
}

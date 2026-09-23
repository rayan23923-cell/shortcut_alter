package com.shortcutalter.app.data

import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.flow.StateFlow

/** Storage-agnostic contract the UI layer depends on — swap [FileShortcutRepository] for a DB later without touching UI. */
interface ShortcutRepository {
    val shortcuts: StateFlow<List<Shortcut>>
    suspend fun save(shortcut: Shortcut)
    suspend fun delete(id: String)
    fun get(id: String): Shortcut?

    /** Replaces the entire library — a backup restore, not a merge (see [com.shortcutalter.app.data.BackupManager]). */
    suspend fun replaceAll(shortcuts: List<Shortcut>)
}

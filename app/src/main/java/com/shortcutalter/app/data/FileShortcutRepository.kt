package com.shortcutalter.app.data

import com.shortcutalter.core.model.Shortcut
import com.shortcutalter.core.model.ShortcutCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * JSON-file-backed store. Good enough for the small, list-shaped data a shortcuts
 * app has (dozens, not millions, of records) — a Room DB would be pure overhead here.
 * Writes are serialized through [mutex] and always go through a temp-file + rename
 * so a crash mid-write can't corrupt the store.
 */
class FileShortcutRepository(
    private val file: File,
    private val externalScope: CoroutineScope,
) : ShortcutRepository {
    private val mutex = Mutex()
    private val _shortcuts = MutableStateFlow<List<Shortcut>>(emptyList())
    override val shortcuts = _shortcuts.asStateFlow()

    init {
        externalScope.launch { _shortcuts.value = readFromDisk() }
    }

    override fun get(id: String): Shortcut? = _shortcuts.value.find { it.id == id }

    override suspend fun save(shortcut: Shortcut) = mutate { list ->
        val index = list.indexOfFirst { it.id == shortcut.id }
        if (index >= 0) list.toMutableList().also { it[index] = shortcut } else list + shortcut
    }

    override suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    override suspend fun replaceAll(shortcuts: List<Shortcut>) = mutate { shortcuts }

    private suspend fun mutate(transform: (List<Shortcut>) -> List<Shortcut>) {
        mutex.withLock {
            val updated = transform(_shortcuts.value)
            writeToDisk(updated)
            _shortcuts.value = updated
        }
    }

    private suspend fun readFromDisk(): List<Shortcut> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching { ShortcutCodec.decode(file.readText()) }.getOrElse { emptyList() }
    }

    private suspend fun writeToDisk(shortcuts: List<Shortcut>) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(ShortcutCodec.encode(shortcuts))
        tmp.renameTo(file)
    }
}

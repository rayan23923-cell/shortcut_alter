package com.shortcutalter.app.data

import com.shortcutalter.core.model.Note
import com.shortcutalter.core.model.NoteCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * JSON-file-backed store for [Note]s, same read/write shape as
 * `com.shortcutalter.app.trigger.NotificationRuleRepository` — synchronous initial read,
 * mutex-guarded temp-file-then-rename writes.
 */
class NoteRepository(private val file: File) {
    private val mutex = Mutex()
    private val _notes = MutableStateFlow(readFromDiskBlocking())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    suspend fun add(note: Note) = mutate { list -> list + note }

    suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    private suspend fun mutate(transform: (List<Note>) -> List<Note>) {
        mutex.withLock {
            val updated = transform(_notes.value)
            writeToDisk(updated)
            _notes.value = updated
        }
    }

    private fun readFromDiskBlocking(): List<Note> {
        if (!file.exists()) return emptyList()
        return runCatching { NoteCodec.decode(file.readText()) }.getOrElse { emptyList() }
    }

    private suspend fun writeToDisk(notes: List<Note>) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(NoteCodec.encode(notes))
        tmp.renameTo(file)
    }
}

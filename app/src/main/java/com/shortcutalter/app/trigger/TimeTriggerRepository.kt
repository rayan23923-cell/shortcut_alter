package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.TimeTrigger
import com.shortcutalter.core.model.TimeTriggerCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * JSON-file-backed store for [TimeTrigger]s, same write pattern as `FileShortcutRepository`
 * (mutex-guarded, temp-file + rename). Unlike that repository, the *initial* read here is
 * synchronous rather than launched on a scope: `BootReceiver`/`TimeTriggerReceiver` need
 * [triggers] populated the instant this is constructed (there is no Activity around to
 * wait on), and a trigger file is always tiny — a handful of entries — so the one-time
 * disk read this costs at Application startup is negligible.
 */
class TimeTriggerRepository(private val file: File) {
    private val mutex = Mutex()
    private val _triggers = MutableStateFlow(readFromDiskBlocking())
    val triggers: StateFlow<List<TimeTrigger>> = _triggers.asStateFlow()

    fun forShortcut(shortcutId: String): TimeTrigger? = _triggers.value.find { it.shortcutId == shortcutId }

    suspend fun save(trigger: TimeTrigger) = mutate { list ->
        val index = list.indexOfFirst { it.id == trigger.id }
        if (index >= 0) list.toMutableList().also { it[index] = trigger } else list + trigger
    }

    suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    private suspend fun mutate(transform: (List<TimeTrigger>) -> List<TimeTrigger>) {
        mutex.withLock {
            val updated = transform(_triggers.value)
            writeToDisk(updated)
            _triggers.value = updated
        }
    }

    private fun readFromDiskBlocking(): List<TimeTrigger> {
        if (!file.exists()) return emptyList()
        return runCatching { TimeTriggerCodec.decode(file.readText()) }.getOrElse { emptyList() }
    }

    private suspend fun writeToDisk(triggers: List<TimeTrigger>) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(TimeTriggerCodec.encode(triggers))
        tmp.renameTo(file)
    }
}

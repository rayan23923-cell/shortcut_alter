package com.shortcutalter.app.data

import com.shortcutalter.core.model.Task
import com.shortcutalter.core.model.TaskCodec
import com.shortcutalter.core.model.moveOpen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * JSON-file-backed store for [Task]s — same shape as [NoteRepository]/
 * `com.shortcutalter.app.trigger.NotificationRuleRepository`.
 */
class TaskRepository(private val file: File, private val onChange: () -> Unit = {}) {
    private val mutex = Mutex()
    private val _tasks = MutableStateFlow(readFromDiskBlocking())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    suspend fun add(task: Task) = mutate { list -> list + task }

    suspend fun setDone(id: String, done: Boolean) = mutate { list ->
        list.map { if (it.id == id) it.copy(done = done) else it }
    }

    suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    suspend fun toggle(id: String) = mutate { list -> list.map { if (it.id == id) it.copy(done = !it.done) else it } }

    /** Changes one item (its text or style); an unknown id changes nothing. */
    suspend fun update(id: String, transform: (Task) -> Task) = mutate { list ->
        list.map { if (it.id == id) transform(it) else it }
    }

    /** Puts the open item [id] at [toIndex] among the open items (drag to reorder). */
    suspend fun moveOpen(id: String, toIndex: Int) = mutate { list -> list.moveOpen(id, toIndex) }

    /** Adds [task] right after the open item [afterId] (Enter in the middle of the list). */
    suspend fun addAfter(afterId: String, task: Task) = mutate { list ->
        val i = list.indexOfFirst { it.id == afterId }
        if (i < 0) list + task else list.toMutableList().apply { add(i + 1, task) }
    }

    suspend fun clearDone() = mutate { list -> list.filterNot { it.done } }

    private suspend fun mutate(transform: (List<Task>) -> List<Task>) {
        mutex.withLock {
            val updated = transform(_tasks.value)
            writeToDisk(updated)
            _tasks.value = updated
            onChange()
        }
    }

    private fun readFromDiskBlocking(): List<Task> {
        if (!file.exists()) return emptyList()
        return runCatching { TaskCodec.decode(file.readText()) }.getOrElse { emptyList() }
    }

    private suspend fun writeToDisk(tasks: List<Task>) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(TaskCodec.encode(tasks))
        tmp.renameTo(file)
    }
}

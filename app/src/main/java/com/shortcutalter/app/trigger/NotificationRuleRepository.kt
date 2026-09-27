package com.shortcutalter.app.trigger

import com.shortcutalter.core.model.NotificationRule
import com.shortcutalter.core.model.NotificationRuleCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * JSON-file-backed store for [NotificationRule]s, same read/write shape as
 * [TimeTriggerRepository] — synchronous initial read ([NotificationTriggerService] needs
 * [rules] populated the instant a notification arrives, with no Activity around to wait on
 * for an async load — and a mutex-guarded, temp-file-then-rename write for everything after.
 */
class NotificationRuleRepository(private val file: File) {
    private val mutex = Mutex()
    private val _rules = MutableStateFlow(readFromDiskBlocking())
    val rules: StateFlow<List<NotificationRule>> = _rules.asStateFlow()

    suspend fun save(rule: NotificationRule) = mutate { list ->
        val index = list.indexOfFirst { it.id == rule.id }
        if (index >= 0) list.toMutableList().also { it[index] = rule } else list + rule
    }

    suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } }

    private suspend fun mutate(transform: (List<NotificationRule>) -> List<NotificationRule>) {
        mutex.withLock {
            val updated = transform(_rules.value)
            writeToDisk(updated)
            _rules.value = updated
        }
    }

    private fun readFromDiskBlocking(): List<NotificationRule> {
        if (!file.exists()) return emptyList()
        return runCatching { NotificationRuleCodec.decode(file.readText()) }.getOrElse { emptyList() }
    }

    private suspend fun writeToDisk(rules: List<NotificationRule>) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(NotificationRuleCodec.encode(rules))
        tmp.renameTo(file)
    }
}

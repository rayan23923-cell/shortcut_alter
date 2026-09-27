package com.shortcutalter.app.widget.host

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * JSON-file-backed list of widgets this app is hosting — same temp-file + rename write
 * pattern as `trigger.TimeTriggerRepository`. Unlike that repository, nothing else (no
 * BroadcastReceiver) ever writes here concurrently — only the Widgets screen, always on
 * the main thread — so a plain synchronous read/write is enough; no mutex needed.
 */
class HostedWidgetStore(private val file: File) {
    private val _widgets = MutableStateFlow(readFromDisk())
    val widgets: StateFlow<List<HostedWidget>> = _widgets.asStateFlow()

    fun add(widget: HostedWidget) {
        val updated = _widgets.value + widget
        _widgets.value = updated
        writeToDisk(updated)
    }

    fun remove(appWidgetId: Int) {
        val updated = _widgets.value.filterNot { it.appWidgetId == appWidgetId }
        _widgets.value = updated
        writeToDisk(updated)
    }

    private fun readFromDisk(): List<HostedWidget> {
        if (!file.exists()) return emptyList()
        return runCatching { Json.decodeFromString<List<HostedWidget>>(file.readText()) }.getOrElse { emptyList() }
    }

    private fun writeToDisk(widgets: List<HostedWidget>) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(Json.encodeToString(widgets))
        tmp.renameTo(file)
    }
}

package com.shortcutalter.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class TaskOrderTest {
    private fun t(id: String, done: Boolean = false) = Task(id, id, done, 0)

    @Test fun `moves an open item and keeps ticked ones in place`() {
        val list = listOf(t("a"), t("x", true), t("b"), t("c"))
        assertEquals(listOf("c", "x", "a", "b"), list.moveOpen("c", 0).map { it.id })
        assertEquals(listOf("b", "x", "c", "a"), list.moveOpen("a", 9).map { it.id })
    }

    @Test fun `unknown or ticked id changes nothing`() {
        val list = listOf(t("a"), t("x", true))
        assertEquals(list, list.moveOpen("zz", 0))
        assertEquals(list, list.moveOpen("x", 0))
    }

    @Test fun `old saved tasks decode as plain text`() {
        val old = """{"version":1,"tasks":[{"id":"1","text":"hi","done":false,"createdAt":5}]}"""
        val task = TaskCodec.decode(old).single()
        assertEquals(false, task.bold)
        assertEquals(Task.SIZE_NORMAL, task.size)
        assertEquals(task, TaskCodec.decode(TaskCodec.encode(listOf(task))).single())
    }
}

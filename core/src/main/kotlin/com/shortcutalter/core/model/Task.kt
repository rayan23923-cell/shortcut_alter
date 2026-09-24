package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * A simple to-do item saved from a shortcut (`tasks.add`) — same "no built-in Android
 * equivalent" reasoning as [Note]. [done] defaults `false` since a shortcut only ever adds
 * new, unfinished tasks; marking one done happens from wherever the task list is reviewed.
 */
@Serializable
data class Task(val id: String, val text: String, val done: Boolean = false, val createdAt: Long)

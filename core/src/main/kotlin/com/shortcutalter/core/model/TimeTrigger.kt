package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * Runs [shortcutId] once a day at [hour]:[minute] (24-hour, local time) while [enabled].
 * [id] is the same as [shortcutId] in practice — this app supports exactly one time
 * trigger per shortcut for now, kept as a separate field so the model doesn't bake
 * that constraint in structurally (a future "multiple times a day" feature wouldn't
 * need a migration).
 */
@Serializable
data class TimeTrigger(
    val id: String,
    val shortcutId: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
)

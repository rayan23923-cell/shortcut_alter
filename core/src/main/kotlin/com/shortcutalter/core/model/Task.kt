package com.shortcutalter.core.model

import kotlinx.serialization.Serializable

/**
 * A to-do item (the checklist behind the to-do widget, and `tasks.add` from shortcuts).
 * The list's order is the stored order, which the user can rearrange.
 *
 * Text style applies to the whole item: [bold], [italic], [underline] and [size]
 * ([SIZE_NORMAL], [SIZE_HEADING] or [SIZE_SUBHEADING]). Old saved tasks have none of these
 * and read back as plain text.
 */
@Serializable
data class Task(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val size: Int = SIZE_NORMAL,
) {
    companion object {
        const val SIZE_NORMAL = 0
        const val SIZE_HEADING = 1
        const val SIZE_SUBHEADING = 2

        /** How much larger than body text each [size] is drawn. */
        fun scaleOf(size: Int): Float = when (size) {
            SIZE_HEADING -> 1.35f
            SIZE_SUBHEADING -> 1.15f
            else -> 1f
        }
    }
}

/**
 * Moves the open item [id] to [toIndex] among the open items, keeping ticked items (and
 * their order) where they are. Out-of-range indices clamp; an unknown id changes nothing.
 */
fun List<Task>.moveOpen(id: String, toIndex: Int): List<Task> {
    val open = filter { !it.done }.toMutableList()
    val from = open.indexOfFirst { it.id == id }
    if (from < 0) return this
    val item = open.removeAt(from)
    open.add(toIndex.coerceIn(0, open.size), item)
    var next = 0
    return map { if (it.done) it else open[next++] }
}

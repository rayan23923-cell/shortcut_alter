package com.shortcutalter.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.recentRunsDataStore by preferencesDataStore(name = "recent_runs")

data class RecentRun(val shortcutId: String, val ranAt: Long)

/**
 * UI Redesign Phase د (docs/UI_REDESIGN_PLAN.md) — real "last run" history for the Home
 * tab's "Recent Commands" list, distinct from [RecentActionsStore] (which remembers recently
 * *added* action types in the editor, not shortcuts actually run). Same comma-joined
 * DataStore string pattern as [RecentActionsStore] — a shortcut id never contains the
 * separators used here (UUIDs), so no JSON machinery is needed for a handful of entries.
 *
 * Recorded only from [com.shortcutalter.app.ui.library.LibraryViewModel.run] (a manual tap)
 * and [com.shortcutalter.app.trigger.QuickRunExecutor] (a voice/notification match) — the
 * two user-facing "I asked for this" paths the mockup's dashboard means. Background/
 * scheduled triggers (time, charger, Wi-Fi, NFC, shake...) don't record here; that's a
 * deliberate scope line, not an oversight — "recent commands" reads as things the user
 * asked for, not everything that happened to run.
 *
 * Also keeps a separate, never-evicted run-count-per-shortcut tally (unlike [recentRuns],
 * which only holds the most recent [MAX_RECENT] distinct shortcuts) — the real "Most Used"
 * signal the UI Redesign plan flagged as a documented gap ("Quick Shortcuts" was just the
 * first few shortcuts in the library, not an actual most-used/pinned set).
 */
class RecentRunsStore(private val context: Context) {
    val recentRuns: Flow<List<RecentRun>> = context.recentRunsDataStore.data.map { prefs -> prefs.toRunList() }
    val runCounts: Flow<Map<String, Int>> = context.recentRunsDataStore.data.map { prefs -> prefs.toRunCounts() }

    suspend fun recordRun(shortcutId: String) {
        context.recentRunsDataStore.edit { prefs ->
            val updated = (listOf(RecentRun(shortcutId, System.currentTimeMillis())) + prefs.toRunList().filterNot { it.shortcutId == shortcutId })
                .take(MAX_RECENT)
            prefs[KEY] = updated.joinToString(ENTRY_SEPARATOR) { "${it.shortcutId}$FIELD_SEPARATOR${it.ranAt}" }

            val counts = prefs.toRunCounts().toMutableMap()
            counts[shortcutId] = (counts[shortcutId] ?: 0) + 1
            prefs[COUNTS_KEY] = counts.entries.joinToString(ENTRY_SEPARATOR) { (id, count) -> "$id$FIELD_SEPARATOR$count" }
        }
    }

    private fun Preferences.toRunList(): List<RecentRun> =
        this[KEY]?.split(ENTRY_SEPARATOR)?.filter { it.isNotEmpty() }?.mapNotNull { entry ->
            val parts = entry.split(FIELD_SEPARATOR)
            if (parts.size == 2) parts[1].toLongOrNull()?.let { RecentRun(parts[0], it) } else null
        }.orEmpty()

    private fun Preferences.toRunCounts(): Map<String, Int> =
        this[COUNTS_KEY]?.split(ENTRY_SEPARATOR)?.filter { it.isNotEmpty() }?.mapNotNull { entry ->
            val parts = entry.split(FIELD_SEPARATOR)
            if (parts.size == 2) parts[1].toIntOrNull()?.let { parts[0] to it } else null
        }?.toMap().orEmpty()

    private companion object {
        val KEY = stringPreferencesKey("recent_runs")
        val COUNTS_KEY = stringPreferencesKey("run_counts")
        const val ENTRY_SEPARATOR = ","
        const val FIELD_SEPARATOR = ":"
        const val MAX_RECENT = 10
    }
}

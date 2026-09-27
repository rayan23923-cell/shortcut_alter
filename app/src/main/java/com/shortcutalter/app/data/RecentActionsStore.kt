package com.shortcutalter.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.recentActionsDataStore by preferencesDataStore(name = "recent_actions")

/**
 * Remembers the last few action types added in the editor, most-recent-first, for
 * the action picker's "Recent" section. Stored as a simple comma-joined string —
 * action types are dotted identifiers (e.g. "text.replace") that never contain a
 * comma, so this needs no JSON/serialization machinery for five short strings.
 */
class RecentActionsStore(private val context: Context) {
    val recentTypes: Flow<List<String>> = context.recentActionsDataStore.data.map { prefs -> prefs.toTypeList() }

    suspend fun recordUsed(type: String) {
        context.recentActionsDataStore.edit { prefs ->
            val updated = (listOf(type) + prefs.toTypeList().filterNot { it == type }).take(MAX_RECENT)
            prefs[KEY] = updated.joinToString(SEPARATOR)
        }
    }

    private fun Preferences.toTypeList(): List<String> = this[KEY]?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    private companion object {
        val KEY = stringPreferencesKey("recent_action_types")
        const val SEPARATOR = ","
        const val MAX_RECENT = 5
    }
}

package com.shortcutalter.app.island

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Which side of the screen the front camera (and so the island) sits on. Physical sides:
 * a camera doesn't move when the language is right-to-left. */
@Serializable
enum class IslandPosition { LEFT, CENTER, RIGHT }

@Serializable
data class IslandContact(val name: String, val number: String)

/** One of Wamid's own widgets on the island's widget page. [id] is negative (never a real
 * home-screen widget's) and keys its look in GlassWidgetStore; [kind] is a GlassWidgetKind name. */
@Serializable
data class IslandWidget(val id: Int, val kind: String)

/** Everything the "Wamid Island" settings page controls. */
@Serializable
data class IslandConfig(
    val enabled: Boolean = false,

    // Assistant
    /** The assistant's orb next to the island; it keeps the island on screen. */
    val orb: Boolean = true,
    /** Listening and answers show in the island instead of the full-screen assistant. */
    val voiceInIsland: Boolean = true,

    // Quick menu
    val menuEnabled: Boolean = true,
    val menuContacts: List<IslandContact> = emptyList(),
    val menuApps: List<String> = emptyList(),
    /** Shortcut ids, in the order picked. */
    val menuShortcuts: List<String> = emptyList(),
    val menuWidgets: List<IslandWidget> = emptyList(),
    val menuControls: List<String> = IslandControl.DEFAULT.map { it.name },

    // Position and size (dp)
    val position: IslandPosition = IslandPosition.CENTER,
    val cameras: Int = 1,
    val topMargin: Int = 6,
    val sideMargin: Int = 12,
    val height: Int = 32,

    // Look
    val titleColor: Int = 0xFFFFFFFF.toInt(),
    val glow: Boolean = true,
    val glowWidth: Int = 2,
    val glowStart: Int = 0xFF7B61FF.toInt(),
    val glowEnd: Int = 0xFF3EC6FF.toInt(),

    // When it shows
    val showAlways: Boolean = false,
    val autoExpand: Boolean = false,
    val musicAnimation: Boolean = true,
    val openButton: Boolean = true,
    /** Needs the top layer; notification text stays hidden there. */
    val showOnLockScreen: Boolean = false,
    val showInFullScreen: Boolean = false,
    val hideInLandscape: Boolean = true,
    val hiddenApps: Set<String> = emptySet(),

    // Calls
    val callCard: Boolean = true,
    val hideSystemCall: Boolean = false,
    val swapCallApps: Set<String> = emptySet(),
) {
    companion object {
        val CAMERAS = 0..3
        val TOP_MARGIN = 0..60
        val SIDE_MARGIN = 0..120
        val HEIGHT = 24..60
        val GLOW_WIDTH = 1..8
        const val MAX_MENU_ITEMS = 8
        const val MAX_WIDGETS = 4

        /** An id no other widget uses: Android's are positive, gallery drafts far below. */
        fun newWidgetId(widgets: List<IslandWidget>): Int = (widgets.minOfOrNull { it.id } ?: -1000) - 1
    }
}

class IslandStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("wamid_island", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(decode(prefs.getString(KEY, null)))
    val config: StateFlow<IslandConfig> = state.asStateFlow()

    fun update(change: (IslandConfig) -> IslandConfig) {
        state.value = change(state.value)
        prefs.edit().putString(KEY, json.encodeToString(IslandConfig.serializer(), state.value)).apply()
    }

    companion object {
        private const val KEY = "config"
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        /** A missing or unreadable value means defaults, never a crash. */
        internal fun decode(raw: String?): IslandConfig =
            raw?.let { runCatching { json.decodeFromString(IslandConfig.serializer(), it) }.getOrNull() } ?: IslandConfig()

        internal fun encode(config: IslandConfig): String = json.encodeToString(IslandConfig.serializer(), config)

        @Volatile private var instance: IslandStore? = null
        fun get(context: Context): IslandStore = instance ?: synchronized(this) {
            instance ?: IslandStore(context).also { instance = it }
        }
    }
}

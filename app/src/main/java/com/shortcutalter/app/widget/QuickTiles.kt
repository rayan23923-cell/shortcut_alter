package com.shortcutalter.app.widget

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.TileService
import androidx.core.content.edit
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.core.model.Shortcut

/**
 * Per-shortcut Quick Settings tiles, the same way Tasker does it: Android only lists tiles
 * that are declared in the manifest ahead of time, so there are [COUNT] fixed "slot" tiles
 * ([ShortcutSlotTile1]..[ShortcutSlotTile8]) and this store remembers which shortcut each
 * slot runs. A slot shows that shortcut's name and icon once linked, and a tap runs it
 * straight away (no picker), unlike the general [ShortcutTileService].
 */
object QuickTiles {
    const val COUNT = 8
    private const val PREFS = "quick_tile_slots"

    private val classes = listOf(
        ShortcutSlotTile1::class.java, ShortcutSlotTile2::class.java, ShortcutSlotTile3::class.java,
        ShortcutSlotTile4::class.java, ShortcutSlotTile5::class.java, ShortcutSlotTile6::class.java,
        ShortcutSlotTile7::class.java, ShortcutSlotTile8::class.java,
    )

    fun component(context: Context, slot: Int) = ComponentName(context, classes[slot - 1])

    /** The slot a tile component belongs to (from a long-press "tile preferences" intent). */
    fun slotOf(component: ComponentName?): Int? =
        component?.className?.let { name -> classes.indexOfFirst { it.name == name }.takeIf { it >= 0 }?.plus(1) }

    fun shortcutId(context: Context, slot: Int): String? =
        prefs(context).getString(key(slot), null)

    fun slotsFor(context: Context, shortcutId: String): List<Int> =
        (1..COUNT).filter { shortcutId(context, it) == shortcutId }

    fun assign(context: Context, slot: Int, shortcutId: String?) {
        prefs(context).edit { if (shortcutId == null) remove(key(slot)) else putString(key(slot), shortcutId) }
        refresh(context, slot)
    }

    /** The slot to suggest for [shortcutId]: one it already has, else the first free one. */
    fun suggestedSlot(context: Context, shortcutId: String): Int? =
        slotsFor(context, shortcutId).firstOrNull() ?: (1..COUNT).firstOrNull { shortcutId(context, it) == null }

    fun refresh(context: Context, slot: Int) {
        runCatching { TileService.requestListeningState(context, component(context, slot)) }
    }

    fun refreshAll(context: Context) = (1..COUNT).forEach { refresh(context, it) }

    fun icon(context: Context, shortcut: Shortcut?): Icon =
        Icon.createWithResource(context, ShortcutIcons.drawableFor(shortcut?.glyph) ?: R.drawable.glyph_bolt)

    /**
     * Asks the system to put [slot]'s tile into Quick Settings (Android 13+), the same
     * prompt Tasker shows. Returns false on older versions, where the user drags the tile
     * in from the Quick Settings editor instead.
     */
    fun requestAdd(context: Context, slot: Int, shortcut: Shortcut, onResult: (Boolean) -> Unit): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val manager = context.getSystemService(StatusBarManager::class.java) ?: return false
        return runCatching {
            manager.requestAddTileService(
                component(context, slot),
                shortcut.name,
                icon(context, shortcut),
                context.mainExecutor,
            ) { code ->
                onResult(
                    code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                        code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED,
                )
            }
        }.isSuccess
    }

    private fun key(slot: Int) = "slot_$slot"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

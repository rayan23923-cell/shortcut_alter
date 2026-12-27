package com.shortcutalter.app.widget

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.GlyphBadge
import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.model.Shortcut
import androidx.compose.ui.graphics.Color
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * Links Quick Settings slot tiles ([QuickTiles]) to shortcuts, from either side:
 * - [EXTRA_SLOT] (an unlinked tile was tapped) or a long-press on a slot tile
 *   (QS_TILE_PREFERENCES): choose which shortcut that tile runs.
 * - [EXTRA_SHORTCUT_ID] (the "Add to Quick Settings" button on a shortcut's page): choose
 *   which of the slots to put it in, then ask the system to add that tile (Android 13+).
 */
class TileSlotActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ShortcutAlterApp).container
        val shortcutId = intent.getStringExtra(EXTRA_SHORTCUT_ID)
        val slot = intent.getIntExtra(EXTRA_SLOT, 0).takeIf { it in 1..QuickTiles.COUNT }
            ?: QuickTiles.slotOf(componentFromPreferences(intent))

        setContent {
            ShortcutAlterTheme {
                Surface(Modifier.fillMaxSize()) {
                    val shortcuts by container.repository.shortcuts.collectAsState()
                    val target = shortcutId?.let { id -> shortcuts.find { it.id == id } }
                    when {
                        target != null -> PickSlot(target, shortcuts) { chosen -> addToSlot(chosen, target) }
                        slot != null -> PickShortcut(slot, shortcuts, QuickTiles.shortcutId(this, slot)) { chosen ->
                            QuickTiles.assign(this, slot, chosen?.id)
                            if (chosen != null) {
                                Toast.makeText(this, getString(R.string.quick_tile_linked, chosen.name, slot), Toast.LENGTH_SHORT).show()
                            }
                            finish()
                        }
                        else -> finish()
                    }
                }
            }
        }
    }

    private fun addToSlot(slot: Int, shortcut: Shortcut) {
        QuickTiles.assign(this, slot, shortcut.id)
        val asked = QuickTiles.requestAdd(this, slot, shortcut) { added ->
            if (added) Toast.makeText(this, getString(R.string.quick_tile_added, shortcut.name), Toast.LENGTH_SHORT).show()
            finish()
        }
        if (!asked) {
            // Android 12 and older can't add a tile for the user: say which one to drag in.
            Toast.makeText(this, getString(R.string.quick_tile_drag_hint, slot), Toast.LENGTH_LONG).show()
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun componentFromPreferences(intent: Intent): ComponentName? {
        if (intent.action != TileService.ACTION_QS_TILE_PREFERENCES) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME)
        }
    }

    companion object {
        const val EXTRA_SLOT = "slot"
        const val EXTRA_SHORTCUT_ID = "shortcut_id"
    }
}

@androidx.compose.runtime.Composable
private fun PickShortcut(slot: Int, shortcuts: List<Shortcut>, currentId: String?, onPick: (Shortcut?) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.quick_tile_pick_shortcut, slot),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
        )
        LazyColumn {
            if (currentId != null) {
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.quick_tile_unlink)) },
                        leadingContent = { Icon(Icons.Default.Close, null) },
                        modifier = Modifier.clickable { onPick(null) },
                    )
                }
            }
            items(shortcuts, key = { it.id }) { shortcut ->
                ListItem(
                    headlineContent = { Text(shortcut.name) },
                    supportingContent = if (shortcut.id == currentId) {
                        { Text(stringResource(R.string.quick_tile_current)) }
                    } else null,
                    leadingContent = { ShortcutGlyphBadge(shortcut) },
                    modifier = Modifier.clickable { onPick(shortcut) },
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun PickSlot(target: Shortcut, shortcuts: List<Shortcut>, onPick: (Int) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.quick_tile_pick_slot, target.name),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
        )
        Text(
            stringResource(R.string.quick_tile_pick_slot_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyColumn {
            items((1..QuickTiles.COUNT).toList()) { slot ->
                val linked = QuickTiles.shortcutId(context, slot)?.let { id -> shortcuts.find { it.id == id } }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.quick_tile_slot_label, slot)) },
                    supportingContent = {
                        Text(linked?.name ?: stringResource(R.string.quick_tile_unassigned))
                    },
                    leadingContent = {
                        if (linked != null) ShortcutGlyphBadge(linked) else GlyphBadge(ShortcutIcons.DEFAULT, Color.Gray)
                    },
                    modifier = Modifier.clickable { onPick(slot) },
                )
            }
        }
    }
}

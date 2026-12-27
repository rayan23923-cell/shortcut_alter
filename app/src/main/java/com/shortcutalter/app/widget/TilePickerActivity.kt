package com.shortcutalter.app.widget

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.ComposeUserInteraction
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.RunResultDialog
import com.shortcutalter.app.ui.ShortcutGlyphBadge
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.launch
import com.shortcutalter.app.ui.theme.ScaledActivity

/**
 * What the Quick Settings tile opens on tap — Android's one-tile-per-declared-`TileService`
 * model has no equivalent to iOS Control Center's general-purpose "Shortcuts" button (which
 * shows every shortcut, not just one pre-assigned favorite), so this activity is the closest
 * match: a picker over the whole library, run visibly (`ComposeUserInteraction`, same as
 * [com.shortcutalter.app.share.ShareReceiverActivity]) since the user is actively present.
 */
class TilePickerActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ShortcutAlterApp).container

        setContent {
            ShortcutAlterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var running by remember { mutableStateOf<ComposeUserInteraction?>(null) }
                    var outcome by remember { mutableStateOf<RunResult?>(null) }
                    val shortcuts by container.repository.shortcuts.collectAsState()

                    PickShortcutToRun(shortcuts) { shortcut ->
                        val interaction = ComposeUserInteraction()
                        running = interaction
                        lifecycleScope.launch {
                            outcome = container.runner.run(shortcut, interaction, Value.Empty)
                            running = null
                        }
                    }

                    running?.let { RunPromptHost(it) }

                    outcome?.let { result ->
                        when {
                            result is RunResult.Success && result.output != Value.Empty ->
                                RunResultDialog(result.output, onDismiss = { finish() })
                            result is RunResult.Failure ->
                                AlertDialog(
                                    onDismissRequest = { finish() },
                                    title = { Text(stringResource(R.string.home_shortcut_failed)) },
                                    text = { Text(result.message) },
                                    confirmButton = { TextButton(onClick = { finish() }) { Text(stringResource(R.string.common_ok)) } },
                                )
                            else -> LaunchedEffect(result) { finish() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickShortcutToRun(shortcuts: List<Shortcut>, onPick: (Shortcut) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.tile_picker_run_shortcut),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
        )
        LazyColumn {
            items(shortcuts, key = { it.id }) { shortcut ->
                ListItem(
                    headlineContent = { Text(shortcut.name) },
                    leadingContent = { ShortcutGlyphBadge(shortcut) },
                    modifier = Modifier.clickable { onPick(shortcut) },
                )
            }
        }
    }
}

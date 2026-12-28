package com.shortcutalter.app.share

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
 * Receives `ACTION_SEND` (shared text from another app) and lets the user pick which
 * shortcut to run with the shared text as `{{shortcut_input}}` — a normal, *visible*
 * run (`ComposeUserInteraction`, not headless like every other Phase 3 trigger),
 * since the user is actively present for a share action.
 */
class ShareReceiverActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        // An answer from Gemini in Wamid's own format: review and save it, don't run it.
        if (com.shortcutalter.app.gemini.GeminiDesign.looksLikeDesign(sharedText)) {
            startActivity(com.shortcutalter.app.gemini.GeminiActivity.reviewIntent(this, sharedText))
            finish()
            return
        }
        val container = (application as ShortcutAlterApp).container

        setContent {
            ShortcutAlterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var running by remember { mutableStateOf<ComposeUserInteraction?>(null) }
                    var outcome by remember { mutableStateOf<RunResult?>(null) }
                    val shortcuts by container.repository.shortcuts.collectAsState()

                    PickShortcutToShareInto(shortcuts) { shortcut ->
                        val interaction = ComposeUserInteraction()
                        running = interaction
                        lifecycleScope.launch {
                            outcome = container.runner.run(shortcut, interaction, Value.Text(sharedText))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickShortcutToShareInto(shortcuts: List<Shortcut>, onPick: (Shortcut) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.share_pick_shortcut),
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

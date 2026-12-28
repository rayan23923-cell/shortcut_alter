package com.shortcutalter.app.gemini

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.brain.LockScreenPolicy
import com.shortcutalter.app.trigger.AssistantLauncher
import com.shortcutalter.app.ui.ComposeUserInteraction
import com.shortcutalter.app.ui.RunPromptHost
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.launch

/**
 * Where every [GeminiName] launcher entry lands: runs the linked shortcut over whatever is on
 * screen, then leaves. The entries are exported (Gemini has to open them), so a shortcut runs
 * with someone to ask: calls, messages and other sensitive steps show their "sure?" dialog,
 * and on a locked phone anything but a harmless switch waits for the unlock.
 */
class GeminiRunActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recreated mid-run (rotation, process death): never run the shortcut a second time.
        if (savedInstanceState != null) return finish()
        val name = GeminiNames.of(componentName)
        if (name == GeminiName.ASSISTANT) {
            startActivity(AssistantLauncher.intent(this, AssistantLauncher.Source.GEMINI))
            return finish()
        }
        val container = (application as ShortcutAlterApp).container
        val shortcut = name?.let { GeminiNames.shortcutId(this, it) }?.let { container.repository.get(it) }
        if (shortcut == null) {
            Toast.makeText(this, R.string.run_shortcut_gone, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, GeminiActivity::class.java))
            return finish()
        }

        val interaction = ComposeUserInteraction()
        setContent { ShortcutAlterTheme(backdrop = false) { RunPromptHost(interaction) } }
        lifecycleScope.launch {
            if (LockScreenPolicy.isLocked(this@GeminiRunActivity) && !LockScreenPolicy.stepsAllowed(shortcut.actions)) {
                if (!LockScreenPolicy.requestUnlock(this@GeminiRunActivity)) return@launch finish()
            }
            val result = container.runner.run(shortcut, interaction, Value.Empty)
            val message = when (result) {
                is RunResult.Failure -> getString(R.string.run_shortcut_failed_toast, shortcut.name, result.message)
                is RunResult.Success -> getString(R.string.gemini_ran, shortcut.name)
                else -> null
            }
            message?.let { Toast.makeText(applicationContext, it, Toast.LENGTH_LONG).show() }
            finish()
        }
    }
}

package com.shortcutalter.app.widget

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.core.engine.RunResult
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.launch

/**
 * A trampoline with no UI of its own (its manifest theme is fully translucent) — tapping
 * a widget lands here just long enough to run its shortcut headlessly (see
 * [HeadlessUserInteraction]) and finish.
 */
class RunShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ShortcutAlterApp).container
        val shortcut = intent?.getStringExtra(EXTRA_SHORTCUT_ID)?.let { container.repository.get(it) }

        if (shortcut == null) {
            Toast.makeText(this, getString(R.string.run_shortcut_gone), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        lifecycleScope.launch {
            val result = container.runner.run(shortcut, HeadlessUserInteraction(this@RunShortcutActivity), Value.Empty)
            if (result is RunResult.Failure) {
                val message = getString(R.string.run_shortcut_failed_toast, shortcut.name, result.message)
                Toast.makeText(this@RunShortcutActivity, message, Toast.LENGTH_LONG).show()
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_SHORTCUT_ID = "shortcut_id"
    }
}

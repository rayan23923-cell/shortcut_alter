package com.shortcutalter.app.island

import android.content.Context
import com.shortcutalter.app.trigger.runEphemeralShortcut
import com.shortcutalter.core.model.ActionStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The quick menu's screenshot button: the same step shortcuts use, once the island is out of the picture. */
internal object IslandScreenshot {
    private const val COLLAPSE_MS = 500L

    fun take(context: Context) {
        CoroutineScope(Dispatchers.Default).launch {
            delay(COLLAPSE_MS)
            runEphemeralShortcut(context.applicationContext, "Screenshot", listOf(ActionStep(id = "shot", type = "device.take_screenshot")))
        }
    }
}

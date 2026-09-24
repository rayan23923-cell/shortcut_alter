package com.shortcutalter.app.widget

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.platform.actions.NotificationChannels
import com.shortcutalter.core.engine.UserInteraction
import com.shortcutalter.core.engine.Value
import kotlin.random.Random

/**
 * The [UserInteraction] a shortcut run gets when there's nothing on screen to show a
 * dialog in — a widget tap today, and any other background trigger Phase 3 adds later.
 * There is no one present to answer a prompt, so the policy is:
 * - `showResult` (what "Show Result" produces): post it as a notification if the user
 *   has notifications enabled, otherwise silently skip — a background run should never
 *   crash or block on this.
 * - `askForInput`/`chooseFromList`: immediately return null, i.e. cancel the run. There
 *   is no one to ask, and a shortcut written for interactive use will surface as
 *   `RunResult.Cancelled` from a headless trigger rather than hanging or guessing.
 * - `confirm` (asked before any sensitive step — a call, a block, a delete...): always
 *   `false`, no exception. A sensitive action never runs unattended just because a
 *   background trigger fired it; the shortcut still runs fine from the app itself, where
 *   someone is actually there to answer.
 */
class HeadlessUserInteraction(private val context: Context) : UserInteraction {
    override suspend fun showResult(title: String, value: Value) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val text = value.asText()
        val notification = NotificationCompat.Builder(context, NotificationChannels.DEFAULT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(Random.nextInt(), notification)
        } catch (_: SecurityException) {
            // Permission revoked between the areNotificationsEnabled() check and now — not worth surfacing.
        }
    }

    override suspend fun askForInput(prompt: String, defaultValue: String): String? = null

    override suspend fun chooseFromList(prompt: String, items: List<String>): Int? = null

    override suspend fun confirm(title: String, detail: String): Boolean = false
}

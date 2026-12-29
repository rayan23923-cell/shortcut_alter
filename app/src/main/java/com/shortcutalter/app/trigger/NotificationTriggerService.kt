package com.shortcutalter.app.trigger

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.model.NotificationRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reads posted notifications system-wide once the user grants "Notification access" —
 * a special, Settings-only permission (see [isEnabled]/the app's "Messages" tab), the
 * same shape as `WRITE_SETTINGS`: never a runtime dialog, granted only through a Settings
 * screen the user finds and toggles themselves. This is the only way for a third-party
 * app to read another app's notification content — a message's actual text included —
 * and unlike every other trigger in this app, it keeps working even while the screen is
 * locked: the system delivers notifications to a granted listener regardless of lock
 * state, it's simply never shown to bystanders.
 *
 * One notification can match more than one [NotificationRule] (e.g. a broad "any
 * WhatsApp message" rule and a narrower "WhatsApp messages containing a code" rule both
 * firing on the same message) — every matching rule runs its own shortcut, independently.
 *
 * Unlike [ShakeDetectorService], this needs no manual restart-on-process-death
 * handling: once access is granted, Android rebinds a `NotificationListenerService`
 * itself, the same way a manifest-registered `BroadcastReceiver` gets redelivered.
 */
class NotificationTriggerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        com.shortcutalter.app.player.NowPlaying.startWatching(this)
        com.shortcutalter.app.island.IslandController.start(this)
    }

    override fun onListenerDisconnected() {
        com.shortcutalter.app.island.IslandController.stop()
        com.shortcutalter.app.player.NowPlaying.stopWatching(this)
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        com.shortcutalter.app.island.IslandController.stop()
        super.onDestroy()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        com.shortcutalter.app.island.IslandController.onRemoved(sbn, reason)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        com.shortcutalter.app.island.IslandController.onPosted(sbn)
        val container = (application as ShortcutAlterApp).container
        val rules = container.notificationRuleRepository.rules.value
        if (rules.isEmpty()) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val input = Value.Dictionary(
            mapOf(
                "package" to Value.Text(sbn.packageName),
                "title" to Value.Text(title),
                "text" to Value.Text(text),
            ),
        )

        rules.filter { matches(it, sbn.packageName, title, text) }.forEach { rule ->
            val shortcut = container.repository.get(rule.shortcutId)?.takeIf { it.enabled } ?: return@forEach
            CoroutineScope(Dispatchers.Default).launch {
                container.runner.run(shortcut, HeadlessUserInteraction(this@NotificationTriggerService), input)
            }
        }
    }

    private fun matches(rule: NotificationRule, packageName: String, title: String, text: String): Boolean {
        val appPackage = rule.appPackage
        if (!appPackage.isNullOrBlank() && packageName != appPackage) return false
        // Local vals, not `rule.appPackage`/`rule.keyword` directly: Kotlin won't smart-cast
        // a property declared in another module (NotificationRule lives in :core) past its
        // null check, even though it's a plain val with the default getter.
        val keyword = rule.keyword
        if (!keyword.isNullOrBlank() && !title.contains(keyword, ignoreCase = true) && !text.contains(keyword, ignoreCase = true)) {
            return false
        }
        return true
    }

    companion object {
        /** Whether the user has actually flipped this app on in Settings' notification
         * access list — the special permission itself, checked the same way
         * `Settings.System.canWrite()` stands in for `WRITE_SETTINGS`. */
        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
}

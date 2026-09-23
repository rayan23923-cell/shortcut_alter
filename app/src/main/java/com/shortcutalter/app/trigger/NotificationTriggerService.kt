package com.shortcutalter.app.trigger

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.widget.HeadlessUserInteraction
import com.shortcutalter.core.engine.Value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reads posted notifications system-wide once the user grants "Notification access" —
 * a special, Settings-only permission (see [isEnabled]/`LibraryScreen`'s "Run on
 * Notification" dialog), the same shape as `WRITE_SETTINGS`: never a runtime dialog,
 * granted only through a Settings screen the user finds and toggles themselves. This
 * is the only way for a third-party app to read another app's notification content —
 * a message's actual text included — and unlike every other trigger in this app, it
 * keeps working even while the screen is locked: the system delivers notifications to
 * a granted listener regardless of lock state, it's simply never shown to bystanders.
 *
 * Unlike [ShakeDetectorService], this needs no manual restart-on-process-death
 * handling: once access is granted, Android rebinds a `NotificationListenerService`
 * itself, the same way a manifest-registered `BroadcastReceiver` gets redelivered.
 */
class NotificationTriggerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val store = NotificationTriggerStore(this)
        val shortcutId = store.shortcutId() ?: return
        val filterPackage = store.appPackage()
        if (!filterPackage.isNullOrBlank() && sbn.packageName != filterPackage) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val keyword = store.keyword()
        if (!keyword.isNullOrBlank() && !title.contains(keyword, ignoreCase = true) && !text.contains(keyword, ignoreCase = true)) {
            return
        }

        val container = (application as ShortcutAlterApp).container
        val shortcut = container.repository.get(shortcutId) ?: return
        val input = Value.Dictionary(
            mapOf(
                "package" to Value.Text(sbn.packageName),
                "title" to Value.Text(title),
                "text" to Value.Text(text),
            ),
        )
        CoroutineScope(Dispatchers.Default).launch {
            container.runner.run(shortcut, HeadlessUserInteraction(this@NotificationTriggerService), input)
        }
    }

    companion object {
        /** Whether the user has actually flipped this app on in Settings' notification
         * access list — the special permission itself, checked the same way
         * `Settings.System.canWrite()` stands in for `WRITE_SETTINGS`. */
        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
}

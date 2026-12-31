package com.shortcutalter.app

import android.app.Application
import kotlinx.coroutines.launch
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.shortcutalter.app.di.AppContainer
import com.shortcutalter.app.trigger.AirplaneModeReceiver
import com.shortcutalter.app.trigger.UnlockPendingRunReceiver
import com.shortcutalter.app.trigger.WifiTriggerReceiver
import com.shortcutalter.app.widget.QuickRunNotification

open class ShortcutAlterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        container = AppContainer(this)
        com.shortcutalter.app.ui.theme.AppFonts.load(this)
        // "If → do" rules: live listeners for headphones/charger/battery, and the alarms
        // behind time and prayer rules (re-armed here in case the process was killed).
        com.shortcutalter.app.automation.AutomationEvents.register(this)
        if (com.shortcutalter.app.automation.AutomationStore.get(this).rules.value.isNotEmpty()) {
            com.shortcutalter.app.automation.AutomationScheduler.rescheduleAll(this)
        }
        com.shortcutalter.app.widget.glass.WidgetTicker.register(this)
        // Wamid hears with TinyASR, on the phone: on Wi-Fi at first start, its model for the
        // user's language comes down by itself, once (a delete in Settings is respected).
        runCatching { com.shortcutalter.app.speech.TinyAsrModel.autoDownload(this) }
        // Warm the store catalog off the main thread so the Store tab opens instantly.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { com.shortcutalter.app.ui.store.StoreCatalogLoader.load(this@ShortcutAlterApp) }
        }

        // See WifiTriggerReceiver's doc comment: this broadcast can't be declared in the
        // manifest on API 26+, so it's registered dynamically here instead — meaning the
        // Wi-Fi trigger only fires while this process is alive.
        ContextCompat.registerReceiver(
            this,
            WifiTriggerReceiver(),
            IntentFilter(WifiManager.NETWORK_STATE_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        // See AirplaneModeReceiver's doc comment: same API 26+ implicit-broadcast
        // restriction as Wi-Fi above — this one isn't on the exemption list either.
        ContextCompat.registerReceiver(
            this,
            AirplaneModeReceiver(),
            IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        // ShakeDetectorService is a foreground service, not a manifest-registered
        // receiver, so it doesn't restart itself after this process is killed — if the
        // user had a shortcut assigned to shake, re-launch it here so the trigger
        // survives a process restart the same way the others effectively do.
        if (container.shakeTriggerStore.isActive) {
            container.startShakeService()
        }

        // The lock-screen icons notification doesn't survive a reboot or a force stop.
        com.shortcutalter.app.lockscreen.LockIconsNotification.refresh(this)

        // Same API 26+ implicit-broadcast restriction as Wi-Fi/airplane-mode above —
        // ACTION_USER_PRESENT isn't on the exemption list either, so this is what lets a
        // shortcut queued while locked (see QuickRunReceiver) actually run on unlock.
        ContextCompat.registerReceiver(
            this,
            UnlockPendingRunReceiver(),
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        // The quick-run notification is not a manifest-registered receiver's UI, so like
        // the shake service above it doesn't survive a process restart on its own —
        // re-post it here if the user had turned it on.
        if (container.quickRunStore.enabled) {
            QuickRunNotification.post(this)
        }

        // Same reasoning as the shake service above: FloatingButtonService is a plain
        // foreground service, not a manifest-registered receiver, so it doesn't come
        // back on its own after this process is killed. The canDrawOverlays() re-check
        // guards against the user revoking "Display over other apps" from Settings
        // directly (bypassing setFloatingButtonEnabled) between one launch and the next.
        if (container.floatingButtonStore.enabled && android.provider.Settings.canDrawOverlays(this)) {
            container.startFloatingButton()
        }

        // Same reasoning as the shake/floating-button services above: HeadsetButtonService
        // doesn't survive a process restart on its own, and unlike the overlay permission
        // above, holding a media session needs no runtime grant to re-check here.
        if (container.headsetButtonStore.enabled) {
            container.startHeadsetButtonService()
        }
    }
}

package com.shortcutalter.app

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.shortcutalter.app.di.AppContainer
import com.shortcutalter.app.trigger.AirplaneModeReceiver
import com.shortcutalter.app.trigger.WifiTriggerReceiver

class ShortcutAlterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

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
    }
}

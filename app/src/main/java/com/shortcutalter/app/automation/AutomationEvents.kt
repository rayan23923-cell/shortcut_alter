package com.shortcutalter.app.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.shortcutalter.core.automation.AutoTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Live event sources for rules, registered once per process.
 *
 * Headphones come from [AudioManager]'s device callback, which covers wired, USB and
 * Bluetooth headsets with no permission at all. Battery-low and the charger use runtime
 * receivers because Android 8+ no longer delivers those broadcasts to the manifest. When
 * the process is asleep, a Bluetooth connection still wakes it through the manifest
 * Bluetooth receiver, and the headset that arrives right after is then caught here.
 */
object AutomationEvents {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var registered = false
    private val headphones = mutableSetOf<Int>()
    private var baselineTaken = false

    fun register(context: Context) {
        if (registered) return
        registered = true
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java)
        audio.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                val newOnes = added.filter { it.isSink && it.type in HEADPHONE_TYPES && headphones.add(it.id) }
                // The first callback just lists what is already plugged in.
                if (!baselineTaken) {
                    baselineTaken = true
                    return
                }
                if (newOnes.isNotEmpty()) fire(app, AutoTrigger.HeadphonesIn)
            }

            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
                val gone = removed.filter { it.type in HEADPHONE_TYPES && headphones.remove(it.id) }
                if (gone.isNotEmpty() && headphones.isEmpty()) fire(app, AutoTrigger.HeadphonesOut)
            }
        }, Handler(Looper.getMainLooper()))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_POWER_CONNECTED -> fire(app, AutoTrigger.ChargerIn)
                    Intent.ACTION_POWER_DISCONNECTED -> fire(app, AutoTrigger.ChargerOut)
                    Intent.ACTION_BATTERY_LOW -> fire(app, AutoTrigger.BatteryLow)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
        }
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun fire(context: Context, event: AutoTrigger) {
        scope.launch { AutomationEngine.dispatch(context.applicationContext, event) }
    }

    private val HEADPHONE_TYPES = buildSet {
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) add(AudioDeviceInfo.TYPE_USB_HEADSET)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }
}

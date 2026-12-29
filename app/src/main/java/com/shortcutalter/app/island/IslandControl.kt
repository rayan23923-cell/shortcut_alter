package com.shortcutalter.app.island

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.platform.screencapture.ScreenCapture
import com.shortcutalter.app.ui.qr.QrScannerActivity
import com.shortcutalter.app.widget.VoiceRunActivity
import com.shortcutalter.app.widget.glass.TorchToggleReceiver

/**
 * Buttons for the island's quick menu. Android lets an app switch only some things itself
 * (flashlight, ringer, Do Not Disturb, rotation, automatic brightness, screenshot); for
 * the rest ([opensSystem]) the button opens the exact system panel, one tap from the switch.
 */
enum class IslandControl(@StringRes val label: Int, @DrawableRes val icon: Int, val opensSystem: Boolean = false) {
    TORCH(R.string.island_ctl_torch, R.drawable.sym_flashlight_on),
    RINGER(R.string.island_ctl_ringer, R.drawable.sym_vibration),
    DND(R.string.island_ctl_dnd, R.drawable.sym_notifications_off),
    ROTATION(R.string.island_ctl_rotation, R.drawable.sym_rotate_right),
    BRIGHTNESS(R.string.island_ctl_brightness, R.drawable.sym_brightness_medium),
    VOLUME(R.string.island_ctl_volume, R.drawable.sym_volume_up),
    SCREENSHOT(R.string.island_ctl_screenshot, R.drawable.sym_screenshot_monitor),
    ASSISTANT(R.string.island_ctl_assistant, R.drawable.sym_mic),
    QR(R.string.island_ctl_qr, R.drawable.sym_barcode_scanner),
    CAMERA(R.string.island_ctl_camera, R.drawable.sym_photo_camera, true),
    CLOCK(R.string.island_ctl_clock, R.drawable.sym_alarm, true),
    WIFI(R.string.island_ctl_wifi, R.drawable.sym_wifi, true),
    DATA(R.string.island_ctl_data, R.drawable.sym_cell_tower, true),
    BLUETOOTH(R.string.island_ctl_bluetooth, R.drawable.sym_bluetooth, true),
    HOTSPOT(R.string.island_ctl_hotspot, R.drawable.sym_link, true),
    AIRPLANE(R.string.island_ctl_airplane, R.drawable.sym_flight, true),
    LOCATION(R.string.island_ctl_location, R.drawable.sym_location_on, true),
    NFC(R.string.island_ctl_nfc, R.drawable.sym_near_me, true),
    CAST(R.string.island_ctl_cast, R.drawable.sym_live_tv, true),
    DARK(R.string.island_ctl_dark, R.drawable.sym_bedtime, true),
    BATTERY_SAVER(R.string.island_ctl_battery_saver, R.drawable.sym_battery_saver, true),
    DATA_SAVER(R.string.island_ctl_data_saver, R.drawable.sym_sync_alt, true),
    SIM(R.string.island_ctl_sim, R.drawable.sym_smartphone, true),
    ;

    /** Lit when what it controls is on; always false for buttons that only open something. */
    fun isOn(context: Context): Boolean = runCatching {
        when (this) {
            TORCH -> TorchToggleReceiver.isOn(context)
            RINGER -> audio(context).ringerMode != AudioManager.RINGER_MODE_NORMAL
            DND -> notifications(context).currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
            ROTATION -> system(context, Settings.System.ACCELEROMETER_ROTATION) == 1
            BRIGHTNESS -> system(context, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            else -> false
        }
    }.getOrDefault(false)

    /** Runs the button. Returns true if the island should close (another screen opened). */
    fun run(context: Context): Boolean {
        when (this) {
            TORCH -> { context.sendBroadcast(Intent(context, TorchToggleReceiver::class.java)); return false }
            RINGER -> {
                val audio = audio(context)
                val next = when (audio.ringerMode) {
                    AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                // Silent needs Do Not Disturb access; without it, ask for the access instead.
                if (runCatching { audio.ringerMode = next }.isSuccess) return false
                open(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
            DND -> {
                val nm = notifications(context)
                if (nm.isNotificationPolicyAccessGranted) {
                    val on = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
                    nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    return false
                }
                open(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
            ROTATION -> if (toggleSystem(context, Settings.System.ACCELEROMETER_ROTATION)) return false
            BRIGHTNESS -> if (toggleSystem(context, Settings.System.SCREEN_BRIGHTNESS_MODE)) return false
            VOLUME -> audio(context).adjustSuggestedStreamVolume(AudioManager.ADJUST_SAME, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
            SCREENSHOT -> screenshot(context)
            ASSISTANT -> open(context, Intent(context, VoiceRunActivity::class.java))
            QR -> open(context, Intent(context, QrScannerActivity::class.java))
            CAMERA -> open(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            CLOCK -> open(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
            WIFI -> open(context, panel(Settings.Panel.ACTION_WIFI), Intent(Settings.ACTION_WIFI_SETTINGS))
            DATA -> open(context, panel(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
            BLUETOOTH -> open(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            HOTSPOT -> open(context, Intent("android.settings.TETHER_SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
            AIRPLANE -> open(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            LOCATION -> open(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            NFC -> open(context, panel(Settings.Panel.ACTION_NFC), Intent(Settings.ACTION_NFC_SETTINGS))
            CAST -> open(context, Intent(Settings.ACTION_CAST_SETTINGS))
            DARK -> open(context, Intent("android.settings.DARK_THEME_SETTINGS"), Intent(Settings.ACTION_DISPLAY_SETTINGS))
            BATTERY_SAVER -> open(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            DATA_SAVER -> open(context, Intent("android.settings.DATA_SAVER_SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
            SIM -> open(context, Intent("android.settings.MANAGE_ALL_SIM_PROFILES_SETTINGS"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
        return true
    }

    companion object {
        val DEFAULT = listOf(TORCH, RINGER, ROTATION, WIFI, BLUETOOTH, SCREENSHOT, ASSISTANT, QR)

        fun byName(name: String): IslandControl? = entries.firstOrNull { it.name == name }

        private fun audio(context: Context) = context.getSystemService(AudioManager::class.java)
        private fun notifications(context: Context) = context.getSystemService(NotificationManager::class.java)
        private fun system(context: Context, key: String) = Settings.System.getInt(context.contentResolver, key, 0)
        private fun panel(action: String): Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(action) else null

        /** Flips a 0/1 system setting; without the "modify system settings" access, opens it and returns false. */
        private fun toggleSystem(context: Context, key: String): Boolean {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(context.contentResolver, key, 1 - system(context, key))
                return true
            }
            open(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return false
        }

        private fun screenshot(context: Context) = IslandScreenshot.take(context)

        /** Opens the first of [intents] this phone has, falling back to the Settings app. */
        fun open(context: Context, vararg intents: Intent?) {
            (intents.filterNotNull() + Intent(Settings.ACTION_SETTINGS)).any {
                runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
            }
        }
    }
}

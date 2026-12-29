package com.shortcutalter.app.widget.glass.mold

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.RectF
import android.location.LocationManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.provider.Settings
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.RingerReceiver
import com.shortcutalter.app.widget.glass.TorchToggleReceiver
import com.shortcutalter.app.widget.glass.WidgetActions
import com.shortcutalter.app.widget.glass.mold.DeviceMolds.reading

/** One setting of the phone as a button, and the levels that can be turned up and down. */
internal object SwitchMolds {
    /** A setting. Reading it never asks for a permission; one Android keeps to itself reads as off. */
    enum class Setting(val label: Int, val icon: Int, val isOn: (MoldData) -> Boolean) {
        WIFI(R.string.mold_set_wifi, R.drawable.symf_wifi, { it.context.applicationContext.getSystemService(WifiManager::class.java)?.isWifiEnabled == true }),
        BLUETOOTH(R.string.mold_set_bluetooth, R.drawable.symf_bluetooth, { global(it, "bluetooth_on") }),
        TORCH(R.string.mold_set_torch, R.drawable.symf_flashlight_on, { TorchToggleReceiver.isOn(it.context) }),
        DATA(R.string.mold_set_data, R.drawable.symf_globe_uk, { global(it, "mobile_data") }),
        HOTSPOT(R.string.mold_set_hotspot, R.drawable.symf_wifi_tethering, { false }),
        LOCATION(R.string.mold_set_location, R.drawable.symf_location_on, { it.context.getSystemService(LocationManager::class.java)?.isLocationEnabled == true }),
        SOUND(R.string.mold_set_sound, R.drawable.symf_volume_up, { RingerReceiver.current(it.context) == AudioManager.RINGER_MODE_NORMAL }),
        VIBRATE(R.string.mold_set_vibrate, R.drawable.symf_vibration, { RingerReceiver.current(it.context) == AudioManager.RINGER_MODE_VIBRATE }),
        DND(R.string.mold_set_dnd, R.drawable.symf_do_not_disturb_on, { (it.context.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter ?: 1) > NotificationManager.INTERRUPTION_FILTER_ALL }),
        AIRPLANE(R.string.mold_set_airplane, R.drawable.symf_flight, { global(it, Settings.Global.AIRPLANE_MODE_ON) }),
        ROTATE(R.string.mold_set_rotate, R.drawable.symf_screen_rotation, { Settings.System.getInt(it.context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1 }),
        DARK(R.string.mold_set_dark, R.drawable.symf_light_mode, { it.context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES }),
        ALARM(R.string.mold_set_alarm, R.drawable.symf_alarm, { it.context.getSystemService(AlarmManager::class.java)?.nextAlarmClock != null }),
    }

    private fun global(d: MoldData, key: String) = Settings.Global.getInt(d.context.contentResolver, key, 0) == 1

    /** What every switch shows, in one line: when it changes, the switches are drawn again. */
    fun signature(d: MoldData): String = Setting.entries.joinToString("") { s -> if (on(d, s)) "1" else "0" } + "|${volume(d)}|${brightness(d)}"
    private fun on(d: MoldData, s: Setting) = runCatching { s.isOn(d) }.getOrDefault(false)

    private const val STYLES = 4
    private fun tap(s: Setting) = listOf(Zone(0f, 0f, 1000f, 1000f) { d, _ -> WidgetActions.setting(d.context, s) })

    private fun of(s: Setting, style: Int) = when (style) {
        0 -> Mold(152f, 68f, Cuts.slim, name = s.label, zones = tap(s)) {
            val on = d.preview || on(d, s)
            icon(s.icon, 30f, cy, 33f, if (on) acc else dim); text(d.s(s.label), 95f, if (d.arabic) 25f else 28f, 18f, weight = 700, maxW = 84f); text(d.s(if (on) R.string.mold_on else R.string.mold_off), 95f, if (d.arabic) 49f else 45f, 10.5f, if (on) acc else dim, 700)
        }
        1 -> Mold(152f, 152f, name = s.label, zones = tap(s)) {
            icon(s.icon, cx, 57f, 32f, if (!d.preview && on(d, s)) acc else ink); text(d.s(s.label), cx, 97f, 14.5f, weight = 400)
        }
        2 -> Mold(152f, 152f, flood = true, name = s.label, zones = tap(s)) {
            val on = d.preview || on(d, s); d.said += d.s(s.label); d.said += d.s(if (on) R.string.mold_on else R.string.mold_off)
            if (on) flood(1f); icon(s.icon, cx, cy, 90f, if (on) onAcc else dim)
        }
        else -> Mold(152f, 68f, Cuts.pill, name = s.label, zones = tap(s)) {
            d.said += d.s(s.label); icon(s.icon, cx, cy, 32f, if (!d.preview && on(d, s)) acc else ink)
        }
    }

    val switches: List<Mold> = Setting.entries.flatMap { s -> (0 until STYLES).map { of(s, it) } } +
        // The torch as a face that lights up.
        Mold(152f, 152f, Cuts.circle, flood = true, name = R.string.mold_set_torch, zones = tap(Setting.TORCH)) {
            val on = d.preview || on(d, Setting.TORCH); val col = if (on) acc else dim
            d.said += d.s(R.string.mold_set_torch)
            c.drawCircle(cx, cy, 67f, stroke(col, 18f))
            for (s in listOf(-1, 1)) c.drawCircle(cx + s * 28f, 72f, 10.5f, fill(ink))
            body(Path().apply { moveTo(cx - 25f, 101f); quadTo(cx, 107f, cx + 25f, 101f); quadTo(cx + 20f, 117f, cx, 117f); quadTo(cx - 20f, 117f, cx - 25f, 101f); close() }, if (on) ink else dim)
        }

    // ---- Levels -----------------------------------------------------------------------------

    fun volume(d: MoldData): Float = if (d.preview) .68f else d.context.getSystemService(AudioManager::class.java)?.let {
        it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    } ?: 0f
    private fun brightness(d: MoldData): Float = if (d.preview) .68f else WidgetActions.brightness(d.context)

    private fun Pen.plus(x: Float, y: Float, color: Int, up: Boolean) { line(x - 4.6f, y, x + 4.6f, y, color, 2f); if (up) line(x, y - 4.6f, x, y + 4.6f, color, 2f) }

    private fun lying(label: Int, down: String, up: String, read: (MoldData) -> Float) = Mold(180f, 80f, Cuts.pill, flood = true, name = label, zones = listOf(
        Zone(0f, 0f, 90f, 80f) { d, _ -> WidgetActions.intent(d.context, down) }, Zone(90f, 0f, 180f, 80f) { d, _ -> WidgetActions.intent(d.context, up) },
    )) {
        val v = read(d); flood(v)
        // The words stand in the lit part, right behind its edge.
        val inside = v > .55f; val col = if (inside) onAcc else ink; val x = if (inside) 180 * v - 6 else 180 * v + 10; val side = if (inside) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.LEFT
        text(d.s(label), if (v > .85f) 148f else x, 30f, 11.5f, col, 700, side, 62f); text("${Math.round(v * 100)}%", if (v > .85f) 148f else x, 47f, 20f, col, 700, side, 62f)
        plus(19f, cy, if (v > .13f) onAcc else ink, false); plus(161f, cy, if (v > .9f) onAcc else ink, true)
    }
    private fun standing(label: Int, down: String, up: String, read: (MoldData) -> Float) = Mold(70f, 152f, Cuts.pill, flood = true, name = label, zones = listOf(
        Zone(0f, 0f, 70f, 76f) { d, _ -> WidgetActions.intent(d.context, up) }, Zone(0f, 76f, 70f, 152f) { d, _ -> WidgetActions.intent(d.context, down) },
    )) { val v = read(d); reading(d.s(label), v); plus(cx, 14f, if (v > .91f) onAcc else ink, true); plus(cx, 135f, if (v > .1f) onAcc else ink, false) }

    private val modes = listOf(Triple(AudioManager.RINGER_MODE_SILENT, R.drawable.symf_volume_off, R.string.mold_silent), Triple(AudioManager.RINGER_MODE_VIBRATE, R.drawable.symf_vibration, R.string.mold_set_vibrate), Triple(AudioManager.RINGER_MODE_NORMAL, R.drawable.symf_volume_up, R.string.mold_ring))
    private fun Pen.mode() = modes.indexOfFirst { it.first == (if (d.preview) AudioManager.RINGER_MODE_VIBRATE else RingerReceiver.current(d.context)) }.coerceAtLeast(0)
    private fun ring(i: Int): (MoldData, Int) -> android.app.PendingIntent? = { d, _ -> RingerReceiver.intent(d.context, modes[i].first) }

    val levels = listOf(
        lying(R.string.mold_volume, WidgetActions.VOLUME_DOWN, WidgetActions.VOLUME_UP, ::volume),
        standing(R.string.mold_volume, WidgetActions.VOLUME_DOWN, WidgetActions.VOLUME_UP, ::volume),
        lying(R.string.mold_brightness, WidgetActions.LIGHT_DOWN, WidgetActions.LIGHT_UP, ::brightness),
        standing(R.string.mold_brightness, WidgetActions.LIGHT_DOWN, WidgetActions.LIGHT_UP, ::brightness),
        // The knob that chooses between silent, vibrate and ring.
        Mold(160f, 70f, Cuts.pill, name = R.string.mold_ringer, zones = (0..2).map { i -> Zone(i * 53.3f, 0f, (i + 1) * 53.3f, 70f, ring(i)) }) {
            val on = mode(); d.said += d.s(modes[on].third)
            for (i in 0..2) { val x = 35f + i * 45f; if (i == on) { disc(x, cy, 26f, acc); icon(modes[i].second, x, cy, 25f, onAcc) } else c.drawCircle(x, cy, 3f, fill(dim)) }
        },
        Mold(66f, 152f, Cuts.pill, name = R.string.mold_ringer, zones = (0..2).map { i -> Zone(0f, i * 50.6f, 66f, (i + 1) * 50.6f, ring(i)) }) {
            val on = mode(); d.said += d.s(modes[on].third)
            for (i in 0..2) { val y = 33f + i * 43f; if (i == on) { disc(cx, y, 25f, acc); icon(modes[i].second, cx, y, 24f, onAcc) } else c.drawCircle(cx, y, 3f, fill(dim)) }
        },
        Mold(152f, 152f, name = R.string.mold_ringer, zones = listOf(Zone(0f, 0f, 152f, 152f) { d, _ -> RingerReceiver.intent(d.context, modes[(modes.indexOfFirst { it.first == RingerReceiver.current(d.context) } + 1) % 3].first) })) {
            val on = mode(); disc(cx, 58f, 34.5f, acc); icon(modes[on].second, cx, 58f, 32f, onAcc); text(d.s(modes[on].third), cx, 108f, 13f, weight = 600)
            var x = cx - 17f
            for (i in 0..2) if (i == on) { rr(x, 122.6f, x + 15f, 127.8f, 2.6f, acc); x += 20f } else { c.drawCircle(x + 2.6f, 125.2f, 2.6f, fill(ink)); x += 9.6f }
        },
        Mold(152f, 152f, name = R.string.mold_ringer, zones = listOf(Zone(8f, 8f, 76f, 144f, ring(2)), Zone(76f, 8f, 144f, 76f, ring(1)), Zone(76f, 76f, 144f, 144f, ring(0)))) {
            val on = mode(); d.said += d.s(modes[on].third)
            for ((i, b) in listOf(2 to RectF(14f, 13f, 69f, 138f), 1 to RectF(82f, 13f, 138f, 69f), 0 to RectF(82f, 82f, 138f, 138f))) {
                rr(b.left, b.top, b.right, b.bottom, 28f, if (i == on) acc else well); icon(modes[i].second, b.centerX(), b.centerY(), 30f, if (i == on) onAcc else ink)
            }
        },
    )
}

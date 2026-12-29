package com.shortcutalter.app.widget.glass.mold

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.view.Display
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassSlab
import com.shortcutalter.app.widget.glass.WidgetActions
import java.util.Locale

/** The battery in twenty faces, and what else the phone can say about itself. */
internal object DeviceMolds {
    private fun Pen.state() = d.s(if (d.charging) R.string.glass_system_charging else R.string.glass_system_on_battery)
    private val Pen.percent get() = "${d.level}%"
    private fun Pen.word() = d.s(R.string.glass_system_battery)

    /** "3 h 14 min", where Android knows how long is left to charge. */
    private fun Pen.left(): String? = timeToFull(d)?.let { d.s(R.string.mold_to_full, it) }
    private fun timeToFull(d: MoldData): String? {
        val ms = if (Build.VERSION.SDK_INT >= 28 && d.charging) d.context.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() ?: -1 else -1
        return if (ms <= 0) null else span(d, ms)
    }
    private fun span(d: MoldData, ms: Long): String {
        val m = ms / 60_000
        return when { m >= 1440 -> d.s(R.string.mold_d_h, m / 1440, m % 1440 / 60); m >= 60 -> d.s(R.string.mold_h_m, m / 60, m % 60); else -> d.s(R.string.mold_m, m) }
    }

    private val cell: (Float, Float) -> Path = { w, h ->
        GlassSlab.melt(w * .02f, Path().apply { addRoundRect(RectF(0f, h * .05f, w, h), w * .17f, w * .17f, Path.Direction.CW) }, Path().apply { addRoundRect(RectF(w * .3f, 0f, w * .7f, h * .2f), w * .08f, w * .08f, Path.Direction.CW) })
    }
    private val lying: (Float, Float) -> Path = { w, h ->
        GlassSlab.melt(h * .02f, Path().apply { addRoundRect(RectF(0f, 0f, w * .95f, h), h * .17f, h * .17f, Path.Direction.CW) }, Path().apply { addRoundRect(RectF(w * .8f, h * .32f, w, h * .68f), h * .08f, h * .08f, Path.Direction.CW) })
    }

    val battery = listOf(
        Mold(152f, 152f) {
            text(word(), cx, 17f, 14f, weight = 500); arc(cx, 77f, 41f, 0f, 360f, accOff, 8f); arc(cx, 77f, 41f, -90f, 360f * d.charge, acc, 8f)
            text(percent, cx, 77f, 24f, weight = 600, maxW = 66f); text(left() ?: state(), cx, 138f, 10f, weight = 500)
        },
        Mold(152f, 152f) { text(word(), cx, 28f, 12.5f, weight = 500); text(percent, cx, 59f, 41f, acc, 700); text(left() ?: state(), cx, 91f, 11.5f, weight = 500); capsule(15f, 110f, 139f, 140f, d.charge) },
        // It smiles as long as there is something to smile about.
        Mold(152f, 152f) {
            text(percent, cx, 29f, 24f, acc, 700); text(state(), cx, 49f, 14f, weight = 500)
            val x = cx; val y = 121f; val r = 46f
            arc(x, y, r, 180f, 180f, accOff, 9f); arc(x, y, r, 180f, 180f * d.charge, acc, 9f)
            for (s in listOf(-1, 1)) { c.save(); c.clipRect(x + s * 18f - 9f, y - 10f, x + s * 18f + 9f, y - 2f); c.drawCircle(x + s * 18f, y - 2f, 7.5f, fill(acc)); c.restore() }
            val m = ((d.charge - .15f) / .35f).coerceIn(-1f, 1f)
            c.drawPath(Path().apply { moveTo(x - 20f, y + 9f - m * 3); quadTo(x, y + 9f + m * 23f, x + 20f, y + 9f - m * 3) }, stroke(acc, 7f))
        },
        Mold(152f, 68f, Cuts.slim) {
            arc(38f, cy, 22.5f, 0f, 360f, well, 7f); arc(38f, cy, 22.5f, -90f, 360 * d.charge, acc, 7f); icon(R.drawable.symf_battery_full, 38f, cy, 24f)
            text(percent, 106f, 27f, 29f, acc, 700, maxW = 72f); text(word(), 106f, 49f, 13f, weight = 500, maxW = 72f)
        },
        Mold(152f, 152f) {
            text(percent, cx, 29f, 34f, weight = 500); text(word(), cx, 51f, 9.5f, dim, 500)
            val p = Path().apply { addRoundRect(RectF(12f, 69f, 140f, 139f), 15f, 15f, Path.Direction.CW) }
            c.drawPath(p, fill(accOff)); c.save(); c.clipRect(0f, 0f, 12f + 128f * d.charge, h); body(p, acc); c.restore()
        },
        Mold(152f, 152f) { dots(29f, 29f, 23.5f, 23.5f, 11.4f, 5, 25, Math.round(d.charge * 25), acc) },
        Mold(152f, 152f) {
            left(percent, 16f, 30f, 25f, acc, 700); left(state(), 16f, 51f, 14f, weight = 500)
            val p = Cuts.heart(72f, 66f).apply { offset(70f, 75f) }
            c.drawPath(p, fill(accOff)); c.save(); c.clipRect(0f, 75f + 66f * (1 - d.charge), w, h); body(p, acc); c.restore()
        },
        Mold(70f, 152f, cell, flood = true) { flood(d.charge * .95f, standing = true); if (d.level < 99) text(percent, cx, if (d.charge > .3f) 136f - 0f else 60f, 17f, if (d.charge > .3f) onAcc else ink, 700) },
        Mold(180f, 82f, lying, flood = true) { flood(d.charge * .95f) },
        Mold(152f, 152f) {
            icon(R.drawable.symf_battery_full, 24f, 25f, 29f, acc); left(percent, 14f, 111f, 19f, acc, 700, 58f); left(state(), 14f, 130f, 12.5f, dim, 500, 60f)
            gloss(78f, 11f, 142f, 141f, 11f)
            for (i in 0 until 5) { val t = 19f + i * 23.4f; val part = (d.charge * 5 - (4 - i)).coerceIn(0f, 1f); rr(85f, t, 135f, t + 18.5f, 4f, accOff); if (part > .02f) rr(85f, t, 85f + 50f * maxOf(part, .12f), t + 18.5f, 4f, acc) }
        },
        Mold(152f, 68f, Cuts.slim) { text(percent, cx, 20f, 15f, weight = 600); text(state(), cx, 37f, 13.5f, dim, 500); bar(17f, 52f, 136f, 55.6f, d.charge) },
        Mold(152f, 152f) {
            icon(R.drawable.symf_bolt, cx, 28f, 34f, acc); text("$percent ${state()}", cx, 58f, 12f, weight = 700, maxW = 124f)
            gloss(13f, 75f, 139f, 141f, 10f)
            for (i in 0 until 5) { val l = 22f + i * 22.4f; val part = (d.charge * 5 - i).coerceIn(0f, 1f); rr(l, 83f, l + 18f, 133f, 4f, accOff); if (part > .02f) rr(l, 133f - 50f * maxOf(part, .15f), l + 18f, 133f, 4f, acc) }
        },
        Mold(152f, 152f) {
            icon(R.drawable.symf_bolt, 24f, 26f, 24f, acc); left(percent, 14f, 98f, 36f, weight = 700, maxW = 104f); left(state(), 16f, 121f, 11.5f, weight = 500, maxW = 104f); left(left() ?: "", 16f, 135f, 9f, weight = 500, maxW = 104f)
            rr(128.5f, 14f, 135.5f, 138f, 3.5f, accOff); rr(128.5f, 138f - 124f * d.charge, 135.5f, 138f, 3.5f, acc)
        },
        Mold(152f, 152f) {
            rr(16f, 15f, 35f, 136f, 9.5f, accOff); rr(16f, 136f - 121f * maxOf(d.charge, .16f), 35f, 136f, 9.5f, acc)
            right(word(), 138f, 27f, 17.5f, weight = 700, maxW = 92f); right(state(), 138f, 44f, 12f, dim, 500, 92f); right(percent, 138f, 118f, 34f, weight = 700, maxW = 92f)
        },
        Mold(152f, 152f) { dots(20.5f, 20.5f, 12.33f, 12.33f, 5.8f, 10, 100, d.level, acc) },
        Mold(300f, 146f) { left(percent, 22f, 32f, 19f, weight = 600); left(state(), 22f, 51f, 12f, weight = 500); dots(29f, 77f, 12.74f, 12.6f, 5.7f, 20, 100, d.level, acc) },
        Mold(152f, 152f) { icon(R.drawable.symf_bolt, cx, 34f, 44f, acc); text(percent, cx, 79f, 40f, weight = 600); for (i in 0 until 6) c.drawCircle(24f + i * 20.8f, 120f, 7.6f, fill(if (d.charge * 6 > i + .3f) acc else accOff)) },
        Mold(152f, 152f) { left(word(), 15f, 25f, 15f, weight = 600, maxW = 76f); right(percent, 137f, 27f, 16f, weight = 600); dots(20f, 51f, 22.4f, 19.6f, 5f, 6, 30, Math.round(d.charge * 30)) },
        Mold(180f, 80f, Cuts.pill, flood = true) {
            flood(d.charge); val far = d.charge < .55f; val x = if (far) 180f * d.charge + 8f else 180f * d.charge - 7f; val col = if (far) ink else onAcc
            text(word(), x, 29f, 14f, col, 700, if (far) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT, 84f); text(percent, x, 50f, 23f, col, 700, if (far) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT, 84f)
        },
        Mold(70f, 152f, Cuts.pill, flood = true) { reading(word(), d.charge) },
    )

    /** The words of a standing capsule: in the lit part while it is tall enough, else above it. */
    fun Pen.reading(title: String, part: Float) {
        flood(part, standing = true)
        val top = h * (1 - part); val inside = part > .42f
        val y = if (inside) maxOf(top + 14f, 34f) else top - 30f
        text(title, cx, y, 11f, if (inside) onAcc else ink, 700, maxW = 54f); text("${Math.round(part * 100)}%", cx, y + 17f, 19f, if (inside) onAcc else ink, 700, maxW = 54f)
    }

    // ---- What the phone is ------------------------------------------------------------------

    private fun gauge(d: MoldData, key: String) = d.context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(key, 0) ?: 0
    private fun gb(b: Double): String = String.format(Locale.US, if (b >= 1e10) "%.0f" else "%.1f", b / 1e9)
    private fun memory(d: MoldData) = ActivityManager.MemoryInfo().also { d.context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it) }
    private fun disk() = StatFs(Environment.getDataDirectory().path)
    private fun screen(d: MoldData): Display? = d.context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
    private fun net(d: MoldData) = d.context.getSystemService(ConnectivityManager::class.java)
    private fun size(d: MoldData, b: Long) = d.plain(android.text.format.Formatter.formatShortFileSize(d.context, b))

    private fun Pen.fact(name: Int, draw: MoldData.() -> String) {
        val v = runCatching { d.draw() }.getOrDefault("--"); d.said += d.s(name)
        text(v, cx, cy, 21f, weight = 600, maxW = 126f)
    }
    private fun info(name: Int, value: MoldData.() -> String) = Mold(152f, 72.6f, Cuts.slim, name = name) { fact(name, value) }

    private fun dotted(name: Int, reading: MoldData.() -> Pair<String, Float>) = Mold(152f, 152f, name = name) {
        val (v, part) = runCatching { d.reading() }.getOrDefault("--" to 0f)
        left(d.s(name), 18f, 25f, 15.5f, acc, 600, 68f); right(v, 136f, 25f, 16f, weight = 700, maxW = 56f)
        dots(23f, 50f, 21.3f, 19f, 6.4f, 6, 30, Math.round(part * 30))
    }

    val info = listOf(
        dotted(R.string.mold_ram) { memory(this).let { m -> (1 - m.availMem.toFloat() / m.totalMem.coerceAtLeast(1)).let { "${Math.round(it * 100)}%" to it } } },
        dotted(R.string.mold_storage) { disk().let { s -> (1 - s.availableBytes.toFloat() / s.totalBytes.coerceAtLeast(1)).let { "${Math.round(it * 100)}%" to it } } },
        dotted(R.string.mold_heat) { gauge(this, BatteryManager.EXTRA_TEMPERATURE).let { "${it / 10}°" to (it / 500f).coerceIn(0f, 1f) } },
        Mold(152f, 152f, name = R.string.mold_volume, zones = listOf(
            Zone(0f, 112f, 76f, 152f) { m, _ -> WidgetActions.intent(m.context, WidgetActions.VOLUME_DOWN) }, Zone(76f, 112f, 152f, 152f) { m, _ -> WidgetActions.intent(m.context, WidgetActions.VOLUME_UP) },
        )) {
            val v = SwitchMolds.volume(d)
            left(d.s(R.string.mold_volume), 27f, 27f, 13f, acc, 600, 58f); right("${Math.round(v * 100)}%", 121f, 27f, 14.5f, weight = 700, maxW = 48f)
            dots(32f, 48f, 17f, 15.4f, 5.2f, 6, 30, Math.round(v * 30))
            for ((l, plus) in listOf(17f to false, 100f to true)) { rr(l, 131f, l + 35f, 146f, 7.5f, acc); line(l + 14.5f, 138.5f, l + 20.5f, 138.5f, onAcc, 1.7f); if (plus) line(l + 17.5f, 135.5f, l + 17.5f, 141.5f, onAcc, 1.7f) }
        },
        info(R.string.mold_i_heat) { String.format(Locale.US, "%.0f° C", gauge(this, BatteryManager.EXTRA_TEMPERATURE) / 10f) },
        info(R.string.mold_i_volt) { String.format(Locale.US, "%.2f V", gauge(this, BatteryManager.EXTRA_VOLTAGE) / 1000f) },
        info(R.string.mold_i_chip) { (if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeIf { it != Build.UNKNOWN } else null) ?: Build.HARDWARE },
        info(R.string.mold_i_power) {
            when (gauge(this, BatteryManager.EXTRA_PLUGGED)) { BatteryManager.BATTERY_PLUGGED_AC -> s(R.string.glass_system_charging) + " · AC"; BatteryManager.BATTERY_PLUGGED_USB -> s(R.string.glass_system_charging) + " · USB"; BatteryManager.BATTERY_PLUGGED_WIRELESS -> s(R.string.mold_wireless); else -> s(R.string.glass_system_on_battery) }
        },
        info(R.string.mold_i_data) { s(R.string.mold_mobile, size(this, (android.net.TrafficStats.getMobileRxBytes() + android.net.TrafficStats.getMobileTxBytes()).coerceAtLeast(0))) },
        info(R.string.mold_i_ip) { net(this)?.let { it.getLinkProperties(it.activeNetwork) }?.linkAddresses?.map { it.address }?.firstOrNull { it is java.net.Inet4Address }?.hostAddress ?: s(R.string.mold_offline) },
        info(R.string.mold_i_boot) { ((System.currentTimeMillis() - (SystemClock.elapsedRealtime())) / 1).let { at -> plain(android.text.format.DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()) } },
        info(R.string.mold_i_name) { android.provider.Settings.Global.getString(context.contentResolver, "device_name")?.takeIf { it.isNotBlank() } ?: Build.MODEL },
        info(R.string.mold_i_net) {
            val caps = net(this)?.let { it.getNetworkCapabilities(it.activeNetwork) }
            when { caps == null -> s(R.string.mold_offline); caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"; caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> s(R.string.mold_set_data); else -> s(R.string.mold_online) }
        },
        info(R.string.mold_i_os) { "Android ${Build.VERSION.RELEASE}" },
        info(R.string.mold_ram) { memory(this).let { "${gb((it.totalMem - it.availMem).toDouble())}/${gb(it.totalMem.toDouble())} GB" } },
        info(R.string.mold_i_hz) { "${Math.round(screen(this)?.refreshRate ?: 60f)} Hz" },
        info(R.string.mold_i_px) { screen(this)?.mode.let { m -> "${m?.physicalWidth}×${m?.physicalHeight}" } },
        info(R.string.mold_storage) { disk().let { "${gb((it.totalBytes - it.availableBytes).toDouble())}/${gb(it.totalBytes.toDouble())} GB" } },
        info(R.string.mold_i_free) { s(R.string.glass_system_storage_free, size(this, disk().availableBytes)) },
        info(R.string.mold_i_full) { timeToFull(this)?.let { s(R.string.mold_to_full, it) } ?: "$level% ${s(if (charging) R.string.glass_system_charging else R.string.glass_system_on_battery)}" },
        info(R.string.mold_i_up) { s(R.string.mold_uptime, span(this, SystemClock.elapsedRealtime())) },
    )
}

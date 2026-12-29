package com.shortcutalter.app.weather

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgetStore
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.weather.OpenMeteo
import com.shortcutalter.core.weather.TempUnit
import com.shortcutalter.core.weather.WeatherReport
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Forecast cache for the weather widgets and screen. Widgets only ever read the cache
 * (drawing must not block); a stale entry starts one background fetch, which re-draws the
 * weather widgets when it lands. Entries are keyed by place rounded to ~1 km, refreshed
 * every 30 minutes at most, and a failed fetch waits 10 minutes before trying again, so a
 * phone without internet never loops.
 */
object WeatherStore {
    const val FRESH_MS = 30 * 60_000L
    private const val RETRY_MS = 10 * 60_000L

    private val executor = Executors.newSingleThreadExecutor()
    private val running = AtomicBoolean(false)
    private val memory = HashMap<String, WeatherReport>()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)

    fun key(lat: Double, lon: Double) = String.format(Locale.ROOT, "%.2f,%.2f", lat, lon)

    fun cached(context: Context, place: WidgetPlace): WeatherReport? {
        val key = key(place.lat, place.lon)
        synchronized(memory) { memory[key]?.let { return it } }
        val p = prefs(context)
        val body = p.getString("body.$key", null) ?: return null
        val at = p.getLong("at.$key", 0)
        return runCatching { OpenMeteo.parse(body, at) }.getOrNull()?.also { synchronized(memory) { memory[key] = it } }
    }

    fun isStale(report: WeatherReport?): Boolean =
        report == null || System.currentTimeMillis() - report.fetchedAtMs > FRESH_MS

    fun unit(context: Context): TempUnit =
        if (prefs(context).getBoolean("fahrenheit", Locale.getDefault().country == "US")) TempUnit.FAHRENHEIT else TempUnit.CELSIUS

    fun setFahrenheit(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("fahrenheit", on).apply()
        GlassWidgets.refreshKind(context, GlassWidgetKind.WEATHER)
    }

    /** Blocking fetch; returns the new report or null. Call off the main thread. */
    fun fetch(context: Context, place: WidgetPlace): WeatherReport? {
        val key = key(place.lat, place.lon)
        val p = prefs(context)
        p.edit().putLong("try.$key", System.currentTimeMillis()).apply()
        val connection = URL(OpenMeteo.url(place.lat, place.lon)).openConnection() as HttpURLConnection
        return runCatching {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("User-Agent", "Wamid-Android")
            if (connection.responseCode !in 200..299) return@runCatching null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val now = System.currentTimeMillis()
            val report = OpenMeteo.parse(body, now)
            p.edit().putString("body.$key", body).putLong("at.$key", now).apply()
            synchronized(memory) { memory[key] = report }
            fetchAir(place, key, p)
            report
        }.getOrNull().also { connection.disconnect() }
    }

    /** The air index is a second service; the forecast never waits for it or fails with it. */
    private fun fetchAir(place: WidgetPlace, key: String, p: android.content.SharedPreferences) {
        val connection = URL(OpenMeteo.airUrl(place.lat, place.lon)).openConnection() as HttpURLConnection
        runCatching {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "Wamid-Android")
            if (connection.responseCode in 200..299) OpenMeteo.parseAir(connection.inputStream.bufferedReader().use { it.readText() })?.let { p.edit().putInt("air.$key", it).apply() }
        }
        connection.disconnect()
    }

    fun airQuality(context: Context, place: WidgetPlace): Int? =
        prefs(context).getInt("air.${key(place.lat, place.lon)}", -1).takeIf { it >= 0 }

    /** Fetches, in the background, every placed weather widget's place whose forecast is
     * stale (and not tried in the last 10 minutes), then re-draws the weather widgets. */
    fun refreshWidgetsAsync(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        if (!running.compareAndSet(false, true)) return
        executor.execute {
            try {
                val ids = AppWidgetManager.getInstance(app)
                    .getAppWidgetIds(ComponentName(app, GlassWidgets.providerClass(GlassWidgetKind.WEATHER)))
                val store = GlassWidgetStore(app)
                val places = ids.map { WidgetPlace.resolve(app, store.get(it).cityId) }.distinctBy { key(it.lat, it.lon) }
                var changed = false
                places.forEach { place ->
                    val key = key(place.lat, place.lon)
                    val lastTry = prefs(app).getLong("try.$key", 0)
                    val due = force || (isStale(cached(app, place)) && System.currentTimeMillis() - lastTry > RETRY_MS)
                    if (due && fetch(app, place) != null) changed = true
                }
                if (changed) GlassWidgets.refreshKind(app, GlassWidgetKind.WEATHER)
            } finally {
                running.set(false)
            }
        }
    }

    /** Background fetch for one place (the customizer / weather screen), then [done] on
     * the fetching thread with the result. */
    fun fetchAsync(context: Context, place: WidgetPlace, done: (WeatherReport?) -> Unit) {
        val app = context.applicationContext
        executor.execute {
            val report = fetch(app, place)
            if (report != null) GlassWidgets.refreshKind(app, GlassWidgetKind.WEATHER)
            done(report)
        }
    }
}

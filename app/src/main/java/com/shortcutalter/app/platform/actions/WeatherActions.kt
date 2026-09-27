package com.shortcutalter.app.platform.actions

import com.shortcutalter.core.engine.JsonValue
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.engine.Value
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Weather via Open-Meteo (open-meteo.com) — chosen specifically because it needs no
 * API key, no signup, and no account of any kind (free for non-commercial use under
 * its fair-use policy). Every other mainstream provider needs a registered API key
 * from a service that in turn needs an account, which is exactly what blocked this
 * action for this repo's owner (see GitHub issue #3: Google Cloud-style account
 * creation isn't available from every country) — Open-Meteo sidesteps that class of
 * problem entirely, for anyone.
 *
 * Same HTTP-fetch shape as `WebActions.getContents` (plain `HttpURLConnection`, no
 * new dependency), reusing `JsonValue` (Phase 6) to turn the response straight into
 * `Value.Dictionary`/`Value.ListValue` — no per-field parsing code needed.
 */
object WeatherActions {

    val current = actionHandler(
        ActionDefinition(
            "weather.current", "Get Current Weather", ActionCategory.WEB,
            "Fetches the current weather for a latitude/longitude, as a dictionary (temperature/humidity/wind_speed/condition).",
            listOf(
                ParamSpec("latitude", "Latitude", default = "{{input}}"),
                ParamSpec("longitude", "Longitude"),
            ),
        ),
    ) { input, _ ->
        val lat = input.number("latitude")
        val lng = input.number("longitude")
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng" +
            "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m&timezone=auto"
        val current = fetchField(url, "current")
        val code = current["weather_code"]?.asNumber()?.toInt() ?: -1
        Value.Dictionary(
            mapOf(
                "temperature" to (current["temperature_2m"] ?: Value.Empty),
                "humidity" to (current["relative_humidity_2m"] ?: Value.Empty),
                "wind_speed" to (current["wind_speed_10m"] ?: Value.Empty),
                "condition" to Value.Text(WeatherCodes.describe(code)),
            ),
        )
    }

    val forecast = actionHandler(
        ActionDefinition(
            "weather.forecast", "Get Weather Forecast", ActionCategory.WEB,
            "Fetches a multi-day forecast for a latitude/longitude, as a list of dictionaries (date/high/low/condition).",
            listOf(
                ParamSpec("latitude", "Latitude", default = "{{input}}"),
                ParamSpec("longitude", "Longitude"),
                ParamSpec("days", "Days", ParamKind.NUMBER, "7"),
            ),
        ),
    ) { input, _ ->
        val lat = input.number("latitude")
        val lng = input.number("longitude")
        val days = input.int("days").coerceIn(1, 16)
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code&timezone=auto&forecast_days=$days"
        val daily = fetchField(url, "daily")
        val dates = daily.listOrEmpty("time")
        val highs = daily.listOrEmpty("temperature_2m_max")
        val lows = daily.listOrEmpty("temperature_2m_min")
        val codes = daily.listOrEmpty("weather_code")

        Value.ListValue(
            dates.indices.map { i ->
                Value.Dictionary(
                    mapOf(
                        "date" to dates[i],
                        "high" to highs.getOrElse(i) { Value.Empty },
                        "low" to lows.getOrElse(i) { Value.Empty },
                        "condition" to Value.Text(WeatherCodes.describe(codes.getOrNull(i)?.asNumber()?.toInt() ?: -1)),
                    ),
                )
            },
        )
    }

    private fun Map<String, Value>.listOrEmpty(key: String): List<Value> = (this[key] as? Value.ListValue)?.items.orEmpty()

    private suspend fun fetchField(url: String, field: String): Map<String, Value> = withContext(Dispatchers.IO) {
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ShortcutException("\"$url\" isn't a valid request")
        }
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            val ok = connection.responseCode in 200..299
            val text = (if (ok) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (!ok) throw ShortcutException("Weather request failed (HTTP ${connection.responseCode}): ${text.take(200)}")
            val parsed = JsonValue.parse(text) as? Value.Dictionary
                ?: throw ShortcutException("Couldn't read the weather response")
            (parsed.entries[field] as? Value.Dictionary)?.entries
                ?: throw ShortcutException("Couldn't read the weather response")
        } catch (e: UnknownHostException) {
            // DNS resolution failing is the clearest signal HttpURLConnection gives for
            // "this device has no working internet connection" — surfaced as its own,
            // plain-language message instead of the raw exception text, which is
            // exactly the kind of interactive feedback ("no internet") a shortcut
            // should be able to react to.
            throw ShortcutException("No internet connection")
        } catch (e: SocketTimeoutException) {
            throw ShortcutException("The weather service didn't respond in time")
        } catch (e: IOException) {
            throw ShortcutException("Couldn't reach the weather service: ${e.message}")
        } finally {
            connection.disconnect()
        }
    }

    val all = listOf(current, forecast)
}

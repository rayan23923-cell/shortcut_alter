package com.shortcutalter.app.weather

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.qibla.CityPickerDialog
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.weather.DayWeather
import com.shortcutalter.core.weather.WeatherCondition
import com.shortcutalter.core.weather.WeatherReport
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import com.shortcutalter.app.ui.theme.ScaledActivity
import com.shortcutalter.app.ui.theme.ScaledIcons

/** The full forecast, opened from a weather widget: now, the next hours, the week and
 * the details, over a sky that follows the weather. Always light text on the sky. */
class WeatherActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialCity = intent?.getStringExtra(EXTRA_CITY).orEmpty()
        setContent { WeatherScreen(initialCity, onBack = { finish() }) }
    }

    companion object {
        const val EXTRA_CITY = "city"
    }
}

private val White = Color.White
private val Dim = Color.White.copy(alpha = 0.72f)
private val Pane = Color.White.copy(alpha = 0.14f)

private fun skyColors(c: WeatherCondition?, day: Boolean): List<Color> = when {
    c == null -> listOf(Color(0xFF3D5368), Color(0xFF7890A6))
    c == WeatherCondition.STORM -> listOf(Color(0xFF2B2D42), Color(0xFF4A4E69))
    c == WeatherCondition.SNOW -> if (day) listOf(Color(0xFF8EA6C1), Color(0xFFBFCEDF)) else listOf(Color(0xFF2E3B52), Color(0xFF56657E))
    c == WeatherCondition.FOG -> listOf(Color(0xFF6F7C86), Color(0xFFA5AFB6))
    c == WeatherCondition.RAIN || c == WeatherCondition.DRIZZLE ->
        if (day) listOf(Color(0xFF41566A), Color(0xFF6E8396)) else listOf(Color(0xFF1E2833), Color(0xFF3A4A5A))
    c == WeatherCondition.CLOUDY -> if (day) listOf(Color(0xFF5F7387), Color(0xFF93A5B5)) else listOf(Color(0xFF232B36), Color(0xFF465363))
    day -> listOf(Color(0xFF2F6FD0), Color(0xFF74B4F5))
    else -> listOf(Color(0xFF0E1A2E), Color(0xFF2A4365))
}

@Composable
private fun WeatherScreen(initialCity: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var cityId by rememberSaveable { mutableStateOf(initialCity) }
    var picking by remember { mutableStateOf(false) }
    val place = remember(cityId) { WidgetPlace.resolve(context, cityId) }
    var report by remember(place) { mutableStateOf(WeatherStore.cached(context, place)) }
    var loading by remember { mutableStateOf(false) }
    val unit = remember { WeatherStore.unit(context) }
    val main = remember { Handler(Looper.getMainLooper()) }
    fun refresh() {
        loading = true
        WeatherStore.fetchAsync(context, place) { r -> main.post { loading = false; if (r != null) report = r } }
    }
    LaunchedEffect(place) { if (WeatherStore.isStale(report)) refresh() }
    val locale = Locale.getDefault()
    fun t(c: Double) = unit.format(c, locale)
    val r = report
    val cur = r?.current

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(skyColors(cur?.condition, cur?.isDay ?: true)))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = White) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { refresh() }, enabled = !loading) { Icon(Icons.Filled.Refresh, stringResource(R.string.weather_refresh), tint = White) }
            }
            TextButton(onClick = { picking = true }) {
                Text(place.name, color = White, fontSize = 26.sp, fontWeight = FontWeight.Medium)
            }
            if (r == null || cur == null) {
                Spacer(Modifier.height(40.dp))
                Text(stringResource(if (loading) R.string.weather_loading else R.string.weather_offline), color = Dim, textAlign = TextAlign.Center)
            } else {
                Text(t(cur.tempC), color = White, fontSize = 88.sp, fontWeight = FontWeight.Thin)
                Text(GlassWidgetRenderer.weatherConditionName(context, cur.condition), color = White, fontSize = 18.sp)
                r.today?.let { Text(stringResource(R.string.weather_hilo, t(it.maxC), t(it.minC)), color = Dim, fontSize = 15.sp) }
                Spacer(Modifier.height(20.dp))
                HourlyCard(r, ::t)
                Spacer(Modifier.height(12.dp))
                WeekCard(r, ::t)
                Spacer(Modifier.height(12.dp))
                DetailsGrid(r, ::t)
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.weather_attribution), color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
        }
    }
    if (picking) {
        CityPickerDialog(selected = cityId, onPick = { cityId = it; picking = false }, onDismiss = { picking = false })
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(SmoothCornerShape(22.dp)).background(Pane).padding(14.dp)) {
        Text(title, color = Dim, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun WeatherIcon(c: WeatherCondition, day: Boolean, size: Int) {
    val bmp = remember(c, day) { WeatherArt.icon(c, day, 144).asImageBitmap() }
    ScaledIcons { Image(bmp, null, Modifier.size(size.dp)) }
}

@Composable
private fun HourlyCard(r: WeatherReport, t: (Double) -> String) {
    val context = LocalContext.current
    val fmt = DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "HH" else "h a", Locale.getDefault())
    Panel(stringResource(R.string.weather_hourly)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            items(r.nextHours(24)) { h ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (h == r.nextHours(1).firstOrNull()) stringResource(R.string.weather_now) else h.time.format(fmt), color = Dim, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    WeatherIcon(h.condition, h.isDay, 28)
                    Spacer(Modifier.height(6.dp))
                    Text(t(h.tempC), color = White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun WeekCard(r: WeatherReport, t: (Double) -> String) {
    val days = r.days
    val lo = days.minOfOrNull { it.minC } ?: 0.0
    val hi = days.maxOfOrNull { it.maxC } ?: 1.0
    Panel(stringResource(R.string.weather_week)) {
        days.forEachIndexed { i, d -> DayRow(i, d, lo, hi, if (i == 0) r.current.tempC else null, t) }
    }
}

@Composable
private fun DayRow(i: Int, d: DayWeather, lo: Double, hi: Double, now: Double?, t: (Double) -> String) {
    val name = if (i == 0) stringResource(R.string.weather_today) else d.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = White, fontSize = 15.sp, modifier = Modifier.width(92.dp), maxLines = 1)
        Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            WeatherIcon(d.condition, true, 24)
            val rain = d.rainChance
            if (rain != null && rain >= 30) Text("$rain%", color = Color(0xFF9FD3FF), fontSize = 10.sp)
        }
        Text(t(d.minC), color = Dim, fontSize = 15.sp, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
        Canvas(Modifier.weight(1f).height(6.dp).padding(horizontal = 8.dp)) {
            val span = (hi - lo).coerceAtLeast(1.0)
            fun x(v: Double) = (((v - lo) / span).toFloat().coerceIn(0f, 1f)) * size.width
            val rr = CornerRadius(size.height / 2, size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = rr)
            val x0 = x(d.minC)
            val x1 = x(d.maxC).coerceAtLeast(x0 + size.height)
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFF6CC6E8), Color(0xFFF2CE5C), Color(0xFFF59E4C)), 0f, size.width),
                topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height), cornerRadius = rr,
            )
            if (now != null) drawCircle(Color.White, size.height * 0.9f, Offset(x(now), size.height / 2))
        }
        Text(t(d.maxC), color = White, fontSize = 15.sp, modifier = Modifier.width(40.dp))
    }
}

@Composable
private fun DetailsGrid(r: WeatherReport, t: (Double) -> String) {
    val today = r.today
    val time = DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a", Locale.getDefault())
    val cells = listOf(
        stringResource(R.string.weather_feels) to t(r.current.feelsC),
        stringResource(R.string.weather_humidity) to "${r.current.humidity}%",
        stringResource(R.string.weather_wind) to stringResource(R.string.weather_wind_value, r.current.windKmh.roundToInt()),
        stringResource(R.string.weather_uv) to (today?.uvMax?.roundToInt()?.toString() ?: "–"),
        stringResource(R.string.weather_sunrise) to (today?.sunrise?.format(time) ?: "–"),
        stringResource(R.string.weather_sunset) to (today?.sunset?.format(time) ?: "–"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (label, value) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Pane).padding(14.dp)) {
                        Text(label, color = Dim, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(value, color = White, fontSize = 24.sp, fontWeight = FontWeight.Light)
                    }
                }
            }
        }
    }
}

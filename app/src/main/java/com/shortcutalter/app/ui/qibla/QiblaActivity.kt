package com.shortcutalter.app.ui.qibla

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.ui.theme.HairlineDivider
import com.shortcutalter.app.ui.theme.GlassCard
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import com.shortcutalter.app.widget.glass.WidgetCities
import com.shortcutalter.app.widget.glass.WidgetPlace
import com.shortcutalter.core.prayer.Qibla
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.shortcutalter.app.ui.theme.ScaledActivity

/** Live Qibla compass (opened from the Qibla widget or the More tab). Uses the rotation
 * vector sensor at UI rate only while visible; the widget itself is a static dial. */
class QiblaActivity : ScaledActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShortcutAlterApp).container
        val initialCity = intent?.getStringExtra(EXTRA_CITY).orEmpty()
        setContent {
            val themeMode by container.themeStore.mode.collectAsStateWithLifecycle()
            ShortcutAlterTheme(mode = themeMode) {
                QiblaScreen(initialCity, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_CITY = "city"
    }
}

/** Device heading in degrees from north, smoothed; null when there's no compass. */
@Composable
private fun rememberHeading(): Float? {
    val context = LocalContext.current
    var heading by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(Unit) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val matrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, orientation)
                val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360) % 360).toFloat()
                val prev = heading
                heading = if (prev == null) deg else {
                    // Low-pass across the 0/360 seam.
                    val diff = ((deg - prev + 540) % 360) - 180
                    (prev + diff * 0.15f + 360) % 360
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensors.unregisterListener(listener) }
    }
    return heading
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QiblaScreen(initialCity: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var cityId by rememberSaveable { mutableStateOf(initialCity) }
    var picking by remember { mutableStateOf(false) }
    val place = remember(cityId) { WidgetPlace.resolve(context, cityId) }
    val bearing = remember(place) { Qibla.bearing(place.lat, place.lon) }
    val points = stringArrayResource(R.array.compass_points)
    val heading = rememberHeading()
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface

    // Unwrap the dial rotation so it never spins the long way round at north.
    val unwrapped = remember { floatArrayOf(0f) }
    val target = -(heading ?: 0f)
    unwrapped[0] += ((target - unwrapped[0] + 540) % 360) - 180
    val dialRotation by animateFloatAsState(unwrapped[0], label = "dial")
    val aligned = heading != null && kotlin.math.abs(((bearing - heading + 540) % 360) - 180) < 4

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.qibla_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth(0.82f).aspectRatio(1f)) {
                        val c = Offset(size.width / 2, size.height / 2)
                        val r = size.minDimension / 2 * 0.92f
                        rotate(dialRotation, c) {
                            drawCircle(ink.copy(alpha = 0.25f), r, c, style = Stroke(2.dp.toPx()))
                            for (i in 0 until 72) {
                                val a = Math.toRadians(i * 5.0)
                                val major = i % 18 == 0
                                val len = if (major) 16.dp.toPx() else if (i % 6 == 0) 10.dp.toPx() else 5.dp.toPx()
                                val o = r - 6.dp.toPx()
                                drawLine(
                                    ink.copy(alpha = if (major) 1f else 0.45f),
                                    Offset(c.x + o * sin(a).toFloat(), c.y - o * cos(a).toFloat()),
                                    Offset(c.x + (o - len) * sin(a).toFloat(), c.y - (o - len) * cos(a).toFloat()),
                                    strokeWidth = if (major) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round,
                                )
                            }
                            // North marker
                            val n = Path().apply {
                                moveTo(c.x, c.y - r + 26.dp.toPx())
                                lineTo(c.x - 7.dp.toPx(), c.y - r + 40.dp.toPx())
                                lineTo(c.x + 7.dp.toPx(), c.y - r + 40.dp.toPx())
                                close()
                            }
                            drawPath(n, Color(0xFFD0714F))
                            // Qibla needle
                            rotate(bearing.toFloat(), c) {
                                val needle = Path().apply {
                                    moveTo(c.x, c.y - r + 52.dp.toPx())
                                    lineTo(c.x - 9.dp.toPx(), c.y)
                                    lineTo(c.x, c.y + 22.dp.toPx())
                                    lineTo(c.x + 9.dp.toPx(), c.y)
                                    close()
                                }
                                drawPath(needle, if (aligned) Color(0xFF7E9F86) else accent)
                                val k = 9.dp.toPx()
                                drawRect(
                                    if (aligned) Color(0xFF7E9F86) else accent,
                                    topLeft = Offset(c.x - k, c.y - r + 26.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size(2 * k, 2 * k),
                                )
                            }
                        }
                        drawCircle(ink, 5.dp.toPx(), c)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("${bearing.roundToInt()}°", fontSize = 40.sp, fontWeight = FontWeight.Light)
                    Text(
                        "${points[Qibla.compassPoint(bearing)]} · ${stringResource(R.string.qibla_from_north)}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(
                            when {
                                heading == null -> R.string.qibla_no_sensor
                                aligned -> R.string.qibla_aligned
                                else -> R.string.qibla_hint
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (aligned) Color(0xFF7E9F86) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            GlassCard(Modifier.fillMaxWidth(), onClick = { picking = true }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, null, tint = accent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(place.name, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.qibla_change_city), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (picking) {
        CityPickerDialog(selected = cityId, onPick = { cityId = it; picking = false }, onDismiss = { picking = false })
    }
}

/** City list shared with the widget customizer. "" = the device's last known location. */
@Composable
fun CityPickerDialog(selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val arabic = java.util.Locale.getDefault().language == "ar"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.glass_config_city)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val rows = listOf("" to stringResource(R.string.glass_place_my_location)) +
                    WidgetCities.all.map { it.id to if (arabic) it.ar else it.en }
                rows.forEachIndexed { i, (id, name) ->
                    if (i > 0) HairlineDivider(inset = 8.dp)
                    Text(
                        name,
                        color = if (id == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (id == selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(id) }.padding(vertical = 12.dp, horizontal = 8.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

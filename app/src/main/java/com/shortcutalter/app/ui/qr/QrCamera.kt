package com.shortcutalter.app.ui.qr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.shortcutalter.app.R
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.core.qr.QrPayloadParser
import kotlinx.coroutines.delay
import kotlin.math.min

/** Brackets colour, like a phone camera's code highlight. */
private val Track = Color(0xFFFFD24A)

/**
 * Camera-app style scanner: a live full-screen preview (CameraX) read by on-device ML Kit,
 * which runs offline and needs no Play services. A detected code is tracked with animated
 * corner brackets and offered in a chip at the bottom ("Open example.com"); tapping the chip
 * opens it. Pinch to zoom and tap to focus come with CameraX's controller; the torch button
 * switches the flash.
 */
@Composable
internal fun QrCamera(onOpen: (String) -> Unit, onGallery: () -> Unit, onHistory: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    fun hasCamera() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(hasCamera()) }
    var asked by remember { mutableStateOf(false) }
    val gate = remember { (context.applicationContext as ShortcutAlterApp).container.permissionGate }

    LaunchedEffect(asked) {
        if (!granted) {
            // Our explanation first, then Android's camera dialog (Play disclosure rule).
            runCatching { gate.ensure("media.scan_qr") }
            granted = hasCamera()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            CameraWithTracking(onOpen)
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.qr_camera_needed), color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { asked = !asked }) { Text(stringResource(R.string.qr_allow_camera)) }
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                    }
                }) { Text(stringResource(R.string.permission_open_settings), color = Color.White) }
            }
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), onClick = onBack)
            Spacer(Modifier.weight(1f))
            RoundButton(Icons.Default.PhotoLibrary, stringResource(R.string.qr_scan_photo), onClick = onGallery)
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Default.History, stringResource(R.string.qr_history), onClick = onHistory)
        }
    }
}

@Composable
private fun CameraWithTracking(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    var torch by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(true) }
    var codes by remember { mutableStateOf<List<Pair<String, Rect>>>(emptyList()) }
    var shown by remember { mutableStateOf<String?>(null) }

    val controller = remember {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    DisposableEffect(owner) {
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build(),
        )
        val executor = ContextCompat.getMainExecutor(context)
        controller.setImageAnalysisAnalyzer(
            executor,
            MlKitAnalyzer(listOf(scanner), CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED, executor) { result ->
                codes = result.getValue(scanner).orEmpty().mapNotNull { b ->
                    val value = b.rawValue
                    val box = b.boundingBox
                    if (value.isNullOrEmpty() || box == null) null else value to box
                }
            },
        )
        controller.bindToLifecycle(owner)
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            scanner.close()
        }
    }

    LaunchedEffect(torch) { runCatching { controller.enableTorch(torch) } }
    LaunchedEffect(Unit) {
        // Flash availability is known once the camera is open.
        repeat(20) {
            controller.cameraInfo?.let { hasFlash = it.hasFlashUnit(); return@LaunchedEffect }
            delay(150)
        }
    }

    // The biggest code in view is the one tracked; the chip stays a moment after it leaves
    // the frame so it can still be tapped.
    val target = codes.maxByOrNull { it.second.width() * it.second.height() }
    LaunchedEffect(target?.first) {
        if (target != null) {
            if (shown != target.first) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            shown = target.first
        } else {
            delay(1500)
            shown = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    this.controller = controller
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        TrackingBrackets(target?.second)

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = shown != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                shown?.let { value -> CodeChip(value) { onOpen(value) } }
            }
            if (shown == null) {
                Text(
                    stringResource(R.string.qr_scan_prompt),
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            if (hasFlash) {
                RoundButton(
                    if (torch) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    stringResource(R.string.glass_torch),
                    active = torch,
                    size = 60,
                ) { torch = !torch }
            }
        }
    }
}

/** Corner brackets that glide to the tracked code (spring-animated), like a phone camera. */
@Composable
private fun TrackingBrackets(box: Rect?) {
    var last by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(box) { if (box != null) last = box }
    val r = box ?: last ?: return
    val spec = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)
    val l by animateFloatAsState(r.left.toFloat(), spec, label = "l")
    val t by animateFloatAsState(r.top.toFloat(), spec, label = "t")
    val rr by animateFloatAsState(r.right.toFloat(), spec, label = "r")
    val b by animateFloatAsState(r.bottom.toFloat(), spec, label = "b")
    val alpha by animateFloatAsState(if (box != null) 1f else 0f, label = "a")
    Canvas(Modifier.fillMaxSize()) {
        if (alpha <= 0.01f) return@Canvas
        val pad = 14.dp.toPx()
        val left = l - pad
        val top = t - pad
        val right = rr + pad
        val bottom = b + pad
        val arm = min(right - left, bottom - top) * 0.24f
        val radius = 10.dp.toPx()
        val stroke = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            val path = Path().apply {
                moveTo(x, y + dy * arm)
                lineTo(x, y + dy * radius)
                quadraticTo(x, y, x + dx * radius, y)
                lineTo(x + dx * arm, y)
            }
            drawPath(path, Track.copy(alpha = alpha), style = stroke)
        }
        corner(left, top, 1f, 1f)
        corner(right, top, -1f, 1f)
        corner(left, bottom, 1f, -1f)
        corner(right, bottom, -1f, -1f)
        drawCircle(Track.copy(alpha = 0.18f * alpha), radius = 3.dp.toPx(), center = Offset((left + right) / 2, (top + bottom) / 2))
    }
}

@Composable
private fun CodeChip(value: String, onClick: () -> Unit) {
    val payload = remember(value) { QrPayloadParser.parse(value) }
    val icon = typeIcon(payload).first
    Row(
        Modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xF2FFD24A))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color(0xFF1E1E1E), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(stringResource(typeName(payload)), color = Color(0xFF3A3A3A), style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
            Text(
                headline(payload),
                color = Color(0xFF111111),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, active: Boolean = false, size: Int = 44, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(if (active) Track else Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = if (active) Color(0xFF1E1E1E) else Color.White, modifier = Modifier.size((size * 0.5f).dp))
    }
}

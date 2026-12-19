package com.shortcutalter.app.widget

import android.Manifest
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.text.style.TextAlign
import com.shortcutalter.app.ShortcutAlterApp
import com.shortcutalter.app.themes.ThemeApplier
import com.shortcutalter.app.themes.WamidTheme
import com.shortcutalter.app.themes.WamidThemes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.shortcutalter.app.R
import com.shortcutalter.app.speech.SpeechErrorKind
import com.shortcutalter.app.speech.SpeechSession
import com.shortcutalter.app.speech.SpeechSessionListener
import com.shortcutalter.app.speech.SystemSpeechSession
import com.shortcutalter.app.trigger.QuickRunExecutor
import com.shortcutalter.app.trigger.QuickRunOutcome
import com.shortcutalter.app.trigger.VoiceBorderStore
import com.shortcutalter.app.trigger.VoiceBorderStyle
import com.shortcutalter.app.ui.theme.ShortcutAlterTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * No system UI of its own to hand the screen over to: instead of firing an implicit
 * `ACTION_RECOGNIZE_SPEECH` intent (which hands the whole screen to the Google app's own
 * recognizer dialog, hiding whatever was there), this drives [SpeechRecognizer] directly so
 * it can paint its own listening indicator — a colorful ring hugging the screen edge (see
 * [ListeningBorder]) — and own the rest of the flow, Siri-style: show what it heard, then
 * what it resolved that to (a matched shortcut, or "no match"), speak the outcome out loud,
 * and only then dismiss itself. [QuickRunExecutor] (shared with [QuickRunReceiver]'s
 * notification path) does the actual matching and running/queuing.
 */
class VoiceRunActivity : ComponentActivity() {
    private var session: SpeechSession? = null
    private var level by mutableFloatStateOf(0f)
    private var heardText by mutableStateOf("")
    private var isListening by mutableStateOf(false)
    // Guards against a second onFinalText/onError callback after the first one already
    // resolved: session?.stop() doesn't cancel a callback the recognizer already had in
    // flight, so a trailing onError (e.g. from the mic closing) could otherwise land after
    // onFinalText's success message and overwrite it with an error the user never hit.
    @Volatile private var resultHandled = false
    private val feedback by lazy { VoiceFeedback(this) }

    private val requestMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startListening()
        } else {
            Toast.makeText(this, getString(R.string.voice_needs_mic), Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Voice commands use Google's (the system's) speech recognizer only.
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, getString(R.string.voice_no_recognizer), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        // Opened as the phone's assistant (holding power/home), from the Quick Settings tile
        // or from the lock-screen icons: show over the lock screen like Siri does. Anything
        // that must not run while locked is still queued for unlock by QuickRunExecutor.
        val source = intent?.getStringExtra(EXTRA_SOURCE)
        val overLock = intent?.action == Intent.ACTION_ASSIST || intent?.action == Intent.ACTION_VOICE_COMMAND ||
            intent?.getBooleanExtra(EXTRA_OVER_LOCK, false) == true || source != null
        if (overLock && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        val borderStore = VoiceBorderStore(this)
        haptics = borderStore.haptics
        val themeMode = (application as ShortcutAlterApp).container.themeStore.mode.value
        val wamidTheme = WamidThemes.byKey(ThemeApplier.activeKey(this))
        setContent {
            ShortcutAlterTheme(mode = themeMode, backdrop = false) {
                ListeningOverlay(
                    level = level,
                    heardText = heardText,
                    isListening = isListening,
                    style = borderStore.style,
                    maxThicknessCm = borderStore.maxThicknessCm,
                    showOrb = borderStore.orb,
                    wamidTheme = wamidTheme,
                    onCancel = { finish() },
                )
            }
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else {
            requestMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /** Starts a listening session on the system (Google) speech recognizer. */
    private fun startListening() = lifecycleScope.launch {
        val newSession = SystemSpeechSession(this@VoiceRunActivity)
        session = newSession
        // isListening flips only once start() returns, i.e. once the mic is genuinely live.
        newSession.start(object : SpeechSessionListener {
            override fun onPartialText(text: String) {
                heardText = text
            }

            override fun onFinalText(text: String) {
                if (resultHandled) return
                resultHandled = true
                // Stopped explicitly so the mic is closed through the "resolve the
                // match, speak the outcome" phase that follows.
                session?.stop()
                heardText = text
                resolveAndFinish(text)
            }

            override fun onLevelChanged(level: Float) {
                this@VoiceRunActivity.level = level
            }

            override fun onError(kind: SpeechErrorKind, detail: String?) {
                if (resultHandled) return
                resultHandled = true
                session?.stop()
                // Detects language from whatever was heard before the error, if anything
                // (e.g. speech started then a network blip cut it off) — falls back to the
                // device's own language for a "nothing was heard at all" error, which is the
                // best guess available with no spoken text to go by.
                val locale = if (heardText.isNotBlank()) VoiceMessages.detectLanguage(heardText) else Locale.getDefault()
                finishWithFeedback(errorMessage(kind, locale), locale)
            }
        })
        isListening = true
        signature(HapticFeedbackConstants.CONFIRM)
    }

    private var haptics = true

    /** Wamid's haptic signature: a crisp tick when the mic opens and when it answers. */
    private fun signature(constant: Int) {
        if (!haptics) return
        val c = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) constant else HapticFeedbackConstants.VIRTUAL_KEY
        window?.decorView?.performHapticFeedback(c)
    }

    private fun errorMessage(kind: SpeechErrorKind, locale: Locale): String = when (kind) {
        SpeechErrorKind.NO_MATCH -> VoiceMessages.didNotCatch(locale)
        SpeechErrorKind.NETWORK -> VoiceMessages.networkError(locale)
        SpeechErrorKind.AUDIO -> VoiceMessages.microphoneError(locale)
        SpeechErrorKind.PERMISSION -> VoiceMessages.needsMicPermission(locale)
        SpeechErrorKind.OTHER -> VoiceMessages.recognitionError(locale)
    }

    /** Holds the raw transcription on screen briefly before switching to the resolved
     * outcome — "show what I heard, then what I understood it to mean" — then runs (or
     * queues) the match exactly like [QuickRunReceiver]'s notification path does, speaks
     * the outcome, and only then dismisses itself, so the result isn't a flash the user
     * has to have been staring at the right moment to catch. */
    private fun resolveAndFinish(text: String) = lifecycleScope.launch {
        // The language of the command itself decides the language of the answer — see
        // [VoiceMessages] — not the device's own configured language, so "شغل اختصار
        // الطقس" is confirmed in Arabic even on an English-locale device and vice versa.
        val locale = VoiceMessages.detectLanguage(text)
        delay(RAW_TEXT_HOLD_MS)
        val outcome = QuickRunExecutor.execute(this@VoiceRunActivity, text)
        val message = when (outcome) {
            is QuickRunOutcome.Ran -> VoiceMessages.ran(locale, outcome.shortcut.name)
            is QuickRunOutcome.QueuedForUnlock -> VoiceMessages.queuedForUnlock(locale, outcome.shortcut.name)
            QuickRunOutcome.SmartHandled -> VoiceMessages.smartHandled(locale)
            QuickRunOutcome.NoMatch -> VoiceMessages.noMatch(locale, text)
            is QuickRunOutcome.Blocked -> outcome.message
        }
        finishWithFeedback(message, locale)
    }

    /** Shows [message] (replacing whatever was there), speaks it in [locale], updates the
     * always-on Quick Run notification the same way [QuickRunReceiver] does so it reflects
     * the latest action regardless of which path triggered it, and only finishes once the
     * speech is done — so the visible/spoken result and the activity's lifetime line up. */
    private fun finishWithFeedback(message: String, locale: Locale = Locale.getDefault()) = lifecycleScope.launch {
        heardText = message
        isListening = false
        signature(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.GESTURE_END else HapticFeedbackConstants.VIRTUAL_KEY)
        QuickRunNotification.post(this@VoiceRunActivity, message)
        feedback.speakAndAwait(message, locale)
        finish()
    }

    override fun onDestroy() {
        session?.release()
        feedback.release()
        super.onDestroy()
    }

    companion object {
        private const val RAW_TEXT_HOLD_MS = 550L

        /** Where it was opened from (an [com.shortcutalter.app.trigger.AssistantLauncher.Source] name). */
        const val EXTRA_SOURCE = "assistant_source"

        /** Show over the lock screen. */
        const val EXTRA_OVER_LOCK = "over_lock"
    }
}

/**
 * Wamid's listening screen. The app underneath stays visible through a soft scrim (the
 * activity window is translucent), a glowing ring hugs the screen edge ([ListeningBorder])
 * and a living orb at the bottom ([SignatureOrb]) breathes with the voice: Wamid's own
 * signature look. Both take their colours from the app theme (or the applied Wamid theme)
 * unless another style is picked in Settings.
 */
@Composable
private fun ListeningOverlay(
    level: Float,
    heardText: String,
    isListening: Boolean,
    style: VoiceBorderStyle,
    maxThicknessCm: Float,
    showOrb: Boolean,
    wamidTheme: WamidTheme?,
    onCancel: () -> Unit,
) {
    val colors = paletteFor(style, wamidTheme)
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0x660A0A12), Color(0xB30A0A12), Color(0xE60A0A12))),
        ),
    ) {
        ListeningBorder(level = level, colors = colors, maxThicknessCm = maxThicknessCm)

        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (heardText.isBlank()) {
                // Before isListening the recognizer is still starting — a distinct
                // message, not "Speak now", since talking now would go unheard.
                Text(
                    stringResource(if (isListening) R.string.voice_listening else R.string.voice_preparing),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (isListening) {
                    Text(
                        stringResource(R.string.voice_speak_now),
                        color = colors.first().copy(alpha = 0.9f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                Text(
                    text = heardText,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (showOrb) {
                SignatureOrb(level = level, active = isListening, colors = colors, modifier = Modifier.size(132.dp))
                Spacer(Modifier.height(18.dp))
            }
            Button(
                onClick = onCancel,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = Color.White),
            ) {
                Icon(Icons.Default.Close, null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.common_cancel))
            }
        }
    }
}

/**
 * The signature orb: three soft colour blobs circling inside a glassy sphere. They drift
 * slowly while waiting and swell and speed up with the voice [level], like a living light.
 */
@Composable
private fun SignatureOrb(level: Float, active: Boolean, colors: List<Color>, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (active) 4200 else 9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbSpin",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "orbBreathe",
    )
    val voice by animateFloatAsState(
        targetValue = if (active) level else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "orbVoice",
    )
    Canvas(modifier) {
        val r = size.minDimension / 2f * (0.78f + 0.22f * voice) * breathe
        val center = Offset(size.width / 2f, size.height / 2f)
        // Halo.
        drawCircle(
            brush = Brush.radialGradient(listOf(colors[0].copy(alpha = 0.45f), Color.Transparent), center, r * 1.5f),
            radius = r * 1.5f,
            center = center,
        )
        // Dark glass body.
        drawCircle(Color(0xFF0E0E16), r, center)
        // Three blobs orbiting at different speeds and radii.
        for (i in 0 until 3) {
            val a = spin * (1f + i * 0.35f) + i * 2.1f
            val orbit = r * (0.28f + 0.12f * voice)
            val p = Offset(center.x + cos(a) * orbit, center.y + sin(a) * orbit)
            val blob = r * (0.72f + 0.2f * voice)
            drawCircle(
                brush = Brush.radialGradient(listOf(colors[(i + 1) % colors.size].copy(alpha = 0.95f), Color.Transparent), p, blob),
                radius = blob,
                center = p,
                blendMode = BlendMode.Screen,
            )
        }
        // Rim light and a small specular highlight: the glass sphere.
        drawCircle(Color.White.copy(alpha = 0.22f), r, center, style = Stroke(width = r * 0.04f))
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), Offset(center.x - r * 0.35f, center.y - r * 0.4f), r * 0.45f),
            radius = r * 0.45f,
            center = Offset(center.x - r * 0.35f, center.y - r * 0.4f),
        )
    }
}

/**
 * A colorful ring hugging the screen edge, thickness driven by [level] (0f..1f, silence to
 * loud) and capped at [maxThicknessCm] *physical* centimeters — computed from the device's
 * real DPI, not approximated with dp, since a dp is only a nominal 1/160in and drifts from
 * a true centimeter across devices. The ring is drawn as many thin concentric strokes with
 * decreasing alpha, so it fades from fully opaque at the screen edge to fully transparent
 * at its inner edge, rather than a hard-edged band. The bands shimmer gently while it listens.
 */
@Composable
private fun ListeningBorder(level: Float, colors: List<Color>, maxThicknessCm: Float) {
    val metrics = LocalContext.current.resources.displayMetrics
    val pxPerCm = (metrics.xdpi + metrics.ydpi) / 2f / 2.54f
    val minPx = pxPerCm * 0.12f
    val maxPx = pxPerCm * maxThicknessCm
    val thickness by animateFloatAsState(
        targetValue = (minPx + (maxPx - minPx) * level).coerceAtLeast(1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "voiceBorderThickness",
    )
    val turn by rememberInfiniteTransition(label = "border").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "borderTurn",
    )
    Canvas(Modifier.fillMaxSize()) {
        val baseCornerPx = 24.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val brush = Brush.sweepGradient(colors = colors + colors.first(), center = center)
        for (step in 0 until FADE_STEPS) {
            val stepFrac = step / (FADE_STEPS - 1f) // 0f at the screen edge .. 1f at the ring's inner edge
            val subThickness = thickness / FADE_STEPS
            val inset = subThickness * step + subThickness / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2f).coerceAtLeast(0f), (size.height - inset * 2f).coerceAtLeast(0f)),
                cornerRadius = CornerRadius((baseCornerPx - inset).coerceAtLeast(0f)),
                style = Stroke(width = subThickness),
                alpha = (1f - stepFrac) * (0.85f + 0.15f * sin(Math.toRadians(turn.toDouble() + step * 12)).toFloat()),
            )
        }
    }
}

/** The ring/orb colours for [style]. THEME follows the applied Wamid theme, else the app's own colours. */
@Composable
private fun paletteFor(style: VoiceBorderStyle, wamidTheme: WamidTheme?): List<Color> = when (style) {
    VoiceBorderStyle.THEME -> {
        val scheme = MaterialTheme.colorScheme
        if (wamidTheme != null) {
            listOf(
                Color(wamidTheme.icon.glyph),
                Color(wamidTheme.glow.first()).copy(alpha = 1f),
                Color(wamidTheme.wall.last()),
                scheme.primary,
            )
        } else {
            listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primaryContainer)
        }
    }
    VoiceBorderStyle.RAINBOW -> listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853))
    VoiceBorderStyle.PURPLE -> listOf(Color(0xFF9C27B0), Color(0xFF5E5CE6), Color(0xFFD500F9), Color(0xFF7C4DFF))
    VoiceBorderStyle.OCEAN -> listOf(Color(0xFF00C6FF), Color(0xFF0072FF), Color(0xFF00E5FF), Color(0xFF26C6DA))
}

private const val FADE_STEPS = 14

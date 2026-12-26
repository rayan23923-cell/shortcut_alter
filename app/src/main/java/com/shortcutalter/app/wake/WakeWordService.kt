package com.shortcutalter.app.wake

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.VoiceRunActivity
import com.shortcutalter.core.wake.Mfcc
import com.shortcutalter.core.wake.NameEmbeddings
import com.shortcutalter.core.wake.WakeWordDetector
import com.shortcutalter.core.wake.WakeWordModel

/**
 * Listens for the assistant's name ("ريان"), Hey-Siri style, and opens the voice assistant.
 *
 * Privacy and battery by design: the microphone audio never leaves this process and is never
 * stored. Only a 10 ms loudness check runs continuously; the name check ([WakeWordDetector])
 * runs once per burst of speech. While the assistant itself listens (Google's recogniser
 * needs the mic), this pauses. A visible notification says it is listening, with Stop.
 *
 * A foreground service of type microphone: it must be started while Wamid is on screen
 * (Android only lets a foreground app open the mic), which the settings switch does.
 */
class WakeWordService : Service() {
    @Volatile private var running = false
    @Volatile private var paused = false
    /** True while this service holds the microphone. */
    @Volatile private var micOpen = false
    @Volatile private var detector: WakeWordDetector? = null
    /** Set to drop the current recording and open the mic again (see [ensureRunning]). */
    @Volatile private var reopenMic = false

    /** Times in a row the mic was reopened and still gave pure silence. */
    @Volatile private var silentReopens = 0
    private var thread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        WakeLog.init(this)
        WakeLog.add("service created (build ${com.shortcutalter.app.BuildConfig.VERSION_CODE}, ${com.shortcutalter.app.BuildConfig.BUILD_TYPE}, ear 2026-12-26b)")
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            WakeWordStore(this).enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        val model = WakeWordStore(this).model()
        if (model == null || ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return START_NOT_STICKY
        }
        runCatching {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
            )
        }.onFailure {
            WakeLog.add("foreground start refused: ${it.javaClass.simpleName} ${it.message}")
            // Started from the background (e.g. after the system restarted it): Android
            // won't open the mic for us now. Stay off until the user opens Wamid again
            // (MainActivity calls ensureRunning), the setting stays on.
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) startLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        WakeLog.add("service destroyed")
        WakeLog.flush()
        running = false
        thread?.interrupt()
        if (instance === this) instance = null
        super.onDestroy()
    }

    @SuppressLint("MissingPermission")
    private fun startLoop() {
        running = true
        thread = Thread({
            val store = WakeWordStore(this)
            val model = store.model() ?: return@Thread
            val embedder = TfliteSpeechEmbedder.create(this)
            var names = store.names()
            if (names == null && embedder != null) {
                // Saved takes from before the neural matcher: learn from them, no new recording needed.
                val takes = store.takes()
                if (takes.size >= 2) {
                    (NameEmbeddings.enroll(takes.map { embedder.takeWindows(it) }) as? NameEmbeddings.Companion.Enrollment.Ready)?.let {
                        store.saveNames(it.model)
                        names = it.model
                    }
                }
            }
            val detector = WakeWordDetector(model, store.sensitivity, names = names, embedder = embedder, minNameDb = store.quietestNameDb())
            this.detector = detector
            val rate = Mfcc.SAMPLE_RATE
            val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val buf = ShortArray(1024)
            var failedReads = 0
            var silentSamples = 0
            var record: AudioRecord? = null
            try {
                while (running) {
                    if (paused) {
                        if (record != null) WakeLog.add("mic handed over (assistant or setup open)")
                        record?.run { runCatching { stop() }; release() }
                        record = null
                        micOpen = false
                        detector.reset()
                        Thread.sleep(250)
                        continue
                    }
                    if (reopenMic) {
                        reopenMic = false
                        record?.run { runCatching { stop() }; release() }
                        record = null
                        micOpen = false
                    }
                    if (record == null) {
                        record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, MIC_BUFFER_BYTES))
                        if (record.state != AudioRecord.STATE_INITIALIZED) {
                            record.release()
                            record = null
                            Thread.sleep(2000)
                            continue
                        }
                        record.startRecording()
                        micOpen = true
                        WakeLog.add("mic open (state ${record.recordingState})")
                    }
                    val n = record.read(buf, 0, buf.size)
                    if (n <= 0) {
                        // The system took the mic away (another app, a battery saver): open it again.
                        if (++failedReads >= 20) {
                            if (!reopenMic) WakeLog.add("mic read failing (code $n): reopening")
                            reopenMic = true
                        }
                        Thread.sleep(50)
                        continue
                    }
                    failedReads = 0
                    // Pure digital silence for a few seconds means the mic is muted for us, not a quiet room.
                    silentSamples = if ((0 until n).all { buf[it] == 0.toShort() }) silentSamples + n else 0
                    if (silentSamples > rate * 4) {
                        silentSamples = 0
                        // Android hands silence to a microphone service started while Wamid was
                        // in the background (after an update or a restart). Reopening can't fix
                        // that; one tap that brings Wamid to the front does (see ensureRunning).
                        if (++silentReopens >= 2) {
                            if (silentReopens == 2) {
                                WakeLog.add("mic still silent: Android blocks it in the background, asking the user to tap")
                                notifyBlocked()
                            }
                            Thread.sleep(250)
                        } else {
                            WakeLog.add("mic gives pure silence (muted by the system?): reopening")
                            reopenMic = true
                        }
                    } else if (silentSamples == 0 && silentReopens > 0) {
                        if (silentReopens >= 2) {
                            WakeLog.add("mic hears again")
                            getSystemService(NotificationManager::class.java).cancel(BLOCKED_ID)
                        }
                        silentReopens = 0
                    }
                    val before = detector.checks
                    val woke = detector.feed(buf, n)
                    if (detector.checks != before) {
                        WakeLog.add("sound: score=${"%.2f".format(java.util.Locale.US, detector.lastScore)} other=${"%.2f".format(java.util.Locale.US, detector.lastCohort)} level=${"%.0f".format(java.util.Locale.US, detector.lastLevelDb)}/${"%.0f".format(java.util.Locale.US, detector.minNameDb)}dB took=${detector.lastCheckMs}ms ${if (woke) "WAKE" else "no"}")
                    }
                    if (woke) {
                        paused = true
                        record.run { runCatching { stop() }; release() }
                        record = null
                        micOpen = false
                        onHeard()
                    }
                }
            } catch (_: InterruptedException) {
            } finally {
                record?.run { runCatching { stop() }; release() }
                micOpen = false
                // Keep what it learned about the room.
                detector.names?.let { runCatching { store.saveNames(it) } }
                embedder?.close()
            }
        }, "wake-word").apply { isDaemon = true; start() }
    }

    /** The name was heard: a soft chime, then the assistant opens (over the lock screen too). */
    private fun onHeard() {
        // One tone, released after it plays: an unreleased ToneGenerator keeps an audio track
        // open each time, and after a few wakes the phone's audio got slow and late.
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 120)
            android.os.Handler(mainLooper).postDelayed({ tone.release() }, 300)
        }
        val open = Intent(this, VoiceRunActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(VoiceRunActivity.EXTRA_SOURCE, SOURCE)
            .putExtra(VoiceRunActivity.EXTRA_OVER_LOCK, true)
        // Locked or screen off: a full-screen notification is the way Android opens a screen
        // at once over the lock screen (an alarm or a call does the same); a plain background
        // start is held back or dropped there, which made the assistant late or missing.
        val power = getSystemService(android.os.PowerManager::class.java)
        val keyguard = getSystemService(android.app.KeyguardManager::class.java)
        val asleep = power?.isInteractive == false || keyguard?.isKeyguardLocked == true
        val main = android.os.Handler(mainLooper)
        heardAt = android.os.SystemClock.elapsedRealtime()
        WakeLog.add("wake: locked/asleep=$asleep fullScreen=${canFullScreen()} overlay=${Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(this)}")
        if (asleep && canFullScreen()) {
            notifyHeard(open, fullScreen = true)
        } else {
            // Unlocked: Android lets a background app open a screen only with "display over
            // other apps"; without it, a heads-up notification the user taps instead.
            val canOpen = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(this)
            if (canOpen) runCatching { startActivity(open) }
            // Android can drop a background launch without an error: if no listening screen
            // came up, show a heads-up the user can tap.
            main.postDelayed({
                if (VoiceRunActivity.openCount == 0 && screenShownAt < heardAt) {
                    WakeLog.add("screen did not open after the wake: showing the notification")
                    notifyHeard(open, fullScreen = false)
                }
            }, if (canOpen) 2500 else 0)
        }
        // Listen again if nothing opened after all.
        main.postDelayed({ if (VoiceRunActivity.openCount == 0) paused = false }, 9000)
    }

    private fun canFullScreen(): Boolean =
        Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    private fun notifyHeard(open: Intent, fullScreen: Boolean) {
        val pi = PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        ensureChannel(HEARD_CHANNEL, getString(R.string.wake_heard_channel), NotificationManager.IMPORTANCE_HIGH)
        getSystemService(NotificationManager::class.java).notify(
            HEARD_ID,
            NotificationCompat.Builder(this, HEARD_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.wake_heard_title, WakeWordStore(this).assistantName))
                .setContentText(getString(R.string.wake_heard_text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setTimeoutAfter(8000)
                .setContentIntent(pi)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .apply { if (fullScreen) setFullScreenIntent(pi, true) }
                .build(),
        )
    }

    /** "Tap so ريان can hear you again": the tap brings Wamid to the front, which frees the mic. */
    private fun notifyBlocked() {
        val open = Intent(this, com.shortcutalter.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        ensureChannel(HEARD_CHANNEL, getString(R.string.wake_heard_channel), NotificationManager.IMPORTANCE_HIGH)
        getSystemService(NotificationManager::class.java).notify(
            BLOCKED_ID,
            NotificationCompat.Builder(this, HEARD_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.wake_blocked_title, WakeWordStore(this).assistantName))
                .setContentText(getString(R.string.wake_blocked_text))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build(),
        )
    }

    private fun ensureChannel(id: String, name: String, importance: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(id, name, importance))
        }
    }

    private fun notification(): Notification {
        ensureChannel(CHANNEL, getString(R.string.wake_channel), NotificationManager.IMPORTANCE_MIN)
        val stop = PendingIntent.getService(
            this, 0, Intent(this, WakeWordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val settings = PendingIntent.getActivity(
            this, 0, Intent(this, WakeWordSetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val name = WakeWordStore(this).assistantName
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.wake_notif_title, name))
            .setContentText(getString(R.string.wake_notif_text))
            .setOngoing(true)
            .setContentIntent(settings)
            .addAction(0, getString(R.string.wake_stop), stop)
            .build()
    }

    companion object {
        const val SOURCE = "wake_word"
        private const val CHANNEL = "wake_word"
        private const val HEARD_CHANNEL = "wake_word_heard"
        private const val NOTIFICATION_ID = 4931
        const val HEARD_ID = 4932
        private const val BLOCKED_ID = 4933
        /** Under this share of the threshold a wake is a clear match of the name. */
        private const val STRONG_MATCH = 0.7f
        private const val ACTION_STOP = "com.shortcutalter.app.wake.STOP"

        @Volatile private var instance: WakeWordService? = null

        /** When the name was last heard (elapsedRealtime), to log how long the screen took. */
        @Volatile var heardAt = 0L

        /** When the assistant screen last came up for a wake (elapsedRealtime). */
        @Volatile var screenShownAt = 0L

        val isRunning: Boolean get() = instance?.running == true

        /** Call from a screen that is in front (Android only lets a foreground app open the mic). */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, WakeWordService::class.java))
        }

        /**
         * Brings the listener back if the user turned it on: after an app update, a restart of
         * the phone, or the system closing it. Called when Wamid comes to the front (the
         * reliable moment: Android gives the mic to a service started then) and from the boot
         * / update broadcast. Already running: the mic is opened afresh, since one opened from
         * the background can be handed silence.
         */
        fun ensureRunning(context: Context, fromForeground: Boolean) {
            val store = WakeWordStore(context)
            if (!store.enabled || !store.hasModel) return
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
            val running = instance
            if (running != null && running.running) {
                if (fromForeground) {
                    // Starting it again from the front renews its right to the mic.
                    runCatching { start(context) }
                    running.silentReopens = 0
                    running.reopenMic = true
                    WakeLog.add("app in front: mic renewed")
                }
                return
            }
            runCatching { start(context) }
        }

        /**
         * What the user did after the last wake teaches the detector (Siri-like, on the phone
         * only): they spoke to the assistant, so it was a real call, kept as one more example;
         * they said nothing, so it was probably a sound that woke it by mistake, kept as one to
         * refuse. A wake that matched the name strongly is never taken as a mistake, so one
         * silent real call can't teach it to ignore the name.
         */
        fun learnFromWake(context: Context, userSpoke: Boolean) {
            WakeLog.add("after the wake the user ${if (userSpoke) "spoke" else "said nothing"}")
            val s = instance ?: return
            val d = s.detector ?: return
            val names = d.names
            if (names != null) {
                val heard = d.lastHeardEmbedding ?: return
                // Silence after a wake is not proof of a false wake: the owner often calls the
                // name just to check it answers. Learning those as "not the name" taught it to
                // refuse the owner's own voice (diagnostics 2026-12-26), so only real calls teach.
                // Speech after a wake is not proof either: a TV or people talking far away
                // woke it, the recognizer heard them, and each such wake was learned as the
                // name, so it woke more and more (diagnostics 2026-12-26). The six takes the
                // owner recorded are the only examples of the name.
                return
            }
            val heard = d.lastHeard ?: return
            val strong = d.lastScore <= WakeWordModel.thresholdFor(d.sensitivity) * STRONG_MATCH
            if (!userSpoke && strong) return
            val app = context.applicationContext
            Thread {
                val store = WakeWordStore(app)
                val current = store.model() ?: return@Thread
                val next = if (userSpoke) current.withConfirmed(heard) else current.withRejected(heard)
                store.save(next)
                d.model = next
            }.start()
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }

        /** The assistant is using the mic: step aside. */
        fun pause() {
            instance?.paused = true
        }

        /**
         * Pauses and waits (briefly) until the microphone is really let go, so Google's
         * recogniser or a recording that starts next gets the mic, not an error.
         */
        suspend fun pauseAndWait(maxMs: Long = 900) {
            val s = instance ?: return
            s.paused = true
            var waited = 0L
            while (s.micOpen && waited < maxMs) {
                kotlinx.coroutines.delay(30)
                waited += 30
            }
        }

        /** The assistant closed: listen for the name again. */
        fun resume() {
            val s = instance ?: return
            if (s.paused) WakeLog.add("listening again")
            s.paused = false
        }
    }
}

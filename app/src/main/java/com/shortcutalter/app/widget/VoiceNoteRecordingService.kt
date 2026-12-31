package com.shortcutalter.app.widget

import com.shortcutalter.app.platform.enterForegroundOrStop
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shortcutalter.app.R
import com.shortcutalter.app.memo.MemoEntry
import com.shortcutalter.app.memo.MemoStore
import com.shortcutalter.app.memo.VoiceMemosActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 5 of docs/SMART_AI_PLAN.md: a press-to-start/press-to-stop voice note, triggered
 * from [FloatingButtonService]'s third mini-button, instead of `media.record_audio`'s fixed
 * duration (that action stays as-is for use inside a shortcut's own step list — this is a
 * separate, UI-driven path with no shortcut run involved). A dedicated foreground service
 * rather than living inside FloatingButtonService itself: recording must keep going even if
 * the bubble is dragged, collapsed, or the screen turns off, none of which the bubble's own
 * lifecycle should be coupled to.
 *
 * Saved straight to this app's own external files dir (no SAF "Save As" prompt, unlike
 * `media.record_audio`) — a picker dialog on every quick voice note would defeat the point
 * of a one-tap floating button, and API 29+'s scoped storage lets an app write its own
 * external files dir with no runtime permission at all.
 *
 * A finished recording becomes a voice memo: [MemoStore] turns it into text.
 */
class VoiceNoteRecordingService : Service() {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRecording()
        } else if (!isRecording) {
            startRecording()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (isRecording) stopRecording()
        scope.cancel()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun startRecording() {
        if (!enterForegroundOrStop(NOTIFICATION_ID, buildRecordingNotification())) return
        val dir = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), MemoStore.FOLDER).apply { mkdirs() }
        val name = "voice_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.m4a"
        val file = File(dir, name)
        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()
        try {
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                // Unset, Android records 8 kHz at 12 kbit/s: a phone line, too poor to be turned into text.
                setAudioChannels(1)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = newRecorder
            outputFile = file
            recordingSince.value = SystemClock.elapsedRealtime()
            active = newRecorder
        } catch (e: Exception) {
            // No microphone available, or another app is holding it exclusively — nothing
            // to show for it, so stop rather than sit here as a foreground service for
            // a recording that never started.
            newRecorder.release()
            stopSelf()
        }
    }

    private fun stopRecording() {
        val file = outputFile
        try {
            recorder?.stop()
        } catch (e: Exception) {
            // Same "never really started" case as media.record_audio — its output is
            // unusable either way, so this just skips the "saved" notification below.
            file?.delete()
            recorder?.release()
            finishRecording()
            finish()
            return
        }
        recorder?.release()
        finishRecording()
        if (file == null) return finish()
        lastSaved.value = file.nameWithoutExtension
        // Stays in the foreground until the text is there: a long memo takes a while, and Android
        // would stop an app left behind.
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildHearingNotification())
        val text = MemoStore.get(this).takeIn(file)
        scope.launch {
            val memo = text.await()
            if (memo != null) postSavedNotification(memo)
            if (!isRecording) finish()
        }
    }

    private fun finishRecording() {
        active = null
        recorder = null
        outputFile = null
        recordingSince.value = null
    }

    private fun finish() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildHearingNotification(): android.app.Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle(getString(R.string.memo_hearing))
        .setSmallIcon(R.drawable.ic_notification)
        .setOngoing(true)
        .setProgress(0, 0, true)
        .build()

    private fun buildRecordingNotification(): android.app.Notification {
        val stopIntent = Intent(this, VoiceNoteRecordingService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = android.app.PendingIntent.getService(
            this, 0, stopIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.voice_note_recording_channel), NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.voice_note_recording_title))
            .setContentText(getString(R.string.voice_note_recording_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .addAction(0, getString(R.string.voice_note_stop_action), stopPendingIntent)
            .build()
    }

    private fun postSavedNotification(memo: MemoEntry) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(SAVED_CHANNEL_ID, getString(R.string.voice_note_saved_channel), NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, SAVED_CHANNEL_ID)
            .setContentTitle(getString(R.string.voice_note_saved_title))
            .setContentText(memo.memo?.text?.ifBlank { getString(R.string.memo_no_words) } ?: getString(R.string.memo_tap_for_text))
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    this, 1, VoiceMemosActivity.open(this, memo.name),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setSmallIcon(R.drawable.ic_notification)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(SAVED_NOTIFICATION_ID, notification)
    }

    companion object {
        /** When the running recording began ([SystemClock.elapsedRealtime]); null when none runs. */
        val recordingSince = MutableStateFlow<Long?>(null)
        val isRecording: Boolean get() = recordingSince.value != null

        /** The memo the last recording became ([MemoEntry.name]). */
        val lastSaved = MutableStateFlow<String?>(null)

        @Volatile private var active: MediaRecorder? = null

        /** How loud it was since the last time this was asked, 0 to 1. */
        fun level(): Float = runCatching { active?.maxAmplitude ?: 0 }.getOrDefault(0) / 32768f

        private const val ACTION_STOP = "com.shortcutalter.app.action.STOP_VOICE_NOTE"
        private const val CHANNEL_ID = "voice_note_recording"
        private const val SAVED_CHANNEL_ID = "voice_note_saved"
        private const val NOTIFICATION_ID = 4823
        private const val SAVED_NOTIFICATION_ID = 4824

        fun start(context: Context) {
            com.shortcutalter.app.platform.SafeStart.foregroundService(context, Intent(context, VoiceNoteRecordingService::class.java))
        }

        fun stop(context: Context) {
            com.shortcutalter.app.platform.SafeStart.service(context, Intent(context, VoiceNoteRecordingService::class.java).setAction(ACTION_STOP))
        }
    }
}

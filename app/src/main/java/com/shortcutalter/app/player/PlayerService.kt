package com.shortcutalter.app.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets

/**
 * Background audio for the built-in player: the platform [MediaPlayer] plus a
 * [MediaSession] (lock screen, headset buttons, Bluetooth) and a media notification.
 * No extra libraries, one player instance, released as soon as playback stops.
 */
class PlayerService : Service() {
    private var player: MediaPlayer? = null
    private lateinit var session: MediaSession
    private lateinit var audio: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())
    private var noisyRegistered = false

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = pause()
    }

    private val ticker = object : Runnable {
        override fun run() {
            val p = player ?: return
            if (!PlayerState.state.value.playing) return
            PlayerState.update { it.copy(positionMs = runCatching { p.currentPosition }.getOrDefault(0)) }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        audio = getSystemService(AudioManager::class.java)
        session = MediaSession(this, "WamidPlayer").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSkipToNext() = skip(1)
                override fun onSkipToPrevious() = skip(-1)
                override fun onStop() = stopAll()
                override fun onSeekTo(pos: Long) = seek(pos.toInt())
            })
            isActive = true
        }
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Foreground first, whatever the command: Android requires it promptly.
        startForegroundCompat()
        when (intent?.action) {
            ACTION_PLAY_INDEX -> playIndex(intent.getIntExtra(EXTRA_INDEX, 0))
            ACTION_TOGGLE -> if (PlayerState.state.value.playing) pause() else resume()
            ACTION_NEXT -> skip(1)
            ACTION_PREVIOUS -> skip(-1)
            ACTION_SEEK -> seek(intent.getIntExtra(EXTRA_POSITION, 0))
            ACTION_STOP -> stopAll()
        }
        return START_NOT_STICKY
    }

    private fun playIndex(index: Int) {
        val state = PlayerState.state.value
        val track = state.queue.getOrNull(index) ?: return stopAll()
        releasePlayer()
        if (!requestFocus()) return
        PlayerState.update { it.copy(index = index, active = true, playing = false, positionMs = 0, durationMs = 0) }
        player = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            setOnPreparedListener { mp ->
                mp.start()
                PlayerState.update { it.copy(playing = true, durationMs = mp.duration) }
                publish()
            }
            runCatching { com.shortcutalter.app.audio.SoundFx.attach(this@PlayerService, audioSessionId, ownPlayer = true) }
            setOnCompletionListener { skip(1, wrap = false) }
            setOnErrorListener { _, _, _ -> skip(1, wrap = false); true }
            runCatching {
                setDataSource(this@PlayerService, Uri.parse(track.uri))
                prepareAsync()
            }.onFailure { skip(1, wrap = false) }
        }
        registerNoisy()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        publish()
    }

    private fun resume() {
        val p = player
        if (p == null) {
            playIndex(PlayerState.state.value.index)
            return
        }
        if (!requestFocus()) return
        p.start()
        PlayerState.update { it.copy(playing = true, active = true) }
        registerNoisy()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        publish()
    }

    private fun pause() {
        runCatching { player?.pause() }
        PlayerState.update { it.copy(playing = false) }
        unregisterNoisy()
        handler.removeCallbacks(ticker)
        publish()
    }

    private fun seek(position: Int) {
        runCatching { player?.seekTo(position) }
        PlayerState.update { it.copy(positionMs = position) }
        publish()
    }

    private fun skip(delta: Int, wrap: Boolean = true) {
        val state = PlayerState.state.value
        if (state.queue.isEmpty()) return stopAll()
        val next = state.index + delta
        when {
            next in state.queue.indices -> playIndex(next)
            wrap -> playIndex(Math.floorMod(next, state.queue.size))
            else -> {
                // End of the queue: stop playing but keep the queue so play restarts it.
                releasePlayer()
                PlayerState.update { it.copy(index = 0, playing = false, positionMs = 0) }
                publish()
            }
        }
    }

    private fun stopAll() {
        releasePlayer()
        abandonFocus()
        unregisterNoisy()
        handler.removeCallbacks(ticker)
        PlayerState.update { it.copy(playing = false, active = false, positionMs = 0) }
        GlassWidgets.refreshKind(this, GlassWidgetKind.MEDIA)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releasePlayer() {
        player?.let {
            runCatching { com.shortcutalter.app.audio.SoundFx.detach(it.audioSessionId) }
            runCatching { it.stop() }
            it.release()
        }
        player = null
    }

    // ---- Audio focus & noisy -----------------------------------------------------------

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
        }
    }

    private fun requestFocus(): Boolean {
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setOnAudioFocusChangeListener(focusListener)
            .build()
            .also { focusRequest = it }
        return audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        focusRequest?.let { audio.abandonAudioFocusRequest(it) }
    }

    private fun registerNoisy() {
        if (noisyRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisy, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(noisy, filter)
        }
        noisyRegistered = true
    }

    private fun unregisterNoisy() {
        if (noisyRegistered) runCatching { unregisterReceiver(noisy) }
        noisyRegistered = false
    }

    // ---- Session, notification, widget -------------------------------------------------

    private fun publish() {
        val state = PlayerState.state.value
        val track = state.current
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track?.title.orEmpty())
                .putString(MediaMetadata.METADATA_KEY_ARTIST, getString(R.string.app_name))
                .putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs.toLong())
                .build(),
        )
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_STOP or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(if (state.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, state.positionMs.toLong(), 1f)
                .build(),
        )
        if (state.active) {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
        }
        GlassWidgets.refreshKind(this, GlassWidgetKind.MEDIA)
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.player_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun action(icon: Int, title: Int, action: String): Notification.Action {
        val pending = PendingIntent.getService(this, action.hashCode(), Intent(this, PlayerService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(Icon.createWithResource(this, icon), getString(title), pending).build()
    }

    private fun buildNotification(): Notification {
        val state = PlayerState.state.value
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.sym_music_note)
            .setContentTitle(state.current?.title ?: getString(R.string.player_title))
            .setContentText(getString(R.string.app_name))
            .setContentIntent(open)
            .setDeleteIntent(PendingIntent.getService(this, 9, Intent(this, PlayerService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(state.playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(action(R.drawable.sym_skip_previous, R.string.player_previous, ACTION_PREVIOUS))
            .addAction(
                if (state.playing) action(R.drawable.sym_pause, R.string.player_pause, ACTION_TOGGLE)
                else action(R.drawable.sym_play_arrow, R.string.player_play, ACTION_TOGGLE),
            )
            .addAction(action(R.drawable.sym_skip_next, R.string.player_next, ACTION_NEXT))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        releasePlayer()
        abandonFocus()
        unregisterNoisy()
        session.release()
        PlayerState.update { it.copy(playing = false, active = false) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY_INDEX = "com.shortcutalter.app.player.PLAY_INDEX"
        const val ACTION_TOGGLE = "com.shortcutalter.app.player.TOGGLE"
        const val ACTION_NEXT = "com.shortcutalter.app.player.NEXT"
        const val ACTION_PREVIOUS = "com.shortcutalter.app.player.PREVIOUS"
        const val ACTION_SEEK = "com.shortcutalter.app.player.SEEK"
        const val ACTION_STOP = "com.shortcutalter.app.player.STOP"
        const val EXTRA_INDEX = "index"
        const val EXTRA_POSITION = "position"
        private const val CHANNEL_ID = "player"
        private const val NOTIFICATION_ID = 4107

        /** Replaces the queue and starts playing [index]. Call from a foreground UI. */
        fun play(context: Context, queue: List<Track>, index: Int) {
            PlayerState.update { it.copy(queue = queue, index = index) }
            command(context, ACTION_PLAY_INDEX) { putExtra(EXTRA_INDEX, index) }
        }

        fun command(context: Context, action: String, extras: Intent.() -> Unit = {}) {
            val intent = Intent(context, PlayerService::class.java).setAction(action).apply(extras)
            if (PlayerState.state.value.active) com.shortcutalter.app.platform.SafeStart.service(context, intent)
            else com.shortcutalter.app.platform.SafeStart.foregroundService(context, intent)
        }
    }
}

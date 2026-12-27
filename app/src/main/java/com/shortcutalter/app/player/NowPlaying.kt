package com.shortcutalter.app.player

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import com.shortcutalter.app.trigger.NotificationTriggerService
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets

/**
 * What the media widgets show: Wamid's own player when it is active, otherwise the app
 * that is playing right now (read from its public media session, which Android only
 * shares with apps the user gave notification access). Without that access the widgets
 * still control whatever plays, through standard media keys.
 */
object NowPlaying {
    data class Info(
        val title: String?,
        val artist: String?,
        val playing: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val art: Bitmap?,
        val own: Boolean,
        val appLabel: String?,
    ) {
        val fraction: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    }

    fun current(context: Context): Info {
        val s = PlayerState.state.value
        val track = s.current
        if (s.active && track != null) {
            return Info(track.title, null, s.playing, s.positionMs.toLong(), s.durationMs.toLong(), null, true, null)
        }
        val c = controller(context) ?: return Info(null, null, false, 0, 0, null, false, null)
        val meta = c.metadata
        val state = c.playbackState
        val label = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString()
        }.getOrNull()
        return Info(
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            playing = state?.state == PlaybackState.STATE_PLAYING,
            positionMs = state?.let { position(it) } ?: 0,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
            art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            own = false,
            appLabel = label,
        )
    }

    private fun position(state: PlaybackState): Long {
        if (state.state != PlaybackState.STATE_PLAYING || state.lastPositionUpdateTime <= 0) return state.position
        val elapsed = android.os.SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        return state.position + (elapsed * state.playbackSpeed).toLong()
    }

    /** The playing session if any, else the most recent one. Null without notification access. */
    fun controller(context: Context): MediaController? {
        if (!NotificationTriggerService.isEnabled(context)) return null
        val msm = context.getSystemService(MediaSessionManager::class.java) ?: return null
        val list = runCatching { msm.getActiveSessions(ComponentName(context, NotificationTriggerService::class.java)) }.getOrNull()
            ?.filter { it.packageName != context.packageName }
            ?: return null
        return list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
    }

    // ---- Keeping the widgets in step with other apps' playback --------------------------

    private val main = Handler(Looper.getMainLooper())
    private var watched: List<MediaController> = emptyList()
    private var appContext: Context? = null
    /** Also told when another app's playback changes (the island). */
    var onChange: (() -> Unit)? = null
    private val refresh = Runnable {
        appContext?.let { GlassWidgets.refreshKind(it, GlassWidgetKind.MEDIA) }
        onChange?.invoke()
    }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = schedule()
        override fun onMetadataChanged(metadata: MediaMetadata?) = schedule()
        override fun onSessionDestroyed() = schedule()
    }

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { controllers -> watch(controllers.orEmpty()) }

    private fun schedule() {
        main.removeCallbacks(refresh)
        main.postDelayed(refresh, 300)
    }

    private fun watch(controllers: List<MediaController>) {
        watched.forEach { runCatching { it.unregisterCallback(callback) } }
        watched = controllers.filter { appContext?.packageName != it.packageName }
        watched.forEach { runCatching { it.registerCallback(callback, main) } }
        schedule()
    }

    /** Called by the notification listener once Android connects it. */
    fun startWatching(context: Context) {
        appContext = context.applicationContext
        val msm = context.getSystemService(MediaSessionManager::class.java) ?: return
        val component = ComponentName(context, NotificationTriggerService::class.java)
        runCatching {
            msm.addOnActiveSessionsChangedListener(sessionsChanged, component, main)
            watch(msm.getActiveSessions(component))
        }
    }

    fun stopWatching(context: Context) {
        runCatching { context.getSystemService(MediaSessionManager::class.java)?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        watched.forEach { runCatching { it.unregisterCallback(callback) } }
        watched = emptyList()
    }
}

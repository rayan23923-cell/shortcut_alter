package com.shortcutalter.app.speech

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * Silences the start / end tones Google's recogniser plays, like Siri listens without a
 * beep. Android has no switch for those tones, so the streams they play on are muted for
 * the length of one listening take and given back right after (only the ones this muted,
 * so a stream the user had muted stays muted). Our own spoken answers come after the take,
 * so they are not affected.
 */
internal class RecognizerBeeps(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val mutedByUs = mutableSetOf<Int>()

    fun mute() {
        main.removeCallbacksAndMessages(null)
        val a = audio ?: return
        for (stream in STREAMS) {
            if (stream in mutedByUs || a.isStreamMute(stream)) continue
            // Changing some streams is refused during do-not-disturb; then that one just beeps.
            if (runCatching { a.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0) }.isSuccess) mutedByUs += stream
        }
    }

    /** Gives the streams back after [delayMs], long enough for the end tone to be skipped. */
    fun restore(delayMs: Long = END_TONE_MS) {
        main.removeCallbacksAndMessages(null)
        if (delayMs <= 0) restoreNow() else main.postDelayed(::restoreNow, delayMs)
    }

    private fun restoreNow() {
        val a = audio ?: return
        for (stream in mutedByUs) runCatching { a.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0) }
        mutedByUs.clear()
    }

    private companion object {
        /** Google's app plays its tones on music on newer versions, system / notification on older ones. */
        val STREAMS = intArrayOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_SYSTEM, AudioManager.STREAM_NOTIFICATION)
        const val END_TONE_MS = 450L
    }
}

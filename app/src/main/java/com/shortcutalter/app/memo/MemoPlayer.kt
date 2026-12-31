package com.shortcutalter.app.memo

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Plays a [MemoSound], all of it or one word: from the samples themselves, because a media player's
 * seek is far too rough for a word of a fifth of a second.
 */
internal class MemoPlayer(context: Context, private val scope: CoroutineScope) {
    /** Where the sound is now (ms), or null when nothing plays. [clip]: it is one word, not the memo. */
    data class Place(val ms: Int, val clip: Boolean)

    private val audio = context.getSystemService(AudioManager::class.java)
    private val _place = MutableStateFlow<Place?>(null)
    val place: StateFlow<Place?> = _place.asStateFlow()
    private var job: Job? = null

    fun play(sound: MemoSound, fromMs: Int, toMs: Int, clip: Boolean, speed: Float = 1f) {
        val before = job
        before?.cancel()
        val from = fromMs.coerceIn(0, sound.durationMs)
        val to = toMs.coerceIn(from, sound.durationMs)
        _place.value = Place(from, clip)
        job = scope.launch(Dispatchers.IO) {
            before?.join()
            _place.value = Place(from, clip)
            try {
                run(sound, from, to, clip, speed)
            } catch (e: IllegalStateException) {
                // the phone wouldn't open its speaker: nothing is played
            } finally {
                if (job === coroutineContext[Job]) _place.value = null
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _place.value = null
    }

    private suspend fun CoroutineScope.run(sound: MemoSound, from: Int, to: Int, clip: Boolean, speed: Float) {
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val buffer = maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE / 2)
        val track = AudioTrack.Builder().setAudioAttributes(attributes)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(buffer).setTransferMode(AudioTrack.MODE_STREAM).build()
        val focus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes).build().also { audio?.requestAudioFocus(it) }
        } else null
        try {
            if (speed != 1f) runCatching { track.playbackParams = track.playbackParams.setSpeed(speed) }
            track.play()
            val feed = launch {
                var at = from
                while (isActive && at < to) {
                    val end = minOf(at + PIECE_MS, to)
                    val pcm = sound.read(at, end)
                    if (clip) soften(pcm, at == from, end == to)
                    write(track, pcm)
                    at = end
                }
                // a short sound only starts once the track's buffer is full
                write(track, ShortArray(buffer))
            }
            val length = to - from
            var still = 0
            var last = -1
            while (isActive) {
                val done = (track.playbackHeadPosition.toLong() * 1000 / RATE).toInt()
                if (done >= length) break
                // a track that stopped moving (another app took the speaker) must not hang here
                still = if (done == last) still + 1 else 0
                if (still > STUCK) break
                last = done
                _place.value = Place(from + done, clip)
                delay(TICK_MS)
            }
            feed.cancel()
        } finally {
            runCatching { track.pause(); track.flush() }
            track.release()
            if (focus != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) audio?.abandonAudioFocusRequest(focus)
        }
    }

    /** Written in bits without waiting, so stopping never waits for a full buffer. */
    private suspend fun CoroutineScope.write(track: AudioTrack, pcm: ShortArray) {
        var at = 0
        while (isActive && at < pcm.size) {
            val n = track.write(pcm, at, pcm.size - at, AudioTrack.WRITE_NON_BLOCKING)
            if (n < 0) return
            at += n
            if (at < pcm.size) delay(TICK_MS)
        }
    }

    /** Fades the cut ends of a word, which would click. */
    private fun soften(pcm: ShortArray, start: Boolean, end: Boolean) {
        val n = minOf(FADE, pcm.size / 2)
        for (i in 0 until n) {
            if (start) pcm[i] = (pcm[i] * i / n).toShort()
            if (end) pcm[pcm.size - 1 - i] = (pcm[pcm.size - 1 - i] * i / n).toShort()
        }
    }

    private companion object {
        const val RATE = MemoSound.RATE
        const val PIECE_MS = 1_000
        const val TICK_MS = 25L
        const val STUCK = 80
        const val FADE = RATE / 200
    }
}

package com.shortcutalter.app.memo

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * A memo's recording as plain sound: 16 kHz, mono, 16 bit. The recogniser hears exactly this file and
 * the screen plays from it, so a word's times point at the same samples in both. It can always be made again
 * from the recording, so it lives in the cache.
 */
internal class MemoSound(private val file: File) {
    val durationMs: Int get() = (file.length() / 2 * 1000 / RATE).toInt()

    /** The samples from [fromMs] to [toMs], as much of them as there is. */
    fun read(fromMs: Int, toMs: Int): ShortArray = RandomAccessFile(file, "r").use { f ->
        val from = (fromMs.coerceAtLeast(0).toLong() * RATE / 1000).coerceAtMost(f.length() / 2)
        val to = (toMs.coerceAtLeast(0).toLong() * RATE / 1000).coerceIn(from, f.length() / 2)
        val bytes = ByteArray(((to - from) * 2).toInt())
        f.seek(from * 2)
        f.readFully(bytes)
        ShortArray(bytes.size / 2).also { ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }
    }

    /** [count] bars of loudness (0 to 1) between two times, for drawing. */
    fun bars(fromMs: Int, toMs: Int, count: Int): FloatArray = bars(read(fromMs, toMs), count, (toMs - fromMs).toLong() * RATE / 1000)

    companion object {
        const val RATE = 16_000

        /** [span]: samples the bars stand for, more than [pcm] where the recording ends sooner. */
        fun bars(pcm: ShortArray, count: Int, span: Long = pcm.size.toLong()): FloatArray {
            val out = FloatArray(count)
            for (i in out.indices) {
                val a = (span * i / count).toInt().coerceAtMost(pcm.size)
                val b = (span * (i + 1) / count).toInt().coerceIn(a, pcm.size)
                // every few samples is enough to find a bar's height in a long recording
                val step = ((b - a) / 200).coerceAtLeast(1)
                var top = 0
                for (j in a until b step step) top = maxOf(top, abs(pcm[j].toInt()))
                out[i] = top / 32768f
            }
            val loudest = out.maxOrNull() ?: 0f
            if (loudest > 0.01f) for (i in out.indices) out[i] /= loudest
            return out
        }

        /** Decodes [recording] into [to], giving each piece to [heard] with how far along it is (0 to 1). */
        suspend fun decode(recording: File, to: File, heard: suspend (ShortArray, Float) -> Unit) {
            val part = File(to.path + ".part")
            part.parentFile?.mkdirs()
            try {
                part.outputStream().buffered().use { out ->
                    decode(recording) { pcm, done ->
                        val bytes = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                        bytes.asShortBuffer().put(pcm)
                        out.write(bytes.array())
                        heard(pcm, done)
                    }
                }
                if (!part.renameTo(to)) throw IOException("can't save ${to.name}")
            } finally {
                part.delete()
            }
        }

        private suspend fun decode(recording: File, heard: suspend (ShortArray, Float) -> Unit) {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(recording.path)
                val track = (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                } ?: throw IOException("no sound in ${recording.name}")
                extractor.selectTrack(track)
                val format = extractor.getTrackFormat(track)
                val length = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
                val c = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
                codec = c
                c.configure(format, null, null, 0)
                c.start()
                var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                var resampler: Resampler? = null
                val info = MediaCodec.BufferInfo()
                var given = false
                while (true) {
                    currentCoroutineContext().ensureActive()
                    if (!given) {
                        val i = c.dequeueInputBuffer(WAIT_US)
                        if (i >= 0) {
                            val n = extractor.readSampleData(c.getInputBuffer(i)!!, 0)
                            if (n < 0) {
                                c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                given = true
                            } else {
                                c.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val o = c.dequeueOutputBuffer(info, WAIT_US)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        rate = c.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = c.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (o < 0) continue
                    val samples = c.getOutputBuffer(o)!!.apply { position(info.offset); limit(info.offset + info.size) }
                        .order(ByteOrder.nativeOrder()).asShortBuffer()
                    val mono = ShortArray(samples.remaining() / channels) { f ->
                        var sum = 0
                        for (ch in 0 until channels) sum += samples.get(f * channels + ch)
                        (sum / channels).toShort()
                    }
                    c.releaseOutputBuffer(o, false)
                    val over = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    val r = resampler ?: Resampler(rate, RATE).also { resampler = it }
                    val pcm = r.push(mono, over)
                    if (pcm.isNotEmpty()) heard(pcm, if (length > 0) (info.presentationTimeUs.toFloat() / length).coerceIn(0f, 1f) else 0f)
                    if (over) return
                }
            } finally {
                runCatching { codec?.stop() }
                codec?.release()
                extractor.release()
            }
        }

        private const val WAIT_US = 10_000L
    }
}

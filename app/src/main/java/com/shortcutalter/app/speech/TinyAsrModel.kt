package com.shortcutalter.app.speech

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Telegram's TinyASR Arabic model (Apache-2.0): downloaded once, on the user's tap, then used
 * without internet. It has an Iraqi dialect of its own ([TinyAsrEngine.DIALECT]).
 *
 * Addresses are pinned to one commit each and the unpacked files are checked against their
 * SHA-256, so a changed or damaged file is never loaded.
 */
object TinyAsrModel {
    sealed interface State {
        data object Unsupported : State
        data object Missing : State
        data class Downloading(val percent: Int) : State
        data object Failed : State
        data object Ready : State
    }

    /** What the user downloads, for the settings text. */
    const val DOWNLOAD_MB = 32

    private class Part(val name: String, val sha256: String, val gzipBytes: Long)

    private val asr = Part("ar.tzf", "9d7104277ee5cb5e6e2b66ad135ea1eea841ea43b1eb4108227e1ad47bcfaf41", 31_288_180)
    private val vad = Part("silero_vad.onnx", "f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31", 1_936_861)
    private val parts = listOf(asr, vad)

    private val mirrors = listOf(
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/444b8ff30da9237f4b0e9532bf483d158dde40cb/models/",
        "https://raw.githubusercontent.com/dkaraush/tinyasr/c2e03f26442ab2e4b9e14c3919a85eede2f86d84/models/",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutable = MutableStateFlow<State?>(null)
    private var job: Job? = null

    fun state(context: Context): StateFlow<State?> {
        if (mutable.value == null) mutable.value = onDisk(context)
        return mutable
    }

    fun isReady(context: Context): Boolean = state(context).value == State.Ready

    internal fun asrFile(context: Context) = File(dir(context), asr.name)
    internal fun vadFile(context: Context) = File(dir(context), vad.name)

    /** Not in the phone's backup: it can always be downloaded again. */
    private fun dir(context: Context) = File(context.noBackupFilesDir, "tinyasr")

    private fun onDisk(context: Context): State = when {
        !TinyAsrNative.available -> State.Unsupported
        parts.all { File(dir(context), it.name).isFile } -> State.Ready
        else -> State.Missing
    }

    @Synchronized
    fun download(context: Context) {
        if (job?.isActive == true || !TinyAsrNative.available || isReady(context)) return
        val dir = dir(context.applicationContext)
        mutable.value = State.Downloading(0)
        job = scope.launch {
            mutable.value = runCatching {
                dir.mkdirs()
                val total = parts.sumOf { it.gzipBytes }
                var before = 0L
                for (p in parts) {
                    val target = File(dir, p.name)
                    if (!target.isFile) fetch(p, target) { done -> mutable.value = State.Downloading(((before + done) * 100 / total).toInt().coerceIn(0, 99)) }
                    before += p.gzipBytes
                }
                State.Ready
            }.getOrElse { if (it is CancellationException) throw it else State.Failed }
        }
    }

    @Synchronized
    fun delete(context: Context) {
        job?.cancel()
        val app = context.applicationContext
        TinyAsrEngine.unload()
        dir(app).deleteRecursively()
        mutable.value = onDisk(app)
    }

    private suspend fun fetch(part: Part, target: File, onBytes: (Long) -> Unit) {
        val temp = File(target.path + ".part")
        var problem: Exception? = null
        for (base in mirrors) {
            try {
                val c = URL(base + part.name + ".gz").openConnection() as HttpURLConnection
                c.connectTimeout = TIMEOUT_MS
                c.readTimeout = TIMEOUT_MS
                // The body is itself a .gz: ask for it as it is, not compressed again (and undone) on the way.
                c.setRequestProperty("Accept-Encoding", "identity")
                try {
                    if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
                    val coroutine = currentCoroutineContext()
                    unpack(c.inputStream, temp, part.sha256) { coroutine.ensureActive(); onBytes(it) }
                } finally {
                    c.disconnect()
                }
                if (!temp.renameTo(target)) throw IOException("can't save ${target.name}")
                return
            } catch (e: IOException) {
                problem = e
                temp.delete()
            }
        }
        throw problem ?: IOException("no mirror")
    }

    /** Unpacks [gz] into [out] and checks it. [onBytes]: how much of the download has been read. */
    internal fun unpack(gz: InputStream, out: File, sha256: String, onBytes: (Long) -> Unit = {}) {
        val counted = object : FilterInputStream(gz) {
            var count = 0L
            override fun read(): Int = super.read().also { if (it >= 0) count++ }
            override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) count += it }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        GZIPInputStream(counted, BUFFER).use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(BUFFER)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                    output.write(buf, 0, n)
                    onBytes(counted.count)
                }
            }
        }
        val got = digest.digest().joinToString("") { "%02x".format(it) }
        if (got != sha256) {
            out.delete()
            throw IOException("checksum mismatch")
        }
    }

    private const val TIMEOUT_MS = 20_000
    private const val BUFFER = 64 * 1024
}

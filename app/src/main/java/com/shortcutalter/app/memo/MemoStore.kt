package com.shortcutalter.app.memo

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Environment
import com.shortcutalter.app.speech.TinyAsrEngine
import com.shortcutalter.app.speech.TinyAsrModel
import com.shortcutalter.app.speech.TinyAsrNative
import com.shortcutalter.app.wake.WakeLog
import com.shortcutalter.core.memo.MemoText
import com.shortcutalter.core.memo.MemoWord
import com.shortcutalter.core.memo.VoiceMemo
import com.shortcutalter.core.memo.VoiceMemoCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** A recording and, once it was heard, its text. [name]: its file's name without the ending. */
data class MemoEntry(
    val name: String,
    val createdAt: Long,
    val durationMs: Int,
    val memo: VoiceMemo? = null,
    val work: Work = Work.None,
) {
    sealed interface Work {
        data object None : Work

        /** Being turned into text: [done] 0 to 1, and the words so far. */
        data class Hearing(val done: Float, val words: List<MemoWord>) : Work
        data object Failed : Work
    }
}

/**
 * The voice memos: recordings of [com.shortcutalter.app.widget.VoiceNoteRecordingService] in the app's own
 * folder, each with its text in a file beside it. TinyASR turns them into text on the phone,
 * one at a time.
 */
class MemoStore private constructor(private val context: Context) {
    private val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), FOLDER)
    private val cache = File(context.cacheDir, "memos")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val hearing = Mutex()
    private val sounds = Mutex()
    private val writing = Mutex()
    private val jobs = HashMap<String, Job>()
    private val _entries = MutableStateFlow<List<MemoEntry>?>(null)

    /** Newest first; null until the folder was read. */
    val entries: StateFlow<List<MemoEntry>?> = _entries.asStateFlow()
    val corrections = MemoCorrections(File(context.filesDir, "memo_corrections.json"))
    private val loaded = CompletableDeferred<Unit>()

    init {
        scope.launch(Dispatchers.IO) {
            dir.listFiles { f -> f.name.endsWith(DELETED) }?.forEach { it.delete() }
            _entries.value = dir.listFiles { f -> f.extension == "m4a" }.orEmpty().mapNotNull(::entry).sortedByDescending { it.createdAt }
            loaded.complete(Unit)
        }
    }

    fun recording(name: String) = File(dir, "$name.m4a")
    private fun textFile(name: String) = File(dir, "$name.json")

    private fun entry(file: File): MemoEntry? {
        if (file.length() == 0L) return null
        val name = file.nameWithoutExtension
        val memo = textFile(name).takeIf { it.isFile }?.let { f -> runCatching { VoiceMemoCodec.decode(f.readText()) }.getOrNull() }
        return MemoEntry(name, file.lastModified(), duration(file), memo)
    }

    private fun duration(file: File): Int {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull() ?: 0
        } catch (e: RuntimeException) {
            0
        } finally {
            runCatching { r.release() }
        }
    }

    private fun change(name: String, how: (MemoEntry) -> MemoEntry) =
        _entries.update { all -> all?.map { if (it.name == name) how(it) else it } }

    fun find(name: String): MemoEntry? = _entries.value?.firstOrNull { it.name == name }

    /** Takes in a recording that was just made and turns it into text, even if nobody waits for it. */
    fun takeIn(file: File): Deferred<MemoEntry?> = scope.async { added(file) }

    private suspend fun added(file: File): MemoEntry? {
        loaded.await()
        val new = withContext(Dispatchers.IO) { entry(file) } ?: return null
        _entries.update { all -> (listOf(new) + all.orEmpty().filterNot { it.name == new.name }) }
        hear(new.name)?.join()
        return find(new.name)
    }

    /**
     * Turns a recording into text, unless that is under way. Null when no language is downloaded yet.
     * What the memo said before is replaced only once the new text is complete.
     */
    @Synchronized
    fun hear(name: String): Job? {
        jobs[name]?.takeIf { it.isActive }?.let { return it }
        val code = TinyAsrModel.codeFor(context, null) ?: return null
        change(name) { it.copy(work = MemoEntry.Work.Hearing(0f, emptyList())) }
        return scope.launch {
            try {
                val words = hearing.withLock { recognise(name, code) }
                val memo = VoiceMemo(code, words)
                save(name, memo)
                change(name) { it.copy(memo = memo, work = MemoEntry.Work.None) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WakeLog.add("memo: ${e.message}")
                change(name) { it.copy(work = MemoEntry.Work.Failed) }
            }
        }.also { jobs[name] = it }
    }

    private suspend fun recognise(name: String, code: String): List<MemoWord> {
        val words = mutableListOf<MemoWord>()
        val sound = sound(name)
        val length = sound.durationMs
        val thread = TinyAsrEngine.thread
        val native = withContext(thread) { TinyAsrEngine.memoBegin(context, code, corrections.words()) }
        try {
            var at = 0
            // in bits, so a command said meanwhile gets its turn on the recogniser's thread
            while (at < length || at == 0) {
                val to = minOf(at + PIECE_MS, length)
                val pcm = withContext(Dispatchers.IO) { sound.read(at, to) }
                withContext(thread) { TinyAsrNative.memoPush(native, pcm, pcm.size, to >= length) }
                at = maxOf(to, 1)
                while (true) {
                    val said = withContext(thread) { TinyAsrNative.memoNext(native) } ?: break
                    words += MemoText.read(said)
                    val done = (words.lastOrNull()?.end ?: 0).toFloat() / length.coerceAtLeast(1)
                    change(name) { it.copy(work = MemoEntry.Work.Hearing(done.coerceIn(0f, 1f), words.toList())) }
                }
                if (to >= length) break
            }
            return words
        } finally {
            withContext(kotlinx.coroutines.NonCancellable + thread) { TinyAsrEngine.memoEnd(native) }
        }
    }

    /** The recording as samples, decoded on first use. */
    internal suspend fun sound(name: String): MemoSound = sounds.withLock {
        withContext(Dispatchers.IO) {
            val file = File(cache, "$name.pcm")
            if (!file.isFile) MemoSound.decode(recording(name), file) { _, _ -> }
            MemoSound(file)
        }
    }

    private suspend fun save(name: String, memo: VoiceMemo) = writing.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(dir, "$name.json.tmp")
            tmp.writeText(VoiceMemoCodec.encode(memo))
            tmp.renameTo(textFile(name))
        }
    }

    /** Puts [memo] in the place of the text (a corrected word, or an undo). */
    fun put(name: String, memo: VoiceMemo) {
        change(name) { it.copy(memo = memo) }
        // the newest text wins, whichever save comes last
        scope.launch { find(name)?.memo?.let { save(name, it) } }
    }

    /** The recording and its text go, but can be brought back with [restore] until the app is next started. */
    fun delete(name: String) {
        synchronized(this) { jobs.remove(name) }?.cancel()
        _entries.update { all -> all?.filterNot { it.name == name } }
        scope.launch(Dispatchers.IO) {
            writing.withLock { for (f in listOf(recording(name), textFile(name))) if (f.isFile) f.renameTo(File(f.path + DELETED)) }
            File(cache, "$name.pcm").delete()
        }
    }

    fun restore(entry: MemoEntry) {
        scope.launch(Dispatchers.IO) {
            writing.withLock { for (f in listOf(recording(entry.name), textFile(entry.name))) File(f.path + DELETED).let { if (it.isFile) it.renameTo(f) } }
            _entries.update { all -> (all.orEmpty().filterNot { it.name == entry.name } + entry.copy(work = MemoEntry.Work.None)).sortedByDescending { it.createdAt } }
        }
    }

    companion object {
        const val FOLDER = "voice_notes"
        private const val DELETED = ".deleted"
        private const val PIECE_MS = 5_000

        @Volatile private var instance: MemoStore? = null

        fun get(context: Context): MemoStore =
            instance ?: synchronized(this) { instance ?: MemoStore(context.applicationContext).also { instance = it } }
    }
}

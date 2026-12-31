package com.shortcutalter.app.speech

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

/**
 * The loaded TinyASR model. All native calls run on [thread], one after another. The model
 * takes about 100 MB of memory, so it is let go after [IDLE_MS] without use; loading it again
 * takes well under a second on most phones.
 */
internal object TinyAsrEngine {
    val thread = Executors.newSingleThreadExecutor { Thread(it, "tinyasr") }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + thread)
    private var models = 0L
    private var modelsFile: String? = null
    private var idle: Job? = null

    /**
     * On [thread]. [code]: the model's own language code (see [TinyAsrModel.codeFor]). Throws
     * when the model can't be loaded. Pair with [end].
     */
    fun begin(context: Context, code: String, phrases: List<String>, lowCpu: Boolean = false): Long =
        TinyAsrNative.begin(models(context, code), code, phrases.take(MAX_PHRASES).toTypedArray(), lowCpu || isSlow(context))

    /** On [thread]: like [begin], for a finished recording. Pair with [memoEnd]. */
    fun memoBegin(context: Context, code: String, phrases: List<String>): Long =
        TinyAsrNative.memoBegin(models(context, code), code, phrases.take(MAX_PHRASES).toTypedArray())

    /** On [thread]. */
    fun memoEnd(memo: Long) {
        TinyAsrNative.memoEnd(memo)
        letGoLater()
    }

    private fun models(context: Context, code: String): Long {
        idle?.cancel()
        val file = TinyAsrModel.fileFor(context, code).path
        if (models != 0L && modelsFile != file) free()
        if (models == 0L) {
            models = TinyAsrNative.load(file, TinyAsrModel.vadFile(context).path)
            modelsFile = file
        }
        return models
    }

    /** On [thread]. */
    fun end(take: Long) {
        TinyAsrNative.end(take)
        letGoLater()
    }

    private fun letGoLater() {
        idle?.cancel()
        idle = scope.launch {
            delay(IDLE_MS)
            free()
        }
    }

    fun unload() {
        scope.launch { free() }
    }

    private fun free() {
        // A take keeps its own hold on the model, so this is safe while one is running.
        if (models != 0L) TinyAsrNative.free(models)
        models = 0L
        modelsFile = null
    }

    /** Older cores without the dot-product instructions, or little memory. */
    private fun isSlow(context: Context): Boolean =
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true ||
            runCatching { "asimddp" !in File("/proc/cpuinfo").readText() }.getOrDefault(true)

    private const val MAX_PHRASES = 32
    private const val IDLE_MS = 120_000L
}

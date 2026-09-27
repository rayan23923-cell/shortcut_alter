package com.shortcutalter.app.speech

import android.content.Context
import org.vosk.Model

/**
 * Caches the one currently-loaded Vosk [Model] across listening sessions.
 * [VoskModelManager.loadModel]'s own doc comment flagged loading fresh every time as "a
 * deliberate simplicity-over-latency tradeoff left as a future optimization" — this is that
 * optimization. Loading a Vosk model from disk takes several seconds (measured ~2.5s for the
 * small Arabic model on a mid-range tablet), and that used to happen on *every* "press and
 * talk," even the second one in a row using the exact same model.
 *
 * A single-entry cache, not a map of every model ever used — only one engine/model is
 * selected in Settings at a time, and holding more than one loaded acoustic model in memory
 * at once has no benefit, only cost. [evict] drops it the moment the cached model's files
 * change underneath it (Settings deleting or re-downloading it).
 */
object VoskModelCache {
    private var cachedId: String? = null
    private var cachedModel: Model? = null

    /** Blocking, same convention as [VoskModelManager.loadModel] — callers run this on
     * `Dispatchers.IO` themselves. */
    @Synchronized
    fun obtain(context: Context, model: VoskModelInfo): Model {
        cachedModel?.let { if (cachedId == model.id) return it }
        cachedModel?.close()
        val loaded = VoskModelManager.loadModel(context, model)
        cachedModel = loaded
        cachedId = model.id
        return loaded
    }

    /** Call after [modelId]'s on-disk files are deleted or replaced, so a later [obtain]
     * never hands back a [Model] whose backing files are gone or stale. */
    @Synchronized
    fun evict(modelId: String) {
        if (cachedId != modelId) return
        cachedModel?.close()
        cachedModel = null
        cachedId = null
    }
}

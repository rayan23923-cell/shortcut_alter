package com.shortcutalter.app.wake

import android.content.Context
import com.shortcutalter.core.wake.NameEmbeddings
import com.shortcutalter.core.wake.WakeWordModel
import java.io.File

/** The wake word's settings and the learned model (the user's own recordings, on the phone only). */
class WakeWordStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("wake_word", Context.MODE_PRIVATE)
    private val file get() = File(app.filesDir, "wake/model.bin")

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) = prefs.edit().putBoolean("enabled", v).apply()

    /** 0..1: higher wakes more easily (and more often by mistake). */
    var sensitivity: Float
        // A new key: values set for the old ear (often turned right down against false wakes)
        // made the neural one refuse the owner's own voice (diagnostics 2026-12-26).
        get() = prefs.getFloat("sensitivity_neural", 0.5f)
        set(v) = prefs.edit().putFloat("sensitivity_neural", v.coerceIn(0f, 1f)).apply()

    /** The assistant's name, shown and used as the wake word's label. */
    var assistantName: String
        get() = prefs.getString("name", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_NAME
        set(v) = prefs.edit().putString("name", v.trim()).apply()

    fun model(): WakeWordModel? = runCatching { if (file.exists()) WakeWordModel.fromBytes(file.readBytes()) else null }.getOrNull()

    val hasModel: Boolean get() = file.exists()

    fun save(model: WakeWordModel) {
        file.parentFile?.mkdirs()
        file.writeBytes(model.toBytes())
    }

    private val namesFile get() = File(app.filesDir, "wake/names.bin")
    private val takesDir get() = File(app.filesDir, "wake/takes")

    /** The name as speech embeddings (the neural matcher). Null until the user has recorded with it. */
    fun names(): NameEmbeddings? = runCatching { if (namesFile.exists()) NameEmbeddings.fromBytes(namesFile.readBytes()) else null }.getOrNull()
        ?.let { n ->
            // Builds before 2026-12-26 learned the owner's own silent calls as mistakes: drop them once.
            // Earlier builds learned from wakes after the fact (silent calls as mistakes, far-off
            // voices as the name): both went wrong, so what they learned is dropped once.
            if ((n.negatives.isNotEmpty() || n.learned.isNotEmpty()) && !prefs.getBoolean("learning_cleared", false)) {
                NameEmbeddings(n.templates, n.mean, emptyList(), emptyList()).also {
                    saveNames(it)
                    prefs.edit().putBoolean("learning_cleared", true).apply()
                }
            } else {
                n
            }
        }

    val hasNames: Boolean get() = namesFile.exists()

    fun saveNames(names: NameEmbeddings) {
        namesFile.parentFile?.mkdirs()
        namesFile.writeBytes(names.toBytes())
    }

    /**
     * The user's takes themselves (16 kHz PCM, on the phone only), so a better matcher in a
     * later update can learn from them without asking the user to record again.
     */
    fun saveTakes(takes: List<ShortArray>) {
        takesDir.deleteRecursively()
        takesDir.mkdirs()
        takes.forEachIndexed { i, pcm ->
            val bytes = java.nio.ByteBuffer.allocate(pcm.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { bytes.putShort(it) }
            File(takesDir, "take$i.pcm").writeBytes(bytes.array())
        }
    }

    fun takes(): List<ShortArray> = takesDir.listFiles { f -> f.name.endsWith(".pcm") }.orEmpty().sortedBy { it.name }.map { f ->
        val b = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        ShortArray(b.remaining() / 2) { b.short }
    }

    /**
     * How loud the owner's quietest take was, minus a margin (dB, same scale as
     * WakeWordDetector.levelDb). A voice far quieter than any take is someone across the room
     * or a TV, not the owner talking to the phone. Null with no takes kept.
     */
    fun quietestNameDb(): Float? {
        val levels = takes().mapNotNull { t ->
            val frames = (0 until t.size / 160).map { k -> com.shortcutalter.core.wake.WakeWordDetector.levelDb(t.copyOfRange(k * 160, k * 160 + 160)) }
            frames.sortedDescending().getOrNull(frames.size / 20)
        }
        return levels.minOrNull()?.minus(FAR_MARGIN_DB)
    }

    fun forget() {
        file.delete()
        namesFile.delete()
        takesDir.deleteRecursively()
        enabled = false
    }

    companion object {
        const val DEFAULT_NAME = "ريان"
    }
}

/**
 * Two seconds of microphone buffer: while the name check runs on a burst, the sound keeps
 * arriving and is waited for, instead of being dropped (which cut words and made it miss).
 */
/** "From a step away" is one of the takes; this leaves room for a little further still. */
private const val FAR_MARGIN_DB = 9f

internal const val MIC_BUFFER_BYTES = 16_000 * 2 * 2

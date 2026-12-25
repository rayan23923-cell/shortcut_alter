package com.shortcutalter.app.wake

import android.content.Context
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
        get() = prefs.getFloat("sensitivity", 0.5f)
        set(v) = prefs.edit().putFloat("sensitivity", v.coerceIn(0f, 1f)).apply()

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

    fun forget() {
        file.delete()
        enabled = false
    }

    companion object {
        const val DEFAULT_NAME = "ريان"
    }
}

package com.shortcutalter.app.trigger

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Holds the user's own Anthropic API key for the AI shortcut generator (Phase 3 of
 * docs/SMART_AI_PLAN.md — "Bring Your Own API Key", no server exists for this app).
 * Unlike every other `*Store` in this package, this is a secret, so it's backed by
 * `EncryptedSharedPreferences` (AES256-GCM, key wrapped by the Android Keystore) rather
 * than plain `SharedPreferences` — the key never needs to be readable outside this app,
 * and a plain prefs file is trivially readable on a rooted device or from a backup.
 */
class AiSettingsStore(context: Context) {
    private val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "ai_settings_encrypted",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_API_KEY, value).apply()
        }

    fun hasApiKey(): Boolean = apiKey.isNotBlank()

    private companion object {
        const val KEY_API_KEY = "anthropic_api_key"
    }
}

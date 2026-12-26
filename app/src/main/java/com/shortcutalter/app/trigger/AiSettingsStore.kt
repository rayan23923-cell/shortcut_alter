package com.shortcutalter.app.trigger

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Holds the user's own API key(s) for the AI features (Phase 3/4/8 of docs/SMART_AI_PLAN.md
 * — "Bring Your Own API Key", no server exists for this app) and which [AiProvider] is
 * active. Unlike every other `*Store` in this package, these are secrets, so they're backed
 * by `EncryptedSharedPreferences` (AES256-GCM, key wrapped by the Android Keystore) rather
 * than plain `SharedPreferences` — a key never needs to be readable outside this app, and a
 * plain prefs file is trivially readable on a rooted device or from a backup.
 *
 * Both providers' keys are kept (not just the active one) so switching [provider] back and
 * forth doesn't lose whichever key isn't currently selected — [ANTHROPIC][AiProvider.ANTHROPIC]
 * is the default, the same "nothing that used to work changes unless the user opts in" rule
 * every other engine/behavior toggle in this app follows (existing users already have an
 * Anthropic key configured; switching their default to a provider they've never set up would
 * silently break "Create with AI").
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

    var provider: AiProvider
        get() = AiProvider.entries.find { it.id == prefs.getString(KEY_PROVIDER, null) } ?: AiProvider.ANTHROPIC
        set(value) {
            prefs.edit().putString(KEY_PROVIDER, value.id).apply()
        }

    var anthropicApiKey: String
        get() = prefs.getString(KEY_ANTHROPIC_API_KEY, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_ANTHROPIC_API_KEY, value).apply()
        }

    var geminiApiKey: String
        get() = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_GEMINI_API_KEY, value).apply()
        }

    /** The key for whichever [provider] is currently active — what [AiRouter] actually
     * sends requests with. */
    var activeApiKey: String
        get() = when (provider) {
            AiProvider.ANTHROPIC -> anthropicApiKey
            AiProvider.GEMINI -> geminiApiKey
        }
        set(value) {
            when (provider) {
                AiProvider.ANTHROPIC -> anthropicApiKey = value
                AiProvider.GEMINI -> geminiApiKey = value
            }
        }

    fun hasApiKey(): Boolean = bestProvider != null

    /** Gemini whenever its (free) key is set, else the selected provider if it has a key:
     * a user who only pasted a Gemini key gets ريان's AI help without also switching the
     * provider picker. */
    val bestProvider: AiProvider?
        get() = when {
            geminiApiKey.isNotBlank() -> AiProvider.GEMINI
            activeApiKey.isNotBlank() -> provider
            else -> null
        }

    private companion object {
        const val KEY_PROVIDER = "ai_provider"
        // Pref key kept as "anthropic_api_key" (unchanged from before Gemini existed) so
        // upgrading the app doesn't lose an already-configured Anthropic key.
        const val KEY_ANTHROPIC_API_KEY = "anthropic_api_key"
        const val KEY_GEMINI_API_KEY = "gemini_api_key"
    }
}

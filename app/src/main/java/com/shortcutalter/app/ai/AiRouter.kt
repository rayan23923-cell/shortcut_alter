package com.shortcutalter.app.ai

import com.shortcutalter.app.trigger.AiProvider
import com.shortcutalter.app.trigger.AiSettingsStore

/**
 * Dispatches to whichever [AiProvider] [AiSettingsStore.provider] currently selects —
 * [AnthropicClient] or [GeminiClient] — so [AiShortcutGenerator], [AiCommandFallback], and
 * `VisionActions` each write their provider-agnostic logic once instead of three separate
 * `when (provider)` blocks (and three separate "is the key for this provider blank" checks).
 * Both underlying clients' own exceptions are normalized to [AiRouterException] here, so
 * callers catch exactly one type regardless of which provider is active.
 */
object AiRouter {
    /** [offline] is true when the provider couldn't be reached at all (no connection). */
    class AiRouterException(message: String, val offline: Boolean = false) : Exception(message)

    fun sendMessage(settingsStore: AiSettingsStore, system: String, userMessage: String, maxTokens: Int): String =
        sendMessageVia(settingsStore.provider, settingsStore, system, userMessage, maxTokens)

    /** To [AiSettingsStore.bestProvider] (Gemini first when its key is set). */
    fun sendBest(settingsStore: AiSettingsStore, system: String, userMessage: String, maxTokens: Int): String =
        sendMessageVia(settingsStore.bestProvider ?: settingsStore.provider, settingsStore, system, userMessage, maxTokens)

    /** Like [sendMessage], but to [provider] regardless of which one Settings selects —
     * used where one provider is preferred whenever its key is set (see
     * [AiShortcutGenerator], which always tries Gemini first). */
    fun sendMessageVia(provider: AiProvider, settingsStore: AiSettingsStore, system: String, userMessage: String, maxTokens: Int): String {
        val apiKey = when (provider) {
            AiProvider.ANTHROPIC -> settingsStore.anthropicApiKey
            AiProvider.GEMINI -> settingsStore.geminiApiKey
        }
        if (apiKey.isBlank()) throw AiRouterException(missingKeyMessage(provider))
        return try {
            when (provider) {
                AiProvider.ANTHROPIC -> AnthropicClient.sendMessage(apiKey, system, userMessage, maxTokens)
                AiProvider.GEMINI -> GeminiClient.sendMessage(apiKey, system, userMessage, maxTokens)
            }
        } catch (e: AnthropicClient.AnthropicException) {
            throw AiRouterException(e.message ?: "Couldn't reach Anthropic", e.offline)
        } catch (e: GeminiClient.GeminiException) {
            throw AiRouterException(e.message ?: "Couldn't reach Gemini", e.offline)
        }
    }

    fun sendVisionMessage(settingsStore: AiSettingsStore, prompt: String, imageBase64: String, mediaType: String, maxTokens: Int): String {
        val apiKey = settingsStore.activeApiKey
        if (apiKey.isBlank()) throw AiRouterException(missingKeyMessage(settingsStore.provider))
        return try {
            when (settingsStore.provider) {
                AiProvider.ANTHROPIC -> AnthropicClient.sendVisionMessage(apiKey, prompt, imageBase64, mediaType, maxTokens)
                AiProvider.GEMINI -> GeminiClient.sendVisionMessage(apiKey, prompt, imageBase64, mediaType, maxTokens)
            }
        } catch (e: AnthropicClient.AnthropicException) {
            throw AiRouterException(e.message ?: "Couldn't reach Anthropic")
        } catch (e: GeminiClient.GeminiException) {
            throw AiRouterException(e.message ?: "Couldn't reach Gemini")
        }
    }

    private fun missingKeyMessage(provider: AiProvider): String = when (provider) {
        AiProvider.ANTHROPIC ->
            "Add your Anthropic API key in Settings first — this feature sends your request to Anthropic's servers using your own key."
        AiProvider.GEMINI ->
            "Add your Gemini API key in Settings first — this feature sends your request to Google's servers using your own key."
    }
}

package com.shortcutalter.app.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Thin, shared wrapper around Anthropic's Messages API (text-only) — the "bring your own
 * API key" HTTP call is identical for [AiShortcutGenerator] (Phase 3) and
 * [AiCommandFallback] (Phase 8), so the request/response shape and error handling live in
 * exactly one place instead of being copy-pasted per feature.
 */
object AnthropicClient {
    const val DEFAULT_MODEL = "claude-sonnet-5"
    private const val API_URL = "https://api.anthropic.com/v1/messages"

    class AnthropicException(message: String) : Exception(message)

    /** Blocking — callers run this on `Dispatchers.IO` themselves (same convention as
     * `WebActions.getContents`). Returns the first text content block's text; throws
     * [AnthropicException] with a message that's already safe to show the user. */
    fun sendMessage(apiKey: String, system: String, userMessage: String, maxTokens: Int, model: String = DEFAULT_MODEL): String {
        val requestBody = Json.encodeToString(
            AnthropicRequest.serializer(),
            AnthropicRequest(model, maxTokens, system, listOf(AnthropicMessage("user", userMessage))),
        )
        val connection = URL(API_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30_000
            connection.readTimeout = 30_000
            connection.doOutput = true
            connection.setRequestProperty("content-type", "application/json")
            connection.setRequestProperty("x-api-key", apiKey)
            connection.setRequestProperty("anthropic-version", "2023-06-01")
            connection.outputStream.use { it.write(requestBody.toByteArray()) }

            val ok = connection.responseCode in 200..299
            val text = (if (ok) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (!ok) {
                throw AnthropicException(
                    if (connection.responseCode == 401) "That Anthropic API key was rejected — check it in Settings"
                    else "Anthropic request failed (HTTP ${connection.responseCode})",
                )
            }
            val parsed = try {
                Json.decodeFromString(AnthropicResponse.serializer(), text)
            } catch (e: Exception) {
                throw AnthropicException("Anthropic returned something this app couldn't read")
            }
            return parsed.content.firstOrNull { it.type == "text" }?.text.orEmpty()
        } catch (e: UnknownHostException) {
            throw AnthropicException("No internet connection")
        } catch (e: SocketTimeoutException) {
            throw AnthropicException("Anthropic didn't respond in time")
        } catch (e: IOException) {
            throw AnthropicException("Couldn't reach Anthropic: ${e.message}")
        } finally {
            connection.disconnect()
        }
    }
}

@Serializable
private data class AnthropicRequest(
    val model: String,
    @SerialName("max_tokens") val maxTokens: Int,
    val system: String,
    val messages: List<AnthropicMessage>,
)

@Serializable
private data class AnthropicMessage(val role: String, val content: String)

@Serializable
private data class AnthropicResponse(val content: List<AnthropicContentBlock> = emptyList())

@Serializable
private data class AnthropicContentBlock(val type: String = "", val text: String = "")

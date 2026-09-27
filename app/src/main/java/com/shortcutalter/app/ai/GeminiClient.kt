package com.shortcutalter.app.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Thin, shared wrapper around Google's Gemini `generateContent` REST API — the free-tier
 * [com.shortcutalter.app.trigger.AiProvider] alternative to [AnthropicClient], routed to by
 * [AiRouter] exactly the same way. Mirrors [AnthropicClient]'s own structure (request
 * building, blocking HTTP call, typed exception, response parsing) deliberately, so the two
 * providers stay interchangeable behind [AiRouter] with no special-casing per feature.
 *
 * A Gemini API key is free to generate at https://aistudio.google.com/apikey — no payment
 * method needed, unlike Anthropic's — which is the whole reason this provider exists
 * alongside Anthropic rather than replacing it.
 */
object GeminiClient {
    // Gemini's real response carries plenty of fields this app never reads (usageMetadata,
    // modelVersion, each candidate's finishReason/safetyRatings/role, ...) — the default
    // Json() throws on any key a data class doesn't declare, so every real response failed
    // to parse here even on a fully successful request, surfacing as "Gemini returned
    // something this app couldn't read". ignoreUnknownKeys lets this stay the minimal
    // "only the fields we use" shape below without choking on everything else Gemini sends.
    private val JSON = Json { ignoreUnknownKeys = true }


    // "gemini-2.5-flash" (this constant's original value) now returns HTTP 404 — Google
    // moved it to the legacy/access-limited tier as newer model generations shipped, the
    // exact way a hardcoded version number here goes stale over and over. "gemini-flash-latest"
    // is Google's own documented alias for this reason: it always resolves to whichever
    // flash model Google currently recommends, hot-swapped on their end, so this app never
    // has to chase a moving model name again.
    const val DEFAULT_MODEL = "gemini-flash-latest"
    private const val API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    /** [offline] marks a failure to reach Google at all (no connection), as opposed to
     * Gemini answering with an error — callers with an offline path can fall back to it. */
    class GeminiException(message: String, val offline: Boolean = false) : Exception(message)

    /** Blocking — callers run this on `Dispatchers.IO` themselves (same convention as
     * [AnthropicClient.sendMessage]). Returns the first candidate's first text part; throws
     * [GeminiException] with a message that's already safe to show the user. */
    fun sendMessage(apiKey: String, system: String, userMessage: String, maxTokens: Int, model: String = DEFAULT_MODEL): String {
        val requestBody = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { add(buildJsonObject { put("text", system) }) }
            }
            putJsonArray("contents") {
                add(buildJsonObject { putJsonArray("parts") { add(buildJsonObject { put("text", userMessage) }) } })
            }
            putJsonObject("generationConfig") { put("maxOutputTokens", maxTokens) }
        }.toString()
        return send(apiKey, model, requestBody)
    }

    /** Same request/response handling as [sendMessage], but with a base64-encoded image
     * alongside the text prompt in the one content entry's parts — Gemini's `inlineData`
     * vision input shape, used by `VisionActions`' `vision.describe_image`. */
    fun sendVisionMessage(
        apiKey: String,
        prompt: String,
        imageBase64: String,
        mediaType: String,
        maxTokens: Int,
        model: String = DEFAULT_MODEL,
    ): String {
        val requestBody = buildJsonObject {
            putJsonArray("contents") {
                add(
                    buildJsonObject {
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", prompt) })
                            add(buildJsonObject { putJsonObject("inlineData") { put("mimeType", mediaType); put("data", imageBase64) } })
                        }
                    },
                )
            }
            putJsonObject("generationConfig") { put("maxOutputTokens", maxTokens) }
        }.toString()
        return send(apiKey, model, requestBody)
    }

    /** 503 (model overloaded), 429 (rate limited) and 500 are routine, transient noise on
     * Gemini's free tier — not a sign anything's actually wrong — so they're retried quietly
     * (the caller just keeps showing its "Generating…" spinner) rather than surfaced. The
     * free tier's per-minute limit usually needs tens of seconds to clear, and Google says
     * how long in the 429 body (`"retryDelay": "34s"`) or a Retry-After header, so that
     * wait is honored when given; otherwise the delay backs off. Retrying stops once
     * [MAX_TOTAL_WAIT_MS] would be exceeded, or straight away for a *daily* quota, which no
     * amount of waiting a minute fixes. */
    private val BACKOFF_MS = longArrayOf(2_000, 4_000, 8_000, 15_000, 30_000)
    private const val MAX_SINGLE_WAIT_MS = 60_000L
    private const val MAX_TOTAL_WAIT_MS = 120_000L
    private val RETRY_DELAY = Regex("\"retryDelay\"\\s*:\\s*\"(\\d+(?:\\.\\d+)?)s\"")

    /** How long to wait before retrying a failed request, or null if it shouldn't be
     * retried. Pure, so the policy is unit-testable without a network. */
    internal fun retryDelayMs(code: Int, body: String, retryAfterHeader: String?, attempt: Int, waitedMs: Long): Long? {
        if (code != 429 && code != 503 && code != 500) return null
        if (code == 429 && isDailyQuota(body)) return null
        if (attempt >= BACKOFF_MS.size) return null
        val suggested = RETRY_DELAY.find(body)?.groupValues?.get(1)?.toDoubleOrNull()?.let { (it * 1000).toLong() }
            ?: retryAfterHeader?.trim()?.toLongOrNull()?.let { it * 1000 }
        val delay = maxOf(suggested ?: 0L, BACKOFF_MS[attempt]).coerceAtMost(MAX_SINGLE_WAIT_MS)
        return delay.takeIf { waitedMs + it <= MAX_TOTAL_WAIT_MS }
    }

    internal fun isDailyQuota(body: String): Boolean = body.contains("PerDay", ignoreCase = true)

    private fun send(apiKey: String, model: String, requestBody: String): String {
        var attempt = 0
        var waitedMs = 0L
        while (true) {
            val connection = URL("$API_BASE/$model:generateContent").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 30_000
                connection.readTimeout = 30_000
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.setRequestProperty("x-goog-api-key", apiKey)
                connection.outputStream.use { it.write(requestBody.toByteArray()) }

                val code = connection.responseCode
                val ok = code in 200..299
                val text = (if (ok) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (!ok) {
                    val delay = retryDelayMs(code, text, connection.getHeaderField("Retry-After"), attempt, waitedMs)
                    if (delay != null) {
                        Thread.sleep(delay)
                        waitedMs += delay
                        attempt++
                        continue
                    }
                    throw GeminiException(
                        when {
                            // Gemini rejects a bad/missing key with 400 (INVALID_ARGUMENT) or
                            // 403 (PERMISSION_DENIED), not Anthropic's 401 — both mean the same
                            // thing from this app's point of view: the configured key isn't usable.
                            code == 400 || code == 403 -> "That Gemini API key was rejected — check it in Settings"
                            code == 429 && isDailyQuota(text) ->
                                "This Gemini key has used up today's free requests — try again tomorrow or use another key"
                            code == 503 || code == 500 -> "Gemini is still overloaded after several retries — try again in a minute"
                            code == 429 -> "Gemini is still rate-limiting after several retries — try again in a minute"
                            else -> "Gemini request failed (HTTP $code)"
                        },
                    )
                }
                val parsed = try {
                    JSON.decodeFromString(GeminiResponse.serializer(), text)
                } catch (e: Exception) {
                    throw GeminiException("Gemini returned something this app couldn't read")
                }
                return parsed.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
            } catch (e: UnknownHostException) {
                throw GeminiException("No internet connection", offline = true)
            } catch (e: SocketTimeoutException) {
                throw GeminiException("Gemini didn't respond in time")
            } catch (e: IOException) {
                throw GeminiException("Couldn't reach Gemini: ${e.message}", offline = true)
            } finally {
                connection.disconnect()
            }
        }
    }
}

@Serializable
private data class GeminiResponse(val candidates: List<GeminiCandidate> = emptyList())

@Serializable
private data class GeminiCandidate(val content: GeminiContent = GeminiContent())

@Serializable
private data class GeminiContent(val parts: List<GeminiPart> = emptyList())

@Serializable
private data class GeminiPart(val text: String = "")

package com.shortcutalter.app.ai

import com.shortcutalter.app.trigger.AiSettingsStore
import com.shortcutalter.core.engine.ActionRegistry
import com.shortcutalter.core.model.ActionStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

/** Outcome of [AiShortcutGenerator.generate] — never throws, so the caller (a ViewModel)
 * can show a plain error message without a try/catch around a suspend call. */
sealed interface AiGenerateResult {
    data class Success(val steps: List<ActionStep>) : AiGenerateResult
    data class Failure(val message: String) : AiGenerateResult
}

/**
 * Phase 3 of docs/SMART_AI_PLAN.md — turns a free-form request ("ذكّرني أشرب مي كل ساعة")
 * into real [ActionStep]s using only action types this device actually has registered.
 * No new execution engine: this is purely a "translation" layer that hands its output to
 * the normal editor, unsaved, for the user to review before anything runs.
 *
 * `ActionRegistry.catalog` is already shaped exactly like a tool-use schema (type + title +
 * description + named/typed params for every registered action), so it's serialized as
 * plain text context rather than duplicated by hand. The model's reply is validated
 * against that same registry before any step is accepted — an unknown `type` is dropped
 * silently rather than breaking the whole draft.
 */
class AiShortcutGenerator(
    private val settingsStore: AiSettingsStore,
    private val actionRegistry: ActionRegistry,
) {
    suspend fun generate(prompt: String): AiGenerateResult = withContext(Dispatchers.IO) {
        val apiKey = settingsStore.apiKey
        if (apiKey.isBlank()) {
            return@withContext AiGenerateResult.Failure(
                "Add your Anthropic API key in Settings first — this feature sends your request to Anthropic's servers using your own key.",
            )
        }
        if (prompt.isBlank()) return@withContext AiGenerateResult.Failure("Describe what you want the shortcut to do first")

        val reply = try {
            AnthropicClient.sendMessage(apiKey, systemPrompt(), prompt, maxTokens = 2048)
        } catch (e: AnthropicClient.AnthropicException) {
            return@withContext AiGenerateResult.Failure(e.message ?: "Couldn't reach Anthropic")
        }
        if (reply.isBlank()) return@withContext AiGenerateResult.Failure("Anthropic didn't return a usable reply")

        val steps = parseSteps(reply)
        if (steps.isEmpty()) {
            return@withContext AiGenerateResult.Failure("Couldn't turn that into any recognizable steps — try rephrasing it")
        }
        AiGenerateResult.Success(steps)
    }

    /** Only the raw `[...]` JSON array is trusted; anything the model wrapped it in
     * (markdown fences, an explanatory sentence) is discarded rather than rejected
     * outright, since chat models reliably ignore "only JSON, nothing else" sometimes. */
    private fun parseSteps(reply: String): List<ActionStep> {
        val start = reply.indexOf('[')
        val end = reply.lastIndexOf(']')
        if (start == -1 || end == -1 || end < start) return emptyList()
        val arrayText = reply.substring(start, end + 1)
        val array = try {
            Json.parseToJsonElement(arrayText) as? JsonArray ?: return emptyList()
        } catch (e: Exception) {
            return emptyList()
        }
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val type = (obj["type"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            if (actionRegistry.definition(type) == null) return@mapNotNull null
            val params = (obj["params"] as? JsonObject)?.mapValues { (_, v) -> v.jsonPrimitive.content }.orEmpty()
            ActionStep(id = UUID.randomUUID().toString(), type = type, params = params)
        }
    }

    private fun systemPrompt(): String {
        val catalog = actionRegistry.catalog.joinToString("\n") { definition ->
            val params = definition.params.joinToString(", ") { param ->
                val choices = if (param.choices.isNotEmpty()) " choices=${param.choices}" else ""
                "${param.key} (${param.kind}${choices})"
            }
            "- \"${definition.type}\" — ${definition.title}: ${definition.description}" +
                if (params.isNotEmpty()) " Params: $params" else ""
        }
        return """
            You turn a free-form request into a list of shortcut steps for an Android automation app.
            Only use these exact action types, never invent new ones:
            $catalog

            Reply with ONLY a JSON array, nothing else — no explanation, no markdown fences. Each
            element is {"type": "<one of the types above>", "params": {"<param key>": "<text value>"}}.
            Use only the param keys listed for that type. Omit a param to use its default. If the
            request can't be mapped to any of these actions at all, reply with [].
        """.trimIndent()
    }
}

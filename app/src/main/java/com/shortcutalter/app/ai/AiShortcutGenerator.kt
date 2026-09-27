package com.shortcutalter.app.ai

import android.content.Context
import com.shortcutalter.app.R
import com.shortcutalter.app.nlu.IraqiIntentActionMapper
import com.shortcutalter.app.nlu.IraqiIntentMatcher
import com.shortcutalter.app.trigger.AiProvider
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
    /** [name] and [voicePhrases] are best-effort — blank/empty when the model left them
     * out (or replied in the older bare-array shape), and the caller falls back to the
     * prompt text for the name. */
    data class Success(
        val steps: List<ActionStep>,
        val name: String = "",
        val voicePhrases: List<String> = emptyList(),
        /** Built on the phone from the Iraqi command catalog because no AI provider could
         * be reached, rather than by an AI. */
        val builtOffline: Boolean = false,
    ) : AiGenerateResult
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
    private val context: Context,
    private val settingsStore: AiSettingsStore,
    private val actionRegistry: ActionRegistry,
    private val phraseGenerator: VoicePhraseGenerator,
) {
    /** Which provider a request goes to: Gemini whenever its key is set (whatever Settings
     * selects), else the selected provider if it has a key. With neither — or when the
     * provider can't be reached because the phone is offline — the request is built on
     * the phone from the Iraqi command catalog instead, when it's one that catalog knows. */
    suspend fun generate(prompt: String): AiGenerateResult = withContext(Dispatchers.IO) {
        if (prompt.isBlank()) return@withContext AiGenerateResult.Failure(context.getString(R.string.lib_ai_error_empty_prompt))

        val provider = when {
            settingsStore.geminiApiKey.isNotBlank() -> AiProvider.GEMINI
            settingsStore.activeApiKey.isNotBlank() -> settingsStore.provider
            else -> null
        }
        if (provider == null) {
            return@withContext buildOffline(prompt)
                ?: AiGenerateResult.Failure(context.getString(R.string.lib_ai_error_no_gemini_key))
        }

        val reply = try {
            AiRouter.sendMessageVia(provider, settingsStore, systemPrompt(), prompt, maxTokens = 8192)
        } catch (e: AiRouter.AiRouterException) {
            if (e.offline) buildOffline(prompt)?.let { return@withContext it }
            return@withContext AiGenerateResult.Failure(e.message ?: context.getString(R.string.lib_ai_error_unreachable))
        }
        if (reply.isBlank()) return@withContext AiGenerateResult.Failure(context.getString(R.string.lib_ai_error_no_reply))

        val result = parseReply(reply)
        if (result.steps.isEmpty()) {
            return@withContext AiGenerateResult.Failure(context.getString(R.string.lib_ai_error_no_steps))
        }
        if (result.voicePhrases.isNotEmpty()) return@withContext result
        // The model left the phrases out (it sometimes does, especially on a long catalog
        // prompt) — ask for them on their own rather than saving a shortcut with none.
        val titles = result.steps.mapNotNull { actionRegistry.definition(it.type)?.title }
        result.copy(voicePhrases = phraseGenerator.generate(result.name.ifBlank { prompt }, titles))
    }

    /** Offline fallback: the same Iraqi Arabic intent catalog voice commands already use
     * without a network. Null when the request isn't one of its commands. */
    private fun buildOffline(prompt: String): AiGenerateResult.Success? {
        val match = runCatching { IraqiIntentMatcher.load(context).match(prompt) }.getOrNull() ?: return null
        if (match.intent.id == "EMERGENCY_SOS") return null
        val steps = IraqiIntentActionMapper.buildSteps(match.intent.id, match.remainder)
            ?.filter { actionRegistry.definition(it.type) != null }
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return AiGenerateResult.Success(steps, name = prompt.trim().take(40), builtOffline = true)
    }

    /** Accepts the `{"name", "phrases", "steps"}` object the prompt asks for, or a bare
     * `[...]` steps array (what this prompt used to ask for, and what a model sometimes
     * still falls back to). Anything the model wrapped the JSON in (markdown fences, an
     * explanatory sentence) is discarded rather than rejected outright, since chat models
     * reliably ignore "only JSON, nothing else" sometimes. */
    internal fun parseReply(reply: String): AiGenerateResult.Success {
        val objStart = reply.indexOf('{')
        val objEnd = reply.lastIndexOf('}')
        val arrStart = reply.indexOf('[')
        if (objStart != -1 && objEnd > objStart && (arrStart == -1 || objStart < arrStart)) {
            val obj = try {
                Json.parseToJsonElement(reply.substring(objStart, objEnd + 1)) as? JsonObject
            } catch (e: Exception) {
                null
            }
            if (obj != null && obj["steps"] is JsonArray) {
                val name = (obj["name"] as? JsonPrimitive)?.content?.trim().orEmpty()
                val phrases = VoicePhraseGenerator.clean(
                    (obj["phrases"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content },
                )
                return AiGenerateResult.Success(parseSteps(obj["steps"] as JsonArray), name, phrases)
            }
        }
        val arrEnd = reply.lastIndexOf(']')
        if (arrStart == -1 || arrEnd < arrStart) return AiGenerateResult.Success(emptyList())
        val array = try {
            Json.parseToJsonElement(reply.substring(arrStart, arrEnd + 1)) as? JsonArray
        } catch (e: Exception) {
            null
        } ?: return AiGenerateResult.Success(emptyList())
        return AiGenerateResult.Success(parseSteps(array))
    }

    private fun parseSteps(array: JsonArray): List<ActionStep> =
        array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val type = (obj["type"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            if (actionRegistry.definition(type) == null) return@mapNotNull null
            val params = (obj["params"] as? JsonObject)
                ?.mapValues { (_, v) -> sanitizePlaceholders(v.jsonPrimitive.content) }
                .orEmpty()
            ActionStep(id = UUID.randomUUID().toString(), type = type, params = params)
        }

    /** The engine only ever resolves the literal `{{input}}` placeholder (the previous
     * step's result) — there is no `{{battery_level}}` or similarly-named variable it
     * knows how to fill in, whatever a param's own key or description might suggest.
     * [Interpolator][com.shortcutalter.core.engine.Interpolator] silently resolves any
     * other `{{name}}` to empty rather than erroring, so a model that invents one (despite
     * [systemPrompt] telling it not to) would otherwise produce a shortcut that quietly
     * loses data instead of failing loudly — the same "never trust a hallucinated
     * identifier" rule this class already applies to a step's `type`, applied here to a
     * step's params instead of dropping the whole step. */
    private fun sanitizePlaceholders(text: String): String =
        PLACEHOLDER.replace(text) { match -> if (match.groupValues[1] == "input") match.value else "{{input}}" }

    private companion object {
        private val PLACEHOLDER = Regex("""\{\{\s*([A-Za-z_][A-Za-z0-9_]*)\s*\}\}""")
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

            Reply with ONLY a JSON object, nothing else — no explanation, no markdown fences:
            {"name": "<short shortcut name, in the request's language>",
             "phrases": ["<spoken command>", ...],
             "steps": [{"type": "<one of the types above>", "params": {"<param key>": "<text value>"}}, ...]}

            "steps": use only the param keys listed for that type. Omit a param to use its default.
            DATE_TIME params are "yyyy-MM-dd HH:mm" (today is ${java.time.LocalDate.now()}); HOUR is 0-23 and
            MINUTE is 0-59. If the request can't be mapped to any of these actions at all, use "steps": [].
            The ONLY placeholder a param value can contain is the literal "{{input}}", meaning the
            immediately preceding step's result — there is no other variable (never write
            "{{battery_level}}", "{{contact_name}}", or any other {{name}}; only "{{input}}" is ever
            filled in, anything else stays literally empty).

            "phrases": 20 to ${VoicePhraseGenerator.MAX_PHRASES} different ways a person would SAY this command out loud to run
            it, so voice recognition catches it however it's phrased. Cover Iraqi Arabic first and most
            (Baghdadi, southern/Basrawi, Moslawi — e.g. "افتحلي", "شغللي", "سويلي", "ابي/اريد", "شوفلي",
            "دزلي"), then Gulf, Levantine, Egyptian, Maghrebi and Modern Standard Arabic, then a few
            English ones. Include polite and short forms, with and without "لي/إلي". Write them the way a
            speech recognizer would transcribe them (Arabic script, no tashkeel), each a short command
            of 1-6 words, no duplicates.
        """.trimIndent()
    }
}

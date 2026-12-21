package com.shortcutalter.app.ai

import android.content.Context
import com.shortcutalter.app.nlu.IraqiIntent
import com.shortcutalter.app.trigger.AiSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Whole-language understanding of a command by a language model (the Gemini or Claude key
 * the user set in Settings > AI): instead of matching phrasings one by one, the model reads
 * the sentence in any dialect or wording and picks what to run from *everything* Wamid can
 * do — every built-in command of the intent catalog and every saved shortcut — and pulls out
 * the entity (contact, app, time, place, text) in a fixed shape the app can run.
 *
 * Used when the on-device engine isn't sure (or always, see [AiBrainSettings]); the reply is
 * checked against the real ids and names, so a made-up command never runs. Without a key or
 * a connection it returns null and the on-device path carries on as before.
 */
class AiCommandBrain(private val settings: AiSettingsStore) {

    sealed interface Decision {
        /** A catalog intent with its entity, already in the shape [entityHint] asks for. */
        data class Intent(val id: String, val entity: String, val label: String) : Decision
        data class Shortcut(val name: String) : Decision
        /** Two or more readings the model can't choose between: ask the user. */
        data class Ask(val ids: List<String>) : Decision
        data object Nothing : Decision
    }

    fun available(): Boolean = settings.hasApiKey()

    suspend fun decide(query: String, intents: List<IraqiIntent>, shortcutNames: List<String>): Decision? =
        withContext(Dispatchers.IO) {
            if (!available() || query.isBlank()) return@withContext null
            val reply = withTimeoutOrNull(TIMEOUT_MS) {
                runCatching { AiRouter.sendMessage(settings, systemPrompt(intents, shortcutNames), query.trim(), maxTokens = 200) }.getOrNull()
            } ?: return@withContext null
            parse(reply, intents, shortcutNames)
        }

    internal fun parse(reply: String, intents: List<IraqiIntent>, shortcutNames: List<String>): Decision? {
        val json = Regex("""\{.*\}""", RegexOption.DOT_MATCHES_ALL).find(reply)?.value ?: return null
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val byId = intents.associateBy { it.id }
        return when (o.optString("t")) {
            "intent" -> {
                val intent = byId[o.optString("id")] ?: return null
                Decision.Intent(intent.id, o.optString("e").trim(), intent.nameAr)
            }
            "shortcut" -> shortcutNames.firstOrNull { it.equals(o.optString("name").trim(), ignoreCase = true) }?.let { Decision.Shortcut(it) }
            "ask" -> {
                val ids = o.optJSONArray("ids")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { it in byId }
                if (ids.size >= 2) Decision.Ask(ids.distinct().take(3)) else ids.singleOrNull()?.let { Decision.Intent(it, "", byId.getValue(it).nameAr) }
            }
            "none" -> Decision.Nothing
            else -> null
        }
    }

    private fun systemPrompt(intents: List<IraqiIntent>, shortcutNames: List<String>): String {
        val commands = intents.joinToString("\n") { i ->
            val needs = if (i.entities.required.isEmpty()) "" else " | needs: ${entityHint(i.id, i.entities.required)}"
            "${i.id} | ${i.nameAr} | e.g. \"${i.canonical.ifBlank { i.patterns.firstOrNull().orEmpty() }}\"$needs"
        }
        val shortcuts = if (shortcutNames.isEmpty()) "(none)" else shortcutNames.joinToString("\n") { "- $it" }
        return """
            You are the command understanding of "Wamid", an Android assistant. The user speaks
            or types one request, mostly in Arabic (Iraqi dialect first, also Gulf, Levantine,
            Egyptian, MSA) or English, often with filler, politeness, slang, speech-recognition
            mistakes or unusual word order. Understand what they want done on the phone and
            choose exactly one thing to run.

            Built-in commands (ID | meaning | example | entity it needs):
            $commands

            The user's own saved shortcuts (run one when the request means it, even if worded
            differently from its name):
            $shortcuts

            Reply with ONE line of JSON only, no other text:
            {"t":"shortcut","name":"<exact name from the list>"}
            {"t":"intent","id":"<ID>","e":"<entity>"}   (e = "" when none is needed)
            {"t":"ask","ids":["<ID>","<ID>"]}   only if it truly could mean either
            {"t":"none"}   if it is not a request the phone can do

            Entity rules: contact/app/place/search/text as said by the user (keep their
            spelling, drop filler like "على", "ب", "ل"); alarm time as 24h "HH:MM"; timer as
            total seconds; volume/brightness as a number 0-100; math as a plain expression with
            digits and + - * /. Prefer a saved shortcut when it clearly matches. On vs off,
            up vs down, open vs close must follow the user's words exactly.
        """.trimIndent()
    }

    /** How the entity must be written for intents whose entity the app parses. */
    private fun entityHint(id: String, required: List<String>): String = when (id) {
        "SET_ALARM" -> "time HH:MM (24h)"
        "SET_TIMER" -> "seconds"
        "SET_VOLUME", "SET_BRIGHTNESS" -> "percent 0-100"
        "CALCULATE_MATH" -> "math expression"
        else -> required.joinToString(", ")
    }

    private companion object {
        const val TIMEOUT_MS = 7000L
    }
}

/** On/off for whole-language AI understanding of voice commands (Settings > Voice). */
object AiBrainSettings {
    private const val PREFS = "ai_brain"
    private const val KEY_ON = "on"
    private const val KEY_ALWAYS = "always"

    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ON, true)
    fun setEnabled(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_ON, on).apply()

    /** Ask the model about every command, not only when the on-device engine is unsure. */
    fun always(context: Context): Boolean = prefs(context).getBoolean(KEY_ALWAYS, false)
    fun setAlways(context: Context, on: Boolean) = prefs(context).edit().putBoolean(KEY_ALWAYS, on).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

package com.shortcutalter.app.gemini

import com.shortcutalter.app.ui.icons.ShortcutIcons
import com.shortcutalter.app.widget.glass.GlassPalette
import com.shortcutalter.app.widget.glass.GlassWidgetConfig
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.WidgetCities
import com.shortcutalter.core.engine.BlockParser
import com.shortcutalter.core.engine.ShortcutException
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.Shortcut
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.LocalDate
import java.util.UUID

/** A widget Gemini designed. Shortcuts and apps are still names here: see [GeminiDesign.resolve]. */
data class DesignedWidget(
    val kind: GlassWidgetKind,
    val config: GlassWidgetConfig,
    val tap: String = "",
    val dock: List<String> = emptyList(),
    val apps: List<String> = emptyList(),
)

/** What was read out of a Gemini reply. [skipped] are step types Wamid doesn't have. */
data class DesignResult(
    val shortcuts: List<Shortcut>,
    val widgets: List<DesignedWidget>,
    val skipped: List<String> = emptyList(),
    /** Names of shortcuts left out because their If/Repeat blocks don't close. */
    val broken: List<String> = emptyList(),
) {
    val isEmpty get() = shortcuts.isEmpty() && widgets.isEmpty()
}

/**
 * The common language between Gemini and Wamid. [lesson] teaches Gemini what Wamid can do and
 * the exact JSON to answer with; [parse] reads that answer back from whatever text the user
 * copied or shared. Nothing here saves or runs anything, and nothing the registry doesn't know
 * is let through. The lesson is built from the live action catalog, so a new action reaches
 * Gemini without touching this file.
 */
object GeminiDesign {
    private const val MARK = "\"wamid\""

    /** True when shared text is meant for [parse], not a plain text for a shortcut to use. */
    fun looksLikeDesign(text: String): Boolean = MARK in straighten(text)

    fun lesson(catalog: List<ActionDefinition>, shortcutNames: List<String>, today: LocalDate = LocalDate.now()): String {
        val actions = catalog.joinToString("\n") { d ->
            val params = d.params.joinToString("; ") { p ->
                p.key + when (p.kind) {
                    ParamKind.CHOICE -> "=" + p.choices.joinToString("|")
                    ParamKind.NUMBER -> ":number"
                    ParamKind.HOUR -> ":0-23"
                    ParamKind.MINUTE -> ":0-59"
                    ParamKind.DATE_TIME -> ":yyyy-MM-dd HH:mm"
                    ParamKind.APP_PICKER -> ":app name"
                    else -> ""
                }
            }
            "${d.type} (${d.title})" + if (params.isEmpty()) "" else " {$params}"
        }
        val widgets = GlassWidgetKind.entries.joinToString(", ") { "${it.name} 0-${it.layoutCount - 1}" }
        return """
You design shortcuts and home-screen widgets for Wamid (وميض), an Android automation app on my phone.
When I ask for something on the phone that you can't do yourself, don't refuse: design a Wamid shortcut that does it with the actions below. If no action below can do it, say so plainly instead of inventing one.

Answer with one short sentence in my language, then ONE json code block in exactly this shape:
{"wamid":1,
 "shortcuts":[{"name":"...","icon":"bolt","phrases":["..."],"steps":[{"type":"device.torch","params":{}}]}],
 "widgets":[{"kind":"CLOCK","layout":0,"finish":"night"}]}
Leave out "shortcuts" or "widgets" when not needed. All param values are strings.

SHORTCUTS
- Use only the types and param keys listed under ACTIONS. Leave out a param to keep its default.
- {{input}} is the previous step's output; {{name}} reads a variable. Every If and Repeat needs its End step.
- "phrases": up to 10 short ways to say it out loud, Iraqi Arabic first.
- "icon" is one of: ${ShortcutIcons.pickerNames.joinToString(" ")}
- A shortcut runs when I tap it, say it or place it on a widget. For "every day at 7" or "when I charge", design the shortcut and tell me to set the time or event in Wamid > Shortcuts > Automatic.
- My shortcuts now: ${shortcutNames.take(40).joinToString("، ").ifBlank { "none" }}

WIDGETS
- kind and its layouts: $widgets
- finish: ${GlassPalette.finishes.joinToString(" ") { it.key }}
- Optional: "accent" (${GlassPalette.accents.joinToString(" ") { it.key }}), "opacity" 0-100, "shape" 0 the design's own 1 soft 2 square 3 circle 4 capsule, "tap" a shortcut name to run on tap.
- COUNTDOWN: "title", "date" yyyy-MM-dd. NOTE and QUOTE: "text", "title". TODO: "title". DOCK: "dock", up to 6 shortcut names. APPS: "apps", up to 6 app names.
- PRAYER, QIBLA, WEATHER: "city" one of ${WidgetCities.all.joinToString(" ") { it.id }}

Today is $today.

ACTIONS
$actions
        """.trim()
    }

    fun parse(reply: String, definition: (String) -> ActionDefinition?, now: Long = System.currentTimeMillis()): DesignResult {
        val shortcuts = mutableListOf<Shortcut>()
        val widgets = mutableListOf<DesignedWidget>()
        val skipped = linkedSetOf<String>()
        val broken = mutableListOf<String>()
        for (obj in objects(reply)) {
            val shortcutObjects = if (obj["steps"] is JsonArray) listOf(obj) else obj.objects("shortcuts")
            for (s in shortcutObjects) {
                val name = s.text("name").take(40).ifBlank { "Gemini" }
                val steps = s.objects("steps").mapNotNull { step(it, definition, skipped) }
                if (steps.isEmpty()) continue
                try {
                    BlockParser.parse(steps)
                } catch (_: ShortcutException) {
                    broken += name
                    continue
                }
                val icon = s.text("icon").removePrefix(ShortcutIcons.PREFIX)
                shortcuts += Shortcut(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    glyph = ShortcutIcons.glyph(icon).takeIf { ShortcutIcons.drawableFor(it) != null } ?: ShortcutIcons.DEFAULT,
                    actions = steps,
                    createdAt = now,
                    updatedAt = now,
                    voicePhrases = s.strings("phrases").map { it.take(60) }.distinct().take(20),
                )
            }
            widgets += (if (obj["kind"] is JsonPrimitive) listOf(obj) else obj.objects("widgets")).mapNotNull(::widget)
        }
        return DesignResult(shortcuts, widgets, skipped.toList(), broken)
    }

    /** What Gemini said around the design, for the user ("اضبط الوقت من ..."); empty when it said nothing. */
    fun comment(reply: String): String =
        reply.substringBefore("```").substringBefore('{').replace(Regex("[*#`]"), "").trim().take(240)

    /** Asks for [shortcut] back with [change] made to it, in the same JSON as [lesson]. */
    fun changeRequest(shortcut: Shortcut, change: String): String {
        val now = buildJsonObject {
            put("name", shortcut.name)
            putJsonArray("steps") {
                shortcut.actions.forEach { step ->
                    addJsonObject {
                        put("type", step.type)
                        putJsonObject("params") { step.params.forEach { (k, v) -> put(k, v) } }
                    }
                }
            }
        }
        return "Change this shortcut of mine:\n$now\n\nWhat I want changed: ${change.trim()}\n\n" +
            "Keep everything I didn't mention exactly as it is, and answer with the whole shortcut."
    }

    /** Turns the names a widget refers to into ids and packages; what isn't found is left empty. */
    fun resolve(widget: DesignedWidget, shortcuts: List<Shortcut>, appPackage: (String) -> String?): GlassWidgetConfig {
        fun id(name: String) = shortcuts.lastOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }?.id
        return widget.config.copy(
            tapShortcutId = widget.tap.takeIf { it.isNotBlank() }?.let(::id).orEmpty(),
            dockShortcutIds = widget.dock.mapNotNull(::id).take(GlassWidgetConfig.DOCK_SLOTS),
            appPackages = widget.apps.mapNotNull(appPackage).distinct().take(GlassWidgetConfig.DOCK_SLOTS),
        )
    }

    private fun step(obj: JsonObject, definition: (String) -> ActionDefinition?, skipped: MutableSet<String>): ActionStep? {
        val type = obj.text("type")
        val def = definition(type) ?: run {
            if (type.isNotBlank()) skipped += type
            return null
        }
        val params = (obj["params"] as? JsonObject).orEmpty().mapNotNull { (key, value) ->
            val spec = def.params.firstOrNull { it.key == key } ?: return@mapNotNull null
            val text = plain(value) ?: return@mapNotNull null
            if (spec.kind == ParamKind.CHOICE && text !in spec.choices && "{{" !in text) null else key to text
        }.toMap()
        return ActionStep(id = UUID.randomUUID().toString(), type = type, params = params)
    }

    private fun widget(obj: JsonObject): DesignedWidget? {
        val kind = GlassWidgetKind.entries.firstOrNull { it.name.equals(obj.text("kind"), ignoreCase = true) } ?: return null
        val finish = GlassPalette.finishes.firstOrNull { it.key == obj.text("finish") } ?: GlassPalette.finishes.first()
        val accent = GlassPalette.accents.firstOrNull { it.key == obj.text("accent") }?.argb
        val style = finish.style.copy(
            accent = accent ?: finish.style.accent,
            opacity = obj.text("opacity").toIntOrNull()?.coerceIn(0, 100) ?: finish.style.opacity,
        )
        val title = obj.text("title").take(60)
        return DesignedWidget(
            kind = kind,
            config = GlassWidgetConfig(
                style = style,
                layout = obj.text("layout").toIntOrNull()?.takeIf { it in 0 until kind.layoutCount } ?: 0,
                countdownTitle = if (kind == GlassWidgetKind.COUNTDOWN) title else "",
                countdownEpochDay = runCatching { LocalDate.parse(obj.text("date")).toEpochDay() }.getOrNull(),
                text = obj.text("text").take(500),
                caption = if (kind == GlassWidgetKind.COUNTDOWN) "" else title,
                cityId = obj.text("city").takeIf { WidgetCities.byId(it) != null }.orEmpty(),
                shape = obj.text("shape").toIntOrNull()?.takeIf { it in 0..3 } ?: 0,
            ),
            tap = obj.text("tap"),
            dock = obj.strings("dock"),
            apps = obj.strings("apps"),
        )
    }

    /** Every outermost JSON object in [reply], whatever prose or code fences surround it. */
    private fun objects(reply: String): List<JsonObject> =
        scan(reply).ifEmpty { scan(straighten(reply)) }

    private fun scan(text: String): List<JsonObject> {
        val found = mutableListOf<JsonObject>()
        var i = text.indexOf('{')
        while (i >= 0) {
            val end = closing(text, i)
            val obj = if (end < 0) null else runCatching { Json.parseToJsonElement(text.substring(i, end + 1)) as? JsonObject }.getOrNull()
            if (obj != null) found += obj
            i = text.indexOf('{', if (obj != null) end + 1 else i + 1)
        }
        return found
    }

    private fun closing(text: String, start: Int): Int {
        var depth = 0
        var quoted = false
        var i = start
        while (i < text.length) {
            when (text[i]) {
                '\\' -> if (quoted) i++
                '"' -> quoted = !quoted
                '{' -> if (!quoted) depth++
                '}' -> if (!quoted && --depth == 0) return i
            }
            i++
        }
        return -1
    }

    /** Some keyboards and share targets turn quotes curly and spaces non-breaking. */
    private fun straighten(text: String) = text.replace('“', '"').replace('”', '"').replace('\u00A0', ' ')

    private fun plain(value: JsonElement): String? = when (value) {
        is JsonNull -> null
        is JsonPrimitive -> value.content
        else -> value.toString()
    }

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim().orEmpty()
    private fun JsonObject.objects(key: String) = (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
    private fun JsonObject.strings(key: String) =
        (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content?.trim() }.filter { it.isNotBlank() }
}

package com.shortcutalter.app.widget.glass

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The one look every glass widget wears, chosen in the Studio tab: glass, colours, font, shape. */
data class WidgetLook(
    val style: GlassWidgetStyle = GlassWidgetStyle(),
    /** A [WidgetFonts] key; "" leaves each design its own font. */
    val fontKey: String = WidgetFonts.DEFAULT_KEY,
    val shape: Int = 0,
    val padding: Int = -1,
) {
    /** [config] in this look, unless that widget was given its own ([GlassWidgetConfig.ownLook]). */
    fun on(config: GlassWidgetConfig): GlassWidgetConfig =
        if (config.ownLook) config else config.copy(style = style, fontKey = fontKey, shape = shape, padding = padding)
}

/** Keeps the [WidgetLook]. [GlassWidgetStore.get] reads it, so every widget follows it by itself. */
object WidgetStudio {
    private val flow = MutableStateFlow<WidgetLook?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pending: Job? = null

    /** The one thread that draws previews and restyled widgets: the renderer's bitmap and
     * font caches aren't built for parallel use. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val drawing = Dispatchers.Default.limitedParallelism(1)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("widget_studio", Context.MODE_PRIVATE)

    @Synchronized
    private fun load(context: Context): WidgetLook = flow.value ?: read(context).also { flow.value = it }

    /** The saved look. Whoever never left the first look, clear frost with yellow, gets the dark
     * glass that replaced it; a look saved since then ("dark_glass") is always respected. */
    internal fun read(context: Context): WidgetLook {
        val look = saved(context)
        val old = GlassPalette.finishes.first { it.key == "frost" }.style
        return if (look.style == old && !prefs(context).getBoolean("dark_glass", false)) look.copy(style = WidgetLook().style) else look
    }

    private fun saved(context: Context): WidgetLook {
        val p = prefs(context)
        // Before the Studio each widget had its own look: start from the commonest one at home.
        if (!p.contains("tint")) return GlassWidgetStore(context).commonLook() ?: WidgetLook()
        val d = WidgetLook()
        return WidgetLook(
            GlassWidgetStyle(
                p.getInt("tint", d.style.tint), p.getInt("opacity", d.style.opacity),
                p.getBoolean("light", d.style.lightText), p.getInt("accent", d.style.accent),
            ),
            p.getString("font", "").orEmpty(), p.getInt("shape", 0), p.getInt("padding", -1),
        )
    }

    fun look(context: Context): WidgetLook = flow.value ?: load(context)

    /** For screens: never null once [look] was read. */
    fun state(context: Context): StateFlow<WidgetLook?> = flow.also { look(context) }

    fun set(context: Context, look: WidgetLook) {
        flow.value = look
        prefs(context).edit()
            .putInt("tint", look.style.tint).putInt("opacity", look.style.opacity)
            .putBoolean("light", look.style.lightText).putInt("accent", look.style.accent)
            .putBoolean("dark_glass", true)
            .putString("font", look.fontKey).putInt("shape", look.shape).putInt("padding", look.padding)
            .apply()
    }

    /** [set], then redraws the placed widgets once the changes pause (a slider sends many). */
    fun change(context: Context, look: WidgetLook) {
        set(context, look)
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            delay(400)
            launch(drawing) { runCatching { GlassWidgets.refreshAll(app) } }
            launch(Dispatchers.Main) { runCatching { com.shortcutalter.app.island.IslandController.refreshWidgets() } }
        }
    }
}

/** Designs marked with a heart in the gallery, as "KIND-layout". */
object WidgetFavorites {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("widget_studio", Context.MODE_PRIVATE)

    private fun key(design: WidgetDesign) = "${design.kind.name}-${design.layout}"

    fun get(context: Context): Set<String> = prefs(context).getStringSet("favorites", null).orEmpty().toSet()

    fun has(all: Set<String>, design: WidgetDesign) = key(design) in all

    fun toggle(context: Context, design: WidgetDesign): Set<String> {
        val now = get(context)
        val next = if (key(design) in now) now - key(design) else now + key(design)
        prefs(context).edit().putStringSet("favorites", next).apply()
        return next
    }
}

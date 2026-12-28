package com.shortcutalter.app.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

/**
 * How big Wamid's own screens are drawn, in percent of the normal size. The three are
 * independent: making [elements] (buttons, cards, spacing) smaller leaves the text and the
 * icons at the size chosen for them.
 */
data class UiSizes(val text: Int = 100, val icons: Int = 100, val elements: Int = 100) {
    /** What the font scale has to be so that text is [text] percent once the density is [elements] percent. */
    fun fontScale(system: Float): Float = system * text / elements

    /** Icon size relative to a density that is already [elements] percent. */
    val iconFactor: Float get() = icons.toFloat() / elements

    fun coerced() = UiSizes(text.coerceIn(TEXT), icons.coerceIn(ICONS), elements.coerceIn(ELEMENTS))

    companion object {
        val TEXT = 80..130
        val ICONS = 70..130
        val ELEMENTS = 80..120
        const val STEP = 5

        val Normal = UiSizes()
        val Small = UiSizes(text = 90, icons = 85, elements = 90)
        val Smallest = UiSizes(text = 85, icons = 75, elements = 80)
        val Large = UiSizes(text = 115, icons = 115, elements = 110)
    }
}

/**
 * The saved [UiSizes] (Settings: size at the top, fine control on its page). Text and elements are applied to the
 * activity's configuration rather than through [LocalDensity], because Compose dialogs,
 * menus and bottom sheets live in windows of their own that read the density from the
 * activity again. Home-screen widgets and overlays never see it.
 */
object UiScale {
    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences("theme", Context.MODE_PRIVATE)

    fun get(context: Context): UiSizes = prefs(context).run {
        UiSizes(getInt("size_text", 100), getInt("size_icons", 100), getInt("size_elements", 100)).coerced()
    }

    /** Saves [sizes]. Open activities pick it up when they start again, or on `recreate()`. */
    fun set(context: Context, sizes: UiSizes) {
        val s = sizes.coerced()
        prefs(context).edit()
            .putInt("size_text", s.text).putInt("size_icons", s.icons).putInt("size_elements", s.elements)
            .apply()
    }

    /** What to change in [base] for [sizes], or null when there is nothing to change. */
    fun overrideFor(base: Configuration, sizes: UiSizes): Configuration? {
        if (sizes.text == 100 && sizes.elements == 100) return null
        val density = (base.densityDpi * sizes.elements / 100f).roundToInt()
        fun dp(value: Int) = if (value > 0) value * base.densityDpi / density else value
        return Configuration().apply {
            fontScale = sizes.fontScale(base.fontScale)
            densityDpi = density
            // The window keeps its pixels, so it is this many of the new dp.
            screenWidthDp = dp(base.screenWidthDp)
            screenHeightDp = dp(base.screenHeightDp)
            smallestScreenWidthDp = dp(base.smallestScreenWidthDp)
        }
    }

    /** For inflating a home-screen widget inside the app: shrinks with its card, text included. */
    fun widgetPreviewContext(context: Context): Context {
        if (appliedTo(context) == UiSizes.Normal) return context
        val real = context.applicationContext.resources.configuration
        return context.createConfigurationContext(
            Configuration().apply {
                fontScale = real.fontScale
                densityDpi = context.resources.configuration.densityDpi
            },
        )
    }

    /** The sizes [context]'s activity was opened with; normal for anything else. */
    fun appliedTo(context: Context): UiSizes {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is ScaledActivity) return c.sizes
            c = c.baseContext
        }
        return UiSizes.Normal
    }
}

/** Base of every activity that draws Wamid's own screens: opens them at the saved [UiSizes]. */
abstract class ScaledActivity : ComponentActivity() {
    var sizes: UiSizes = UiSizes.Normal
        private set

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        sizes = UiScale.get(newBase)
        UiScale.overrideFor(newBase.resources.configuration, sizes)?.let(::applyOverrideConfiguration)
    }

    override fun onStart() {
        super.onStart()
        // Changed from another screen while this one was in the background.
        if (UiScale.get(this) != sizes) recreate()
    }
}

/** What icons are multiplied by here; [ScaledIcons] resets it so nested icons scale once. */
val LocalIconScale = compositionLocalOf { 1f }

/** Draws [content] (an icon, or a tile made around one) at the chosen icon size. */
@Composable
fun ScaledIcons(content: @Composable () -> Unit) {
    val scale = LocalIconScale.current
    if (scale == 1f) return content()
    val density = LocalDensity.current
    val scaled = remember(density, scale) { Density(density.density * scale, density.fontScale / scale) }
    CompositionLocalProvider(LocalDensity provides scaled, LocalIconScale provides 1f, content = content)
}

/**
 * Draws [content] at the phone's real density, whatever sizes are chosen: for previews of
 * things that live outside the app's screens, such as Wamid Island.
 */
@Composable
fun RealSize(content: @Composable () -> Unit) {
    val context = LocalContext.current
    if (UiScale.appliedTo(context) == UiSizes.Normal) return content()
    val real = context.applicationContext
    val metrics = real.resources.displayMetrics
    CompositionLocalProvider(
        LocalContext provides real,
        LocalDensity provides Density(metrics.density, real.resources.configuration.fontScale),
        LocalIconScale provides 1f,
        content = content,
    )
}

/** Material's Icon at the chosen icon size. Use this one in Wamid's screens. */
@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
) = ScaledIcons { androidx.compose.material3.Icon(imageVector, contentDescription, modifier, tint) }

@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = androidx.compose.material3.LocalContentColor.current,
) = ScaledIcons { androidx.compose.material3.Icon(painter, contentDescription, modifier, tint) }

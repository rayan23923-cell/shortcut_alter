package com.shortcutalter.app.todo

import android.content.Context
import com.shortcutalter.app.widget.glass.GlassWidgetKind
import com.shortcutalter.app.widget.glass.GlassWidgets
import com.shortcutalter.app.widget.glass.WidgetFonts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The checklist's typeface: a [WidgetFonts] key, or [WidgetFonts.DEFAULT_KEY] for the
 * system font. Picked in the list screen; every to-do widget uses it unless the widget's
 * own font is set in its customizer.
 */
object TodoFont {
    private const val PREFS = "todo_list"
    private const val KEY = "font"
    private var state: MutableStateFlow<String>? = null

    private fun flow(context: Context): MutableStateFlow<String> = state ?: synchronized(this) {
        state ?: MutableStateFlow(
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, WidgetFonts.DEFAULT_KEY)
                ?: WidgetFonts.DEFAULT_KEY,
        ).also { state = it }
    }

    fun get(context: Context): String = flow(context).value
    fun observe(context: Context): StateFlow<String> = flow(context).asStateFlow()

    fun set(context: Context, key: String) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, key).apply()
        flow(context).value = key
        GlassWidgets.refreshKind(context, GlassWidgetKind.TODO)
        TodoWidgetService.notifyChanged(context)
    }
}

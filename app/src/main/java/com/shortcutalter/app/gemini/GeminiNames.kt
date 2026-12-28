package com.shortcutalter.app.gemini

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.shortcutalter.app.R

/**
 * Names Gemini can open. Google offers ordinary apps no way to register voice commands on
 * phones before Android 16 (App Actions is closed, AppFunctions needs 16), but Gemini can
 * "open" any app by name. So each entry here is a launcher entry of Wamid with a speakable
 * name (an activity-alias in the manifest, off until used) that runs the shortcut linked to
 * it: "افتح وميض البيت". Launcher labels can't be set at run time, hence the fixed list.
 * See docs/GEMINI.md.
 */
enum class GeminiName(@StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME(R.string.gemini_name_home, R.drawable.sym_home),
    WORK(R.string.gemini_name_work, R.drawable.sym_work),
    SLEEP(R.string.gemini_name_sleep, R.drawable.sym_bedtime),
    MORNING(R.string.gemini_name_morning, R.drawable.sym_light_mode),
    CAR(R.string.gemini_name_car, R.drawable.sym_directions_car),
    STUDY(R.string.gemini_name_study, R.drawable.sym_school),
    SPORT(R.string.gemini_name_sport, R.drawable.sym_fitness_center),
    PRAYER(R.string.gemini_name_prayer, R.drawable.sym_mosque),
    TRAVEL(R.string.gemini_name_travel, R.drawable.sym_flight),
    GAMES(R.string.gemini_name_games, R.drawable.sym_sports_esports),

    /** Not linked to a shortcut: opens Wamid's own assistant, listening. */
    ASSISTANT(R.string.gemini_name_assistant, R.drawable.sym_mic),
}

object GeminiNames {
    private const val PREFS = "gemini_names"
    private const val ALIAS_PREFIX = "com.shortcutalter.app.gemini.Open_"

    /** The names that run a shortcut of the user's choice. */
    val forShortcuts = GeminiName.entries - GeminiName.ASSISTANT

    fun component(context: Context, name: GeminiName) = ComponentName(context.packageName, ALIAS_PREFIX + name.name)

    fun of(component: ComponentName?): GeminiName? =
        GeminiName.entries.firstOrNull { ALIAS_PREFIX + it.name == component?.className }

    fun shortcutId(context: Context, name: GeminiName): String? = prefs(context).getString(name.name, null)

    fun link(context: Context, name: GeminiName, shortcutId: String?) {
        prefs(context).edit { if (shortcutId == null) remove(name.name) else putString(name.name, shortcutId) }
        show(context, name, shortcutId != null)
    }

    fun assistantOn(context: Context): Boolean = prefs(context).getBoolean(GeminiName.ASSISTANT.name, false)

    fun setAssistantOn(context: Context, on: Boolean) {
        prefs(context).edit { putBoolean(GeminiName.ASSISTANT.name, on) }
        show(context, GeminiName.ASSISTANT, on)
    }

    /** Puts the launcher entries back in step with the links (after a restored backup). */
    fun sync(context: Context) {
        forShortcuts.forEach { show(context, it, shortcutId(context, it) != null) }
        show(context, GeminiName.ASSISTANT, assistantOn(context))
    }

    private fun show(context: Context, name: GeminiName, on: Boolean) {
        val wanted = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        val pm = context.packageManager
        val component = component(context, name)
        // Every change makes the launcher reload its icons, so only touch what differs.
        if (pm.getComponentEnabledSetting(component) != wanted) {
            pm.setComponentEnabledSetting(component, wanted, PackageManager.DONT_KILL_APP)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

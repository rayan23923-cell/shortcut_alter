package com.shortcutalter.app.automation

import android.content.Context
import androidx.annotation.StringRes
import com.shortcutalter.app.R
import com.shortcutalter.core.automation.AutoAction
import com.shortcutalter.core.automation.AutoTrigger
import com.shortcutalter.core.automation.AutomationRule
import com.shortcutalter.core.automation.RingerMode

/** Ready-made rules, added with one tap. A template whose action is [needsApp] asks
 * which app to open first. */
data class AutomationTemplate(
    val id: String,
    val category: Category,
    val trigger: AutoTrigger,
    val action: (Context) -> AutoAction,
    val needsApp: Boolean = false,
) {
    enum class Category(@StringRes val title: Int) {
        PRAYER(R.string.auto_cat_prayer),
        MUSIC(R.string.auto_cat_music),
        SLEEP(R.string.auto_cat_sleep),
        DAY(R.string.auto_cat_day),
    }

    fun toRule(context: Context, action: AutoAction = this.action(context)) =
        AutomationRule(id = AutomationStore.newId(), trigger = trigger, action = action, templateId = id)
}

object AutomationTemplates {
    val all = listOf(
        AutomationTemplate("prayer_silent", AutomationTemplate.Category.PRAYER, AutoTrigger.PrayerTime(null), { AutoAction.Ringer(RingerMode.SILENT, 20) }),
        AutomationTemplate("fajr_adhkar", AutomationTemplate.Category.PRAYER, AutoTrigger.PrayerTime("FAJR"), { AutoAction.Remind(it.getString(R.string.auto_text_morning_adhkar)) }),
        AutomationTemplate("asr_adhkar", AutomationTemplate.Category.PRAYER, AutoTrigger.PrayerTime("ASR"), { AutoAction.Remind(it.getString(R.string.auto_text_evening_adhkar)) }),
        AutomationTemplate("headphones_play", AutomationTemplate.Category.MUSIC, AutoTrigger.HeadphonesIn, { AutoAction.ResumeMusic }),
        AutomationTemplate("headphones_pause", AutomationTemplate.Category.MUSIC, AutoTrigger.HeadphonesOut, { AutoAction.PauseMusic }),
        AutomationTemplate("headphones_app", AutomationTemplate.Category.MUSIC, AutoTrigger.HeadphonesIn, { AutoAction.OpenApp("", it.getString(R.string.auto_app_choice)) }, needsApp = true),
        AutomationTemplate("night_vibrate", AutomationTemplate.Category.SLEEP, AutoTrigger.TimeOfDay(23, 0), { AutoAction.Ringer(RingerMode.VIBRATE) }),
        AutomationTemplate("morning_ring", AutomationTemplate.Category.SLEEP, AutoTrigger.TimeOfDay(7, 0), { AutoAction.Ringer(RingerMode.NORMAL) }),
        AutomationTemplate("battery_low", AutomationTemplate.Category.DAY, AutoTrigger.BatteryLow, { AutoAction.Remind(it.getString(R.string.auto_text_charge)) }),
        AutomationTemplate("charger_unplug", AutomationTemplate.Category.DAY, AutoTrigger.ChargerOut, { AutoAction.Remind(it.getString(R.string.auto_text_unplugged)) }),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }
}

/** Which permissions a rule needs to work fully, asked only when it is added. */
enum class AutomationNeed { NOTIFICATIONS, DND_ACCESS, OVERLAY, LOCATION }

object AutomationNeeds {
    fun of(context: Context, trigger: AutoTrigger, action: AutoAction, steps: List<com.shortcutalter.core.model.ActionStep> = emptyList()): List<AutomationNeed> = buildList {
        // A whole shortcut: from the background Android refuses to open anything on screen
        // without "draw over apps", and to silence the phone without Do Not Disturb access.
        if (steps.any { it.type == "device.set_ringer_mode" } && !AutomationPermissions.hasDnd(context)) add(AutomationNeed.DND_ACCESS)
        if (steps.isNotEmpty() && !com.shortcutalter.app.brain.LockScreenPolicy.stepsAllowed(steps) && !AutomationPermissions.hasOverlay(context)) add(AutomationNeed.OVERLAY)
        when (action) {
            is AutoAction.Ringer -> if (action.mode != RingerMode.NORMAL && !AutomationPermissions.hasDnd(context)) add(AutomationNeed.DND_ACCESS)
            is AutoAction.Remind -> if (!AutomationActions.canNotify(context)) add(AutomationNeed.NOTIFICATIONS)
            is AutoAction.OpenApp -> if (!AutomationPermissions.hasOverlay(context)) add(AutomationNeed.OVERLAY)
            else -> {}
        }
        if (trigger is AutoTrigger.PrayerTime && !AutomationPermissions.hasPrayerPlace(context)) add(AutomationNeed.LOCATION)
    }
}

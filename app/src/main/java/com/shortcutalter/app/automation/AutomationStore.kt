package com.shortcutalter.app.automation

import android.content.Context
import com.shortcutalter.core.automation.AutomationCodec
import com.shortcutalter.core.automation.AutomationRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** The user's "if → do" rules, kept as one small JSON blob. Every change re-arms the
 * time and prayer alarms, so the schedule can never drift from what the screen shows. */
class AutomationStore private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("automations", Context.MODE_PRIVATE)
    private val _rules = MutableStateFlow(AutomationCodec.decode(prefs.getString(KEY, null) ?: ""))
    val rules: StateFlow<List<AutomationRule>> = _rules.asStateFlow()

    fun add(rule: AutomationRule) = save(_rules.value.filterNot { it.id == rule.id } + rule)

    fun update(rule: AutomationRule) = save(_rules.value.map { if (it.id == rule.id) rule else it })

    fun remove(id: String) = save(_rules.value.filterNot { it.id == id })

    fun setEnabled(id: String, enabled: Boolean) = save(_rules.value.map { if (it.id == id) it.copy(enabled = enabled) else it })

    fun hasTemplate(templateId: String) = _rules.value.any { it.templateId == templateId }

    private fun save(rules: List<AutomationRule>) {
        _rules.value = rules
        prefs.edit().putString(KEY, AutomationCodec.encode(rules)).apply()
        AutomationScheduler.rescheduleAll(context)
    }

    companion object {
        private const val KEY = "rules_v1"

        @Volatile private var instance: AutomationStore? = null

        fun get(context: Context): AutomationStore =
            instance ?: synchronized(this) {
                instance ?: AutomationStore(context.applicationContext).also { instance = it }
            }

        fun newId(): String = UUID.randomUUID().toString()
    }
}

package com.shortcutalter.app.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.data.ShortcutRepository
import com.shortcutalter.app.trigger.NotificationRuleRepository
import com.shortcutalter.core.model.NotificationRule
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * The "Messages" tab: every [NotificationRule] in one place, rather than buried one at a
 * time under each shortcut's overflow menu — since a real setup wants several at once
 * (a WhatsApp rule, an SMS rule, an Instagram rule, each pointing at a different
 * shortcut), a flat list you manage directly is the natural shape, the same reasoning
 * `NfcTagRepository`/`WidgetsScreen` already apply to their own many-at-once triggers.
 */
class MessagesViewModel(
    private val ruleRepository: NotificationRuleRepository,
    private val repository: ShortcutRepository,
    private val isNotificationAccessEnabled: () -> Boolean,
    private val onOpenNotificationAccessSettings: () -> Unit,
) : ViewModel() {
    val rules: StateFlow<List<NotificationRule>> = ruleRepository.rules
    val shortcuts: StateFlow<List<Shortcut>> = repository.shortcuts

    /** "Notification access" has no request-and-result flow at all (it's a special,
     * Settings-only permission) — this just re-checks the live state on demand, e.g.
     * right before showing the add/edit dialog. */
    fun notificationAccessEnabled(): Boolean = isNotificationAccessEnabled()

    fun openNotificationAccessSettings() = onOpenNotificationAccessSettings()

    fun addRule(shortcutId: String, appPackages: List<String>, keyword: String?) = viewModelScope.launch {
        ruleRepository.save(
            NotificationRule(
                id = UUID.randomUUID().toString(),
                shortcutId = shortcutId,
                appPackages = appPackages,
                keyword = keyword?.trim()?.ifBlank { null },
            ),
        )
    }

    /** Always writes [NotificationRule.appPackages] and clears the legacy single
     * [NotificationRule.appPackage] — any rule edited through this UI is fully migrated off
     * it, whether or not it started out using it. */
    fun updateRule(rule: NotificationRule, shortcutId: String, appPackages: List<String>, keyword: String?) = viewModelScope.launch {
        ruleRepository.save(
            rule.copy(
                shortcutId = shortcutId,
                appPackage = null,
                appPackages = appPackages,
                keyword = keyword?.trim()?.ifBlank { null },
            ),
        )
    }

    fun deleteRule(id: String) = viewModelScope.launch { ruleRepository.delete(id) }

    class Factory(
        private val ruleRepository: NotificationRuleRepository,
        private val repository: ShortcutRepository,
        private val isNotificationAccessEnabled: () -> Boolean,
        private val onOpenNotificationAccessSettings: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MessagesViewModel(ruleRepository, repository, isNotificationAccessEnabled, onOpenNotificationAccessSettings) as T
    }
}

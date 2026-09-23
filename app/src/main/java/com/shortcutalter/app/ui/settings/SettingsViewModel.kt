package com.shortcutalter.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shortcutalter.app.trigger.FloatingButtonStore
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val floatingButtonStore: FloatingButtonStore,
    private val ensureOverlayPermission: suspend () -> Boolean,
    private val onStartFloatingButton: () -> Unit,
    private val onStopFloatingButton: () -> Unit,
) : ViewModel() {
    var floatingButtonEnabled by mutableStateOf(floatingButtonStore.enabled)
        private set
    var overlayPermissionError by mutableStateOf<String?>(null)
        private set

    /** "Display over other apps" is a *special* permission (same shape as
     * `PermissionGate.ensureWriteSettings`) — Android grants it only through a Settings
     * screen, never a runtime dialog, so [ensureOverlayPermission] is a plain suspend
     * check-then-maybe-launch-Settings function rather than going through
     * `PlatformCapabilities`, which is only for normal runtime-dialog permissions. */
    fun setFloatingButtonEnabled(enabled: Boolean) = viewModelScope.launch {
        if (!enabled) {
            floatingButtonStore.enabled = false
            floatingButtonEnabled = false
            onStopFloatingButton()
            return@launch
        }
        if (ensureOverlayPermission()) {
            floatingButtonStore.enabled = true
            floatingButtonEnabled = true
            onStartFloatingButton()
        } else {
            overlayPermissionError = "Shortcut Alter needs the \"Display over other apps\" " +
                "permission for the floating button — turn it on in the screen that just " +
                "opened, then try again."
        }
    }

    fun dismissOverlayPermissionError() { overlayPermissionError = null }

    class Factory(
        private val floatingButtonStore: FloatingButtonStore,
        private val ensureOverlayPermission: suspend () -> Boolean,
        private val onStartFloatingButton: () -> Unit,
        private val onStopFloatingButton: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(floatingButtonStore, ensureOverlayPermission, onStartFloatingButton, onStopFloatingButton) as T
    }
}

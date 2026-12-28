package com.shortcutalter.app.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.AirplanemodeInactive
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ReleaseFeatures
import com.shortcutalter.app.ui.settings.RowDivider
import com.shortcutalter.app.ui.settings.SettingsRow
import com.shortcutalter.app.ui.settings.TileBlue
import com.shortcutalter.app.ui.settings.TileClay
import com.shortcutalter.app.ui.settings.TileGray
import com.shortcutalter.app.ui.settings.TileMauve
import com.shortcutalter.app.ui.settings.TileOchre
import com.shortcutalter.app.ui.settings.TileSage
import com.shortcutalter.app.ui.settings.TileTeal
import com.shortcutalter.app.ui.theme.Advanced
import com.shortcutalter.core.model.Shortcut

/**
 * Every way [shortcut] can start besides tapping it, in one sheet instead of a dozen menu
 * entries: its spoken phrase and daily time first, phone events under them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TriggersSheet(
    shortcut: Shortcut,
    viewModel: LibraryViewModel,
    schedule: String?,
    onVoicePhrase: () -> Unit,
    onSchedule: () -> Unit,
    onWifi: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.triggers_for, shortcut.name),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            TriggerRows(shortcut.id, shortcut.voicePhrase, viewModel, schedule, onVoicePhrase, onSchedule, onWifi, onDismiss)
        }
    }
}

@Composable
private fun TriggerRows(
    id: String,
    voicePhrase: String?,
    viewModel: LibraryViewModel,
    schedule: String?,
    onVoicePhrase: () -> Unit,
    onSchedule: () -> Unit,
    onWifi: () -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsRow(
        Icons.Default.RecordVoiceOver, TileMauve,
        stringResource(R.string.lib_menu_voice_phrase_off), voicePhrase ?: stringResource(R.string.triggers_voice_none),
        onClick = onVoicePhrase,
    )
    RowDivider()
    SettingsRow(
        Icons.Default.Schedule, TileBlue,
        stringResource(R.string.lib_menu_schedule), schedule ?: stringResource(R.string.triggers_not_set),
        onClick = onSchedule,
    )
    // Already in use? Then it opens showing which one.
    val events = listOf(
        viewModel.chargerConnectedShortcutId, viewModel.chargerDisconnectedShortcutId, viewModel.bootShortcutId,
        viewModel.wifiTriggerShortcutId, viewModel.bluetoothConnectedShortcutId, viewModel.bluetoothDisconnectedShortcutId,
        viewModel.airplaneModeOnShortcutId, viewModel.airplaneModeOffShortcutId, viewModel.shakeTriggerShortcutId,
    )
    Advanced(stringResource(R.string.triggers_events), open = id in events) {
        Column {
            EventRow(Icons.Default.BatteryChargingFull, TileSage, R.string.lib_menu_charge_start_off, viewModel.chargerConnectedShortcutId == id) {
                if (it) viewModel.setChargerConnectedShortcut(id) else viewModel.clearChargerConnectedShortcut()
            }
            EventRow(Icons.Default.BatteryStd, TileSage, R.string.lib_menu_charge_stop_off, viewModel.chargerDisconnectedShortcutId == id) {
                if (it) viewModel.setChargerDisconnectedShortcut(id) else viewModel.clearChargerDisconnectedShortcut()
            }
            EventRow(Icons.Default.Bluetooth, TileBlue, R.string.lib_menu_bt_connect_off, viewModel.bluetoothConnectedShortcutId == id) {
                if (it) viewModel.setBluetoothConnectedShortcut(id) else viewModel.clearBluetoothConnectedShortcut()
            }
            EventRow(Icons.Default.BluetoothDisabled, TileBlue, R.string.lib_menu_bt_disconnect_off, viewModel.bluetoothDisconnectedShortcutId == id) {
                if (it) viewModel.setBluetoothDisconnectedShortcut(id) else viewModel.clearBluetoothDisconnectedShortcut()
            }
            EventRow(Icons.Default.AirplanemodeActive, TileClay, R.string.lib_menu_airplane_on_off, viewModel.airplaneModeOnShortcutId == id) {
                if (it) viewModel.setAirplaneModeOnShortcut(id) else viewModel.clearAirplaneModeOnShortcut()
            }
            EventRow(Icons.Default.AirplanemodeInactive, TileClay, R.string.lib_menu_airplane_off_off, viewModel.airplaneModeOffShortcutId == id) {
                if (it) viewModel.setAirplaneModeOffShortcut(id) else viewModel.clearAirplaneModeOffShortcut()
            }
            EventRow(Icons.Default.PowerSettingsNew, TileGray, R.string.lib_menu_boot_off, viewModel.bootShortcutId == id) {
                if (it) viewModel.setBootShortcut(id) else viewModel.clearBootShortcut()
            }
            if (ReleaseFeatures.SPECIAL_FGS) {
                EventRow(Icons.Default.Vibration, TileOchre, R.string.lib_menu_shake_off, viewModel.shakeTriggerShortcutId == id) {
                    if (it) viewModel.setShakeTriggerShortcut(id) else viewModel.clearShakeTriggerShortcut()
                }
            }
            SettingsRow(
                Icons.Default.Wifi, TileTeal,
                stringResource(R.string.lib_menu_wifi_off), viewModel.wifiTriggerSsid.takeIf { viewModel.wifiTriggerShortcutId == id },
                onClick = onWifi,
            )
            SettingsRow(
                Icons.Default.Nfc, TileMauve, stringResource(R.string.lib_menu_nfc_register),
                onClick = { onDismiss(); viewModel.startNfcRegistration(id) },
            )
        }
    }
}

@Composable
private fun EventRow(icon: ImageVector, tile: Color, title: Int, on: Boolean, onChange: (Boolean) -> Unit) = SettingsRow(
    icon, tile, stringResource(title),
    onClick = { onChange(!on) },
    trailing = { Switch(checked = on, onCheckedChange = onChange) },
)

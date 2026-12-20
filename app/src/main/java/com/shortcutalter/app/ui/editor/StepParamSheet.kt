package com.shortcutalter.app.ui.editor

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedDescription
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.ParamKind
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The magic token every [com.shortcutalter.core.model.ParamSpec] uses to mean "pipe in
 * whatever the previous step produced" — see [com.shortcutalter.core.engine.Interpolator]. */
private const val INPUT_TOKEN = "{{input}}"

/** Bottom sheet editing one step's parameters, generated from its [ActionDefinition]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StepParamSheet(
    step: ActionStep,
    definition: ActionDefinition,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit,
) {
    val values = remember(step.id) {
        definition.params.associate { spec -> spec.key to mutableStateOf(step.params[spec.key] ?: spec.default) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val context = LocalContext.current
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            // Same header as the automation editor: the step's tile beside its name.
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                com.shortcutalter.app.ui.automation.IconTile(
                    com.shortcutalter.app.ui.picker.ActionStyle.icon(definition.category),
                    com.shortcutalter.app.ui.picker.ActionStyle.tint(definition.category),
                    40.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(definition.localizedTitle(context), style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text(definition.localizedDescription(context), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))

            definition.params.forEach { spec ->
                var value by values.getValue(spec.key)
                when (spec.kind) {
                    ParamKind.CHOICE -> {
                        Text(spec.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                        ChoiceChips(spec.choices, value) { value = it }
                    }
                    ParamKind.DATE_TIME -> if (value == INPUT_TOKEN) {
                        UsesPreviousField(spec.label) { value = "" }
                    } else {
                        PickerField(
                            label = spec.label,
                            display = value,
                            icon = Icons.Default.CalendarMonth,
                            onPick = { pickDateTime(context, value) { value = it } },
                        )
                    }
                    ParamKind.HOUR -> {
                        // The paired MINUTE param has no field of its own — this one picker
                        // fills both, so an alarm reads as a time ("07:30"), not two numbers.
                        val minuteKey = definition.params.firstOrNull { it.kind == ParamKind.MINUTE }?.key
                        val minuteState = minuteKey?.let { values.getValue(it) }
                        val hour = value.toIntOrNull()
                        val minute = minuteState?.value?.toIntOrNull() ?: 0
                        PickerField(
                            label = stringResource(R.string.editor_param_time),
                            display = if (hour != null) "%02d:%02d".format(hour, minute) else value,
                            icon = Icons.Default.Schedule,
                            onPick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> value = h.toString(); minuteState?.value = m.toString() },
                                    hour ?: 7, minute, true,
                                ).show()
                            },
                        )
                    }
                    ParamKind.MINUTE -> Unit
                    ParamKind.APP_PICKER -> {
                        var showAppPicker by remember { mutableStateOf(false) }
                        val pickAppIcon: @Composable () -> Unit = {
                            IconButton(onClick = { showAppPicker = true }) {
                                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.editor_pick_app))
                            }
                        }
                        if (value == INPUT_TOKEN) {
                            OutlinedTextField(
                                value = "",
                                onValueChange = { value = it },
                                label = { Text(spec.label) },
                                placeholder = { Text(stringResource(R.string.editor_param_uses_previous)) },
                                leadingIcon = pickAppIcon,
                                trailingIcon = {
                                    IconButton(onClick = { value = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.editor_param_type_instead))
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            OutlinedTextField(
                                value = value,
                                onValueChange = { value = it },
                                label = { Text(spec.label) },
                                leadingIcon = pickAppIcon,
                                trailingIcon = if (spec.default == INPUT_TOKEN) {
                                    {
                                        IconButton(onClick = { value = INPUT_TOKEN }) {
                                            Icon(Icons.Default.Undo, contentDescription = stringResource(R.string.editor_param_use_previous))
                                        }
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (showAppPicker) {
                            AppPickerDialog(
                                onPick = { appName -> value = appName; showAppPicker = false },
                                onDismiss = { showAppPicker = false },
                            )
                        }
                    }
                    // A param whose value is still the raw "{{input}}" pipe token showed
                    // that literal text in the field — meaningless to anyone who doesn't
                    // know the token syntax. Render it instead as an empty box explaining
                    // what it will do, with a one-tap way to type a literal value instead
                    // (and, symmetrically, a way back to piping once a param supports it).
                    else -> if (value == INPUT_TOKEN) {
                        OutlinedTextField(
                            value = "",
                            onValueChange = { value = it },
                            label = { Text(spec.label) },
                            placeholder = { Text(stringResource(R.string.editor_param_uses_previous)) },
                            trailingIcon = {
                                IconButton(onClick = { value = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.editor_param_type_instead))
                                }
                            },
                            singleLine = spec.kind != ParamKind.MULTILINE,
                            minLines = if (spec.kind == ParamKind.MULTILINE) 3 else 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it },
                            label = { Text(spec.label) },
                            trailingIcon = if (spec.default == INPUT_TOKEN) {
                                {
                                    IconButton(onClick = { value = INPUT_TOKEN }) {
                                        Icon(Icons.Default.Undo, contentDescription = stringResource(R.string.editor_param_use_previous))
                                    }
                                }
                            } else {
                                null
                            },
                            singleLine = spec.kind != ParamKind.MULTILINE,
                            minLines = if (spec.kind == ParamKind.MULTILINE) 3 else 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (spec.kind != ParamKind.MINUTE) Spacer(Modifier.height(12.dp))
            }

            Spacer(Modifier.height(8.dp))
            com.shortcutalter.app.ui.automation.PrimaryCapsule(stringResource(R.string.editor_param_done), Modifier.fillMaxWidth()) {
                onSave(values.mapValues { it.value.value })
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** Date dialog, then time dialog, starting from [current] when it already parses — the
 * result is the same `"yyyy-MM-dd HH:mm"` text [com.shortcutalter.app.platform.actions.CalendarActions]
 * has always read, so saved shortcuts and AI drafts keep working unchanged. */
private fun pickDateTime(context: Context, current: String, onPicked: (String) -> Unit) {
    val start = runCatching { LocalDateTime.parse(current.trim(), DATE_TIME_FORMAT) }.getOrNull()
        ?: LocalDateTime.now().withSecond(0).withNano(0)
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute -> onPicked(LocalDateTime.of(year, month + 1, day, hour, minute).format(DATE_TIME_FORMAT)) },
                start.hour, start.minute, true,
            ).show()
        },
        start.year, start.monthValue - 1, start.dayOfMonth,
    ).show()
}

/** A read-only field that opens a picker when tapped anywhere on it, instead of a keyboard. */
@Composable
private fun PickerField(label: String, display: String, icon: ImageVector, onPick: () -> Unit) {
    Box {
        OutlinedTextField(
            value = display,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text(stringResource(R.string.editor_param_tap_to_pick)) },
            trailingIcon = { Icon(icon, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable(onClick = onPick))
    }
}

@Composable
private fun UsesPreviousField(label: String, onTypeInstead: () -> Unit) {
    OutlinedTextField(
        value = "",
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        placeholder = { Text(stringResource(R.string.editor_param_uses_previous)) },
        trailingIcon = {
            IconButton(onClick = onTypeInstead) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.editor_param_type_instead))
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChips(choices: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { choice ->
            com.shortcutalter.app.ui.picker.CategoryChip(choice, null, androidx.compose.ui.graphics.Color.Unspecified, selected == choice) { onSelect(choice) }
        }
    }
}

package com.shortcutalter.app.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedDescription
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.ParamKind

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

    ModalBottomSheet(onDismissRequest = onDismiss) {
        val context = LocalContext.current
        Column(Modifier.padding(16.dp)) {
            Text(definition.localizedTitle(context), style = MaterialTheme.typography.titleLarge)
            Text(definition.localizedDescription(context), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))

            definition.params.forEach { spec ->
                var value by values.getValue(spec.key)
                when (spec.kind) {
                    ParamKind.CHOICE -> {
                        Text(spec.label, style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            spec.choices.forEach { choice ->
                                FilterChip(
                                    selected = value == choice,
                                    onClick = { value = choice },
                                    label = { Text(choice) },
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                        }
                    }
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
                Spacer(Modifier.height(12.dp))
            }

            Button(
                onClick = { onSave(values.mapValues { it.value.value }) },
                modifier = Modifier.align(androidx.compose.ui.Alignment.End),
            ) { Text(stringResource(R.string.editor_param_done)) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

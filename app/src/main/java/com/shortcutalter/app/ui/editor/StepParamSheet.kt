package com.shortcutalter.app.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.ParamKind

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
        Column(Modifier.padding(16.dp)) {
            Text(definition.title, style = MaterialTheme.typography.titleLarge)
            Text(definition.description, style = MaterialTheme.typography.bodySmall)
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
                    else -> OutlinedTextField(
                        value = value,
                        onValueChange = { value = it },
                        label = { Text(spec.label) },
                        singleLine = spec.kind != ParamKind.MULTILINE,
                        minLines = if (spec.kind == ParamKind.MULTILINE) 3 else 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            Button(
                onClick = { onSave(values.mapValues { it.value.value }) },
                modifier = Modifier.align(androidx.compose.ui.Alignment.End),
            ) { Text("Done") }
            Spacer(Modifier.height(8.dp))
        }
    }
}

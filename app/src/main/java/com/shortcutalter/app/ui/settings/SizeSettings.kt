package com.shortcutalter.app.ui.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.InsertEmoticon
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.ui.theme.LocalIconScale
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.UiScale
import com.shortcutalter.app.ui.theme.UiSizes
import kotlin.math.roundToInt

private enum class SizePreset(@StringRes val label: Int, val sizes: UiSizes) {
    SMALLEST(R.string.settings_size_smallest, UiSizes.Smallest),
    SMALL(R.string.settings_size_small, UiSizes.Small),
    NORMAL(R.string.settings_size_normal, UiSizes.Normal),
    LARGE(R.string.settings_size_large, UiSizes.Large),
}

/**
 * Text, icon and element size of the app's screens. Changes show in the sample first and
 * reach the app on Apply: resizing the page under the finger would move the slider away.
 */
@Composable
internal fun SizeGroup() {
    val context = LocalContext.current
    val saved = remember(context) { UiScale.get(context) }
    var text by rememberSaveable { mutableIntStateOf(saved.text) }
    var icons by rememberSaveable { mutableIntStateOf(saved.icons) }
    var elements by rememberSaveable { mutableIntStateOf(saved.elements) }
    val draft = UiSizes(text, icons, elements)
    fun edit(sizes: UiSizes) {
        text = sizes.text
        icons = sizes.icons
        elements = sizes.elements
    }

    SettingsGroup(stringResource(R.string.settings_size_title), footer = stringResource(R.string.settings_size_desc)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceChips(SizePreset.entries, { it.sizes == draft }, { stringResource(it.label) }) { edit(it.sizes) }
            SizeSample(draft)
            SizeSlider(Icons.Default.FormatSize, R.string.settings_size_text, text, UiSizes.TEXT) { text = it }
            SizeSlider(Icons.Default.InsertEmoticon, R.string.settings_size_icons, icons, UiSizes.ICONS) { icons = it }
            SizeSlider(Icons.Default.Dashboard, R.string.settings_size_elements, elements, UiSizes.ELEMENTS) { elements = it }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = { edit(saved) }, enabled = draft != saved) { Text(stringResource(R.string.common_cancel)) }
                Button(
                    onClick = {
                        UiScale.set(context, draft)
                        context.activity()?.recreate()
                    },
                    enabled = draft != saved,
                ) { Text(stringResource(R.string.settings_size_apply)) }
            }
        }
    }
}

@Composable
private fun SizeSlider(icon: ImageVector, @StringRes label: Int, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val name = stringResource(label)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.shortcutalter.app.ui.theme.Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.settings_size_percent, value),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((it / UiSizes.STEP).roundToInt() * UiSizes.STEP) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / UiSizes.STEP - 1,
            modifier = Modifier.semantics { contentDescription = name },
        )
    }
}

/** Two rows like the app's own lists, drawn at exactly the size [sizes] will give them. */
@Composable
private fun SizeSample(sizes: UiSizes) {
    val real = LocalContext.current.applicationContext.resources
    val shape = SmoothCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(
                real.displayMetrics.density * sizes.elements / 100f,
                sizes.fontScale(real.configuration.fontScale),
            ),
            LocalIconScale provides sizes.iconFactor,
        ) {
            SettingsRow(
                Icons.Default.Notifications, TileMauve,
                stringResource(R.string.settings_size_sample_title), stringResource(R.string.settings_size_sample_desc),
                trailing = { Switch(checked = true, onCheckedChange = null) },
            )
            RowDivider()
            SettingsRow(
                Icons.Default.GraphicEq, TileTeal,
                stringResource(R.string.settings_section_voice_language), stringResource(R.string.settings_size_sample_desc),
                trailing = { Switch(checked = false, onCheckedChange = null) },
            )
        }
    }
}

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

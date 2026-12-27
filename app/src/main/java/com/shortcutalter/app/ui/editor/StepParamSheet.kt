package com.shortcutalter.app.ui.editor

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.i18n.localizedDescription
import com.shortcutalter.app.i18n.localizedTitle
import com.shortcutalter.app.ui.automation.IconTile
import com.shortcutalter.app.ui.automation.PrimaryCapsule
import com.shortcutalter.app.ui.picker.ActionStyle
import com.shortcutalter.app.ui.picker.CategoryChip
import com.shortcutalter.app.ui.picker.GlassSearchField
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.glass
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val INPUT_TOKEN = "{{input}}"

/** What a setting really is, whatever its raw kind says, so it gets the right way to pick it. */
private enum class Field { APP, PHONE, EMAIL, CONTACT, PLACE, COORDS, HIDDEN, URL, PERCENT, NUMBER, CHOICE, TIME, DATE_TIME, TEXT, MULTILINE }

private fun fieldOf(definition: ActionDefinition, spec: ParamSpec): Field {
    val type = definition.type
    return when {
        spec.kind == ParamKind.MINUTE -> Field.HIDDEN
        spec.kind == ParamKind.HOUR -> Field.TIME
        spec.kind == ParamKind.DATE_TIME -> Field.DATE_TIME
        spec.kind == ParamKind.CHOICE -> Field.CHOICE
        spec.kind == ParamKind.APP_PICKER -> Field.APP
        spec.key == "longitude" && definition.params.any { it.key == "latitude" } -> Field.HIDDEN
        spec.key == "latitude" -> Field.COORDS
        spec.key == "number" && type.startsWith("communication.") -> Field.PHONE
        spec.key == "to" && spec.label.contains("phone", ignoreCase = true) -> Field.PHONE
        spec.key == "to" && type.contains("email") -> Field.EMAIL
        spec.label == "Contact name" -> Field.CONTACT
        spec.key in setOf("query", "address", "destination", "origin", "location") -> Field.PLACE
        spec.key == "url" -> Field.URL
        spec.key == "percent" -> Field.PERCENT
        spec.kind == ParamKind.NUMBER -> Field.NUMBER
        spec.kind == ParamKind.MULTILINE -> Field.MULTILINE
        else -> Field.TEXT
    }
}

/**
 * A step's settings, made for someone who has never programmed: every setting has a plain
 * Arabic name, and wherever there is something to choose (an app, a contact, a place, a
 * time, an option) it is chosen from a searchable list instead of typed. Typing is only
 * for real free text. "Use the previous step's result" is a visible choice, not a token.
 */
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
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(ActionStyle.icon(definition.category), ActionStyle.tint(definition.category), 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(definition.localizedTitle(context), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(definition.localizedDescription(context), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))

            definition.params.forEach { spec ->
                val field = fieldOf(definition, spec)
                if (field == Field.HIDDEN) return@forEach
                val state = values.getValue(spec.key)
                Spacer(Modifier.height(14.dp))
                Text(
                    ParamText.label(context, spec.label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                val canUsePrevious = spec.default == INPUT_TOKEN
                if (canUsePrevious) {
                    SourceChips(usingPrevious = state.value == INPUT_TOKEN) { previous ->
                        state.value = if (previous) INPUT_TOKEN else ""
                        if (!previous && field == Field.COORDS) values["longitude"]?.value = ""
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (canUsePrevious && state.value == INPUT_TOKEN) {
                    Text(
                        stringResource(R.string.param_previous_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                } else {
                    ParamControl(field, spec, state, values, definition)
                }
            }

            Spacer(Modifier.height(24.dp))
            PrimaryCapsule(stringResource(R.string.editor_param_done), Modifier.fillMaxWidth()) {
                onSave(values.mapValues { it.value.value })
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SourceChips(usingPrevious: Boolean, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CategoryChip(stringResource(R.string.param_choose_myself), Icons.Default.Edit, MaterialTheme.colorScheme.onSurfaceVariant, !usingPrevious) { onChange(false) }
        CategoryChip(stringResource(R.string.param_previous_result), Icons.AutoMirrored.Filled.KeyboardReturn, MaterialTheme.colorScheme.onSurfaceVariant, usingPrevious) { onChange(true) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParamControl(
    field: Field,
    spec: ParamSpec,
    state: MutableState<String>,
    values: Map<String, MutableState<String>>,
    definition: ActionDefinition,
) {
    val context = LocalContext.current
    var value by state
    when (field) {
        Field.APP -> {
            var picking by remember { mutableStateOf(false) }
            PickCard(Icons.Default.Apps, value.ifBlank { null }, stringResource(R.string.param_pick_app)) { picking = true }
            if (picking) AppPickerDialog(onPick = { value = it; picking = false }, onDismiss = { picking = false })
        }
        Field.PHONE -> {
            var shownName by remember { mutableStateOf<String?>(null) }
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val uri = result.data?.data ?: return@rememberLauncherForActivityResult
                if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
                readContact(context, uri, ContactsContract.CommonDataKinds.Phone.NUMBER)?.let { (name, number) -> value = number; shownName = name }
            }
            PickCard(Icons.Default.Contacts, shownName?.let { "$it · $value" } ?: value.ifBlank { null }, stringResource(R.string.param_pick_contact)) {
                runCatching { launcher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
            }
            Spacer(Modifier.height(8.dp))
            GlassTextField(value, { value = it; shownName = null }, stringResource(R.string.param_or_type_number), KeyboardType.Phone)
        }
        Field.EMAIL -> {
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val uri = result.data?.data ?: return@rememberLauncherForActivityResult
                if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
                readContact(context, uri, ContactsContract.CommonDataKinds.Email.ADDRESS)?.let { (_, address) -> value = address }
            }
            PickCard(Icons.Default.AlternateEmail, value.ifBlank { null }, stringResource(R.string.param_pick_contact)) {
                runCatching { launcher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Email.CONTENT_URI)) }
            }
            Spacer(Modifier.height(8.dp))
            GlassTextField(value, { value = it }, stringResource(R.string.param_or_type_email), KeyboardType.Email)
        }
        Field.CONTACT -> {
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val uri = result.data?.data ?: return@rememberLauncherForActivityResult
                if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
                readContact(context, uri, null)?.let { (name, _) -> value = name }
            }
            PickCard(Icons.Default.Person, value.ifBlank { null }, stringResource(R.string.param_pick_contact)) {
                runCatching { launcher.launch(Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI)) }
            }
        }
        Field.PLACE -> {
            var picking by remember { mutableStateOf(false) }
            val optionalHere = spec.key == "origin" || spec.label.contains("optional", ignoreCase = true)
            PickCard(Icons.Default.Place, value.ifBlank { null }, stringResource(if (optionalHere) R.string.param_place_here else R.string.param_pick_place)) { picking = true }
            if (picking) {
                PlaceSearchSheet(
                    allowHere = optionalHere,
                    onPick = { place -> value = place?.address.orEmpty(); picking = false },
                    onDismiss = { picking = false },
                )
            }
        }
        Field.COORDS -> {
            var picking by remember { mutableStateOf(false) }
            var shown by remember { mutableStateOf<String?>(null) }
            val lng = values["longitude"]
            val display = shown ?: value.takeIf { it.isNotBlank() }?.let { lat -> "%s، %s".format(lat.take(8), lng?.value.orEmpty().take(8)) }
            PickCard(Icons.Default.Place, display, stringResource(R.string.param_pick_place)) { picking = true }
            if (picking) {
                PlaceSearchSheet(
                    allowHere = false,
                    onPick = { place ->
                        if (place != null && (place.latitude != 0.0 || place.longitude != 0.0)) {
                            value = place.latitude.toString()
                            lng?.value = place.longitude.toString()
                            shown = place.address
                        }
                        picking = false
                    },
                    onDismiss = { picking = false },
                )
            }
        }
        Field.URL -> GlassTextField(value, { value = it }, "https://", KeyboardType.Uri, leading = Icons.Default.Link)
        Field.PERCENT -> {
            val percent = value.toFloatOrNull()?.coerceIn(0f, 100f) ?: 50f
            Row(Modifier.fillMaxWidth().glass(SmoothCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = percent,
                    onValueChange = { value = it.toInt().toString() },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = LocalGlass.current.accent, activeTrackColor = LocalGlass.current.accent),
                )
                Spacer(Modifier.width(12.dp))
                Text("${percent.toInt()}٪", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        Field.NUMBER -> Stepper(value, { value = it }, decimal = spec.default.contains('.'))
        Field.CHOICE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            spec.choices.forEach { choice ->
                CategoryChip(ParamText.choice(context, choice), null, Color.Unspecified, value == choice) { value = choice }
            }
        }
        Field.TIME -> {
            val minuteState = definition.params.firstOrNull { it.kind == ParamKind.MINUTE }?.key?.let { values.getValue(it) }
            val hour = value.toIntOrNull()
            val minute = minuteState?.value?.toIntOrNull() ?: 0
            PickCard(Icons.Default.Schedule, hour?.let { "%02d:%02d".format(it, minute) }, stringResource(R.string.param_pick_time)) {
                TimePickerDialog(context, { _, h, m -> value = h.toString(); minuteState?.value = m.toString() }, hour ?: 7, minute, true).show()
            }
        }
        Field.DATE_TIME -> PickCard(Icons.Default.CalendarMonth, value.ifBlank { null }, stringResource(R.string.param_pick_date)) {
            pickDateTime(context, value) { value = it }
        }
        Field.MULTILINE -> GlassTextField(value, { value = it }, stringResource(R.string.param_type_here), KeyboardType.Text, multiline = true)
        Field.TEXT -> GlassTextField(value, { value = it }, stringResource(R.string.param_type_here), KeyboardType.Text)
        Field.HIDDEN -> Unit
    }
}

/** A tappable glass row: icon tile, what's chosen (or what to do), and a chevron. */
@Composable
private fun PickCard(icon: ImageVector, chosen: String?, placeholder: String, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        Modifier.fillMaxWidth().glass(SmoothCornerShape(18.dp), onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, glass.accent, 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            chosen ?: placeholder,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (chosen != null) FontWeight.Medium else FontWeight.Normal,
            color = if (chosen != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Default.ChevronLeft, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp).rotate(if (rtl) 0f else 180f),
        )
    }
}

@Composable
private fun GlassTextField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardType,
    multiline: Boolean = false,
    leading: ImageVector? = null,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        leadingIcon = leading?.let { { Icon(it, null) } },
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().glass(SmoothCornerShape(18.dp)),
    )
}

/** − value + : numbers are nudged, not typed (the middle can still be typed into). */
@Composable
private fun Stepper(value: String, onChange: (String) -> Unit, decimal: Boolean) {
    val step = if (decimal) 0.1 else 1.0
    fun nudge(by: Double) {
        val current = value.toDoubleOrNull() ?: 0.0
        val next = (current + by).coerceAtLeast(0.0)
        onChange(if (decimal) "%.1f".format(Locale.US, next) else next.toLong().toString())
    }
    Row(
        Modifier.fillMaxWidth().glass(SmoothCornerShape(18.dp)).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(Icons.Default.Remove) { nudge(-step) }
        TextField(
            value = value,
            onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )
        RoundButton(Icons.Default.Add) { nudge(step) }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, onClick: () -> Unit) {
    val glass = LocalGlass.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(glass.accent.copy(alpha = 0.16f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = glass.accent) }
}

private class Place(val address: String, val latitude: Double, val longitude: Double)

/**
 * Search for a place by name with the system geocoder (no key, no extra permission) and
 * pick one of the matches. "Here" (current location) is offered where blank means that.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceSearchSheet(allowHere: Boolean, onPick: (Place?) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(400)
        searching = true
        results = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                Geocoder(context, Locale.getDefault()).getFromLocationName(q, 8).orEmpty().map { a ->
                    val line = (0..a.maxAddressLineIndex).mapNotNull { a.getAddressLine(it) }.joinToString("، ").ifBlank { a.featureName ?: q }
                    Place(line, a.latitude, a.longitude)
                }
            }.getOrDefault(emptyList())
        }
        searching = false
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.param_pick_place),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            GlassSearchField(query, stringResource(R.string.param_place_search_hint)) { query = it }
            Spacer(Modifier.height(10.dp))
            if (allowHere) {
                PlaceRow(Icons.Default.MyLocation, stringResource(R.string.param_place_here), null) { onPick(null) }
            }
            if (searching) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(results) { place ->
                    PlaceRow(Icons.Default.Place, place.address, null) { onPick(place) }
                }
                if (!searching && query.trim().length >= 2) {
                    item {
                        // The words themselves, for when the geocoder has no match (or no network).
                        PlaceRow(Icons.Default.Edit, query.trim(), stringResource(R.string.param_place_use_text)) {
                            onPick(Place(query.trim(), 0.0, 0.0))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(SmoothCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, LocalGlass.current.accent, 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Reads the picked contact row: (display name, [column] value). The picker grants read
 * access to just that row, so no contacts permission is needed. */
private fun readContact(context: Context, uri: Uri, column: String?): Pair<String, String>? = runCatching {
    val nameColumn = if (column == null) ContactsContract.Contacts.DISPLAY_NAME else ContactsContract.Data.DISPLAY_NAME
    val projection = listOfNotNull(nameColumn, column).toTypedArray()
    context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
        if (!c.moveToFirst()) return@use null
        val name = c.getString(c.getColumnIndexOrThrow(nameColumn)).orEmpty()
        val data = column?.let { c.getString(c.getColumnIndexOrThrow(it)) }.orEmpty()
        name to data
    }
}.getOrNull()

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

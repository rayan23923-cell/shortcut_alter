package com.shortcutalter.app.ui.automation

import com.shortcutalter.app.ui.quietDisc
import com.shortcutalter.app.ui.theme.pressScale
import com.shortcutalter.app.ui.theme.Motion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shortcutalter.app.R
import com.shortcutalter.app.automation.AutomationNeed
import com.shortcutalter.app.automation.AutomationPermissions
import com.shortcutalter.app.ui.onDisc
import com.shortcutalter.app.ui.theme.LocalGlass
import com.shortcutalter.app.ui.theme.SmoothCornerShape
import com.shortcutalter.app.ui.theme.ScaledIcons

/** An icon on a disc: quiet unless a [tint] says something, then solid with its icon in white (black on light colours). */
@Composable
fun IconTile(icon: ImageVector, tint: Color = Color.Unspecified, size: Dp = 32.dp) = ScaledIcons {
    val quiet = tint == Color.Unspecified
    Box(
        Modifier.size(size).clip(RoundedCornerShape(50)).background(if (quiet) quietDisc() else tint),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (quiet) MaterialTheme.colorScheme.onSurface else onDisc(tint), modifier = Modifier.size(size * 0.52f)) }
}

/** The name over a group of rows. Every page writes it this way. */
@Composable
fun SectionCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/** The primary button: a solid accent capsule that gives a little under the finger. */
@Composable
fun PrimaryCapsule(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, leading: ImageVector? = null, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (enabled) glass.accent else glass.accent.copy(alpha = 0.35f), Motion.change(), label = "fill")
    Row(
        modifier
            .pressScale(source)
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(fill)
            .clickable(interactionSource = source, indication = ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Icon(leading, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
    }
}

/** A small tonal "Add"-style pill, as in a contacts or channels list. */
@Composable
fun TonalPill(text: String, modifier: Modifier = Modifier, done: Boolean = false, onClick: () -> Unit) {
    val glass = LocalGlass.current
    val source = remember { MutableInteractionSource() }
    // Drawn small, touched large: the finger gets 48 dp whatever the pill's size.
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .pressScale(source, 0.95f)
            .clip(RoundedCornerShape(50))
            .background(if (done) Color.Transparent else glass.accent.copy(alpha = 0.16f))
            .let { if (done) it.border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)) else it }
            .clickable(source, ripple(), enabled = !done, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else glass.accent,
        )
    }
}

/**
 * Walks the user through the permissions a rule needs, one short card at a time, right
 * after they chose to add it. Every card can be skipped: the rule is kept either way and
 * simply does less until the permission is given.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeedsSheet(needs: List<AutomationNeed>, onDone: () -> Unit) {
    if (needs.isEmpty()) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onDone() }
        return
    }
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val advance = {
        // Skip ahead past anything granted meanwhile (e.g. location also covers prayer).
        var next = index + 1
        while (next < needs.size && AutomationPermissions.granted(context, needs[next])) next++
        if (next >= needs.size) onDone() else index = next
    }
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { advance() }
    var waitingForSettings by remember { mutableIntStateOf(-1) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingForSettings == index) {
                waitingForSettings = -1
                advance()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val need = needs[index.coerceIn(needs.indices)]
    val (icon, title, body) = when (need) {
        AutomationNeed.NOTIFICATIONS -> Triple(Icons.Default.Notifications, R.string.auto_need_notif_title, R.string.auto_need_notif_body)
        AutomationNeed.DND_ACCESS -> Triple(Icons.Default.DoNotDisturbOn, R.string.auto_need_dnd_title, R.string.auto_need_dnd_body)
        AutomationNeed.OVERLAY -> Triple(Icons.Default.Layers, R.string.auto_need_overlay_title, R.string.auto_need_overlay_body)
        AutomationNeed.LOCATION -> Triple(Icons.Default.LocationOn, R.string.auto_need_location_title, R.string.auto_need_location_body)
    }
    ModalBottomSheet(onDismissRequest = onDone, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconTile(icon, LocalGlass.current.accent, size = 56.dp)
            Spacer(Modifier.height(18.dp))
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (needs.size > 1) {
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.auto_need_step, index + 1, needs.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
            PrimaryCapsule(stringResource(R.string.auto_need_allow), Modifier.fillMaxWidth()) {
                when (need) {
                    AutomationNeed.NOTIFICATIONS ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runtime.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) else advance()
                    AutomationNeed.LOCATION -> runtime.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                    AutomationNeed.DND_ACCESS -> {
                        waitingForSettings = index
                        runCatching { context.startActivity(AutomationPermissions.dndSettings()) }.onFailure { advance() }
                    }
                    AutomationNeed.OVERLAY -> {
                        waitingForSettings = index
                        runCatching { context.startActivity(AutomationPermissions.overlaySettings(context)) }.onFailure { advance() }
                    }
                }
            }
            TextButton(onClick = { advance() }, modifier = Modifier.padding(vertical = 6.dp)) {
                Text(stringResource(R.string.auto_need_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}


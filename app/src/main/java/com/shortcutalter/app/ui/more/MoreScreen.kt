package com.shortcutalter.app.ui.more

import com.shortcutalter.app.ui.theme.SmoothCornerShape
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.shortcutalter.app.ui.theme.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
import com.shortcutalter.app.player.PlayerActivity
import com.shortcutalter.app.ui.qibla.QiblaActivity
import com.shortcutalter.app.themes.ThemesActivity
import com.shortcutalter.app.ui.qr.QrScannerActivity
import androidx.compose.material.icons.filled.GraphicEq
import com.shortcutalter.app.ui.theme.GlassCard

/**
 * The "More" tab: a hub for screens without a permanent tab. Glass redesign: each entry
 * is a row inside a glass pane with a tinted icon chip, grouped like a settings page.
 * Import/Backup/Restore stay on the Shortcuts tab's own app bar (their result dialogs
 * live in LibraryViewModel/LibraryScreen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    onOpenAutomations: () -> Unit = {},
    onOpenGlassWidgets: () -> Unit = {},
    onOpenWidgets: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val privacyUrl = stringResource(R.string.privacy_policy_url)
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.more_title), fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    MoreRow(
                        icon = Icons.Default.AutoMode,
                        tint = Color(0xFF8E7CC3),
                        title = stringResource(R.string.auto_title),
                        subtitle = stringResource(R.string.more_auto_desc),
                        onClick = onOpenAutomations,
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.Palette,
                        tint = Color(0xFFB08A5F),
                        title = stringResource(R.string.themes_title),
                        subtitle = stringResource(R.string.more_themes_desc),
                        onClick = { context.startActivity(Intent(context, ThemesActivity::class.java)) },
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.AutoAwesome,
                        tint = Color(0xFF8F7F9F),
                        title = stringResource(R.string.glass_gallery_title),
                        subtitle = stringResource(R.string.more_glass_widgets_desc),
                        onClick = onOpenGlassWidgets,
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.Widgets,
                        tint = Color(0xFF5F9A9A),
                        title = stringResource(R.string.lib_widgets),
                        subtitle = stringResource(R.string.more_hosted_widgets_desc),
                        onClick = onOpenWidgets,
                    )
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    MoreRow(
                        icon = Icons.Default.PlayCircle,
                        tint = Color(0xFF6F8FAF),
                        title = stringResource(R.string.player_title),
                        subtitle = stringResource(R.string.more_player_desc),
                        onClick = { context.startActivity(Intent(context, PlayerActivity::class.java)) },
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.Explore,
                        tint = Color(0xFF7E9F86),
                        title = stringResource(R.string.qibla_title),
                        subtitle = stringResource(R.string.more_qibla_desc),
                        onClick = { context.startActivity(Intent(context, QiblaActivity::class.java)) },
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.QrCodeScanner,
                        tint = Color(0xFF6F8FAF),
                        title = stringResource(R.string.qr_title),
                        subtitle = stringResource(R.string.more_qr_desc),
                        onClick = { context.startActivity(Intent(context, QrScannerActivity::class.java)) },
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = androidx.compose.material.icons.Icons.Default.GraphicEq,
                        tint = Color(0xFFB98A6E),
                        title = stringResource(R.string.fx_title),
                        subtitle = stringResource(R.string.more_fx_desc),
                        onClick = { context.startActivity(Intent(context, com.shortcutalter.app.audio.SoundFxActivity::class.java)) },
                    )
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    MoreRow(
                        icon = Icons.Default.Notifications,
                        tint = Color(0xFFB07C86),
                        title = stringResource(R.string.lib_messages),
                        subtitle = stringResource(R.string.more_messages_desc),
                        onClick = onOpenMessages,
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.Settings,
                        tint = Color(0xFF8A8F98),
                        title = stringResource(R.string.common_settings),
                        subtitle = null,
                        onClick = onOpenSettings,
                    )
                    HairlineDivider()
                    MoreRow(
                        icon = Icons.Default.PrivacyTip,
                        tint = Color(0xFFB7A06A),
                        title = stringResource(R.string.more_privacy_policy),
                        subtitle = stringResource(R.string.more_privacy_policy_desc),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MoreRow(icon: ImageVector, tint: Color, title: String, subtitle: String?, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clip(SmoothCornerShape(18.dp)).clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Box(
                Modifier.size(40.dp).clip(SmoothCornerShape(12.dp)).background(tint.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = tint) }
        },
        headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
        supportingContent = subtitle?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
    )
}

/** macOS-style grouped-list separator: a hairline inset to line up with the row text. */
@Composable
fun HairlineDivider(inset: Dp = 72.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = inset, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

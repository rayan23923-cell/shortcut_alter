package com.shortcutalter.app.ui.more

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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.shortcutalter.app.R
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
                        icon = Icons.Default.AutoAwesome,
                        tint = Color(0xFF8F7BFF),
                        title = stringResource(R.string.glass_gallery_title),
                        subtitle = stringResource(R.string.more_glass_widgets_desc),
                        onClick = onOpenGlassWidgets,
                    )
                    MoreRow(
                        icon = Icons.Default.Widgets,
                        tint = Color(0xFF45B5FF),
                        title = stringResource(R.string.lib_widgets),
                        subtitle = stringResource(R.string.more_hosted_widgets_desc),
                        onClick = onOpenWidgets,
                    )
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    MoreRow(
                        icon = Icons.Default.Notifications,
                        tint = Color(0xFFFF7AB8),
                        title = stringResource(R.string.lib_messages),
                        subtitle = stringResource(R.string.more_messages_desc),
                        onClick = onOpenMessages,
                    )
                    MoreRow(
                        icon = Icons.Default.Settings,
                        tint = Color(0xFF19C3B4),
                        title = stringResource(R.string.common_settings),
                        subtitle = null,
                        onClick = onOpenSettings,
                    )
                    MoreRow(
                        icon = Icons.Default.PrivacyTip,
                        tint = Color(0xFFFFB547),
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
        modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = tint) }
        },
        headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
        supportingContent = subtitle?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
    )
}

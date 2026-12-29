package com.shortcutalter.app.ui.picker

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.shortcutalter.core.model.ActionCategory

/**
 * One icon and one quiet tint per action category, so a step reads at a glance the same
 * way an automation's trigger and action tiles do (see ui/automation/AutomationUi.kt).
 * The tints are the same muted family AutomationText uses, never full-saturation.
 */
object ActionStyle {
    fun icon(category: ActionCategory): ImageVector = when (category) {
        ActionCategory.SCRIPTING -> Icons.Default.Code
        ActionCategory.VARIABLES -> Icons.Default.ViewInAr
        ActionCategory.DATA -> Icons.Default.DataObject
        ActionCategory.TEXT -> Icons.Default.TextFields
        ActionCategory.MATH -> Icons.Default.Calculate
        ActionCategory.INTERACTION -> Icons.Default.TouchApp
        ActionCategory.WEB -> Icons.Default.Language
        ActionCategory.APPS -> Icons.Default.Apps
        ActionCategory.DEVICE -> Icons.Default.PhoneAndroid
        ActionCategory.COMMUNICATION -> Icons.Default.Forum
    }

    fun tint(category: ActionCategory): Color = when (category) {
        ActionCategory.SCRIPTING -> Color(0xFF5B5E66)
        ActionCategory.VARIABLES -> Color(0xFFE0B000)
        ActionCategory.DATA -> Color(0xFFFF8F00)
        ActionCategory.TEXT -> Color(0xFF1283FF)
        ActionCategory.MATH -> Color(0xFF00BF95)
        ActionCategory.INTERACTION -> Color(0xFF8F5BFF)
        ActionCategory.WEB -> Color(0xFF00AEFF)
        ActionCategory.APPS -> Color(0xFF00B84A)
        ActionCategory.DEVICE -> Color(0xFF4F6BFF)
        ActionCategory.COMMUNICATION -> Color(0xFFFF2D55)
    }
}

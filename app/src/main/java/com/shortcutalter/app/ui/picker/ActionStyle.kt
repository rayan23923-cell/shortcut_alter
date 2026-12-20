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
        ActionCategory.SCRIPTING -> Color(0xFF8A8F98)
        ActionCategory.VARIABLES -> Color(0xFFB7A06A)
        ActionCategory.DATA -> Color(0xFFC08B5C)
        ActionCategory.TEXT -> Color(0xFF6F8FAF)
        ActionCategory.MATH -> Color(0xFF5E9A8C)
        ActionCategory.INTERACTION -> Color(0xFF8E7CC3)
        ActionCategory.WEB -> Color(0xFF5B8DB8)
        ActionCategory.APPS -> Color(0xFF6FA287)
        ActionCategory.DEVICE -> Color(0xFF7D8AA6)
        ActionCategory.COMMUNICATION -> Color(0xFFB0707E)
    }
}

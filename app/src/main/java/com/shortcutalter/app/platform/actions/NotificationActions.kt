package com.shortcutalter.app.platform.actions

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.shortcutalter.app.platform.permissions.PermissionGate
import com.shortcutalter.app.R
import com.shortcutalter.core.engine.actionHandler
import com.shortcutalter.core.model.ActionCategory
import com.shortcutalter.core.model.ActionDefinition
import com.shortcutalter.core.model.ParamKind
import com.shortcutalter.core.model.ParamSpec
import kotlin.random.Random

class NotificationActions(private val context: Context, private val permissions: PermissionGate) {
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Shortcuts", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }

    val notify = actionHandler(
        ActionDefinition(
            "interaction.notify", "Show Notification", ActionCategory.INTERACTION, "Posts a notification.",
            listOf(
                ParamSpec("title", "Title", default = "Shortcut Alter"),
                ParamSpec("text", "Text", ParamKind.MULTILINE, "{{input}}"),
            ),
        ),
    ) { input, ctx ->
        permissions.ensure("interaction.notify")
        val notification = androidx.core.app.NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(input.text("title"))
            .setContentText(input.text("text"))
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(input.text("text")))
            .setAutoCancel(true)
            .build()
        manager.notify(Random.nextInt(), notification)
        ctx.lastResult
    }

    val all = listOf(notify)

    companion object {
        private const val CHANNEL_ID = "shortcut_alter.default"
    }
}

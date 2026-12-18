package com.shortcutalter.app.todo

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shortcutalter.app.ShortcutAlterApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Ticks / un-ticks a task from the to-do widget. The repository re-draws the widgets. */
class TodoWidgetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_TASK) ?: return
        val repo = (context.applicationContext as ShortcutAlterApp).container.taskRepository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { repo.toggle(id) } finally { pending.finish() }
        }
    }

    companion object {
        const val EXTRA_TASK = "task"

        fun toggleIntent(context: Context, requestCode: Int, taskId: String): PendingIntent {
            val intent = Intent(context, TodoWidgetReceiver::class.java)
                .putExtra(EXTRA_TASK, taskId)
                .setData(Uri.parse("shortcutalter://todo/toggle/$taskId"))
            return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}

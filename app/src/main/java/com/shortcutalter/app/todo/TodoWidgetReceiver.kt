package com.shortcutalter.app.todo

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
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

        /**
         * The to-do list's click template: each row fills in [EXTRA_TASK]. It has to be
         * mutable for the fill-in; the intent is explicit, so nothing can be redirected.
         */
        fun template(context: Context, widgetId: Int): PendingIntent {
            val intent = Intent(context, TodoWidgetReceiver::class.java)
                .setData(Uri.parse("shortcutalter://todo/toggle-template/$widgetId"))
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            return PendingIntent.getBroadcast(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        }
    }
}

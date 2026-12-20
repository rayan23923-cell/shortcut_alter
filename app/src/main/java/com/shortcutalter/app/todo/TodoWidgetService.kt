package com.shortcutalter.app.todo

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.shortcutalter.app.R
import com.shortcutalter.app.widget.glass.GlassTodoWidget
import com.shortcutalter.app.widget.glass.GlassWidgetRenderer
import com.shortcutalter.app.widget.glass.GlassWidgetStore

/**
 * Feeds the to-do widget's scrolling list on Android 8–11, and on every version when the
 * items are drawn in a chosen font (each row is a bitmap then, too heavy to send in one
 * RemoteCollectionItems update). Otherwise the renderer hands the rows over directly.
 */
class TodoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))

    private class Factory(private val context: Context, private val widgetId: Int) : RemoteViewsFactory {
        private var rows: List<Pair<Long, RemoteViews>> = emptyList()

        override fun onCreate() = Unit
        override fun onDataSetChanged() {
            rows = GlassWidgetRenderer.todoItems(context, GlassWidgetStore(context).get(widgetId))
        }
        override fun onDestroy() { rows = emptyList() }
        override fun getCount() = rows.size
        override fun getViewAt(position: Int): RemoteViews =
            rows.getOrNull(position)?.second ?: RemoteViews(context.packageName, R.layout.widget_todo_item)
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 3
        override fun getItemId(position: Int) = rows.getOrNull(position)?.first ?: position.toLong()
        override fun hasStableIds() = true
    }

    companion object {
        /** Tells launchers bound to this service to re-read the list after the tasks change. */
        fun notifyChanged(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GlassTodoWidget::class.java))
            @Suppress("DEPRECATION")
            if (ids.isNotEmpty()) manager.notifyAppWidgetViewDataChanged(ids, R.id.todo_list)
        }
    }
}

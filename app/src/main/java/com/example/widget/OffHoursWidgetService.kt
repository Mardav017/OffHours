package com.example.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.core.model.Task
import com.example.core.scheduling.IstTime

class OffHoursWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        OffHoursRemoteViewsFactory(applicationContext)
}

private class OffHoursRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var tasks: List<Task> = emptyList()

    override fun onCreate() {
        tasks = WidgetCache.loadTasks(context)
    }

    override fun onDataSetChanged() {
        tasks = WidgetCache.loadTasks(context)
    }

    override fun onDestroy() {
        tasks = emptyList()
    }

    override fun getCount(): Int = tasks.size

    override fun getViewAt(position: Int): RemoteViews {
        val task = tasks.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_offhours_item)
        val views = RemoteViews(context.packageName, R.layout.widget_offhours_item)
        val now = System.currentTimeMillis()
        val meta = when {
            task.scheduledStart != null -> {
                val label = when {
                    now in task.scheduledStart..(task.scheduledEnd ?: task.scheduledStart) -> "Now"
                    (task.scheduledEnd ?: task.scheduledStart) < now -> "Earlier"
                    else -> "${IstTime.relativeDayLabelForMillis(task.scheduledStart, now)} · ${IstTime.formatTime12h(task.scheduledStart)}"
                }
                "$label · ${IstTime.formatDuration(task.durationMinutes)}"
            }
            else -> "Unscheduled · ${IstTime.formatDuration(task.durationMinutes)}"
        }

        views.setTextViewText(R.id.widget_item_title, task.title)
        views.setTextViewText(R.id.widget_item_meta, meta)

        val checkIntent = Intent().apply {
            putExtra(OffHoursWidgetProvider.EXTRA_TASK_ID, task.id)
            putExtra(OffHoursWidgetProvider.EXTRA_IS_CHECK, true)
        }
        views.setOnClickFillInIntent(R.id.widget_item_check, checkIntent)

        val rowIntent = Intent().apply {
            putExtra(OffHoursWidgetProvider.EXTRA_TASK_ID, task.id)
            putExtra(OffHoursWidgetProvider.EXTRA_IS_CHECK, false)
        }
        views.setOnClickFillInIntent(R.id.widget_item_text_container, rowIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = true
}

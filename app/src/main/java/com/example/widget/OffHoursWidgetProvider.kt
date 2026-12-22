package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.cloud.FirestoreSettingsRepository
import com.example.data.cloud.FirestoreTaskRepository
import com.example.voice.VoiceActionActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OffHoursWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH"
        const val ACTION_ITEM_CLICK = "com.example.widget.ACTION_ITEM_CLICK"
        const val EXTRA_TASK_ID = "extra_widget_task_id"
        const val EXTRA_IS_CHECK = "extra_widget_is_check"

        fun notifyDataChanged(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, OffHoursWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_task_list)
                for (id in ids) {
                    updateAppWidget(context, manager, id)
                }
            }
        }

        private fun updateAppWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_offhours)

            // Scrollable list adapter
            val serviceIntent = Intent(context, OffHoursWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_task_list, serviceIntent)
            views.setEmptyView(R.id.widget_task_list, R.id.widget_empty_view)

            // Header opens Today screen
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("offhours://today")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widget_header_title,
                PendingIntent.getActivity(context, 1, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )

            // Refresh icon
            val refreshIntent = Intent(context, OffHoursWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            views.setOnClickPendingIntent(
                R.id.widget_refresh_btn,
                PendingIntent.getBroadcast(context, 2, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )

            // Mic button launches VoiceActionActivity
            val voiceIntent = Intent(context, VoiceActionActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widget_mic_btn,
                PendingIntent.getActivity(context, 3, voiceIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )

            // Row click template
            val itemIntent = Intent(context, OffHoursWidgetProvider::class.java).apply {
                action = ACTION_ITEM_CLICK
            }
            views.setPendingIntentTemplate(
                R.id.widget_task_list,
                PendingIntent.getBroadcast(
                    context,
                    4,
                    itemIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
            )

            manager.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val user = Firebase.auth.currentUser
                        if (user != null) {
                            val taskRepo = FirestoreTaskRepository(context)
                            val settingsRepo = FirestoreSettingsRepository(context)
                            val settings = settingsRepo.getSettingsOnce()
                            val tasks = taskRepo.fetchAllTasksOnce().getOrNull().orEmpty()
                            taskRepo.syncSideEffects(user.uid, tasks, settings)
                        } else {
                            WidgetCache.clear(context)
                        }
                        notifyDataChanged(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_ITEM_CLICK -> {
                val isCheck = intent.getBooleanExtra(EXTRA_IS_CHECK, false)
                val taskId = intent.getStringExtra(EXTRA_TASK_ID).orEmpty()
                if (isCheck && taskId.isNotBlank()) {
                    WidgetCache.removeTaskOptimistic(context, taskId)
                    notifyDataChanged(context)
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            if (Firebase.auth.currentUser != null) {
                                FirestoreTaskRepository(context).completeTaskById(taskId)
                            }
                        } finally {
                            pending.finish()
                        }
                    }
                } else {
                    val open = Intent(context, MainActivity::class.java).apply {
                        data = Uri.parse("offhours://today")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    context.startActivity(open)
                }
            }
        }
    }
}

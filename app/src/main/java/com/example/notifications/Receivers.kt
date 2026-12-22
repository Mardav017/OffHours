package com.example.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.cloud.FirestoreSettingsRepository
import com.example.data.cloud.FirestoreTaskRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "OffHoursReceivers"

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(TaskNotificationScheduler.EXTRA_TASK_TITLE) ?: "Upcoming task"
        val time = intent.getStringExtra(TaskNotificationScheduler.EXTRA_TASK_TIME).orEmpty()
        val taskId = intent.getStringExtra(TaskNotificationScheduler.EXTRA_TASK_ID) ?: title

        TaskNotificationScheduler.ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            taskId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, TaskNotificationScheduler.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_offhours_mark)
            .setContentTitle(title)
            .setContentText(if (time.isNotBlank()) "Scheduled at $time IST" else "Starting soon")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        try {
            manager?.notify(taskId.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied: ${e.message}")
        }
    }
}

class DailyRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (Firebase.auth.currentUser != null) {
                    val taskRepo = FirestoreTaskRepository(context)
                    val settingsRepo = FirestoreSettingsRepository(context)
                    val settings = settingsRepo.getSettingsOnce()
                    val tasks = taskRepo.fetchAllTasksOnce().getOrNull().orEmpty()
                    if (tasks.isNotEmpty()) {
                        taskRepo.recalculateAndPersist(tasks, settings, System.currentTimeMillis())
                    }
                }
                TaskNotificationScheduler.scheduleDailyNinePm(context)
            } catch (e: Exception) {
                Log.e(TAG, "Daily reschedule failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (Firebase.auth.currentUser != null) {
                    val taskRepo = FirestoreTaskRepository(context)
                    val settingsRepo = FirestoreSettingsRepository(context)
                    val settings = settingsRepo.getSettingsOnce()
                    val tasks = taskRepo.fetchAllTasksOnce().getOrNull().orEmpty()
                    TaskNotificationScheduler.rescheduleAll(context, tasks, settings)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Boot alarm restore failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

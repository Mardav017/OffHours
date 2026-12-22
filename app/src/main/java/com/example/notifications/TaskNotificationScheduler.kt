package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.scheduling.IstTime

private const val TAG = "TaskNotifications"

object TaskNotificationScheduler {
    const val CHANNEL_REMINDERS = "offhours_task_reminders"
    const val CHANNEL_DAILY = "offhours_daily_plan"
    const val ACTION_TASK_REMINDER = "com.example.ACTION_TASK_REMINDER"
    const val ACTION_DAILY_RESCHEDULE = "com.example.ACTION_DAILY_RESCHEDULE"
    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_TASK_TIME = "extra_task_time"
    private const val PREFS_ALARMS = "offhours_scheduled_alarms"
    private const val KEY_IDS = "scheduled_request_codes"
    private const val DAILY_REQUEST_CODE = 900_021

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Task Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts before your scheduled OffHours tasks begin."
            }
            val dailyChannel = NotificationChannel(
                CHANNEL_DAILY,
                "Daily Schedule Refresh",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Automatic 9:00 PM IST schedule refresh and carry-over alerts."
            }
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(dailyChannel)
        }
    }

    fun rescheduleAll(context: Context, tasks: List<Task>, settings: ScheduleSettings) {
        ensureChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelTaskReminders(context)

        val now = System.currentTimeMillis()
        val leadMs = settings.notificationLeadMinutes.coerceIn(0, 60) * IstTime.MINUTE_MS
        val scheduledCodes = mutableSetOf<String>()

        for (task in tasks) {
            if (task.status == TaskStatus.DONE) continue
            val start = task.scheduledStart ?: continue
            val triggerAt = start - leadMs
            if (triggerAt <= now + 5_000L) continue

            val requestCode = (task.id.hashCode() and 0x7FFFFFFF).let { if (it == DAILY_REQUEST_CODE) it + 1 else it }
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = ACTION_TASK_REMINDER
                putExtra(EXTRA_TASK_ID, task.id)
                putExtra(EXTRA_TASK_TITLE, task.title)
                putExtra(EXTRA_TASK_TIME, IstTime.formatTime12h(start))
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrInexact(alarmManager, triggerAt, pi)
            scheduledCodes.add(requestCode.toString())
        }

        context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_IDS, scheduledCodes)
            .apply()

        scheduleDailyNinePm(context)
    }

    fun scheduleDailyNinePm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = IstTime.nextNinePmIstMillis(System.currentTimeMillis())
        val intent = Intent(context, DailyRescheduleReceiver::class.java).apply {
            action = ACTION_DAILY_RESCHEDULE
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrInexact(alarmManager, triggerAt, pi)
    }

    fun cancelTaskReminders(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = context.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
        val codes = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty()
        for (raw in codes) {
            val code = raw.toIntOrNull() ?: continue
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = ACTION_TASK_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
        prefs.edit().remove(KEY_IDS).apply()
    }

    fun cancelAllOnSignOut(context: Context) {
        cancelTaskReminders(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyRescheduleReceiver::class.java).apply {
            action = ACTION_DAILY_RESCHEDULE
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleExactOrInexact(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else true
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm denied, falling back to inexact: ${e.message}")
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }
}

package com.example.widget

import android.content.Context
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.model.WidgetTaskFilter
import org.json.JSONArray
import org.json.JSONObject

object WidgetCache {
    private const val PREFS_NAME = "offhours_widget_cache"
    private const val KEY_TASKS_JSON = "cached_personal_tasks_json_v2"
    private const val KEY_USER_ID = "cached_user_id"

    fun saveTasks(context: Context, userId: String, allTasks: List<Task>) {
        val now = System.currentTimeMillis()
        val filtered = WidgetTaskFilter.incompletePersonalTasks(allTasks, now)
        val array = JSONArray()
        for (task in filtered) {
            array.put(
                JSONObject().apply {
                    put("id", task.id)
                    put("title", task.title)
                    put("durationMinutes", task.durationMinutes)
                    put("priority", task.priority)
                    put("status", task.status.wireValue)
                    put("originalDate", task.originalDate)
                    if (task.scheduledStart != null) put("scheduledStart", task.scheduledStart)
                    if (task.scheduledEnd != null) put("scheduledEnd", task.scheduledEnd)
                    put("carryOverCount", task.carryOverCount)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USER_ID, userId)
            .putString(KEY_TASKS_JSON, array.toString())
            .apply()
    }

    fun loadTasks(context: Context): List<Task> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TASKS_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<Task>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val start = if (obj.has("scheduledStart")) obj.optLong("scheduledStart") else null
                val end = if (obj.has("scheduledEnd")) obj.optLong("scheduledEnd") else null
                list.add(
                    Task(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        durationMinutes = obj.optInt("durationMinutes", 30),
                        priority = obj.optInt("priority", 2),
                        type = TaskType.PERSONAL,
                        status = TaskStatus.fromWire(obj.optString("status", "pending")),
                        originalDate = obj.optString("originalDate"),
                        scheduledStart = start,
                        scheduledEnd = end,
                        carryOverCount = obj.optInt("carryOverCount", 0)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun removeTaskOptimistic(context: Context, taskId: String) {
        val userId = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_ID, "").orEmpty()
        val remaining = loadTasks(context).filterNot { it.id == taskId }
        saveTasks(context, userId, remaining)
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}

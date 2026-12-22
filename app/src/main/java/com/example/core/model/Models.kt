package com.example.core.model

enum class TaskType(val wireValue: String, val label: String) {
    PERSONAL("personal", "Personal"),
    WORK("work", "Work");

    companion object {
        fun fromWire(value: String?): TaskType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: PERSONAL
    }
}

enum class TaskStatus(val wireValue: String, val label: String) {
    PENDING("pending", "Pending"),
    SCHEDULED("scheduled", "Scheduled"),
    DONE("done", "Done"),
    MISSED("missed", "Missed");

    companion object {
        fun fromWire(value: String?): TaskStatus =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: PENDING
    }
}

enum class AppThemeMode(val wireValue: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromWire(value: String?): AppThemeMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: SYSTEM
    }
}

data class Task(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val durationMinutes: Int = 30,
    val priority: Int = 2,
    val deadline: Long? = null,
    val preferredTime: String? = null,
    val type: TaskType = TaskType.PERSONAL,
    val status: TaskStatus = TaskStatus.PENDING,
    val scheduledStart: Long? = null,
    val scheduledEnd: Long? = null,
    val originalDate: String = "",
    val carryOverCount: Int = 0,
    val locked: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isCompleted: Boolean get() = status == TaskStatus.DONE
    val isCarriedOver: Boolean get() = carryOverCount > 0 || status == TaskStatus.MISSED
}

data class ScheduleSettings(
    val workStart: String = "09:30",
    val workEnd: String = "19:30",
    val workDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val bufferMinutes: Int = 10,
    val notificationLeadMinutes: Int = 5,
    val autoApplyAssistantActions: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM
)

data class TimeWindow(
    val startMillis: Long,
    val endMillis: Long,
    val kind: WindowKind
) {
    val durationMinutes: Int
        get() = ((endMillis - startMillis) / 60_000L).toInt().coerceAtLeast(0)
}

enum class WindowKind {
    WORK,
    PERSONAL,
    FREE_GAP
}

data class ScheduleResult(
    val updatedTasks: List<Task>,
    val changedTasks: List<Task>,
    val workBlocksByDate: Map<String, TimeWindow>,
    val freeGapsToday: List<TimeWindow>,
    val unscheduledTaskIds: List<String>
)

object WidgetTaskFilter {
    fun incompletePersonalTasks(tasks: List<Task>, nowMillis: Long): List<Task> {
        val personal = tasks.filter { it.type == TaskType.PERSONAL && it.status != TaskStatus.DONE }
        val scheduled = personal
            .filter { it.scheduledStart != null }
            .sortedWith(compareBy<Task>({ it.scheduledStart ?: Long.MAX_VALUE }, { it.priority }, { -it.durationMinutes }))
        val unscheduled = personal
            .filter { it.scheduledStart == null }
            .sortedWith(compareBy<Task>({ it.priority }, { -it.durationMinutes }, { it.title.lowercase() }))
        return scheduled + unscheduled
    }
}

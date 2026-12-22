package com.example.data.cloud

import androidx.annotation.Keep
import com.example.core.model.AppThemeMode
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreTaskDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val durationMinutes: Long = 30L,
    val priority: Long = 2L,
    val deadline: Long? = null,
    val preferredTime: String? = null,
    val type: String = TaskType.PERSONAL.wireValue,
    val status: String = TaskStatus.PENDING.wireValue,
    val scheduledStart: Long? = null,
    val scheduledEnd: Long? = null,
    val originalDate: String = "",
    val carryOverCount: Long = 0L,
    val locked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(fallbackDate: String = IstTime.dateIsoOf(System.currentTimeMillis())): Task = Task(
        id = id,
        userId = userId,
        title = title,
        notes = notes,
        durationMinutes = durationMinutes.toInt().coerceIn(5, 480),
        priority = priority.toInt().coerceIn(1, 3),
        deadline = deadline,
        preferredTime = preferredTime?.takeIf { it.isNotBlank() },
        type = TaskType.fromWire(type),
        status = TaskStatus.fromWire(status),
        scheduledStart = scheduledStart,
        scheduledEnd = scheduledEnd,
        originalDate = originalDate.ifBlank { fallbackDate },
        carryOverCount = carryOverCount.toInt().coerceIn(0, 1000),
        locked = locked,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )
}

fun Task.toCreateMap(userId: String): Map<String, Any> {
    val sanitizedTitle = title.trim().take(200).ifEmpty { "New task" }
    val sanitizedNotes = notes.trim().take(2000)
    val sanitizedDate = if (IstTime.parseDateIso(originalDate) != null) originalDate
        else IstTime.dateIsoOf(System.currentTimeMillis())
    val sanitizedPreferred = preferredTime?.takeIf { IstTime.parseHHmmToMinutes(it) != null }
    return mapOf<String, Any?>(
        "userId" to userId,
        "title" to sanitizedTitle,
        "notes" to sanitizedNotes,
        "durationMinutes" to durationMinutes.coerceIn(5, 480),
        "priority" to priority.coerceIn(1, 3),
        "deadline" to deadline?.takeIf { it >= 0L },
        "preferredTime" to sanitizedPreferred,
        "type" to type.wireValue,
        "status" to status.wireValue,
        "scheduledStart" to scheduledStart?.takeIf { it >= 0L },
        "scheduledEnd" to scheduledEnd?.takeIf { it >= 0L },
        "originalDate" to sanitizedDate,
        "carryOverCount" to carryOverCount.coerceIn(0, 1000),
        "locked" to locked,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

fun Task.toUpdateMap(): Map<String, Any?> {
    val sanitizedTitle = title.trim().take(200).ifEmpty { "New task" }
    val sanitizedNotes = notes.trim().take(2000)
    val sanitizedDate = if (IstTime.parseDateIso(originalDate) != null) originalDate
        else IstTime.dateIsoOf(System.currentTimeMillis())
    val sanitizedPreferred = preferredTime?.takeIf { IstTime.parseHHmmToMinutes(it) != null }
    return mapOf<String, Any?>(
        "title" to sanitizedTitle,
        "notes" to sanitizedNotes,
        "durationMinutes" to durationMinutes.coerceIn(5, 480),
        "priority" to priority.coerceIn(1, 3),
        "deadline" to deadline?.takeIf { it >= 0L },
        "preferredTime" to sanitizedPreferred,
        "type" to type.wireValue,
        "status" to status.wireValue,
        "scheduledStart" to scheduledStart?.takeIf { it >= 0L },
        "scheduledEnd" to scheduledEnd?.takeIf { it >= 0L },
        "originalDate" to sanitizedDate,
        "carryOverCount" to carryOverCount.coerceIn(0, 1000),
        "locked" to locked,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreSettingsDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workStart: String = "09:30",
    val workEnd: String = "19:30",
    val workDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L),
    val bufferMinutes: Long = 10L,
    val notificationLeadMinutes: Long = 5L,
    val autoApplyAssistantActions: Boolean = false,
    val themeMode: String = AppThemeMode.SYSTEM.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ScheduleSettings = ScheduleSettings(
        workStart = if (IstTime.parseHHmmToMinutes(workStart) != null) workStart else "09:30",
        workEnd = if (IstTime.parseHHmmToMinutes(workEnd) != null) workEnd else "19:30",
        workDays = workDays.map { it.toInt() }.filter { it in 1..7 }.toSet().ifEmpty { setOf(1, 2, 3, 4, 5) },
        bufferMinutes = bufferMinutes.toInt().coerceIn(0, 60),
        notificationLeadMinutes = notificationLeadMinutes.toInt().coerceIn(0, 60),
        autoApplyAssistantActions = autoApplyAssistantActions,
        themeMode = AppThemeMode.fromWire(themeMode)
    )
}

fun ScheduleSettings.toCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "workStart" to workStart,
    "workEnd" to workEnd,
    "workDays" to workDays.sorted().map { it.toLong() },
    "bufferMinutes" to bufferMinutes.coerceIn(0, 60),
    "notificationLeadMinutes" to notificationLeadMinutes.coerceIn(0, 60),
    "autoApplyAssistantActions" to autoApplyAssistantActions,
    "themeMode" to themeMode.wireValue,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

fun ScheduleSettings.toUpdateMap(): Map<String, Any> = mapOf(
    "workStart" to workStart,
    "workEnd" to workEnd,
    "workDays" to workDays.sorted().map { it.toLong() },
    "bufferMinutes" to bufferMinutes.coerceIn(0, 60),
    "notificationLeadMinutes" to notificationLeadMinutes.coerceIn(0, 60),
    "autoApplyAssistantActions" to autoApplyAssistantActions,
    "themeMode" to themeMode.wireValue,
    "updatedAt" to FieldValue.serverTimestamp()
)

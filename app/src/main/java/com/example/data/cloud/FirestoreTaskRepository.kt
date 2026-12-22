package com.example.data.cloud

import android.content.Context
import com.example.core.model.ScheduleResult
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.example.core.scheduling.SchedulingEngine
import com.example.notifications.TaskNotificationScheduler
import com.example.widget.OffHoursWidgetProvider
import com.example.widget.WidgetCache
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class FirestoreTaskRepository(
    private val context: Context,
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        context.applicationContext,
        FirestoreClientProvider.get(context)
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing tasks.")

    private fun tasksCollection(uid: String) =
        db.collection("users").document(uid).collection("tasks")

    fun observeTasks(): Flow<List<Task>> = flow {
        val uid = requireUserId()
        val col = tasksCollection(uid)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            FirestoreTaskDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toDomain()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchAllTasksOnce(): Result<List<Task>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val col = tasksCollection(uid)
            path = col.path
            val snapshot = col.get().await()
            val tasks = snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    FirestoreTaskDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
            }
            Result.success(tasks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun addTask(
        task: Task,
        settings: ScheduleSettings,
        allExistingTasks: List<Task>
    ): Result<Task> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val col = tasksCollection(uid)
            val docRef = col.document()
            path = docRef.path
            val sanitized = task.copy(
                id = docRef.id,
                userId = uid,
                title = task.title.trim().take(200).ifEmpty { "New task" },
                notes = task.notes.trim().take(2000),
                durationMinutes = task.durationMinutes.coerceIn(5, 480),
                priority = task.priority.coerceIn(1, 3),
                originalDate = if (IstTime.parseDateIso(task.originalDate) != null) task.originalDate
                else IstTime.dateIsoOf(System.currentTimeMillis())
            )
            docRef.set(sanitized.toCreateMap(uid)).await()
            recalculateAndPersist(allExistingTasks + sanitized, settings)
            Result.success(sanitized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        task: Task,
        settings: ScheduleSettings,
        allExistingTasks: List<Task>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Task ID must not be blank" }
            val docRef = tasksCollection(uid).document(task.id)
            path = docRef.path
            docRef.update(task.toUpdateMap()).await()
            val merged = allExistingTasks.map { if (it.id == task.id) task else it }
            recalculateAndPersist(merged, settings)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskDone(
        task: Task,
        done: Boolean,
        settings: ScheduleSettings,
        allExistingTasks: List<Task>
    ): Result<Unit> {
        val nextStatus = if (done) TaskStatus.DONE else TaskStatus.PENDING
        val updated = task.copy(
            status = nextStatus,
            locked = if (done) task.locked else false
        )
        return updateTask(updated, settings, allExistingTasks)
    }

    suspend fun completeTaskById(taskId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = tasksCollection(uid).document(taskId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to TaskStatus.DONE.wireValue,
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
            ).await()
            WidgetCache.removeTaskOptimistic(context, taskId)
            OffHoursWidgetProvider.notifyDataChanged(context)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(
        taskId: String,
        settings: ScheduleSettings,
        allExistingTasks: List<Task>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = tasksCollection(uid).document(taskId)
            path = docRef.path
            docRef.delete().await()
            val remaining = allExistingTasks.filterNot { it.id == taskId }
            recalculateAndPersist(remaining, settings)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearCompleted(
        allTasks: List<Task>,
        settings: ScheduleSettings
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val col = tasksCollection(uid)
            path = col.path
            val completed = allTasks.filter { it.status == TaskStatus.DONE }
            if (completed.isEmpty()) return Result.success(0)
            val batch = db.batch()
            for (t in completed) {
                batch.delete(col.document(t.id))
            }
            batch.commit().await()
            val remaining = allTasks.filterNot { it.status == TaskStatus.DONE }
            syncSideEffects(uid, remaining, settings)
            Result.success(completed.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recalculateAndPersist(
        tasks: List<Task>,
        settings: ScheduleSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<ScheduleResult> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val col = tasksCollection(uid)
            path = col.path
            val result = SchedulingEngine.buildSchedule(tasks, settings, nowMillis)
            if (result.changedTasks.isNotEmpty()) {
                result.changedTasks.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    for (task in chunk) {
                        if (task.id.isNotBlank()) {
                            batch.update(col.document(task.id), task.toUpdateMap())
                        }
                    }
                    batch.commit().await()
                }
            }
            syncSideEffects(uid, result.updatedTasks, settings)
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun syncSideEffects(userId: String, tasks: List<Task>, settings: ScheduleSettings) {
        WidgetCache.saveTasks(context, userId, tasks)
        OffHoursWidgetProvider.notifyDataChanged(context)
        TaskNotificationScheduler.rescheduleAll(context, tasks, settings)
    }

    fun exportToJson(tasks: List<Task>, settings: ScheduleSettings): String {
        val tasksArr = JSONArray()
        for (t in tasks) {
            tasksArr.put(
                JSONObject().apply {
                    put("title", t.title)
                    put("notes", t.notes)
                    put("durationMinutes", t.durationMinutes)
                    put("priority", t.priority)
                    if (t.deadline != null) put("deadline", t.deadline)
                    if (t.preferredTime != null) put("preferredTime", t.preferredTime)
                    put("type", t.type.wireValue)
                    put("status", t.status.wireValue)
                    if (t.scheduledStart != null) put("scheduledStart", t.scheduledStart)
                    if (t.scheduledEnd != null) put("scheduledEnd", t.scheduledEnd)
                    put("originalDate", t.originalDate)
                    put("carryOverCount", t.carryOverCount)
                    put("locked", t.locked)
                }
            )
        }
        val settingsObj = JSONObject().apply {
            put("workStart", settings.workStart)
            put("workEnd", settings.workEnd)
            put("workDays", JSONArray(settings.workDays.sorted()))
            put("bufferMinutes", settings.bufferMinutes)
            put("notificationLeadMinutes", settings.notificationLeadMinutes)
            put("autoApplyAssistantActions", settings.autoApplyAssistantActions)
            put("themeMode", settings.themeMode.wireValue)
        }
        return JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("settings", settingsObj)
            put("tasks", tasksArr)
        }.toString(2)
    }

    suspend fun importFromJson(
        jsonString: String,
        settings: ScheduleSettings,
        existingTasks: List<Task>
    ): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val col = tasksCollection(uid)
            path = col.path
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("tasks") ?: JSONArray()
            val imported = mutableListOf<Task>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val docRef = col.document()
                val task = Task(
                    id = docRef.id,
                    userId = uid,
                    title = obj.optString("title").trim().take(200).ifEmpty { "Imported task" },
                    notes = obj.optString("notes").trim().take(2000),
                    durationMinutes = obj.optInt("durationMinutes", 30).coerceIn(5, 480),
                    priority = obj.optInt("priority", 2).coerceIn(1, 3),
                    deadline = if (obj.has("deadline")) obj.optLong("deadline") else null,
                    preferredTime = obj.optString("preferredTime").takeIf { it.isNotBlank() && IstTime.parseHHmmToMinutes(it) != null },
                    type = TaskType.fromWire(obj.optString("type", "personal")),
                    status = TaskStatus.fromWire(obj.optString("status", "pending")),
                    scheduledStart = if (obj.has("scheduledStart")) obj.optLong("scheduledStart") else null,
                    scheduledEnd = if (obj.has("scheduledEnd")) obj.optLong("scheduledEnd") else null,
                    originalDate = obj.optString("originalDate").takeIf { IstTime.parseDateIso(it) != null }
                        ?: IstTime.dateIsoOf(System.currentTimeMillis()),
                    carryOverCount = obj.optInt("carryOverCount", 0).coerceIn(0, 1000),
                    locked = obj.optBoolean("locked", false)
                )
                imported.add(task)
            }
            imported.chunked(400).forEach { chunk ->
                val batch = db.batch()
                for (t in chunk) {
                    batch.set(col.document(t.id), t.toCreateMap(uid))
                }
                batch.commit().await()
            }
            recalculateAndPersist(existingTasks + imported, settings)
            Result.success(imported.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

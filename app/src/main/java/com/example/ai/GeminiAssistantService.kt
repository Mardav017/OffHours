package com.example.ai

import android.util.Log
import com.example.core.assistant.AssistantToolCall
import com.example.core.assistant.ProposedAction
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "GeminiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AssistantResponse(
    val reply: String,
    val proposedActions: List<ProposedAction>
)

class GeminiAssistantService {

    private val actionItemSchema = Schema.obj(
        properties = mapOf(
            "tool" to Schema.enumeration(
                values = listOf(
                    "add_task", "update_task", "complete_task", "delete_task",
                    "move_task", "get_schedule", "clear_completed", "sync_schedule"
                ),
                description = "The action tool to propose."
            ),
            "title" to Schema.string(description = "Clean short task title (e.g. 'Buy bread').", nullable = true),
            "taskIdOrTitle" to Schema.string(description = "Existing task ID or title for update/complete/delete/move.", nullable = true),
            "durationMinutes" to Schema.integer(description = "Duration in minutes (5-480). Estimate sensibly if omitted.", nullable = true),
            "priority" to Schema.integer(description = "1=High, 2=Medium, 3=Low", nullable = true),
            "deadlineIso" to Schema.string(description = "Optional YYYY-MM-DD deadline or date in IST.", nullable = true),
            "preferredTime" to Schema.string(description = "Optional HH:mm 24-hour IST start time.", nullable = true),
            "type" to Schema.enumeration(values = listOf("personal", "work"), description = "Task bucket."),
            "notes" to Schema.string(description = "Optional short note.", nullable = true),
            "lockTime" to Schema.boolean(description = "True when user specified a fixed time or range.", nullable = true)
        ),
        optionalProperties = listOf(
            "title", "taskIdOrTitle", "durationMinutes", "priority",
            "deadlineIso", "preferredTime", "type", "notes", "lockTime"
        )
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Friendly concise response explaining what you understood and proposed."),
            "actions" to Schema.array(
                items = actionItemSchema,
                description = "Zero or more proposed tool actions."
            )
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                this.responseSchema = this@GeminiAssistantService.responseSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    """
                    You are the OffHours scheduling assistant for an IST (UTC+05:30) task planner.
                    Rules:
                    - Protect configured work hours strictly for "work" tasks; "personal" tasks go outside work hours (or anytime on non-working days).
                    - Always clean spoken filler words into short crisp titles (e.g. "Today need to buy bread so add to task" -> "Buy bread").
                    - When a user specifies a time range (e.g. "7:30 to 8:30 after work"), infer PM appropriately (19:30), set durationMinutes (60), set lockTime=true, and keep type="personal".
                    - Estimate sensible durations when omitted (quick text/stretch=10, call/email/bill=15, grocery/bread/banana=20, jog/cook/shower=45, gym/visit/clean/study=60, report/deck/research=90).
                    - Keep replies concise, helpful, and natural.
                    - Only propose tools from the allowed enum. When proposing add_task, phrase the reply briefly so the user can confirm.
                    """.trimIndent()
                )
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    suspend fun sendMessage(
        userMessage: String,
        tasks: List<Task>,
        settings: ScheduleSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): AssistantResponse {
        val prompt = buildContextPrompt(userMessage, tasks, settings, nowMillis)
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("Assistant returned an empty response.")
        }
        return parseStructuredResponse(rawJson, nowMillis)
    }

    private fun buildContextPrompt(
        userMessage: String,
        tasks: List<Task>,
        settings: ScheduleSettings,
        nowMillis: Long
    ): String {
        val today = IstTime.dateOf(nowMillis)
        val tasksJson = JSONArray()
        for (t in tasks.take(40)) {
            tasksJson.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("type", t.type.wireValue)
                    put("status", t.status.wireValue)
                    put("durationMinutes", t.durationMinutes)
                    put("priority", t.priority)
                    if (t.scheduledStart != null) {
                        put("scheduledIst", "${IstTime.dateIsoOf(t.scheduledStart)} ${IstTime.formatTime12h(t.scheduledStart)}")
                    }
                    put("locked", t.locked)
                }
            )
        }
        val workDaysLabels = settings.workDays.sorted().joinToString(",") { IstTime.shortDayLabelForIso(it) }
        return """
            Current IST date/time: ${today.toIsoString()} (${IstTime.shortDayName(today)}) ${IstTime.formatTime12h(nowMillis)}
            Work hours (protected): ${settings.workStart} - ${settings.workEnd} IST on [$workDaysLabels], buffer=${settings.bufferMinutes}m
            Existing tasks: $tasksJson

            User message: $userMessage
        """.trimIndent()
    }

    private fun parseStructuredResponse(rawJson: String, nowMillis: Long): AssistantResponse {
        val root = JSONObject(rawJson)
        val reply = root.optString("reply").trim().ifEmpty { "Here's what I prepared for you:" }
        val actionsArr = root.optJSONArray("actions") ?: JSONArray()
        val proposals = mutableListOf<ProposedAction>()
        val todayIso = IstTime.dateIsoOf(nowMillis)

        for (i in 0 until actionsArr.length()) {
            val obj = actionsArr.optJSONObject(i) ?: continue
            val tool = obj.optString("tool").lowercase()
            val id = UUID.randomUUID().toString()
            when (tool) {
                "add_task" -> {
                    val title = obj.optString("title").trim().ifEmpty { "New task" }
                    val dur = obj.optInt("durationMinutes", 30).coerceIn(5, 480)
                    val prio = obj.optInt("priority", 2).coerceIn(1, 3)
                    val type = TaskType.fromWire(obj.optString("type", "personal"))
                    val pref = obj.optString("preferredTime").takeIf { it.isNotBlank() && IstTime.parseHHmmToMinutes(it) != null }
                    val dateIso = obj.optString("deadlineIso").takeIf { it.isNotBlank() && IstTime.parseDateIso(it) != null }
                    val lock = obj.optBoolean("lockTime", pref != null)
                    val notes = obj.optString("notes").trim()
                    val slotText = buildString {
                        append(type.label)
                        append(" · ${IstTime.formatDuration(dur)} · P$prio")
                        if (pref != null) append(" · ${IstTime.formatHHmmTo12h(pref)}")
                        if (lock) append(" · Pinned")
                    }
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.AddTask(
                                title = title,
                                durationMinutes = dur,
                                priority = prio,
                                deadlineIso = dateIso,
                                preferredTime = pref,
                                type = type,
                                notes = notes,
                                lockTime = lock
                            ),
                            title = title,
                            subtitle = slotText,
                            confirmLabel = "Add"
                        )
                    )
                }
                "update_task" -> {
                    val target = obj.optString("taskIdOrTitle").ifEmpty { obj.optString("title") }.trim()
                    if (target.isBlank()) continue
                    val title = obj.optString("title").takeIf { it.isNotBlank() }
                    val dur = if (obj.has("durationMinutes") && !obj.isNull("durationMinutes")) obj.optInt("durationMinutes").coerceIn(5, 480) else null
                    val prio = if (obj.has("priority") && !obj.isNull("priority")) obj.optInt("priority").coerceIn(1, 3) else null
                    val pref = obj.optString("preferredTime").takeIf { it.isNotBlank() && IstTime.parseHHmmToMinutes(it) != null }
                    val type = if (obj.has("type") && !obj.isNull("type")) TaskType.fromWire(obj.optString("type")) else null
                    val notes = obj.optString("notes").takeIf { it.isNotBlank() }
                    val lock = if (obj.has("lockTime") && !obj.isNull("lockTime")) obj.optBoolean("lockTime") else null
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.UpdateTask(target, title, dur, prio, pref, type, notes, lock),
                            title = "Update \"$target\"",
                            subtitle = listOfNotNull(
                                title?.let { "→ $it" },
                                dur?.let { IstTime.formatDuration(it) },
                                pref?.let { IstTime.formatHHmmTo12h(it) }
                            ).joinToString(" · ").ifBlank { "Modify task details" },
                            confirmLabel = "Update"
                        )
                    )
                }
                "complete_task" -> {
                    val target = obj.optString("taskIdOrTitle").ifEmpty { obj.optString("title") }.trim()
                    if (target.isBlank()) continue
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.CompleteTask(target),
                            title = "Complete \"$target\"",
                            subtitle = "Mark as done and refresh schedule",
                            confirmLabel = "Complete"
                        )
                    )
                }
                "delete_task" -> {
                    val target = obj.optString("taskIdOrTitle").ifEmpty { obj.optString("title") }.trim()
                    if (target.isBlank()) continue
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.DeleteTask(target),
                            title = "Delete \"$target\"",
                            subtitle = "Remove permanently from your list",
                            confirmLabel = "Delete"
                        )
                    )
                }
                "move_task" -> {
                    val target = obj.optString("taskIdOrTitle").ifEmpty { obj.optString("title") }.trim()
                    if (target.isBlank()) continue
                    val dateIso = obj.optString("deadlineIso").takeIf { it.isNotBlank() && IstTime.parseDateIso(it) != null }
                    val pref = obj.optString("preferredTime").takeIf { it.isNotBlank() && IstTime.parseHHmmToMinutes(it) != null }
                    val lock = obj.optBoolean("lockTime", true)
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.MoveTask(target, dateIso, pref, lock),
                            title = "Move \"$target\"",
                            subtitle = listOfNotNull(dateIso, pref?.let { IstTime.formatHHmmTo12h(it) })
                                .joinToString(" · ").ifBlank { "Reschedule task" },
                            confirmLabel = "Move"
                        )
                    )
                }
                "get_schedule" -> {
                    val dateIso = obj.optString("deadlineIso").takeIf { IstTime.parseDateIso(it) != null } ?: todayIso
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.GetSchedule(dateIso),
                            title = "Show schedule ($dateIso)",
                            subtitle = "Summarize planned tasks in IST",
                            confirmLabel = "View"
                        )
                    )
                }
                "clear_completed" -> {
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.ClearCompleted,
                            title = "Clear completed tasks",
                            subtitle = "Remove all finished tasks",
                            confirmLabel = "Clear"
                        )
                    )
                }
                "sync_schedule" -> {
                    proposals.add(
                        ProposedAction(
                            id = id,
                            call = AssistantToolCall.SyncSchedule,
                            title = "Sync & recalculate",
                            subtitle = "Rebuild schedule around work hours",
                            confirmLabel = "Sync"
                        )
                    )
                }
            }
        }
        return AssistantResponse(reply = reply, proposedActions = proposals)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}

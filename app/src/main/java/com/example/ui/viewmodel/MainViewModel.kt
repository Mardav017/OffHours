package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAssistantService
import com.example.core.assistant.ActionCardStatus
import com.example.core.assistant.AssistantToolCall
import com.example.core.assistant.ChatMessage
import com.example.core.assistant.ProposedAction
import com.example.core.assistant.ToolExecutionOutcome
import com.example.core.model.AppThemeMode
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.example.data.cloud.FirestoreSettingsRepository
import com.example.data.cloud.FirestoreTaskRepository
import com.example.data.cloud.friendlyFirestoreMessage
import com.example.notifications.TaskNotificationScheduler
import com.example.widget.WidgetCache
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "MainViewModel"

sealed interface MainTab {
    data object Today : MainTab
    data object Tasks : MainTab
    data object Assistant : MainTab
    data object Settings : MainTab
}

data class MainUiState(
    val userId: String = "",
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val tasks: List<Task> = emptyList(),
    val settings: ScheduleSettings = ScheduleSettings(),
    val selectedDate: IstTime.IstDate = IstTime.dateOf(System.currentTimeMillis()),
    val nowMillis: Long = System.currentTimeMillis(),
    val activeTab: MainTab = MainTab.Today,
    val errorBanner: String? = null,
    val statusSnackbar: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isAssistantThinking: Boolean = false,
    val editingTask: Task? = null,
    val showEditorSheet: Boolean = false
)

class MainViewModel(
    private val appContext: Context,
    private val userId: String,
    private val taskRepository: FirestoreTaskRepository,
    private val settingsRepository: FirestoreSettingsRepository,
    private val assistantService: GeminiAssistantService = GeminiAssistantService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(
            userId = userId,
            messages = listOf(
                ChatMessage(
                    id = "welcome",
                    isUser = false,
                    text = "I'm your OffHours planner. Tell me what you need to do, move, or clear—I'll protect your IST work hours and let you confirm changes first."
                )
            )
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var didInitialRecalc = false

    init {
        observeUserData()
    }

    private fun observeUserData() {
        viewModelScope.launch {
            settingsRepository.observeSettings()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.e(TAG, "Settings stream error", fsError ?: error)
                    _uiState.update {
                        it.copy(
                            errorBanner = friendlyFirestoreMessage(
                                fsError ?: error,
                                "Could not sync settings."
                            )
                        )
                    }
                }
                .collect { settings ->
                    _uiState.update { it.copy(settings = settings) }
                    val tasks = _uiState.value.tasks
                    if (tasks.isNotEmpty()) {
                        taskRepository.syncSideEffects(userId, tasks, settings)
                    }
                }
        }

        viewModelScope.launch {
            taskRepository.observeTasks()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.e(TAG, "Tasks stream error", fsError ?: error)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorBanner = friendlyFirestoreMessage(
                                fsError ?: error,
                                "Could not load tasks from cloud."
                            )
                        )
                    }
                }
                .collect { tasks ->
                    val now = System.currentTimeMillis()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            tasks = tasks,
                            nowMillis = now
                        )
                    }
                    taskRepository.syncSideEffects(userId, tasks, _uiState.value.settings)
                    if (!didInitialRecalc && tasks.isNotEmpty()) {
                        didInitialRecalc = true
                        recalculateSchedule(silent = true)
                    }
                }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectDate(date: IstTime.IstDate) {
        _uiState.update { it.copy(selectedDate = date, nowMillis = System.currentTimeMillis()) }
    }

    fun refreshClock() {
        _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(errorBanner = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(statusSnackbar = null) }
    }

    fun openNewTaskEditor(defaultDate: IstTime.IstDate? = null, defaultType: TaskType = TaskType.PERSONAL) {
        val dateIso = (defaultDate ?: _uiState.value.selectedDate).toIsoString()
        _uiState.update {
            it.copy(
                editingTask = Task(
                    userId = userId,
                    type = defaultType,
                    durationMinutes = 30,
                    priority = 2,
                    originalDate = dateIso,
                    status = TaskStatus.PENDING
                ),
                showEditorSheet = true
            )
        }
    }

    fun openTaskEditor(task: Task) {
        _uiState.update { it.copy(editingTask = task, showEditorSheet = true) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(showEditorSheet = false, editingTask = null) }
    }

    fun saveTask(task: Task) {
        val state = _uiState.value
        _uiState.update { it.copy(showEditorSheet = false, editingTask = null, isSyncing = true) }
        viewModelScope.launch {
            val result = if (task.id.isBlank()) {
                taskRepository.addTask(task, state.settings, state.tasks)
                    .map { "Added \"${task.title}\"" }
            } else {
                taskRepository.updateTask(task, state.settings, state.tasks)
                    .map { "Updated \"${task.title}\"" }
            }
            _uiState.update { current ->
                result.fold(
                    onSuccess = { msg -> current.copy(isSyncing = false, statusSnackbar = msg) },
                    onFailure = { err ->
                        current.copy(
                            isSyncing = false,
                            errorBanner = friendlyFirestoreMessage(err, "Failed to save task.")
                        )
                    }
                )
            }
        }
    }

    fun toggleTaskDone(task: Task) {
        val state = _uiState.value
        val nextDone = task.status != TaskStatus.DONE
        viewModelScope.launch {
            val res = taskRepository.toggleTaskDone(task, nextDone, state.settings, state.tasks)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusSnackbar = if (nextDone) "Completed \"${task.title}\""
                            else "Reopened \"${task.title}\""
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorBanner = friendlyFirestoreMessage(err, "Failed to update task."))
                    }
                }
            )
        }
    }

    fun deleteTask(task: Task) {
        val state = _uiState.value
        viewModelScope.launch {
            val res = taskRepository.deleteTask(task.id, state.settings, state.tasks)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusSnackbar = "Deleted \"${task.title}\"") }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorBanner = friendlyFirestoreMessage(err, "Failed to delete task."))
                    }
                }
            )
        }
    }

    fun recalculateSchedule(silent: Boolean = false) {
        val state = _uiState.value
        if (!silent) _uiState.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            val res = taskRepository.recalculateAndPersist(state.tasks, state.settings, System.currentTimeMillis())
            _uiState.update { current ->
                res.fold(
                    onSuccess = { result ->
                        val msg = if (silent) null else {
                            if (result.changedTasks.isEmpty()) "Schedule is up to date"
                            else "Refreshed ${result.changedTasks.size} task(s)"
                        }
                        current.copy(
                            isSyncing = false,
                            nowMillis = System.currentTimeMillis(),
                            statusSnackbar = msg
                        )
                    },
                    onFailure = { err ->
                        current.copy(
                            isSyncing = false,
                            errorBanner = if (silent) null else friendlyFirestoreMessage(err, "Could not recalculate schedule.")
                        )
                    }
                )
            }
        }
    }

    fun updateSettings(newSettings: ScheduleSettings, recalculateAfter: Boolean = true) {
        _uiState.update { it.copy(settings = newSettings, isSyncing = true) }
        viewModelScope.launch {
            val res = settingsRepository.saveSettings(newSettings)
            res.fold(
                onSuccess = {
                    if (recalculateAfter) {
                        taskRepository.recalculateAndPersist(_uiState.value.tasks, newSettings)
                    } else {
                        taskRepository.syncSideEffects(userId, _uiState.value.tasks, newSettings)
                    }
                    _uiState.update { it.copy(isSyncing = false, statusSnackbar = "Settings saved") }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            errorBanner = friendlyFirestoreMessage(err, "Failed to save settings.")
                        )
                    }
                }
            )
        }
    }

    fun clearCompleted() {
        val state = _uiState.value
        viewModelScope.launch {
            val res = taskRepository.clearCompleted(state.tasks, state.settings)
            res.fold(
                onSuccess = { count ->
                    _uiState.update {
                        it.copy(
                            statusSnackbar = if (count == 0) "No completed tasks to clear"
                            else "Cleared $count completed task(s)"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorBanner = friendlyFirestoreMessage(err, "Could not clear completed tasks."))
                    }
                }
            )
        }
    }

    fun exportBackupJson(): String = taskRepository.exportToJson(_uiState.value.tasks, _uiState.value.settings)

    fun importBackupJson(json: String) {
        val state = _uiState.value
        _uiState.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            val res = taskRepository.importFromJson(json, state.settings, state.tasks)
            res.fold(
                onSuccess = { count ->
                    _uiState.update { it.copy(isSyncing = false, statusSnackbar = "Imported $count task(s)") }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isSyncing = false, errorBanner = err.localizedMessage ?: "Invalid backup JSON.")
                    }
                }
            )
        }
    }

    fun launchAssistantPrompt(prompt: String) {
        _uiState.update { it.copy(activeTab = MainTab.Assistant) }
        sendAssistantMessage(prompt)
    }

    fun sendAssistantMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _uiState.value.isAssistantThinking) return

        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = text)
        _uiState.update {
            it.copy(messages = it.messages + userMsg, isAssistantThinking = true)
        }

        viewModelScope.launch {
            try {
                val state = _uiState.value
                val response = assistantService.sendMessage(
                    userMessage = text,
                    tasks = state.tasks,
                    settings = state.settings,
                    nowMillis = System.currentTimeMillis()
                )
                val botMsgId = UUID.randomUUID().toString()
                val botMsg = ChatMessage(
                    id = botMsgId,
                    isUser = false,
                    text = response.reply,
                    proposedActions = response.proposedActions
                )
                _uiState.update {
                    it.copy(messages = it.messages + botMsg, isAssistantThinking = false)
                }

                if (state.settings.autoApplyAssistantActions && response.proposedActions.isNotEmpty()) {
                    for (action in response.proposedActions) {
                        applyProposedAction(botMsgId, action.id)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini timed out", e)
                appendAssistantError("The assistant timed out while thinking. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini assistant error", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Assistant request failed. Please check your connection and try again."
                appendAssistantError(msg)
            }
        }
    }

    private fun appendAssistantError(message: String) {
        _uiState.update {
            it.copy(
                isAssistantThinking = false,
                messages = it.messages + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = message,
                    isError = true
                )
            )
        }
    }

    fun applyProposedAction(messageId: String, actionId: String) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val action = msg.proposedActions.firstOrNull { it.id == actionId } ?: return
        if (action.status == ActionCardStatus.APPLIED) return

        viewModelScope.launch {
            val outcome = executeToolCall(action.call)
            updateActionStatus(
                messageId = messageId,
                actionId = actionId,
                status = if (outcome.success) ActionCardStatus.APPLIED else ActionCardStatus.FAILED,
                resultMessage = outcome.message
            )
            if (outcome.success) {
                _uiState.update { it.copy(statusSnackbar = outcome.message) }
            }
        }
    }

    fun dismissProposedAction(messageId: String, actionId: String) {
        updateActionStatus(messageId, actionId, ActionCardStatus.DISMISSED, "Dismissed")
    }

    private fun updateActionStatus(
        messageId: String,
        actionId: String,
        status: ActionCardStatus,
        resultMessage: String
    ) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { m ->
                    if (m.id != messageId) m else m.copy(
                        proposedActions = m.proposedActions.map { a ->
                            if (a.id != actionId) a else a.copy(status = status, resultMessage = resultMessage)
                        }
                    )
                }
            )
        }
    }

    private suspend fun executeToolCall(call: AssistantToolCall): ToolExecutionOutcome {
        val state = _uiState.value
        val todayIso = IstTime.dateIsoOf(System.currentTimeMillis())
        return when (call) {
            is AssistantToolCall.AddTask -> {
                val dateIso = call.deadlineIso?.takeIf { IstTime.parseDateIso(it) != null } ?: todayIso
                val date = IstTime.parseDateIso(dateIso) ?: IstTime.dateOf(System.currentTimeMillis())
                val prefMin = IstTime.parseHHmmToMinutes(call.preferredTime)
                val lockedStart = if (call.lockTime && prefMin != null) IstTime.atMillis(date, prefMin) else null
                val lockedEnd = lockedStart?.let { it + call.durationMinutes.coerceIn(5, 480) * IstTime.MINUTE_MS }
                val task = Task(
                    userId = userId,
                    title = call.title,
                    notes = call.notes,
                    durationMinutes = call.durationMinutes.coerceIn(5, 480),
                    priority = call.priority.coerceIn(1, 3),
                    preferredTime = call.preferredTime,
                    type = call.type,
                    status = if (lockedStart != null) TaskStatus.SCHEDULED else TaskStatus.PENDING,
                    scheduledStart = lockedStart,
                    scheduledEnd = lockedEnd,
                    originalDate = dateIso,
                    locked = call.lockTime && lockedStart != null
                )
                taskRepository.addTask(task, state.settings, state.tasks).fold(
                    onSuccess = { ToolExecutionOutcome(true, "Added \"${it.title}\"") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not add task.")) }
                )
            }
            is AssistantToolCall.UpdateTask -> {
                val match = findMatchingTask(call.taskIdOrTitle, state.tasks)
                    ?: return ToolExecutionOutcome(false, "Couldn't find task \"${call.taskIdOrTitle}\".")
                val updated = match.copy(
                    title = call.title ?: match.title,
                    durationMinutes = call.durationMinutes ?: match.durationMinutes,
                    priority = call.priority ?: match.priority,
                    preferredTime = call.preferredTime ?: match.preferredTime,
                    type = call.type ?: match.type,
                    notes = call.notes ?: match.notes,
                    locked = call.lockTime ?: match.locked
                )
                taskRepository.updateTask(updated, state.settings, state.tasks).fold(
                    onSuccess = { ToolExecutionOutcome(true, "Updated \"${updated.title}\"") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not update task.")) }
                )
            }
            is AssistantToolCall.CompleteTask -> {
                val match = findMatchingTask(call.taskIdOrTitle, state.tasks)
                    ?: return ToolExecutionOutcome(false, "Couldn't find task \"${call.taskIdOrTitle}\".")
                taskRepository.toggleTaskDone(match, true, state.settings, state.tasks).fold(
                    onSuccess = { ToolExecutionOutcome(true, "Completed \"${match.title}\"") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not complete task.")) }
                )
            }
            is AssistantToolCall.DeleteTask -> {
                val match = findMatchingTask(call.taskIdOrTitle, state.tasks)
                    ?: return ToolExecutionOutcome(false, "Couldn't find task \"${call.taskIdOrTitle}\".")
                taskRepository.deleteTask(match.id, state.settings, state.tasks).fold(
                    onSuccess = { ToolExecutionOutcome(true, "Deleted \"${match.title}\"") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not delete task.")) }
                )
            }
            is AssistantToolCall.MoveTask -> {
                val match = findMatchingTask(call.taskIdOrTitle, state.tasks)
                    ?: return ToolExecutionOutcome(false, "Couldn't find task \"${call.taskIdOrTitle}\".")
                val dateIso = call.dateIso?.takeIf { IstTime.parseDateIso(it) != null } ?: match.originalDate
                val date = IstTime.parseDateIso(dateIso) ?: IstTime.dateOf(System.currentTimeMillis())
                val prefMin = IstTime.parseHHmmToMinutes(call.preferredTime ?: match.preferredTime)
                val start = if (call.lockTime && prefMin != null) IstTime.atMillis(date, prefMin) else null
                val end = start?.let { it + match.durationMinutes * IstTime.MINUTE_MS }
                val moved = match.copy(
                    originalDate = dateIso,
                    preferredTime = call.preferredTime ?: match.preferredTime,
                    scheduledStart = start,
                    scheduledEnd = end,
                    locked = call.lockTime && start != null,
                    status = if (start != null) TaskStatus.SCHEDULED else TaskStatus.PENDING
                )
                taskRepository.updateTask(moved, state.settings, state.tasks).fold(
                    onSuccess = { ToolExecutionOutcome(true, "Moved \"${match.title}\"") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not move task.")) }
                )
            }
            is AssistantToolCall.GetSchedule -> {
                val targetDate = IstTime.parseDateIso(call.dateIso) ?: IstTime.dateOf(System.currentTimeMillis())
                val dayTasks = state.tasks.filter {
                    val s = it.scheduledStart
                    (s != null && IstTime.dateOf(s) == targetDate) || (s == null && it.originalDate == targetDate.toIsoString())
                }.sortedBy { it.scheduledStart ?: Long.MAX_VALUE }
                val summary = if (dayTasks.isEmpty()) {
                    "No tasks scheduled for ${IstTime.formatCompactDate(targetDate)}."
                } else {
                    dayTasks.joinToString("\n") { t ->
                        val slot = t.scheduledStart?.let { IstTime.formatTime12h(it) } ?: "Pending"
                        "• $slot — ${t.title} (${IstTime.formatDuration(t.durationMinutes)})"
                    }
                }
                ToolExecutionOutcome(true, summary)
            }
            AssistantToolCall.ClearCompleted -> {
                taskRepository.clearCompleted(state.tasks, state.settings).fold(
                    onSuccess = { count -> ToolExecutionOutcome(true, "Cleared $count completed task(s)") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not clear tasks.")) }
                )
            }
            AssistantToolCall.SyncSchedule -> {
                taskRepository.recalculateAndPersist(state.tasks, state.settings).fold(
                    onSuccess = { ToolExecutionOutcome(true, "Schedule refreshed (${it.changedTasks.size} updated)") },
                    onFailure = { ToolExecutionOutcome(false, friendlyFirestoreMessage(it, "Could not refresh schedule.")) }
                )
            }
        }
    }

    private fun findMatchingTask(idOrTitle: String, tasks: List<Task>): Task? {
        val needle = idOrTitle.trim().lowercase()
        return tasks.firstOrNull { it.id == idOrTitle }
            ?: tasks.firstOrNull { it.title.equals(idOrTitle, ignoreCase = true) }
            ?: tasks.firstOrNull { it.title.lowercase().contains(needle) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        updateSettings(_uiState.value.settings.copy(themeMode = mode), recalculateAfter = false)
    }

    fun cleanupBeforeSignOut() {
        TaskNotificationScheduler.cancelAllOnSignOut(appContext)
        WidgetCache.clear(appContext)
    }
}

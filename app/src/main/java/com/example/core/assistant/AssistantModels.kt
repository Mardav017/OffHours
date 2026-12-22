package com.example.core.assistant

import com.example.core.model.TaskType

sealed interface AssistantToolCall {
    data class AddTask(
        val title: String,
        val durationMinutes: Int,
        val priority: Int = 2,
        val deadlineIso: String? = null,
        val preferredTime: String? = null,
        val type: TaskType = TaskType.PERSONAL,
        val notes: String = "",
        val lockTime: Boolean = false
    ) : AssistantToolCall

    data class UpdateTask(
        val taskIdOrTitle: String,
        val title: String? = null,
        val durationMinutes: Int? = null,
        val priority: Int? = null,
        val preferredTime: String? = null,
        val type: TaskType? = null,
        val notes: String? = null,
        val lockTime: Boolean? = null
    ) : AssistantToolCall

    data class CompleteTask(val taskIdOrTitle: String) : AssistantToolCall
    data class DeleteTask(val taskIdOrTitle: String) : AssistantToolCall
    data class MoveTask(
        val taskIdOrTitle: String,
        val dateIso: String? = null,
        val preferredTime: String? = null,
        val lockTime: Boolean = true
    ) : AssistantToolCall

    data class GetSchedule(val dateIso: String) : AssistantToolCall
    data object ClearCompleted : AssistantToolCall
    data object SyncSchedule : AssistantToolCall
}

enum class ActionCardStatus {
    PENDING,
    APPLIED,
    DISMISSED,
    FAILED
}

data class ProposedAction(
    val id: String,
    val call: AssistantToolCall,
    val title: String,
    val subtitle: String,
    val confirmLabel: String,
    val status: ActionCardStatus = ActionCardStatus.PENDING,
    val resultMessage: String? = null
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val proposedActions: List<ProposedAction> = emptyList(),
    val isError: Boolean = false
)

data class ToolExecutionOutcome(
    val success: Boolean,
    val message: String
)

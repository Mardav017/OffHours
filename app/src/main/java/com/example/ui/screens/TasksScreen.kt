package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.example.ui.components.PriorityDot
import com.example.ui.components.RoundTaskCheckbox
import com.example.ui.components.StatusPill
import com.example.ui.components.WaveSurfaceCard
import com.example.ui.theme.OffHoursTheme
import com.example.ui.viewmodel.MainUiState

private enum class StatusFilter(val label: String) {
    ALL("All"),
    SCHEDULED("Scheduled"),
    PENDING("Pending"),
    DONE("Done"),
    CARRIED("Carried / Missed")
}

private enum class TypeFilter(val label: String) {
    ALL("All"),
    PERSONAL("Personal"),
    WORK("Work")
}

private enum class SortMode(val label: String) {
    DEADLINE("Deadline"),
    PRIORITY("Priority")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    state: MainUiState,
    onTaskClick: (Task) -> Unit,
    onToggleTaskDone: (Task) -> Unit,
    onDeleteTask: (Task) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = OffHoursTheme.colors
    val haptics = LocalHapticFeedback.current

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var sortMode by remember { mutableStateOf(SortMode.DEADLINE) }

    val filtered = remember(state.tasks, query, statusFilter, typeFilter, sortMode) {
        val needle = query.trim().lowercase()
        state.tasks.filter { task ->
            val matchesQuery = needle.isEmpty() ||
                task.title.lowercase().contains(needle) ||
                task.notes.lowercase().contains(needle)
            val matchesStatus = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.SCHEDULED -> task.status == TaskStatus.SCHEDULED
                StatusFilter.PENDING -> task.status == TaskStatus.PENDING
                StatusFilter.DONE -> task.status == TaskStatus.DONE
                StatusFilter.CARRIED -> task.isCarriedOver
            }
            val matchesType = when (typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.PERSONAL -> task.type == TaskType.PERSONAL
                TypeFilter.WORK -> task.type == TaskType.WORK
            }
            matchesQuery && matchesStatus && matchesType
        }.sortedWith(
            if (sortMode == SortMode.DEADLINE) {
                compareBy<Task>(
                    { it.status == TaskStatus.DONE },
                    { it.deadline ?: it.scheduledStart ?: Long.MAX_VALUE },
                    { it.priority }
                )
            } else {
                compareBy<Task>(
                    { it.status == TaskStatus.DONE },
                    { it.priority },
                    { it.deadline ?: it.scheduledStart ?: Long.MAX_VALUE }
                )
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Editorial dark wave header band (inspired by Ref 1 top header)
        WaveSurfaceCard(
            darkStyle = true,
            cornerRadius = 0.dp,
            waveAlpha = 0.45f,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 18.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${state.tasks.size} total tasks",
                            style = MaterialTheme.typography.labelMedium,
                            color = extras.heroMuted
                        )
                        Text(
                            text = "All Tasks",
                            style = MaterialTheme.typography.headlineMedium,
                            color = extras.onHeroSurface
                        )
                    }

                    // Sort toggle chip
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                sortMode = if (sortMode == SortMode.DEADLINE) SortMode.PRIORITY else SortMode.DEADLINE
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("sort_toggle_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = "Toggle sort order",
                            tint = extras.onHeroSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sort: ${sortMode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.onHeroSurface
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search tasks or notes…", color = extras.heroMuted) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = extras.heroMuted)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tasks_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }
        }

        // Filter chip rows
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusFilter.entries.forEach { f ->
                    FilterPill(
                        label = f.label,
                        selected = statusFilter == f,
                        onClick = { statusFilter = f },
                        testTag = "status_filter_${f.name.lowercase()}"
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypeFilter.entries.forEach { f ->
                    FilterPill(
                        label = f.label,
                        selected = typeFilter == f,
                        onClick = { typeFilter = f },
                        testTag = "type_filter_${f.name.lowercase()}"
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Checklist,
                    contentDescription = null,
                    tint = extras.inkTertiary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No matching tasks",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Try adjusting filters or tap + to add a new task.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tasks_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = filtered, key = { it.id }) { task ->
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            when (value) {
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleTaskDone(task)
                                    false
                                }
                                SwipeToDismissBoxValue.EndToStart -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDeleteTask(task)
                                    true
                                }
                                SwipeToDismissBoxValue.Settled -> false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            val direction = dismissState.dismissDirection
                            val bgColor = when (direction) {
                                SwipeToDismissBoxValue.StartToEnd -> extras.doneGreen
                                SwipeToDismissBoxValue.EndToStart -> extras.priorityHigh
                                else -> Color.Transparent
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(bgColor)
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> Arrangement.Start
                                    else -> Arrangement.End
                                }
                            ) {
                                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                    Icon(Icons.Filled.Check, contentDescription = "Complete", tint = Color.White)
                                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = Color.White)
                                }
                            }
                        }
                    ) {
                        TaskListCard(
                            task = task,
                            nowMillis = state.nowMillis,
                            onClick = { onTaskClick(task) },
                            onToggleDone = { onToggleTaskDone(task) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val ink = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val border = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = ink,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TaskListCard(
    task: Task,
    nowMillis: Long,
    onClick: () -> Unit,
    onToggleDone: () -> Unit
) {
    val extras = OffHoursTheme.colors
    val slotLabel = task.scheduledStart?.let {
        "${IstTime.relativeDayLabelForMillis(it, nowMillis)} · ${IstTime.formatTime12h(it)}"
    } ?: task.originalDate.takeIf { it.isNotBlank() }?.let { "Pending · $it" } ?: "Pending"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, extras.hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("task_item_card_${task.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                PriorityDot(priority = task.priority)
                Text(
                    text = slotLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (task.locked) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Pinned",
                        tint = extras.inkTertiary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (task.isCompleted) extras.inkTertiary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = IstTime.formatDuration(task.durationMinutes),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusPill(
                    text = task.type.label,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (task.carryOverCount > 0 && !task.isCompleted) {
                    StatusPill(
                        text = "Carried (${task.carryOverCount})",
                        containerColor = extras.warningAmber.copy(alpha = 0.14f),
                        contentColor = extras.warningAmber
                    )
                }
            }
        }
        RoundTaskCheckbox(
            checked = task.isCompleted,
            onToggle = onToggleDone,
            contentDescription = if (task.isCompleted) "Reopen ${task.title}" else "Complete ${task.title}"
        )
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.model.TimeWindow
import com.example.core.model.WindowKind
import com.example.core.scheduling.IstTime
import com.example.core.scheduling.SchedulingEngine
import com.example.ui.components.PriorityDot
import com.example.ui.components.RoundTaskCheckbox
import com.example.ui.components.StatusPill
import com.example.ui.components.WaveSurfaceCard
import com.example.ui.components.WeekDateStrip
import com.example.ui.theme.OffHoursTheme
import com.example.ui.viewmodel.MainUiState

private sealed interface TimelineItem {
    val sortTime: Long

    data class NowMarker(override val sortTime: Long, val label: String) : TimelineItem
    data class WorkBlock(override val sortTime: Long, val window: TimeWindow) : TimelineItem
    data class FreeGap(override val sortTime: Long, val window: TimeWindow) : TimelineItem
    data class TaskEntry(override val sortTime: Long, val task: Task, val isFocal: Boolean) : TimelineItem
}

@Composable
fun TodayScreen(
    state: MainUiState,
    userInitial: String,
    onSelectDate: (IstTime.IstDate) -> Unit,
    onRecalculate: () -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleTaskDone: (Task) -> Unit,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = OffHoursTheme.colors
    val todayDate = remember(state.nowMillis) { IstTime.dateOf(state.nowMillis) }
    val selectedDate = state.selectedDate
    val isViewingToday = selectedDate == todayDate

    val dayTasks = remember(state.tasks, selectedDate) {
        state.tasks.filter { task ->
            val start = task.scheduledStart
            if (start != null) {
                IstTime.dateOf(start) == selectedDate
            } else {
                task.originalDate == selectedDate.toIsoString()
            }
        }
    }

    val tasksLeftCount = remember(dayTasks) { dayTasks.count { it.status != TaskStatus.DONE } }
    val completedCount = remember(dayTasks) { dayTasks.count { it.status == TaskStatus.DONE } }

    val freeGaps = remember(state.tasks, selectedDate, state.settings, state.nowMillis) {
        SchedulingEngine.computeFreeGapsForDate(
            date = selectedDate,
            tasks = state.tasks,
            settings = state.settings,
            nowMillis = state.nowMillis,
            minGapMinutes = 30
        )
    }
    val totalFreeMinutes = remember(freeGaps) { freeGaps.sumOf { it.durationMinutes } }

    val nextFocalTaskId = remember(dayTasks, state.nowMillis) {
        dayTasks
            .filter { it.status != TaskStatus.DONE && it.scheduledStart != null }
            .sortedBy { it.scheduledStart }
            .firstOrNull { (it.scheduledEnd ?: Long.MAX_VALUE) >= state.nowMillis }
            ?.id
    }

    val timelineItems = remember(dayTasks, freeGaps, selectedDate, state.settings, state.nowMillis, nextFocalTaskId) {
        val items = mutableListOf<TimelineItem>()
        if (IstTime.isWorkDay(selectedDate, state.settings.workDays)) {
            IstTime.workWindowMillis(selectedDate, state.settings.workStart, state.settings.workEnd)?.let { (ws, we) ->
                items.add(TimelineItem.WorkBlock(ws, TimeWindow(ws, we, WindowKind.WORK)))
            }
        }
        dayTasks.forEach { t ->
            val sortKey = t.scheduledStart ?: IstTime.atMillis(selectedDate, 23, 59)
            items.add(TimelineItem.TaskEntry(sortKey, t, isFocal = t.id == nextFocalTaskId))
        }
        freeGaps.forEach { gap ->
            items.add(TimelineItem.FreeGap(gap.startMillis, gap))
        }
        if (isViewingToday) {
            items.add(TimelineItem.NowMarker(state.nowMillis, IstTime.formatTime12h(state.nowMillis)))
        }
        items.sortedWith(compareBy<TimelineItem> { it.sortTime }.thenBy {
            when (it) {
                is TimelineItem.NowMarker -> 0
                is TimelineItem.WorkBlock -> 1
                is TimelineItem.TaskEntry -> 2
                is TimelineItem.FreeGap -> 3
            }
        })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Editorial upper header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${IstTime.formatHeaderDate(selectedDate)} · IST",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = IstTime.relativeDayLabel(selectedDate, todayDate),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onRecalculate,
                        enabled = !state.isSyncing,
                        modifier = Modifier.testTag("recalculate_schedule_button")
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Recalculate schedule",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onAvatarClick)
                            .testTag("today_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = userInitial.uppercase().take(1),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            // 7-day capsule strip (inspired by both UI references)
            WeekDateStrip(
                selectedDate = selectedDate,
                todayDate = todayDate,
                onDateSelected = onSelectDate
            )

            // Dark editorial wave summary card
            WaveSurfaceCard(
                darkStyle = true,
                cornerRadius = 24.dp,
                waveAlpha = 0.5f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_summary_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SummaryMetric(
                        label = "Left today",
                        value = tasksLeftCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    VerticalHairline()
                    SummaryMetric(
                        label = "Completed",
                        value = completedCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    VerticalHairline()
                    SummaryMetric(
                        label = "Free time",
                        value = IstTime.formatDuration(totalFreeMinutes),
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }
        }

        // Sweeping rounded timeline surface
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            color = extras.sheetSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp
        ) {
            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (timelineItems.isEmpty() || (dayTasks.isEmpty() && !IstTime.isWorkDay(selectedDate, state.settings.workDays))) {
                EmptyTimelineState(selectedDate = selectedDate, todayDate = todayDate)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("today_timeline_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (dayTasks.isEmpty()) {
                        item(key = "no_tasks_banner") {
                            Text(
                                text = "No personal or work tasks planned yet — tap + or ask Assistant to schedule one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 26.dp, bottom = 10.dp)
                            )
                        }
                    }

                    items(
                        items = timelineItems,
                        key = { item ->
                            when (item) {
                                is TimelineItem.NowMarker -> "now"
                                is TimelineItem.WorkBlock -> "work_${item.window.startMillis}"
                                is TimelineItem.FreeGap -> "gap_${item.window.startMillis}"
                                is TimelineItem.TaskEntry -> "task_${item.task.id}"
                            }
                        }
                    ) { item ->
                        TimelineRow(
                            item = item,
                            settings = state.settings,
                            onTaskClick = onTaskClick,
                            onToggleTaskDone = onToggleTaskDone
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val extras = OffHoursTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = extras.onHeroSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extras.heroMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun VerticalHairline() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(30.dp)
            .background(Color.White.copy(alpha = 0.14f))
    )
}

@Composable
private fun TimelineRow(
    item: TimelineItem,
    settings: ScheduleSettings,
    onTaskClick: (Task) -> Unit,
    onToggleTaskDone: (Task) -> Unit
) {
    val extras = OffHoursTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        // Left timeline rail with circular node
        Column(
            modifier = Modifier
                .width(26.dp)
                .padding(top = when (item) {
                    is TimelineItem.NowMarker -> 6.dp
                    is TimelineItem.FreeGap -> 10.dp
                    else -> 18.dp
                }),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (item) {
                is TimelineItem.NowMarker -> {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(extras.priorityHigh)
                    )
                }
                is TimelineItem.TaskEntry -> {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    item.task.isCompleted -> extras.doneGreen
                                    item.isFocal -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = 1.8.dp,
                                color = when {
                                    item.task.isCompleted -> extras.doneGreen
                                    item.isFocal -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            )
                    )
                }
                is TimelineItem.WorkBlock -> {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(extras.workBlockBorder)
                    )
                }
                is TimelineItem.FreeGap -> {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(
                        when (item) {
                            is TimelineItem.NowMarker -> 16.dp
                            is TimelineItem.FreeGap -> 22.dp
                            is TimelineItem.WorkBlock -> 56.dp
                            is TimelineItem.TaskEntry -> if (item.isFocal) 82.dp else 54.dp
                        }
                    )
                    .background(extras.hairline)
            )
        }

        // Right content block
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            when (item) {
                is TimelineItem.NowMarker -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = "NOW · ${item.label}",
                            containerColor = extras.priorityHigh.copy(alpha = 0.14f),
                            contentColor = extras.priorityHigh
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(extras.priorityHigh.copy(alpha = 0.35f))
                        )
                    }
                }

                is TimelineItem.WorkBlock -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(extras.workBlock)
                            .border(1.dp, extras.workBlockBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkOutline,
                                    contentDescription = "Protected work block",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Work Hours",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Protected · ${IstTime.formatHHmmTo12h(settings.workStart)} – ${IstTime.formatHHmmTo12h(settings.workEnd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Non-editable",
                            tint = extras.inkTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                is TimelineItem.FreeGap -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = extras.inkTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${IstTime.formatDuration(item.window.durationMinutes)} free · ${IstTime.formatTimeRange(item.window.startMillis, item.window.endMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.inkTertiary
                        )
                    }
                }

                is TimelineItem.TaskEntry -> {
                    TimelineTaskCard(
                        task = item.task,
                        isFocal = item.isFocal,
                        onClick = { onTaskClick(item.task) },
                        onToggleDone = { onToggleTaskDone(item.task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineTaskCard(
    task: Task,
    isFocal: Boolean,
    onClick: () -> Unit,
    onToggleDone: () -> Unit
) {
    val extras = OffHoursTheme.colors
    val timeText = if (task.scheduledStart != null && task.scheduledEnd != null) {
        IstTime.formatTimeRange(task.scheduledStart, task.scheduledEnd)
    } else {
        "Unscheduled"
    }

    if (isFocal && !task.isCompleted) {
        // High-contrast inverted focal card (mirrors Ref 1 dark card / Ref 2 white inverted card)
        WaveSurfaceCard(
            darkStyle = !extras.isDark,
            cornerRadius = 22.dp,
            waveAlpha = if (!extras.isDark) 0.48f else 0.25f,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag("timeline_task_card_${task.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PriorityDot(priority = task.priority)
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!extras.isDark) extras.heroMuted else Color(0xFF5D626E)
                        )
                    }
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (!extras.isDark) extras.onHeroSurface else Color(0xFF121316),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = IstTime.formatDuration(task.durationMinutes),
                            containerColor = if (!extras.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                            contentColor = if (!extras.isDark) extras.onHeroSurface else Color(0xFF121316)
                        )
                        StatusPill(
                            text = task.type.label,
                            containerColor = if (!extras.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                            contentColor = if (!extras.isDark) extras.onHeroSurface else Color(0xFF121316)
                        )
                        if (task.locked) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Pinned",
                                tint = if (!extras.isDark) extras.heroMuted else Color(0xFF5D626E),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                RoundTaskCheckbox(
                    checked = task.isCompleted,
                    onToggle = onToggleDone,
                    contentDescription = "Complete ${task.title}",
                    borderColor = if (!extras.isDark) Color.White.copy(alpha = 0.65f) else Color(0xFF121316).copy(alpha = 0.55f)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, extras.hairline, RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                .testTag("timeline_task_card_${task.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    PriorityDot(priority = task.priority)
                    Text(
                        text = timeText,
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
                    Text(
                        text = "${IstTime.formatDuration(task.durationMinutes)} · ${task.type.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (task.carryOverCount > 0 && !task.isCompleted) {
                        StatusPill(
                            text = "Carried over (${task.carryOverCount})",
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
}

@Composable
private fun EmptyTimelineState(
    selectedDate: IstTime.IstDate,
    todayDate: IstTime.IstDate
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Schedule,
            contentDescription = null,
            tint = OffHoursTheme.colors.inkTertiary,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Open day ahead",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "No tasks scheduled for ${IstTime.relativeDayLabel(selectedDate, todayDate)}. Tap + to add one or ask the Assistant.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

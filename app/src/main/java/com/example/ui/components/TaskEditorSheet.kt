package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.example.ui.theme.OffHoursTheme

private val DURATION_PRESETS = listOf(10, 15, 20, 30, 45, 60, 90, 120)

/**
 * High-contrast editorial Task Editor bottom sheet inspired by the segmented obsidian sheet design.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    initialTask: Task,
    settings: ScheduleSettings,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit,
    onDelete: ((Task) -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = OffHoursTheme.colors
    val isEditing = initialTask.id.isNotBlank()

    var activeSection by remember { mutableIntStateOf(0) } // 0=Details, 1=Timing, 2=Notes
    var title by remember { mutableStateOf(initialTask.title) }
    var notes by remember { mutableStateOf(initialTask.notes) }
    var durationMinutes by remember { mutableIntStateOf(initialTask.durationMinutes.coerceIn(5, 480)) }
    var priority by remember { mutableIntStateOf(initialTask.priority.coerceIn(1, 3)) }
    var type by remember { mutableStateOf(initialTask.type) }
    var originalDate by remember { mutableStateOf(initialTask.originalDate.ifBlank { IstTime.dateIsoOf(System.currentTimeMillis()) }) }
    var preferredTime by remember { mutableStateOf(initialTask.preferredTime) }
    var locked by remember { mutableStateOf(initialTask.locked) }
    var deadlineMillis by remember { mutableStateOf(initialTask.deadline) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isEditing) "Edit Task" else "New Task",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isEditing && onDelete != null) {
                        IconButton(
                            onClick = { onDelete(initialTask) },
                            modifier = Modifier.testTag("editor_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = extras.priorityHigh
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close editor"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // High-contrast editorial rounded container (mirrors Ref 2 dark sheet card)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(extras.heroSurface)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Segmented pill switcher: Details | Timing | Notes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(4.dp)
                ) {
                    listOf("Details", "Timing", "Notes").forEachIndexed { idx, label ->
                        val selected = activeSection == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) extras.onHeroSurface else Color.Transparent)
                                .clickable { activeSection = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) extras.heroSurface else extras.heroMuted
                            )
                        }
                    }
                }

                when (activeSection) {
                    0 -> {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(200) },
                            label = { Text("Task title") },
                            placeholder = { Text("e.g. Buy bread") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_title_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = extras.onHeroSurface,
                                unfocusedTextColor = extras.onHeroSurface,
                                focusedBorderColor = extras.onHeroSurface,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                focusedLabelColor = extras.onHeroSurface,
                                unfocusedLabelColor = extras.heroMuted,
                                cursorColor = extras.onHeroSurface
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )

                        // Type toggle: Personal / Work
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Bucket",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.heroMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TaskType.entries.forEach { option ->
                                    val selected = type == option
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (selected) extras.onHeroSurface
                                                else Color.White.copy(alpha = 0.08f)
                                            )
                                            .clickable { type = option }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (option == TaskType.PERSONAL) "Personal · Off-Hours" else "Work · ${settings.workStart}–${settings.workEnd}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) extras.heroSurface else extras.onHeroSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Priority selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Priority",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.heroMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(1 to "High", 2 to "Medium", 3 to "Low").forEach { (p, label) ->
                                    val selected = priority == p
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (selected) extras.onHeroSurface
                                                else Color.White.copy(alpha = 0.08f)
                                            )
                                            .clickable { priority = p }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            PriorityDot(priority = p)
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) extras.heroSurface else extras.onHeroSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Duration chips
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Duration · ${IstTime.formatDuration(durationMinutes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.heroMuted
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DURATION_PRESETS.forEach { preset ->
                                    val selected = durationMinutes == preset
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) extras.onHeroSurface
                                                else Color.White.copy(alpha = 0.08f)
                                            )
                                            .clickable { durationMinutes = preset }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = IstTime.formatDuration(preset),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) extras.heroSurface else extras.onHeroSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Date picker row
                        val parsedDate = IstTime.parseDateIso(originalDate) ?: IstTime.dateOf(System.currentTimeMillis())
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            originalDate = IstTime.IstDate(y, m + 1, d).toIsoString()
                                        },
                                        parsedDate.year,
                                        parsedDate.month - 1,
                                        parsedDate.day
                                    ).show()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null, tint = extras.onHeroSurface, modifier = Modifier.size(18.dp))
                                Text("Target date (IST)", style = MaterialTheme.typography.bodyMedium, color = extras.heroMuted)
                            }
                            Text(
                                text = IstTime.formatCompactDate(parsedDate),
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.onHeroSurface
                            )
                        }

                        // Preferred time picker row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    val mins = IstTime.parseHHmmToMinutes(preferredTime) ?: (19 * 60 + 30)
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            preferredTime = IstTime.formatMinutesHHmm(h * 60 + min)
                                        },
                                        mins / 60,
                                        mins % 60,
                                        false
                                    ).show()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.AccessTime, contentDescription = null, tint = extras.onHeroSurface, modifier = Modifier.size(18.dp))
                                Text("Preferred time", style = MaterialTheme.typography.bodyMedium, color = extras.heroMuted)
                            }
                            Text(
                                text = preferredTime?.let { IstTime.formatHHmmTo12h(it) } ?: "Auto",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.onHeroSurface
                            )
                        }
                        if (preferredTime != null) {
                            TextButton(
                                onClick = { preferredTime = null; locked = false },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Clear preferred time", color = extras.heroMuted)
                            }
                        }

                        // Deadline row
                        val deadlineDate = deadlineMillis?.let { IstTime.dateOf(it) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    val d = deadlineDate ?: parsedDate
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, day ->
                                            deadlineMillis = IstTime.atMillis(IstTime.IstDate(y, m + 1, day), 23, 55)
                                        },
                                        d.year,
                                        d.month - 1,
                                        d.day
                                    ).show()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Optional deadline", style = MaterialTheme.typography.bodyMedium, color = extras.heroMuted)
                            Text(
                                text = deadlineDate?.let { IstTime.formatCompactDate(it) } ?: "None",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.onHeroSurface
                            )
                        }

                        // Lock slot switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = extras.onHeroSurface, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Pin / Lock slot", style = MaterialTheme.typography.bodyMedium, color = extras.onHeroSurface)
                                    Text("Other tasks shift around this time", style = MaterialTheme.typography.bodySmall, color = extras.heroMuted)
                                }
                            }
                            Switch(
                                checked = locked,
                                onCheckedChange = { locked = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = extras.heroSurface,
                                    checkedTrackColor = extras.onHeroSurface
                                )
                            )
                        }
                    }

                    else -> {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(2000) },
                            label = { Text("Notes") },
                            placeholder = { Text("Context, links, checklist items…") },
                            minLines = 4,
                            maxLines = 7,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = extras.onHeroSurface,
                                unfocusedTextColor = extras.onHeroSurface,
                                focusedBorderColor = extras.onHeroSurface,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                focusedLabelColor = extras.onHeroSurface,
                                unfocusedLabelColor = extras.heroMuted,
                                cursorColor = extras.onHeroSurface
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Footer notification preview + Save button (mirrors Ref 2 bottom row)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Notify me (${settings.notificationLeadMinutes}m prior)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        val trimmed = title.trim()
                        if (trimmed.isEmpty()) return@Button
                        val prefMin = IstTime.parseHHmmToMinutes(preferredTime)
                        val targetDate = IstTime.parseDateIso(originalDate) ?: IstTime.dateOf(System.currentTimeMillis())
                        val lockedStart = if (locked && prefMin != null) IstTime.atMillis(targetDate, prefMin) else initialTask.scheduledStart
                        val lockedEnd = if (locked && lockedStart != null) lockedStart + durationMinutes * IstTime.MINUTE_MS else initialTask.scheduledEnd
                        onSave(
                            initialTask.copy(
                                title = trimmed,
                                notes = notes.trim(),
                                durationMinutes = durationMinutes,
                                priority = priority,
                                type = type,
                                originalDate = originalDate,
                                preferredTime = preferredTime,
                                deadline = deadlineMillis,
                                locked = locked && prefMin != null,
                                scheduledStart = if (locked) lockedStart else null,
                                scheduledEnd = if (locked) lockedEnd else null,
                                status = when {
                                    initialTask.status == TaskStatus.DONE -> TaskStatus.DONE
                                    locked && lockedStart != null -> TaskStatus.SCHEDULED
                                    else -> TaskStatus.PENDING
                                }
                            )
                        )
                    },
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("editor_save_button")
                ) {
                    Text(if (isEditing) "Save" else "Add Task")
                }
            }
        }
    }
}

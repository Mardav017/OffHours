package com.example.core.scheduling

import com.example.core.model.ScheduleResult
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.model.TimeWindow
import com.example.core.model.WindowKind
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic OffHours scheduling engine (pure Kotlin).
 * - Protects work hours on working days for WORK tasks only.
 * - Schedules PERSONAL tasks strictly outside work hours (and anywhere on non-working days).
 * - Preserves DONE and locked tasks in place.
 * - Detects missed uncompleted tasks, increments carryOverCount, and reschedules from now forward.
 * - Places preferred-time tasks first so flexible tasks flow around them.
 * - Looks up to 14 days ahead with configurable buffer minutes between tasks.
 */
object SchedulingEngine {
    private const val LOOKAHEAD_DAYS = 14
    private const val DAY_EARLIEST_MIN = 6 * 60 // 06:00 AM IST for unanchored personal tasks
    private const val DAY_LATEST_MIN = 23 * 60 + 55 // 11:55 PM IST

    fun buildSchedule(
        tasks: List<Task>,
        settings: ScheduleSettings,
        nowMillis: Long
    ): ScheduleResult {
        val today = IstTime.dateOf(nowMillis)
        val workStartMin = IstTime.parseHHmmToMinutes(settings.workStart) ?: (9 * 60 + 30)
        val workEndMin = IstTime.parseHHmmToMinutes(settings.workEnd) ?: (19 * 60 + 30)
        val bufferMs = settings.bufferMinutes.coerceIn(0, 60) * IstTime.MINUTE_MS

        val workBlocksByDate = mutableMapOf<String, TimeWindow>()
        for (offset in 0 until LOOKAHEAD_DAYS) {
            val d = today.plusDays(offset)
            if (IstTime.isWorkDay(d, settings.workDays) && workEndMin > workStartMin) {
                workBlocksByDate[d.toIsoString()] = TimeWindow(
                    startMillis = IstTime.atMillis(d, workStartMin),
                    endMillis = IstTime.atMillis(d, workEndMin),
                    kind = WindowKind.WORK
                )
            }
        }

        // Partition fixed (done or locked) vs flexible tasks
        val fixedTasks = mutableListOf<Task>()
        val flexibleTasks = mutableListOf<Task>()
        val originalById = tasks.associateBy { it.id }

        for (task in tasks) {
            when {
                task.status == TaskStatus.DONE -> fixedTasks.add(task)
                task.locked && task.scheduledStart != null && task.scheduledEnd != null -> {
                    if (task.scheduledEnd <= nowMillis) {
                        // Locked task already passed without completion -> mark missed & carry over
                        flexibleTasks.add(
                            task.copy(
                                status = TaskStatus.MISSED,
                                carryOverCount = task.carryOverCount + 1,
                                locked = false,
                                scheduledStart = null,
                                scheduledEnd = null
                            )
                        )
                    } else {
                        fixedTasks.add(task)
                    }
                }
                else -> {
                    val wasOverdue = task.status == TaskStatus.SCHEDULED &&
                        task.scheduledEnd != null && task.scheduledEnd <= nowMillis
                    if (wasOverdue) {
                        flexibleTasks.add(
                            task.copy(
                                status = TaskStatus.MISSED,
                                carryOverCount = task.carryOverCount + 1,
                                scheduledStart = null,
                                scheduledEnd = null
                            )
                        )
                    } else {
                        flexibleTasks.add(task.copy(scheduledStart = null, scheduledEnd = null))
                    }
                }
            }
        }

        // Occupied intervals from non-done locked tasks (or done tasks still in future/today window)
        val occupied = mutableListOf<Pair<Long, Long>>()
        for (ft in fixedTasks) {
            val s = ft.scheduledStart
            val e = ft.scheduledEnd
            if (s != null && e != null && e > s && ft.status != TaskStatus.DONE) {
                occupied.add(s to e)
            }
        }

        // Sort flexible tasks: preferredTime first, then earliest deadline, highest priority (1 before 3), longest duration
        val sortedFlexible = flexibleTasks.sortedWith(
            compareBy<Task>(
                { it.preferredTime.isNullOrBlank() },
                { it.deadline ?: Long.MAX_VALUE },
                { it.priority },
                { -it.durationMinutes },
                { it.originalDate },
                { it.createdAtMillis }
            )
        )

        val placementStartBase = roundUpToFiveMinutes(nowMillis + IstTime.MINUTE_MS)
        val updatedFlexible = mutableListOf<Task>()
        val unscheduledIds = mutableListOf<String>()

        for (task in sortedFlexible) {
            val durationMs = task.durationMinutes.coerceIn(5, 480) * IstTime.MINUTE_MS
            val targetDate = IstTime.parseDateIso(task.originalDate)?.let {
                if (it < today) today else it
            } ?: today
            val startOffset = (IstTime.epochDayFromDate(targetDate) - IstTime.epochDayFromDate(today))
                .toInt().coerceIn(0, LOOKAHEAD_DAYS - 1)

            val preferredMin = IstTime.parseHHmmToMinutes(task.preferredTime)
            var placedSlot: Pair<Long, Long>? = null
            var carriedDays = 0

            // Attempt preferred time first if specified
            if (preferredMin != null) {
                for (dayOffset in startOffset until LOOKAHEAD_DAYS) {
                    val date = today.plusDays(dayOffset)
                    val allowedWindows = dailyAllowedWindows(
                        date = date,
                        taskType = task.type,
                        settings = settings,
                        workStartMin = workStartMin,
                        workEndMin = workEndMin,
                        earliestMillis = if (dayOffset == 0) placementStartBase else IstTime.atMillis(date, 0)
                    )
                    val prefStart = IstTime.atMillis(date, preferredMin)
                    val prefEnd = prefStart + durationMs
                    if (fitsInsideAny(prefStart, prefEnd, allowedWindows) &&
                        !overlapsOccupied(prefStart, prefEnd, occupied, bufferMs)
                    ) {
                        placedSlot = prefStart to prefEnd
                        carriedDays = dayOffset - startOffset
                        break
                    }
                }
            }

            // Otherwise earliest available slot in allowed windows
            if (placedSlot == null) {
                for (dayOffset in startOffset until LOOKAHEAD_DAYS) {
                    val date = today.plusDays(dayOffset)
                    val dayEarliest = if (dayOffset == 0) {
                        placementStartBase
                    } else {
                        IstTime.atMillis(date, DAY_EARLIEST_MIN)
                    }
                    val allowedWindows = dailyAllowedWindows(
                        date = date,
                        taskType = task.type,
                        settings = settings,
                        workStartMin = workStartMin,
                        workEndMin = workEndMin,
                        earliestMillis = dayEarliest
                    )
                    val candidate = findEarliestSlot(
                        durationMs = durationMs,
                        bufferMs = bufferMs,
                        windows = allowedWindows,
                        occupied = occupied
                    )
                    if (candidate != null) {
                        placedSlot = candidate
                        carriedDays = dayOffset - startOffset
                        break
                    }
                }
            }

            if (placedSlot != null) {
                occupied.add(placedSlot)
                val extraCarry = if (carriedDays > 0 && task.status != TaskStatus.MISSED) 1 else 0
                updatedFlexible.add(
                    task.copy(
                        status = TaskStatus.SCHEDULED,
                        scheduledStart = placedSlot.first,
                        scheduledEnd = placedSlot.second,
                        carryOverCount = task.carryOverCount + extraCarry
                    )
                )
            } else {
                unscheduledIds.add(task.id)
                updatedFlexible.add(
                    task.copy(
                        status = TaskStatus.PENDING,
                        scheduledStart = null,
                        scheduledEnd = null
                    )
                )
            }
        }

        val allUpdated = (fixedTasks + updatedFlexible)
            .sortedWith(compareBy<Task>({ it.scheduledStart ?: Long.MAX_VALUE }, { it.priority }, { it.title }))

        val changedTasks = allUpdated.filter { updated ->
            val orig = originalById[updated.id]
            orig != null && (
                orig.status != updated.status ||
                    orig.scheduledStart != updated.scheduledStart ||
                    orig.scheduledEnd != updated.scheduledEnd ||
                    orig.carryOverCount != updated.carryOverCount ||
                    orig.locked != updated.locked
                )
        }

        // Compute upcoming free gaps >= 30 min for today
        val freeGapsToday = computeFreeGapsForDate(
            date = today,
            tasks = allUpdated,
            settings = settings,
            nowMillis = nowMillis,
            minGapMinutes = 30
        )

        return ScheduleResult(
            updatedTasks = allUpdated,
            changedTasks = changedTasks,
            workBlocksByDate = workBlocksByDate,
            freeGapsToday = freeGapsToday,
            unscheduledTaskIds = unscheduledIds
        )
    }

    fun computeFreeGapsForDate(
        date: IstTime.IstDate,
        tasks: List<Task>,
        settings: ScheduleSettings,
        nowMillis: Long,
        minGapMinutes: Int = 30
    ): List<TimeWindow> {
        val today = IstTime.dateOf(nowMillis)
        val workStartMin = IstTime.parseHHmmToMinutes(settings.workStart) ?: (9 * 60 + 30)
        val workEndMin = IstTime.parseHHmmToMinutes(settings.workEnd) ?: (19 * 60 + 30)
        val startBound = when {
            date < today -> return emptyList()
            date == today -> max(nowMillis, IstTime.atMillis(date, DAY_EARLIEST_MIN))
            else -> IstTime.atMillis(date, DAY_EARLIEST_MIN)
        }
        val endBound = IstTime.atMillis(date, DAY_LATEST_MIN)
        if (startBound >= endBound) return emptyList()

        val busy = mutableListOf<Pair<Long, Long>>()
        if (IstTime.isWorkDay(date, settings.workDays) && workEndMin > workStartMin) {
            busy.add(IstTime.atMillis(date, workStartMin) to IstTime.atMillis(date, workEndMin))
        }
        for (t in tasks) {
            if (t.status == TaskStatus.DONE) continue
            val s = t.scheduledStart ?: continue
            val e = t.scheduledEnd ?: continue
            if (e > startBound && s < endBound) {
                busy.add(max(s, startBound) to min(e, endBound))
            }
        }
        val merged = mergeIntervals(busy)
        val gaps = mutableListOf<TimeWindow>()
        var cursor = startBound
        val minGapMs = minGapMinutes * IstTime.MINUTE_MS
        for ((bs, be) in merged) {
            if (bs - cursor >= minGapMs) {
                gaps.add(TimeWindow(cursor, bs, WindowKind.FREE_GAP))
            }
            if (be > cursor) cursor = be
        }
        if (endBound - cursor >= minGapMs) {
            gaps.add(TimeWindow(cursor, endBound, WindowKind.FREE_GAP))
        }
        return gaps
    }

    private fun dailyAllowedWindows(
        date: IstTime.IstDate,
        taskType: TaskType,
        settings: ScheduleSettings,
        workStartMin: Int,
        workEndMin: Int,
        earliestMillis: Long
    ): List<TimeWindow> {
        val dayStart = max(IstTime.atMillis(date, 0), earliestMillis)
        val dayEnd = IstTime.atMillis(date, DAY_LATEST_MIN)
        if (dayStart >= dayEnd) return emptyList()

        val isWorkDay = IstTime.isWorkDay(date, settings.workDays) && workEndMin > workStartMin
        val workStartMs = IstTime.atMillis(date, workStartMin)
        val workEndMs = IstTime.atMillis(date, workEndMin)

        return if (taskType == TaskType.WORK) {
            if (!isWorkDay) return emptyList()
            val s = max(dayStart, workStartMs)
            val e = min(dayEnd, workEndMs)
            if (e > s) listOf(TimeWindow(s, e, WindowKind.WORK)) else emptyList()
        } else {
            if (!isWorkDay) {
                listOf(TimeWindow(dayStart, dayEnd, WindowKind.PERSONAL))
            } else {
                val list = mutableListOf<TimeWindow>()
                if (dayStart < workStartMs) {
                    list.add(TimeWindow(dayStart, min(workStartMs, dayEnd), WindowKind.PERSONAL))
                }
                if (dayEnd > workEndMs) {
                    list.add(TimeWindow(max(workEndMs, dayStart), dayEnd, WindowKind.PERSONAL))
                }
                list
            }
        }
    }

    private fun fitsInsideAny(start: Long, end: Long, windows: List<TimeWindow>): Boolean =
        windows.any { start >= it.startMillis && end <= it.endMillis }

    private fun overlapsOccupied(
        start: Long,
        end: Long,
        occupied: List<Pair<Long, Long>>,
        bufferMs: Long
    ): Boolean = occupied.any { (os, oe) ->
        start < oe + bufferMs && end + bufferMs > os
    }

    private fun findEarliestSlot(
        durationMs: Long,
        bufferMs: Long,
        windows: List<TimeWindow>,
        occupied: List<Pair<Long, Long>>
    ): Pair<Long, Long>? {
        val sortedOccupied = mergeIntervals(occupied)
        for (window in windows) {
            var cursor = window.startMillis
            for ((os, oe) in sortedOccupied) {
                if (oe <= cursor) continue
                if (os >= window.endMillis) break
                val gapEnd = min(os - bufferMs, window.endMillis)
                if (gapEnd - cursor >= durationMs) {
                    return cursor to (cursor + durationMs)
                }
                cursor = max(cursor, oe + bufferMs)
            }
            if (window.endMillis - cursor >= durationMs) {
                return cursor to (cursor + durationMs)
            }
        }
        return null
    }

    private fun mergeIntervals(intervals: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.sortedBy { it.first }
        val result = mutableListOf<Pair<Long, Long>>()
        var (cs, ce) = sorted.first()
        for (i in 1 until sorted.size) {
            val (ns, ne) = sorted[i]
            if (ns <= ce) {
                ce = max(ce, ne)
            } else {
                result.add(cs to ce)
                cs = ns
                ce = ne
            }
        }
        result.add(cs to ce)
        return result
    }

    private fun roundUpToFiveMinutes(millis: Long): Long {
        val step = 5 * IstTime.MINUTE_MS
        val rem = millis % step
        return if (rem == 0L) millis else millis + (step - rem)
    }
}

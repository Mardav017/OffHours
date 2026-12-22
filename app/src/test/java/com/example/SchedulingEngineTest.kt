package com.example

import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.example.core.scheduling.SchedulingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulingEngineTest {
    private val settings = ScheduleSettings(
        workStart = "09:30",
        workEnd = "19:30",
        workDays = setOf(1, 2, 3, 4, 5),
        bufferMinutes = 10
    )

    @Test
    fun personalTaskSchedulesOutsideWorkHours() {
        // Monday 2026-12-21 at 10:00 AM IST (inside work hours)
        val monday = IstTime.IstDate(2026, 12, 21)
        val now = IstTime.atMillis(monday, 10, 0)
        val personal = Task(
            id = "p1",
            title = "Buy bread",
            durationMinutes = 20,
            type = TaskType.PERSONAL,
            originalDate = monday.toIsoString()
        )
        val result = SchedulingEngine.buildSchedule(listOf(personal), settings, now)
        val scheduled = result.updatedTasks.first { it.id == "p1" }
        assertEquals(TaskStatus.SCHEDULED, scheduled.status)
        assertNotNull(scheduled.scheduledStart)
        val startMin = IstTime.minutesOfDay(scheduled.scheduledStart!!)
        assertTrue("Personal task must start at or after 19:30 IST, got $startMin", startMin >= 19 * 60 + 30)
    }

    @Test
    fun workTaskSchedulesInsideWorkHours() {
        val monday = IstTime.IstDate(2026, 12, 21)
        val now = IstTime.atMillis(monday, 8, 0)
        val workTask = Task(
            id = "w1",
            title = "Quarterly report",
            durationMinutes = 60,
            type = TaskType.WORK,
            originalDate = monday.toIsoString()
        )
        val result = SchedulingEngine.buildSchedule(listOf(workTask), settings, now)
        val scheduled = result.updatedTasks.first { it.id == "w1" }
        assertNotNull(scheduled.scheduledStart)
        val startMin = IstTime.minutesOfDay(scheduled.scheduledStart!!)
        assertTrue("Work task must start at or after 09:30 IST", startMin >= 9 * 60 + 30)
        assertTrue("Work task must end by 19:30 IST", IstTime.minutesOfDay(scheduled.scheduledEnd!!) <= 19 * 60 + 30)
    }

    @Test
    fun overdueTaskMarksMissedAndCarriesOver() {
        val monday = IstTime.IstDate(2026, 12, 21)
        val now = IstTime.atMillis(monday, 12, 0)
        val overdue = Task(
            id = "m1",
            title = "Morning walk",
            durationMinutes = 30,
            type = TaskType.PERSONAL,
            status = TaskStatus.SCHEDULED,
            scheduledStart = IstTime.atMillis(monday, 7, 0),
            scheduledEnd = IstTime.atMillis(monday, 7, 30),
            originalDate = monday.toIsoString(),
            carryOverCount = 0
        )
        val result = SchedulingEngine.buildSchedule(listOf(overdue), settings, now)
        val updated = result.updatedTasks.first { it.id == "m1" }
        assertTrue("carryOverCount should increment", updated.carryOverCount >= 1)
        assertTrue("rescheduled end must be after now", (updated.scheduledEnd ?: 0L) > now)
    }
}

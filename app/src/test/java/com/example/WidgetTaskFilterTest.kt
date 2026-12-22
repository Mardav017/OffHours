package com.example

import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.model.TaskType
import com.example.core.model.WidgetTaskFilter
import com.example.core.scheduling.IstTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetTaskFilterTest {
    @Test
    fun includesAllIncompletePersonalTasksAndExcludesWorkAndDone() {
        val monday = IstTime.IstDate(2026, 12, 21)
        val now = IstTime.atMillis(monday, 10, 0)
        val tasks = listOf(
            Task(id = "p_done", title = "Done", type = TaskType.PERSONAL, status = TaskStatus.DONE),
            Task(id = "w_active", title = "Work", type = TaskType.WORK, status = TaskStatus.SCHEDULED, scheduledStart = now + 3_600_000L),
            Task(id = "p_unsched", title = "Read book", type = TaskType.PERSONAL, status = TaskStatus.PENDING, priority = 1),
            Task(id = "p_later", title = "Gym", type = TaskType.PERSONAL, status = TaskStatus.SCHEDULED, scheduledStart = now + 40_000_000L),
            Task(id = "p_next", title = "Buy bread", type = TaskType.PERSONAL, status = TaskStatus.SCHEDULED, scheduledStart = now + 35_000_000L)
        )
        val filtered = WidgetTaskFilter.incompletePersonalTasks(tasks, now)
        assertEquals(listOf("p_next", "p_later", "p_unsched"), filtered.map { it.id })
    }
}

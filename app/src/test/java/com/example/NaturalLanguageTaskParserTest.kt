package com.example

import com.example.core.model.ScheduleSettings
import com.example.core.model.TaskType
import com.example.core.scheduling.IstTime
import com.example.core.scheduling.NaturalLanguageTaskParser
import com.example.core.scheduling.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalLanguageTaskParserTest {
    private val settings = ScheduleSettings(workStart = "09:30", workEnd = "19:30")
    private val now = IstTime.atMillis(IstTime.IstDate(2026, 12, 21), 11, 0)

    @Test
    fun cleansFillerWordsForSimpleTask() {
        val parsed = NaturalLanguageTaskParser.parse(
            "Today need to buy bread so add to task",
            now,
            settings
        ) as ParsedCommand.AddTask
        assertEquals("Buy bread", parsed.title)
        assertEquals(20, parsed.estimatedDurationMinutes)
        assertFalse(parsed.needsDurationPrompt)
    }

    @Test
    fun parsesAfterWorkTimeRangeAndLocksSlot() {
        val parsed = NaturalLanguageTaskParser.parse(
            "After work I need to visit my friend from 7:30 to 8:30",
            now,
            settings
        ) as ParsedCommand.AddTask
        assertEquals("Visit my friend", parsed.title)
        assertEquals("19:30", parsed.preferredTime)
        assertEquals(60, parsed.durationMinutes)
        assertEquals(TaskType.PERSONAL, parsed.type)
        assertTrue(parsed.lockTime)
    }

    @Test
    fun promptsForDurationWhenUnestimable() {
        val parsed = NaturalLanguageTaskParser.parse(
            "Handle bank paperwork today",
            now,
            settings
        ) as ParsedCommand.AddTask
        assertTrue(parsed.needsDurationPrompt)
    }
}

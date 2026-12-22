package com.example.core.scheduling

import com.example.core.model.ScheduleSettings
import com.example.core.model.TaskType

sealed interface ParsedCommand {
    data class AddTask(
        val title: String,
        val durationMinutes: Int?,
        val estimatedDurationMinutes: Int?,
        val priority: Int,
        val type: TaskType,
        val dateIso: String,
        val preferredTime: String?,
        val lockTime: Boolean,
        val needsDurationPrompt: Boolean
    ) : ParsedCommand

    data class CompleteTask(val queryTitle: String) : ParsedCommand
    data class DeleteTask(val queryTitle: String) : ParsedCommand
    data class MoveTask(val queryTitle: String, val dateIso: String?, val preferredTime: String?) : ParsedCommand
    data object ClearCompleted : ParsedCommand
    data object SyncSchedule : ParsedCommand
}

/**
 * Pure Kotlin offline spoken/typed command parser, filler stripper,
 * smart AM/PM time-range extractor, and activity duration estimator.
 */
object NaturalLanguageTaskParser {

    private val DURATION_KEYWORDS: List<Pair<Int, List<String>>> = listOf(
        10 to listOf("text", "message", "sms", "stretch", "medicine", "pill", "vitamin", "water", "check in", "quick check"),
        15 to listOf("call", "phone", "email", "mail", "bill", "pay", "invoice", "remind", "confirm", "reply", "ping"),
        20 to listOf("buy", "grocer", "grocery", "bread", "banana", "milk", "eggs", "fruits", "veg", "pick up", "drop off", "order", "pharmacy", "medicine"),
        45 to listOf("jog", "run", "walk", "cook", "dinner", "lunch", "breakfast", "shower", "bath", "read", "meditate", "yoga"),
        60 to listOf("gym", "workout", "exercise", "visit", "meet", "friend", "clean", "laundry", "study", "practice", "review", "dentist", "doctor", "haircut", "coffee"),
        90 to listOf("report", "slides", "presentation", "deck", "research", "design", "write", "deep work", "plan", "architecture", "tax", "sprint")
    )

    private val WORK_KEYWORDS = listOf(
        "meeting", "standup", "report", "slides", "deck", "client", "office",
        "jira", "pr", "code review", "sync", "sprint", "manager", "team", "work task", "deadline", "deploy", "email boss", "presentation"
    )

    private val HIGH_PRIORITY_KEYWORDS = listOf("urgent", "asap", "important", "high priority", "must", "critical")
    private val LOW_PRIORITY_KEYWORDS = listOf("whenever", "low priority", "optional", "maybe", "someday")

    fun parse(
        rawInput: String,
        nowMillis: Long,
        settings: ScheduleSettings
    ): ParsedCommand {
        val text = rawInput.trim().replace(Regex("\\s+"), " ")
        val lower = text.lowercase()

        // 1. Utility / mutation intents
        if (Regex("\\b(clear|remove|delete)\\s+(all\\s+)?completed(\\s+tasks?)?\\b").containsMatchIn(lower)) {
            return ParsedCommand.ClearCompleted
        }
        if (Regex("\\b(sync|refresh|recalculate|rebuild)\\s+(my\\s+)?(schedule|tasks|plan)\\b").containsMatchIn(lower)) {
            return ParsedCommand.SyncSchedule
        }
        Regex("^(?:mark\\s+|complete\\s+|finish\\s+|done\\s+(?:with\\s+)?)(.+?)(?:\\s+as\\s+done|\\s+done)?$").matchEntire(text)?.let { m ->
            if (!lower.startsWith("mark as")) {
                val target = cleanTitle(m.groupValues[1])
                if (target.isNotBlank()) return ParsedCommand.CompleteTask(target)
            }
        }
        Regex("^(?:delete|remove|cancel)\\s+(?:the\\s+)?(?:task\\s+)?(.+)$", RegexOption.IGNORE_CASE).matchEntire(text)?.let { m ->
            val target = cleanTitle(m.groupValues[1])
            if (target.isNotBlank()) return ParsedCommand.DeleteTask(target)
        }
        Regex("^(?:move|reschedule|shift)\\s+(?:the\\s+)?(?:task\\s+)?(.+?)\\s+(?:to|at)\\s+(.+)$", RegexOption.IGNORE_CASE).matchEntire(text)?.let { m ->
            val target = cleanTitle(m.groupValues[1])
            val tail = m.groupValues[2]
            val date = extractDate(tail.lowercase(), nowMillis)
            val timeRange = extractTimeRange(tail.lowercase(), settings)
            return ParsedCommand.MoveTask(target, date, timeRange?.first)
        }

        // 2. Date extraction
        val dateIso = extractDate(lower, nowMillis) ?: IstTime.dateIsoOf(nowMillis)

        // 3. Explicit duration extraction
        val explicitDuration = extractExplicitDuration(lower)

        // 4. Time-range or single time extraction
        val afterWork = lower.contains("after work") || lower.contains("after office")
        val timeRange = extractTimeRange(lower, settings, afterWorkHint = afterWork)
        val rangeDuration = timeRange?.let { (startHHmm, endHHmm) ->
            if (endHHmm != null) {
                val s = IstTime.parseHHmmToMinutes(startHHmm) ?: 0
                var e = IstTime.parseHHmmToMinutes(endHHmm) ?: 0
                if (e <= s) e += 12 * 60
                val diff = e - s
                if (diff in 5..480) diff else null
            } else null
        }

        val preferredTime = when {
            timeRange != null -> timeRange.first
            afterWork -> settings.workEnd
            else -> null
        }
        val lockTime = timeRange?.second != null

        // 5. Task type classification
        val type = when {
            lower.contains("work task") || lower.contains("for work") || lower.contains("at office") -> TaskType.WORK
            afterWork || lower.contains("personal") -> TaskType.PERSONAL
            WORK_KEYWORDS.any { it in lower } && !afterWork -> TaskType.WORK
            else -> TaskType.PERSONAL
        }

        // 6. Priority
        val priority = when {
            HIGH_PRIORITY_KEYWORDS.any { it in lower } -> 1
            LOW_PRIORITY_KEYWORDS.any { it in lower } -> 3
            else -> 2
        }

        // 7. Clean title
        val title = cleanTitle(text)

        // 8. Duration resolution (explicit > range > smart estimate > prompt user)
        val estimated = explicitDuration ?: rangeDuration ?: estimateDurationMinutes(title, lower)
        val needsPrompt = explicitDuration == null && rangeDuration == null && estimated == null

        return ParsedCommand.AddTask(
            title = title.ifBlank { "New task" },
            durationMinutes = explicitDuration ?: rangeDuration ?: estimated,
            estimatedDurationMinutes = estimated,
            priority = priority,
            type = type,
            dateIso = dateIso,
            preferredTime = preferredTime,
            lockTime = lockTime,
            needsDurationPrompt = needsPrompt
        )
    }

    fun cleanTitle(raw: String): String {
        var s = raw.trim()
        // Strip leading spoken filler
        val leadingPatterns = listOf(
            "^(?:hey\\s+|ok\\s+|please\\s+)?(?:can\\s+you\\s+|could\\s+you\\s+)?",
            "^(?:add\\s+(?:a\\s+)?(?:new\\s+)?(?:task|reminder)(?:\\s+to)?\\s+)",
            "^(?:create\\s+(?:a\\s+)?(?:new\\s+)?(?:task|reminder)(?:\\s+to)?\\s+)",
            "^(?:remind\\s+me\\s+to\\s+)",
            "^(?:after\\s+work\\s+|after\\s+office\\s+)",
            "^(?:today\\s+|tomorrow\\s+|tonight\\s+)",
            "^(?:i\\s+(?:need|want|have)\\s+to\\s+|need\\s+to\\s+|want\\s+to\\s+|have\\s+to\\s+|gotta\\s+)",
            "^(?:to\\s+)"
        )
        for (p in leadingPatterns) {
            s = s.replace(Regex(p, RegexOption.IGNORE_CASE), "")
        }

        // Strip trailing command/time/duration clauses
        val trailingPatterns = listOf(
            "\\s*,?\\s*so\\s+add(?:\\s+it)?(?:\\s+to)?\\s+(?:my\\s+)?tasks?.*$",
            "\\s+(?:to\\s+(?:my\\s+)?tasks?|as\\s+a\\s+task).*$",
            "\\s+from\\s+\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?\\s*(?:to|-|–)\\s*\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?.*$",
            "\\s+at\\s+\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?.*$",
            "\\s+for\\s+\\d+\\s*(?:min|mins|minute|minutes|hr|hrs|hour|hours).*$",
            "\\s+(?:today|tomorrow|tonight)\\s*(?:after\\s+work|after\\s+office)?\\s*$",
            "\\s+(?:after\\s+work|after\\s+office)\\s*$",
            "\\s+(?:urgent|urgently|asap|high\\s+priority|low\\s+priority|personal|for\\s+work)\\s*$"
        )
        var prev: String
        do {
            prev = s
            for (p in trailingPatterns) {
                s = s.replace(Regex(p, RegexOption.IGNORE_CASE), "")
            }
            s = s.trim(' ', ',', '.', ';', '-', '–')
        } while (s != prev)

        // Collapse whitespace and sentence-case
        s = s.replace(Regex("\\s+"), " ").trim()
        return if (s.isNotEmpty()) {
            s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        } else ""
    }

    fun estimateDurationMinutes(title: String, lowerFull: String = title.lowercase()): Int? {
        val combined = "${title.lowercase()} $lowerFull"
        for ((minutes, keywords) in DURATION_KEYWORDS) {
            if (keywords.any { kw ->
                    Regex("\\b${Regex.escape(kw)}").containsMatchIn(combined)
                }
            ) {
                return minutes
            }
        }
        return null
    }

    private fun extractDate(lower: String, nowMillis: Long): String? {
        val today = IstTime.dateOf(nowMillis)
        return when {
            lower.contains("tomorrow") -> today.plusDays(1).toIsoString()
            lower.contains("today") || lower.contains("tonight") -> today.toIsoString()
            else -> null
        }
    }

    private fun extractExplicitDuration(lower: String): Int? {
        Regex("\\b(\\d+(?:\\.\\d+)?)\\s*(hours?|hrs?|h)\\b").find(lower)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (v * 60).toInt().coerceIn(5, 480)
        }
        Regex("\\b(\\d+)\\s*(minutes?|mins?|m)\\b").find(lower)?.let { m ->
            val v = m.groupValues[1].toIntOrNull() ?: return@let
            return v.coerceIn(5, 480)
        }
        if (lower.contains("half an hour") || lower.contains("half hour")) return 30
        if (lower.contains("an hour")) return 60
        return null
    }

    private fun extractTimeRange(
        lower: String,
        settings: ScheduleSettings,
        afterWorkHint: Boolean = false
    ): Pair<String, String?>? {
        val workEndHour = (IstTime.parseHHmmToMinutes(settings.workEnd) ?: (19 * 60 + 30)) / 60
        val rangeRegex = Regex(
            "from\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\s*(?:to|-|–)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?"
        )
        rangeRegex.find(lower)?.let { m ->
            val h1Raw = m.groupValues[1].toIntOrNull() ?: return@let
            val m1 = m.groupValues[2].toIntOrNull() ?: 0
            val p1 = m.groupValues[3]
            val h2Raw = m.groupValues[4].toIntOrNull() ?: return@let
            val m2 = m.groupValues[5].toIntOrNull() ?: 0
            val p2 = m.groupValues[6]

            val assumePm = afterWorkHint || lower.contains("evening") || lower.contains("night") ||
                lower.contains("tonight") || lower.contains("afternoon") ||
                (p1.isEmpty() && p2.isEmpty() && h1Raw in 1..11 && workEndHour >= 17 && h1Raw <= 10)

            val h1 = normalizeHour(h1Raw, p1.ifEmpty { if (p2.isNotEmpty()) p2 else if (assumePm) "pm" else "" })
            var h2 = normalizeHour(h2Raw, p2.ifEmpty { if (p1.isNotEmpty()) p1 else if (assumePm) "pm" else "" })
            if (h2 * 60 + m2 <= h1 * 60 + m1 && h2 < 12) {
                h2 += 12
            }
            if (h1 in 0..23 && h2 in 0..23 && m1 in 0..59 && m2 in 0..59) {
                return IstTime.formatMinutesHHmm(h1 * 60 + m1) to IstTime.formatMinutesHHmm(h2 * 60 + m2)
            }
        }

        val singleRegex = Regex("\\bat\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b")
        singleRegex.find(lower)?.let { m ->
            val hRaw = m.groupValues[1].toIntOrNull() ?: return@let
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val period = m.groupValues[3]
            val assumePm = afterWorkHint || lower.contains("evening") || lower.contains("night") || lower.contains("tonight")
            val h = normalizeHour(hRaw, period.ifEmpty { if (assumePm && hRaw in 1..11) "pm" else "" })
            if (h in 0..23 && min in 0..59) {
                return IstTime.formatMinutesHHmm(h * 60 + min) to null
            }
        }
        return null
    }

    private fun normalizeHour(hour: Int, period: String): Int = when (period.lowercase()) {
        "pm" -> if (hour in 1..11) hour + 12 else hour
        "am" -> if (hour == 12) 0 else hour
        else -> hour
    }
}

package com.example.core.scheduling

import kotlin.math.floor

/**
 * Pure Kotlin fixed UTC+05:30 (Asia/Kolkata, IST) calendar/time utilities.
 * Zero dependency on java.time or Android APIs so it works identically on API 24+ and JVM tests.
 */
object IstTime {
    const val IST_OFFSET_MS: Long = (5 * 60 + 30) * 60_000L
    const val MINUTE_MS: Long = 60_000L
    const val HOUR_MS: Long = 60 * MINUTE_MS
    const val DAY_MS: Long = 24 * HOUR_MS

    data class IstDate(val year: Int, val month: Int, val day: Int) : Comparable<IstDate> {
        override fun compareTo(other: IstDate): Int =
            compareValuesBy(this, other, IstDate::year, IstDate::month, IstDate::day)

        fun toIsoString(): String = "%04d-%02d-%02d".format(year, month, day)

        fun plusDays(days: Int): IstDate = dateFromEpochDay(epochDayFromDate(this) + days)

        /** ISO-8601 day of week: 1 = Monday .. 7 = Sunday. */
        fun isoDayOfWeek(): Int {
            val epochDay = epochDayFromDate(this)
            // 1970-01-01 was Thursday (4)
            return ((epochDay + 3) % 7 + 7).toInt() % 7 + 1
        }
    }

    private val MONTH_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    private val MONTH_LONG = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val DAY_SHORT = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val DAY_MINI = arrayOf("M", "T", "W", "T", "F", "S", "S")

    fun dateOf(epochMillis: Long): IstDate {
        val localMs = epochMillis + IST_OFFSET_MS
        val epochDay = floor(localMs.toDouble() / DAY_MS.toDouble()).toLong()
        return dateFromEpochDay(epochDay)
    }

    fun dateIsoOf(epochMillis: Long): String = dateOf(epochMillis).toIsoString()

    fun minutesOfDay(epochMillis: Long): Int {
        val localMs = epochMillis + IST_OFFSET_MS
        val dayStart = floor(localMs.toDouble() / DAY_MS.toDouble()).toLong() * DAY_MS
        return ((localMs - dayStart) / MINUTE_MS).toInt().coerceIn(0, 1439)
    }

    fun atMillis(date: IstDate, minutesFromMidnight: Int): Long {
        val epochDay = epochDayFromDate(date)
        return epochDay * DAY_MS + minutesFromMidnight * MINUTE_MS - IST_OFFSET_MS
    }

    fun atMillis(date: IstDate, hour: Int, minute: Int): Long =
        atMillis(date, hour * 60 + minute)

    fun startOfDayMillis(date: IstDate): Long = atMillis(date, 0)

    fun endOfDayMillis(date: IstDate): Long = atMillis(date, 24 * 60)

    fun parseDateIso(iso: String?): IstDate? {
        if (iso.isNullOrBlank()) return null
        val parts = iso.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..daysInMonth(y, m)) return null
        return IstDate(y, m, d)
    }

    fun parseHHmmToMinutes(hhmm: String?): Int? {
        if (hhmm.isNullOrBlank()) return null
        val match = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(hhmm.trim()) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatMinutesHHmm(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }

    fun formatMinutes12h(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 1439)
        val h24 = clamped / 60
        val m = clamped % 60
        val period = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "%d:%02d %s".format(h12, m, period)
    }

    fun formatTime12h(epochMillis: Long): String = formatMinutes12h(minutesOfDay(epochMillis))

    fun formatTimeRange(startMillis: Long, endMillis: Long): String =
        "${formatTime12h(startMillis)} – ${formatTime12h(endMillis)}"

    fun formatHHmmTo12h(hhmm: String): String =
        parseHHmmToMinutes(hhmm)?.let { formatMinutes12h(it) } ?: hhmm

    fun monthName(date: IstDate): String = MONTH_LONG[date.month - 1]

    fun shortMonthName(date: IstDate): String = MONTH_SHORT[date.month - 1]

    fun shortDayName(date: IstDate): String = DAY_SHORT[date.isoDayOfWeek() - 1]

    fun miniDayName(isoDay: Int): String = DAY_MINI[(isoDay - 1).coerceIn(0, 6)]

    fun shortDayLabelForIso(isoDay: Int): String = DAY_SHORT[(isoDay - 1).coerceIn(0, 6)]

    fun formatHeaderDate(date: IstDate): String =
        "${MONTH_LONG[date.month - 1]} ${date.day}, ${date.year}"

    fun formatCompactDate(date: IstDate): String =
        "${shortDayName(date)}, ${date.day} ${shortMonthName(date)}"

    fun relativeDayLabel(date: IstDate, today: IstDate): String = when {
        date == today -> "Today"
        date == today.plusDays(1) -> "Tomorrow"
        date == today.plusDays(-1) -> "Yesterday"
        else -> formatCompactDate(date)
    }

    fun relativeDayLabelForMillis(epochMillis: Long, nowMillis: Long): String {
        val target = dateOf(epochMillis)
        val today = dateOf(nowMillis)
        return relativeDayLabel(target, today)
    }

    fun formatDuration(minutes: Int): String {
        if (minutes < 60) return "${minutes}m"
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0) "${h}h" else "${h}h ${m}m"
    }

    fun weekDatesAround(selected: IstDate): List<IstDate> {
        val dow = selected.isoDayOfWeek() // 1=Mon..7=Sun
        val monday = selected.plusDays(-(dow - 1))
        return (0..6).map { monday.plusDays(it) }
    }

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 30
    }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    /** Howard Hinnant civil-from-days / days-from-civil algorithms. */
    fun epochDayFromDate(date: IstDate): Long {
        val y = date.year.toLong() - if (date.month <= 2) 1L else 0L
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val m = date.month.toLong()
        val d = date.day.toLong()
        val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun dateFromEpochDay(z: Long): IstDate {
        val zz = z + 719468
        val era = (if (zz >= 0) zz else zz - 146096) / 146097
        val doe = zz - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        val finalY = y + if (m <= 2) 1 else 0
        return IstDate(finalY.toInt(), m.toInt(), d.toInt())
    }

    fun isWorkDay(date: IstDate, workDays: Set<Int>): Boolean = date.isoDayOfWeek() in workDays

    fun workWindowMillis(date: IstDate, workStart: String, workEnd: String): Pair<Long, Long>? {
        val startMin = parseHHmmToMinutes(workStart) ?: 9 * 60 + 30
        val endMin = parseHHmmToMinutes(workEnd) ?: 19 * 60 + 30
        if (endMin <= startMin) return null
        return atMillis(date, startMin) to atMillis(date, endMin)
    }

    fun nextNinePmIstMillis(nowMillis: Long): Long {
        val today = dateOf(nowMillis)
        val todayNinePm = atMillis(today, 21, 0)
        return if (todayNinePm > nowMillis + 5_000L) todayNinePm else atMillis(today.plusDays(1), 21, 0)
    }
}

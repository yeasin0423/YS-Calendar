package com.ys.calendar.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * All date maths lives here, on top of java.time epoch days.
 *
 * Days are represented as `Long` epoch days whenever they mean "a calendar day"
 * and as `Long` epoch millis whenever they mean "an instant". Keeping the two
 * apart is what stops all-day events from sliding across midnight when the
 * device changes time zone.
 */
object DateX {

    const val MILLIS_PER_DAY = 86_400_000L

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun today(zone: ZoneId = zone()): LocalDate = LocalDate.now(zone)

    fun startOfDay(millis: Long, zone: ZoneId = zone()): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDay(millis: Long, zone: ZoneId = zone()): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone)
            .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    fun epochDay(millis: Long, zone: ZoneId = zone()): Long =
        LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone).toEpochDay()

    fun millisAtStartOfDay(epochDay: Long, zone: ZoneId = zone()): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

    fun localDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun dayOfWeek(epochDay: Long): DayOfWeek = LocalDate.ofEpochDay(epochDay).dayOfWeek

    /** Sunday = 0 ... Saturday = 6, matching the Calendar Provider's WEEK_START. */
    fun sundayIndex(epochDay: Long): Int = dayOfWeek(epochDay).value % 7

    /** Inverse of [sundayIndex]: 0 -> Sunday, 1 -> Monday, ... 6 -> Saturday. */
    fun fromSundayIndex(index: Int): DayOfWeek {
        val i = ((index % 7) + 7) % 7
        return if (i == 0) DayOfWeek.SUNDAY else DayOfWeek.of(i)
    }

    fun weekStartOf(epochDay: Long, weekStart: Int): Long {
        val current = sundayIndex(epochDay)
        val delta = (current - weekStart + 7) % 7
        return epochDay - delta
    }

    /**
     * The 6x7 grid for a month: always 42 cells so the pager never changes height
     * while swiping between months of different lengths.
     */
    fun monthGrid(year: Int, month: Int, weekStart: Int): List<Long> {
        val first = YearMonth.of(year, month).atDay(1)
        val start = weekStartOf(first.toEpochDay(), weekStart)
        return (0L until 42L).map { start + it }
    }

    fun monthGridFor(date: LocalDate, weekStart: Int): List<Long> =
        monthGrid(date.year, date.monthValue, weekStart)

    fun weekDays(anchor: Long, weekStart: Int): List<Long> {
        val s = weekStartOf(anchor, weekStart)
        return (0L until 7L).map { s + it }
    }

    fun isSameMonth(epochDay: Long, year: Int, month: Int): Boolean {
        val d = LocalDate.ofEpochDay(epochDay)
        return d.year == year && d.monthValue == month
    }

    fun isWeekend(epochDay: Long): Boolean {
        val d = dayOfWeek(epochDay)
        return d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY
    }

    fun addMonths(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val ym = YearMonth.of(year, month).plusMonths(delta.toLong())
        return ym.year to ym.monthValue
    }

    fun monthDiff(from: YearMonth, to: YearMonth): Int =
        (to.year - from.year) * 12 + (to.monthValue - from.monthValue)

    fun monthsBetween(anchor: YearMonth, count: Int): List<YearMonth> =
        (0 until count).map { anchor.plusMonths(it.toLong()) }

    // ------------------------------------------------------------------ text

    private fun locale(): Locale = Locale.getDefault()

    /**
     * DateTimeFormatter.ofPattern parses the pattern and builds a formatter on
     * every call — roughly 40 µs. An event row formats twice per row and the
     * agenda formats on every scroll frame, so the same dozen patterns were
     * being rebuilt thousands of times a second. They are immutable and
     * thread-safe, so one instance each is enough.
     */
    private val formatters = java.util.concurrent.ConcurrentHashMap<String, DateTimeFormatter>()

    private fun formatter(pattern: String, locale: Locale = locale()): DateTimeFormatter {
        val key = locale.toLanguageTag() + "|" + pattern
        formatters[key]?.let { return it }
        return DateTimeFormatter.ofPattern(pattern, locale).also { formatters[key] = it }
    }

    fun monthYear(date: LocalDate, pattern: String = "MMMM yyyy"): String =
        date.format(formatter(pattern))

    fun monthShort(date: LocalDate): String =
        date.month.getDisplayName(TextStyle.SHORT, locale())

    fun weekdayShort(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).dayOfWeek.getDisplayName(TextStyle.SHORT, locale())

    fun weekdayNarrow(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).dayOfWeek.getDisplayName(TextStyle.NARROW, locale())

    fun weekdayShort(dow: DayOfWeek): String = dow.getDisplayName(TextStyle.SHORT, locale())

    fun weekdayShort(date: LocalDate): String = weekdayShort(date.dayOfWeek)

    fun dayLong(date: LocalDate): String =
        date.format(formatter("EEEE, d MMMM"))

    fun dayLongWithYear(date: LocalDate): String =
        date.format(formatter("EEEE, d MMMM yyyy"))

    fun dayMedium(date: LocalDate): String =
        date.format(formatter("EEE, d MMM"))

    fun dayShortWithMonth(date: LocalDate): String =
        date.format(formatter("d MMM"))

    fun dayMonth(date: LocalDate): String = date.format(formatter("d MMMM"))

    fun dayMediumYear(date: LocalDate): String = date.format(formatter("EEE, d MMM yyyy"))

    fun fullDateTime(millis: Long, use24h: Boolean, zone: ZoneId = zone()): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
        val pattern = if (use24h) "EEE, d MMM yyyy · HH:mm" else "EEE, d MMM yyyy · h:mm a"
        return dt.format(formatter(pattern))
    }

    fun time(millis: Long, use24h: Boolean, zone: ZoneId = zone()): String {
        val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).toLocalTime()
        return time(t, use24h)
    }

    fun time(t: LocalTime, use24h: Boolean): String =
        t.format(formatter(if (use24h) "HH:mm" else "h:mm a"))

    fun hourLabel(hour: Int, use24h: Boolean): String {
        if (use24h) return String.format(locale(), "%02d:00", hour)
        val h = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val suffix = if (hour < 12) "AM" else "PM"
        return "$h $suffix"
    }

    /** "9:00 – 10:30 AM" collapsed the way One UI prints ranges. */
    fun timeRange(start: Long, end: Long, use24h: Boolean, zone: ZoneId = zone()): String {
        val s = LocalDateTime.ofInstant(Instant.ofEpochMilli(start), zone)
        val e = LocalDateTime.ofInstant(Instant.ofEpochMilli(end), zone)
        val sameSuffix = !use24h && (s.hour < 12) == (e.hour < 12)
        return if (sameSuffix) {
            val sf = s.format(formatter("h:mm"))
            val ef = e.format(formatter("h:mm a"))
            "$sf – $ef"
        } else {
            val pattern = formatter(if (use24h) "HH:mm" else "h:mm a")
            "${s.format(pattern)} – ${e.format(pattern)}"
        }
    }

    /** Human description of a span in days, used by the editor summary. */
    fun durationLabel(start: Long, end: Long, allDay: Boolean): String {
        if (allDay) {
            val days = ChronoUnit.DAYS.between(
                LocalDate.ofInstant(Instant.ofEpochMilli(start), zone()),
                LocalDate.ofInstant(Instant.ofEpochMilli(end), zone()),
            )
            return when (days) {
                0L, 1L -> "All day"
                else -> "$days days"
            }
        }
        val minutes = (end - start) / 60_000
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun relativeDayLabel(epochDay: Long, today: LocalDate = today()): String? {
        val delta = epochDay - today.toEpochDay()
        return when (delta) {
            0L -> "Today"
            1L -> "Tomorrow"
            -1L -> "Yesterday"
            else -> null
        }
    }
}

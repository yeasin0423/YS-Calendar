package com.ys.calendar.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * RFC 5545 RRULE, the subset the Calendar Provider can round-trip.
 *
 * YS Calendar never expands rules itself — the provider's Instances table does
 * that, and it does it better (time zones, EXDATE, RDATE, overrides). This class
 * only reads a rule well enough to describe it in the editor, builds one from
 * the editor's choices, and truncates one when a user deletes "this and
 * following events".
 */
data class RecurrenceSpec(
    val freq: Freq,
    val interval: Int = 1,
    val byDay: List<DayOfWeek> = emptyList(),
    val byMonthDay: List<Int> = emptyList(),
    val count: Int? = null,
    val until: Long? = null,
    val weekStart: Int = 0,
) {
    enum class Freq { DAILY, WEEKLY, MONTHLY, YEARLY }

    fun toRule(allDay: Boolean): String {
        val parts = mutableListOf("FREQ=${freq.name}", "INTERVAL=${interval.coerceAtLeast(1)}")
        if (byDay.isNotEmpty() && freq != Freq.DAILY) {
            parts += "BYDAY=" + byDay.joinToString(",") { code(it) }
        }
        if (byMonthDay.isNotEmpty() && (freq == Freq.MONTHLY || freq == Freq.YEARLY)) {
            parts += "BYMONTHDAY=" + byMonthDay.joinToString(",")
        }
        count?.let { parts += "COUNT=$it" }
        until?.let { parts += "UNTIL=" + formatUntil(it, allDay) }
        parts += "WKST=" + code(DayOfWeek.of(if (weekStart == 0) 7 else weekStart))
        return parts.joinToString(";")
    }

    companion object {
        private val CODES = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")

        fun code(day: DayOfWeek): String = CODES[day.value - 1]

        fun dayFrom(code: String): DayOfWeek? = when (code.takeLast(2).uppercase()) {
            "MO" -> DayOfWeek.MONDAY
            "TU" -> DayOfWeek.TUESDAY
            "WE" -> DayOfWeek.WEDNESDAY
            "TH" -> DayOfWeek.THURSDAY
            "FR" -> DayOfWeek.FRIDAY
            "SA" -> DayOfWeek.SATURDAY
            "SU" -> DayOfWeek.SUNDAY
            else -> null
        }

        fun formatUntil(millis: Long, allDay: Boolean): String {
            return if (allDay) {
                LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC)
                    .format(DateTimeFormatter.ofPattern("yyyyMMdd"))
            } else {
                LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC)
                    .format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
            }
        }

        fun parse(rrule: String?): RecurrenceSpec? {
            if (rrule.isNullOrBlank()) return null
            val map = rrule.split(";").mapNotNull {
                val i = it.indexOf('=')
                if (i <= 0) null else it.substring(0, i).uppercase() to it.substring(i + 1)
            }.toMap()
            val freq = runCatching { Freq.valueOf(map["FREQ"]?.uppercase() ?: return null) }
                .getOrNull() ?: return null
            val byDay = map["BYDAY"]?.split(",")?.mapNotNull { dayFrom(it) } ?: emptyList()
            val byMonthDay = map["BYMONTHDAY"]?.split(",")?.mapNotNull { it.trim().toIntOrNull() } ?: emptyList()
            val count = map["COUNT"]?.toIntOrNull()
            val until = map["UNTIL"]?.let { parseUntil(it) }
            val wkst = map["WKST"]?.let { dayFrom(it)?.value?.rem(7) } ?: 0
            return RecurrenceSpec(
                freq = freq,
                interval = map["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                byDay = byDay,
                byMonthDay = byMonthDay,
                count = count,
                until = until,
                weekStart = wkst,
            )
        }

        fun parseUntil(raw: String): Long? = runCatching {
            if (raw.length == 8) {
                LocalDate.parse(raw, DateTimeFormatter.ofPattern("yyyyMMdd"))
                    .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } else {
                LocalDateTime.parse(
                    raw.trimEnd('Z'),
                    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"),
                ).toInstant(ZoneOffset.UTC).toEpochMilli()
            }
        }.getOrNull()
    }
}

object Recurrence {

    /** Rewrites a rule so that it stops just before [untilMillis]. */
    fun truncate(rrule: String?, untilMillis: Long): String? {
        if (rrule.isNullOrBlank()) return rrule
        val kept = rrule.split(";").filter {
            !it.startsWith("UNTIL", true) && !it.startsWith("COUNT", true)
        }.toMutableList()
        val allDay = !rrule.contains("T")
        kept += "UNTIL=" + RecurrenceSpec.formatUntil(untilMillis, allDay)
        return kept.joinToString(";")
    }

    /** "Does not repeat" / "Every week on Mon, Wed" / "Every 3 months on the 2nd Tuesday". */
    fun describe(rrule: String?, start: Long, allDay: Boolean, zone: ZoneId = ZoneId.systemDefault()): String {
        val spec = RecurrenceSpec.parse(rrule) ?: return "Does not repeat"
        val date = if (allDay) LocalDate.ofInstant(Instant.ofEpochMilli(start), ZoneOffset.UTC)
        else LocalDate.ofInstant(Instant.ofEpochMilli(start), zone)
        val every = when (spec.interval) {
            1 -> ""
            else -> "${spec.interval} "
        }
        val unit = when (spec.freq) {
            RecurrenceSpec.Freq.DAILY -> if (spec.interval == 1) "day" else "days"
            RecurrenceSpec.Freq.WEEKLY -> if (spec.interval == 1) "week" else "weeks"
            RecurrenceSpec.Freq.MONTHLY -> if (spec.interval == 1) "month" else "months"
            RecurrenceSpec.Freq.YEARLY -> if (spec.interval == 1) "year" else "years"
        }
        val base = if (spec.interval == 1) "Every $unit" else "Every $every$unit"

        val detail = when (spec.freq) {
            RecurrenceSpec.Freq.WEEKLY -> {
                val days = spec.byDay.ifEmpty { listOf(date.dayOfWeek) }
                " on " + days.joinToString(", ") {
                    it.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
                }
            }

            RecurrenceSpec.Freq.MONTHLY -> {
                val md = spec.byMonthDay.firstOrNull()
                when {
                    md != null -> " on day $md"
                    else -> " on the " + ordinal(date.dayOfMonth)
                }
            }

            RecurrenceSpec.Freq.YEARLY -> " on " +
                date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()))

            RecurrenceSpec.Freq.DAILY -> ""
        }

        val tail = when {
            spec.count != null -> ", ${spec.count} times"
            spec.until != null -> ", until " + run {
                val u = if (allDay) LocalDate.ofInstant(Instant.ofEpochMilli(spec.until), ZoneOffset.UTC)
                else LocalDate.ofInstant(Instant.ofEpochMilli(spec.until), zone)
                u.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
            }

            else -> ""
        }
        return base + detail + tail
    }

    fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    /**
     * Compares two rules by shape only — frequency, interval and the day
     * selectors — ignoring WKST, COUNT and UNTIL, which is what the repeat
     * picker needs in order to tick the preset a rule was built from.
     */
    fun sameShape(a: String?, b: String?): Boolean {
        val x = RecurrenceSpec.parse(a)
        val y = RecurrenceSpec.parse(b)
        if (x == null || y == null) return x == null && y == null
        return x.freq == y.freq &&
            x.interval == y.interval &&
            x.byDay.toSet() == y.byDay.toSet() &&
            x.byMonthDay.toSet() == y.byMonthDay.toSet()
    }

    /** Editor presets, resolved against the event's own start date. */
    fun preset(index: Int, start: Long, allDay: Boolean, weekStart: Int): String? {
        val date = if (allDay) LocalDate.ofInstant(Instant.ofEpochMilli(start), ZoneOffset.UTC)
        else LocalDate.ofInstant(Instant.ofEpochMilli(start), ZoneId.systemDefault())
        return when (index) {
            0 -> null
            1 -> RecurrenceSpec(RecurrenceSpec.Freq.DAILY, weekStart = weekStart).toRule(allDay)
            2 -> RecurrenceSpec(
                RecurrenceSpec.Freq.WEEKLY,
                byDay = listOf(date.dayOfWeek),
                weekStart = weekStart,
            ).toRule(allDay)

            3 -> RecurrenceSpec(
                RecurrenceSpec.Freq.MONTHLY,
                byMonthDay = listOf(date.dayOfMonth),
                weekStart = weekStart,
            ).toRule(allDay)

            4 -> RecurrenceSpec(
                RecurrenceSpec.Freq.YEARLY,
                byMonthDay = listOf(date.dayOfMonth),
                weekStart = weekStart,
            ).toRule(allDay)

            5 -> RecurrenceSpec(
                RecurrenceSpec.Freq.WEEKLY,
                byDay = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                weekStart = weekStart,
            ).toRule(allDay)

            else -> null
        }
    }

    val presetLabels = listOf(
        "Does not repeat",
        "Every day",
        "Every week",
        "Every month",
        "Every year",
        "Every weekday",
        "Custom…",
    )
}

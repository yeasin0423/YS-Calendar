package com.ys.calendar.data

import com.ys.calendar.domain.RecurrenceSpec
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * RRULE expansion for the built-in store.
 *
 * Android's Calendar Provider expands recurrence itself and hands the app an
 * Instances table, which is why nothing in the provider path needs this. The
 * local store has no Instances table, so the subset of RFC 5545 that
 * [com.ys.calendar.domain.RecurrenceSpec] can produce is expanded here:
 * FREQ, INTERVAL, BYDAY, BYMONTHDAY, COUNT and UNTIL.
 *
 * Deliberately not a general RRULE engine. Anything it does not understand
 * (BYSETPOS, BYWEEKNO, EXDATE, RDATE) is ignored rather than guessed at, and the
 * provider path — which does understand them — is used whenever it is available.
 */
object RecurrenceExpander {

    /** Guards against a rule that never reaches the window (a COUNT-less daily from 1990). */
    private const val MAX_PERIODS = 4_000
    private const val MAX_OCCURRENCES = 2_000

    /**
     * Start instants of one event that overlap `[from, to)`.
     *
     * [dtStart] is the first occurrence, [duration] the length of each one, and
     * [allDay] events are computed in UTC because that is how their midnight is
     * stored.
     */
    fun expand(
        dtStart: Long,
        duration: Long,
        allDay: Boolean,
        timeZone: String?,
        rrule: String?,
        from: Long,
        to: Long,
    ): List<Long> {
        val span = duration.coerceAtLeast(1L)
        val spec = RecurrenceSpec.parse(rrule)
        if (spec == null) {
            return if (dtStart < to && dtStart + span > from) listOf(dtStart) else emptyList()
        }

        val zone: ZoneId = if (allDay) {
            ZoneOffset.UTC
        } else {
            runCatching { ZoneId.of(timeZone ?: "") }.getOrDefault(ZoneId.systemDefault())
        }
        val first = Instant.ofEpochMilli(dtStart).atZone(zone)
        val until = spec.until
        val out = ArrayList<Long>()

        // A COUNT rule is counted from the first occurrence, so it cannot skip
        // ahead; everything else starts as close to the window as arithmetic allows.
        val skip = if (spec.count == null) periodsBefore(spec, first, from) else 0
        var emitted = 0
        var period = skip
        var done = false
        var guard = 0

        while (!done && guard < MAX_PERIODS) {
            guard++
            for (candidate in candidates(spec, first, period)) {
                if (candidate.isBefore(first)) continue
                val millis = candidate.toInstant().toEpochMilli()
                if (until != null && millis > until) { done = true; break }
                emitted++
                if (spec.count != null && emitted > spec.count) { done = true; break }
                if (millis >= to) { done = true; break }
                if (millis + span > from) out.add(millis)
                if (out.size >= MAX_OCCURRENCES) { done = true; break }
            }
            period++
        }
        return out
    }

    /**
     * How many whole periods sit between the first occurrence and [from], so a
     * rule that started years ago is not walked one period at a time. Only valid
     * when the rule has no COUNT, because skipping periods would skip occurrences
     * that the count is supposed to include.
     */
    private fun periodsBefore(spec: RecurrenceSpec, first: ZonedDateTime, from: Long): Int {
        if (from <= first.toInstant().toEpochMilli()) return 0
        val target = Instant.ofEpochMilli(from).atZone(first.zone)
        val raw = when (spec.freq) {
            RecurrenceSpec.Freq.DAILY -> ChronoUnit.DAYS.between(first.toLocalDate(), target.toLocalDate())
            RecurrenceSpec.Freq.WEEKLY -> ChronoUnit.WEEKS.between(first.toLocalDate(), target.toLocalDate())
            RecurrenceSpec.Freq.MONTHLY -> ChronoUnit.MONTHS.between(first, target)
            RecurrenceSpec.Freq.YEARLY -> ChronoUnit.YEARS.between(first, target)
        }
        val step = spec.interval.coerceAtLeast(1)
        // Two periods of margin: an occurrence that started before the window can
        // still overlap it, and for a weekly rule that is a week of slack.
        return ((raw / step) - 2).coerceAtLeast(0).toInt()
    }

    private fun candidates(spec: RecurrenceSpec, first: ZonedDateTime, period: Int): List<ZonedDateTime> {
        val step = spec.interval.coerceAtLeast(1).toLong() * period
        return when (spec.freq) {
            RecurrenceSpec.Freq.DAILY -> listOf(first.plusDays(step))

            RecurrenceSpec.Freq.WEEKLY -> {
                if (spec.byDay.isEmpty()) {
                    listOf(first.plusWeeks(step))
                } else {
                    val weekStartDay = DayOfWeek.of(if (spec.weekStart == 0) 7 else spec.weekStart)
                    val weekStart = first.toLocalDate()
                        .with(TemporalAdjusters.previousOrSame(weekStartDay))
                        .plusWeeks(step)
                    val time = first.toLocalTime()
                    spec.byDay
                        .map { dow ->
                            weekStart.plusDays(offset(weekStartDay, dow).toLong())
                                .atTime(time).atZone(first.zone)
                        }
                        .sorted()
                }
            }

            RecurrenceSpec.Freq.MONTHLY -> {
                val base = first.plusMonths(step)
                if (spec.byMonthDay.isEmpty()) {
                    listOf(base)
                } else {
                    spec.byMonthDay
                        .map { day -> base.withDayOfMonth(day.coerceIn(1, base.toLocalDate().lengthOfMonth())) }
                        .sorted()
                }
            }

            RecurrenceSpec.Freq.YEARLY -> {
                val base = first.plusYears(step)
                if (spec.byMonthDay.isEmpty()) {
                    listOf(base)
                } else {
                    spec.byMonthDay
                        .map { day -> base.withDayOfMonth(day.coerceIn(1, base.toLocalDate().lengthOfMonth())) }
                        .sorted()
                }
            }
        }
    }

    private fun offset(from: DayOfWeek, to: DayOfWeek): Int = (to.value - from.value + 7) % 7
}

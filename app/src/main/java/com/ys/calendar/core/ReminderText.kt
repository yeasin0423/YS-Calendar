package com.ys.calendar.core

/**
 * One place that turns a reminder offset in minutes into words.
 *
 * The editor, the settings screen and the notification body all describe the
 * same number, and they used to do it three different ways: the editor said
 * "1 hour before", the settings screen said "60 minutes before" and the
 * notification said "in 1 h". With custom offsets (7, 13, 36 minutes) the
 * arithmetic branches in each of them got visibly wrong, so it lives here now.
 */
object ReminderText {

    /** "At time of event", "7 minutes before", "1 hour 30 minutes before". */
    fun before(minutes: Int): String {
        if (minutes <= 0) return "At time of event"
        val parts = buildList {
            val days = minutes / 1440
            val hours = (minutes % 1440) / 60
            val mins = minutes % 60
            if (days > 0) add(count(days, "day"))
            if (hours > 0) add(count(hours, "hour"))
            if (mins > 0) add(count(mins, "minute"))
        }
        return parts.joinToString(" ") + " before"
    }

    /** "at the start", "in 7 min", "in 1 h 30 min" — the notification needs it short. */
    fun inShort(minutes: Int): String {
        if (minutes <= 0) return "now"
        val days = minutes / 1440
        val hours = (minutes % 1440) / 60
        val mins = minutes % 60
        val parts = buildList {
            if (days > 0) add("${days}d")
            if (hours > 0) add("${hours}h")
            if (mins > 0) add("${mins}m")
        }
        return "in " + parts.joinToString(" ")
    }

    /** Compact form for the settings summary: "1 h 30 min", "45 min", "2 days". */
    fun duration(minutes: Int): String {
        if (minutes <= 0) return "At time of event"
        val days = minutes / 1440
        val hours = (minutes % 1440) / 60
        val mins = minutes % 60
        return buildList {
            if (days > 0) add(if (days == 1) "1 day" else "$days days")
            if (hours > 0) add(if (hours == 1) "1 hour" else "$hours hours")
            if (mins > 0) add(if (mins == 1) "1 minute" else "$mins minutes")
        }.joinToString(" ")
    }

    private fun count(n: Int, unit: String) = if (n == 1) "1 $unit" else "$n ${unit}s"
}

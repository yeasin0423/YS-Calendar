package com.ys.calendar.data

import android.provider.CalendarContract
import androidx.compose.runtime.Immutable

/** A calendar row as the UI needs it. */
@Immutable
data class CalendarInfo(
    val id: Long,
    val name: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
    val visible: Boolean,
    val syncable: Boolean,
    val isPrimary: Boolean,
    val accessLevel: Int,
    val owner: String,
    val timeZone: String,
) {
    val canWrite: Boolean get() = accessLevel >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
    val isLocal: Boolean get() = accountType == CalendarContract.ACCOUNT_TYPE_LOCAL
    val accountLabel: String
        get() = if (isLocal) "On this device" else accountName.ifBlank { accountType }
}

/** One occurrence on screen — a provider instance, or a computed holiday. */
@Immutable
data class EventItem(
    val key: String,
    val eventId: Long,
    val calendarId: Long,
    val calendarName: String,
    val title: String,
    val location: String?,
    val start: Long,
    val end: Long,
    val allDay: Boolean,
    val color: Int,
    val rrule: String?,
    val timeZone: String?,
    val selfStatus: Int = CalendarContract.Attendees.ATTENDEE_STATUS_NONE,
    val isHoliday: Boolean = false,
    val readOnly: Boolean = false,
) {
    val isRecurring: Boolean get() = !rrule.isNullOrBlank()
    val duration: Long get() = (end - start).coerceAtLeast(0L)
}

data class ReminderSpec(
    val minutes: Int,
    val method: Int = CalendarContract.Reminders.METHOD_ALERT,
)

data class Guest(
    val name: String,
    val email: String,
    val status: Int = CalendarContract.Attendees.ATTENDEE_STATUS_NONE,
    val isOrganizer: Boolean = false,
)

data class EventDraft(
    val id: Long = 0L,
    val calendarId: Long,
    val title: String = "",
    val location: String = "",
    val description: String = "",
    val allDay: Boolean = false,
    val start: Long = 0L,
    val end: Long = 0L,
    val timeZone: String = java.util.TimeZone.getDefault().id,
    val rrule: String? = null,
    val reminders: List<ReminderSpec> = emptyList(),
    val guests: List<Guest> = emptyList(),
    val availability: Int = CalendarContract.Events.AVAILABILITY_BUSY,
    val accessLevel: Int = CalendarContract.Events.ACCESS_DEFAULT,
    val organizer: String? = null,
    val originalId: Long? = null,
    val originalInstanceTime: Long? = null,
    val originalSyncId: String? = null,
    val selfStatus: Int = CalendarContract.Attendees.ATTENDEE_STATUS_NONE,
) {
    val isNew: Boolean get() = id == 0L
}

enum class SaveScope { ALL, THIS }

enum class DeleteScope { THIS, THIS_AND_FOLLOWING, ALL }

/** A calendar account that owns at least one calendar. */
data class CalendarAccount(
    val name: String,
    val type: String,
    val calendarCount: Int,
) {
    val isLocal: Boolean get() = type == CalendarContract.ACCOUNT_TYPE_LOCAL
    val label: String get() = if (isLocal) "On this device" else name
}

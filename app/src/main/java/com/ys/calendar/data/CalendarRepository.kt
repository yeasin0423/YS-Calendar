package com.ys.calendar.data

import android.Manifest
import android.accounts.Account
import android.accounts.AccountManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.provider.CalendarContract.Reminders
import android.util.Log
import androidx.core.content.ContextCompat
import com.ys.calendar.core.DateX
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

private const val TAG = "YsCalendar"

/**
 * What an event row cannot exist without, in the order the provider checks it.
 *
 * `CalendarProvider2.validateEventData()` rejects an insert that lacks any of
 * calendar_id, dtstart, dtend and event_timezone, and it rejects an event that
 * carries both dtend and duration. This list is the retry payload for
 * [CalendarRepository.insertEvent].
 */
private val REQUIRED_EVENT_COLUMNS = arrayOf(
    Events.CALENDAR_ID,
    Events.DTSTART,
    Events.DTEND,
    Events.ALL_DAY,
    Events.EVENT_TIMEZONE,
    Events.TITLE,
    Events.HAS_ALARM,
)

/**
 * The only place that talks to Android's Calendar Provider.
 *
 * Nothing is cached locally: the provider is the source of truth, which is what
 * makes YS Calendar interoperable with Etar, Google Calendar, Samsung Calendar
 * and anything else on the device. Recurrence expansion is delegated to the
 * provider's Instances table rather than reimplemented, so a rule written by
 * another app still renders correctly here.
 */
class CalendarRepository(private val context: Context) {

    private val resolver: ContentResolver get() = context.contentResolver

    /**
     * Used only when the system provider cannot be reached at all. See
     * [LocalCalendarStore] — a phone with a working provider never opens it.
     */
    private val local = LocalCalendarStore(context)

    /**
     * Whether `content://com.android.calendar` answers. Probed once per process:
     * if the provider is missing or disabled, every later call is short-circuited
     * to the built-in store instead of failing one query at a time.
     */
    private val providerAvailable: Boolean by lazy { probeProvider() }

    private fun probeProvider(): Boolean {
        // Without the runtime permission the query throws for the wrong reason,
        // so assume the normal path and let the permission gate deal with it.
        if (!hasCalendarPermission()) return true
        return runCatching {
            resolver.query(Calendars.CONTENT_URI, arrayOf(Calendars._ID), null, null, null)?.use { true } ?: false
        }.getOrDefault(false)
    }

    /** True when the built-in store is carrying the app. */
    val usingLocalStore: Boolean get() = !providerAvailable

    fun hasPermission(): Boolean = hasCalendarPermission() || !providerAvailable

    private fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    // ------------------------------------------------------------- calendars

    suspend fun calendars(): List<CalendarInfo> = withContext(Dispatchers.IO) {
        if (!providerAvailable) local.calendars() else queryCalendars()
    }

    /** Blocking body of [calendars]; every caller is already off the main thread. */
    private fun queryCalendars(): List<CalendarInfo> {
        val projection = arrayOf(
            Calendars._ID,
            Calendars.CALENDAR_DISPLAY_NAME,
            Calendars.ACCOUNT_NAME,
            Calendars.ACCOUNT_TYPE,
            Calendars.CALENDAR_COLOR,
            Calendars.VISIBLE,
            Calendars.SYNC_EVENTS,
            Calendars.IS_PRIMARY,
            Calendars.CALENDAR_ACCESS_LEVEL,
            Calendars.OWNER_ACCOUNT,
            Calendars.CALENDAR_TIME_ZONE,
        )
        val out = mutableListOf<CalendarInfo>()
        runCatching {
            resolver.query(
                Calendars.CONTENT_URI, projection, null, null,
                "${Calendars.ACCOUNT_TYPE} ASC, ${Calendars.CALENDAR_DISPLAY_NAME} COLLATE NOCASE ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    out += CalendarInfo(
                        id = c.getLong(0),
                        name = c.getString(1) ?: "Calendar",
                        accountName = c.getString(2) ?: "",
                        accountType = c.getString(3) ?: "",
                        color = c.getInt(4),
                        visible = c.getInt(5) == 1,
                        syncable = c.getInt(6) == 1,
                        isPrimary = !c.isNull(7) && c.getInt(7) == 1,
                        accessLevel = c.getInt(8),
                        owner = c.getString(9) ?: "",
                        timeZone = c.getString(10) ?: TimeZone.getDefault().id,
                    )
                }
            }
        }
        return out
    }

    suspend fun accounts(): List<CalendarAccount> = calendars()
        .groupBy { it.accountType to it.accountName }
        .map { (key, list) -> CalendarAccount(key.second, key.first, list.size) }
        .sortedWith(compareBy({ !it.isLocal }, { it.name.lowercase() }))

    suspend fun setCalendarVisible(calendarId: Long, visible: Boolean) = withContext(Dispatchers.IO) {
        if (!providerAvailable) {
            local.setVisible(calendarId, visible)
            return@withContext
        }
        runCatching {
            val values = ContentValues().apply { put(Calendars.VISIBLE, if (visible) 1 else 0) }
            resolver.update(
                ContentUris.withAppendedId(Calendars.CONTENT_URI, calendarId), values, null, null,
            )
        }
        Unit
    }

    /**
     * Guarantees the device has somewhere to write. If the phone has no writable
     * calendar at all (a fresh install with no account), a local one is created
     * through the sync-adapter entry point, exactly like the AOSP calendar does.
     */
    suspend fun ensureWritableCalendar(): Long? = withContext(Dispatchers.IO) {
        if (!providerAvailable) return@withContext local.ensureCalendar()
        queryCalendars().firstOrNull { it.canWrite }?.id ?: createLocalCalendar()
    }

    /** Blocking body of [ensureWritableCalendar]. */
    private fun createLocalCalendar(): Long? {
        val existing = queryCalendars().firstOrNull { it.canWrite }
        if (existing != null) return existing.id
        return runCatching {
            val account = CalendarAccount("local", CalendarContract.ACCOUNT_TYPE_LOCAL, 0)
            val uri = Calendars.CONTENT_URI.buildUpon()
                .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(Calendars.ACCOUNT_NAME, account.name)
                .appendQueryParameter(Calendars.ACCOUNT_TYPE, account.type)
                .build()
            val values = ContentValues().apply {
                put(Calendars.ACCOUNT_NAME, account.name)
                put(Calendars.ACCOUNT_TYPE, account.type)
                put(Calendars.NAME, "YS Calendar")
                put(Calendars.CALENDAR_DISPLAY_NAME, "My calendar")
                put(Calendars.CALENDAR_COLOR, 0xFF3482FF.toInt())
                put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
                put(Calendars.OWNER_ACCOUNT, account.name)
                put(Calendars.VISIBLE, 1)
                put(Calendars.SYNC_EVENTS, 1)
                put(Calendars.CALENDAR_TIME_ZONE, TimeZone.getDefault().id)
            }
            resolver.insert(uri, values)?.let { ContentUris.parseId(it) }
        }.onFailure {
            // The "no account signed in" path. If this fails the device has no
            // writable calendar and no way to make one, and the user will see the
            // save error with the provider's own message.
            Log.e(TAG, "could not create a local calendar in the provider", it)
        }.getOrNull()
    }

    /** Asks the owning sync adapter to run now (Google, Exchange, DAVx5, ...). */    fun requestSync(account: CalendarAccount) {
        if (account.isLocal) return
        runCatching {
            val acc = Account(account.name, account.type)
            ContentResolver.requestSync(acc, CalendarContract.AUTHORITY, android.os.Bundle().apply {
                putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
            })
        }
    }

    fun isSyncEnabled(account: CalendarAccount): Boolean = runCatching {
        ContentResolver.getSyncAutomatically(
            Account(account.name, account.type), CalendarContract.AUTHORITY,
        )
    }.getOrDefault(false)

    fun setSyncEnabled(account: CalendarAccount, enabled: Boolean) {
        if (account.isLocal) return
        runCatching {
            val acc = Account(account.name, account.type)
            ContentResolver.setSyncAutomatically(acc, CalendarContract.AUTHORITY, enabled)
            if (enabled) ContentResolver.setIsSyncable(acc, CalendarContract.AUTHORITY, 1)
        }
    }

    /** Google accounts present on the device that have no calendar yet. */
    fun googleAccountsWithoutCalendar(): List<CalendarAccount> = runCatching {
        val am = AccountManager.get(context)
        @Suppress("DEPRECATION")
        am.getAccountsByType("com.google").map { CalendarAccount(it.name, it.type, 0) }
    }.getOrDefault(emptyList())

    // ------------------------------------------------------------- instances

    /**
     * Occurrences overlapping [start, end), for the given calendars. All-day
     * events are returned with UTC-midnight bounds, which is how the provider
     * stores them.
     */
    suspend fun instances(
        start: Long,
        end: Long,
        calendarIds: Collection<Long>,
        includeDeclined: Boolean = false,
    ): List<EventItem> = withContext(Dispatchers.IO) {
        if (calendarIds.isEmpty()) return@withContext emptyList()
        if (!providerAvailable) {
            return@withContext runCatching {
                local.instances(start, end, calendarIds, includeDeclined)
            }.getOrDefault(emptyList())
        }
        val uri = Instances.CONTENT_URI.buildUpon()
            .appendPath(start.toString())
            .appendPath(end.toString())
            .build()
        val projection = arrayOf(
            Instances.EVENT_ID,
            Instances.BEGIN,
            Instances.END,
            Instances.TITLE,
            Instances.ALL_DAY,
            Instances.CALENDAR_ID,
            Instances.RRULE,
            Instances.EVENT_LOCATION,
            Instances.SELF_ATTENDEE_STATUS,
            Instances.EVENT_TIMEZONE,
            Instances.STATUS,
        )
        val ids = calendarIds.joinToString(",") { it.toString() }
        val selection = buildString {
            append("${Instances.CALENDAR_ID} IN ($ids)")
            append(" AND ${Instances.STATUS} != ${Events.STATUS_CANCELED}")
            if (!includeDeclined) {
                append(" AND (${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED}")
                append(" OR ${Instances.SELF_ATTENDEE_STATUS} IS NULL)")
            }
        }
        val out = mutableListOf<EventItem>()
        runCatching {
            resolver.query(uri, projection, selection, null, "${Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext()) {
                    val eventId = c.getLong(0)
                    val begin = c.getLong(1)
                    val finish = if (c.isNull(2)) begin else c.getLong(2)
                    val allDay = c.getInt(4) == 1
                    out += EventItem(
                        key = "$eventId:$begin",
                        eventId = eventId,
                        calendarId = c.getLong(5),
                        calendarName = "",
                        title = c.getString(3)?.takeIf { it.isNotBlank() } ?: "(No title)",
                        location = c.getString(7),
                        start = begin,
                        end = finish,
                        allDay = allDay,
                        color = 0,
                        rrule = c.getString(6),
                        timeZone = c.getString(9),
                        selfStatus = if (c.isNull(8)) Attendees.ATTENDEE_STATUS_NONE else c.getInt(8),
                    )
                }
            }
        }
        if (out.isEmpty()) {
            android.util.Log.d("CalendarRepo", "no instances between $start and $end")
        }
        out
    }

    suspend fun event(id: Long): EventDraft? = withContext(Dispatchers.IO) {
        if (!providerAvailable) return@withContext runCatching { local.event(id) }.getOrNull()
        val projection = arrayOf(
            Events._ID, Events.CALENDAR_ID, Events.TITLE, Events.EVENT_LOCATION,
            Events.DESCRIPTION, Events.DTSTART, Events.DTEND, Events.DURATION,
            Events.ALL_DAY, Events.EVENT_TIMEZONE, Events.RRULE, Events.AVAILABILITY,
            Events.ORGANIZER, Events.ORIGINAL_ID, Events.ORIGINAL_INSTANCE_TIME,
            Events.ORIGINAL_SYNC_ID, Events.SELF_ATTENDEE_STATUS, Events.STATUS,
            Events.ACCESS_LEVEL,
        )
        runCatching {
            resolver.query(
                ContentUris.withAppendedId(Events.CONTENT_URI, id),
                projection, null, null, null,
            )?.use { c ->
                if (!c.moveToFirst()) return@use null
                val allDay = c.getInt(8) == 1
                val dtEnd = if (c.isNull(6)) {
                    parseDuration(c.getLong(5), c.getString(7), allDay)
                } else c.getLong(6)
                EventDraft(
                    id = c.getLong(0),
                    calendarId = c.getLong(1),
                    title = c.getString(2) ?: "",
                    location = c.getString(3) ?: "",
                    description = c.getString(4) ?: "",
                    allDay = allDay,
                    start = c.getLong(5),
                    end = dtEnd,
                    timeZone = c.getString(9) ?: TimeZone.getDefault().id,
                    rrule = c.getString(10),
                    availability = if (c.isNull(11)) Events.AVAILABILITY_BUSY else c.getInt(11),
                    organizer = c.getString(12),
                    originalId = if (c.isNull(13)) null else c.getLong(13),
                    originalInstanceTime = if (c.isNull(14)) null else c.getLong(14),
                    originalSyncId = c.getString(15),
                    selfStatus = if (c.isNull(16)) Attendees.ATTENDEE_STATUS_NONE else c.getInt(16),
                    accessLevel = if (c.isNull(17)) Events.ACCESS_DEFAULT else c.getInt(17),
                )
            }
        }.getOrNull()
    }

    private fun parseDuration(dtStart: Long, duration: String?, allDay: Boolean): Long {
        if (duration.isNullOrBlank()) return dtStart + if (allDay) DateX.MILLIS_PER_DAY else 3_600_000L
        // RFC 2445 duration: P[n]W / P[n]D / PT[n]H[n]M
        val m = Regex("""P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?)?""").find(duration)
            ?: return dtStart + 3_600_000L
        val weeks = m.groupValues[1].toLongOrNull() ?: 0
        val days = m.groupValues[2].toLongOrNull() ?: 0
        val hours = m.groupValues[3].toLongOrNull() ?: 0
        val minutes = m.groupValues[4].toLongOrNull() ?: 0
        return dtStart + ((weeks * 7 + days) * 86_400 + hours * 3600 + minutes * 60) * 1000
    }

    suspend fun reminders(eventId: Long): List<ReminderSpec> = withContext(Dispatchers.IO) {
        if (!providerAvailable) return@withContext runCatching { local.reminders(eventId) }.getOrDefault(emptyList())
        val out = mutableListOf<ReminderSpec>()
        runCatching {
            resolver.query(
                Reminders.CONTENT_URI,
                arrayOf(Reminders.MINUTES, Reminders.METHOD),
                "${Reminders.EVENT_ID} = ?", arrayOf(eventId.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) {
                    if (!c.isNull(0)) out += ReminderSpec(c.getInt(0), c.getInt(1))
                }
            }
        }
        out.sortedBy { it.minutes }
    }

    suspend fun guests(eventId: Long): List<Guest> = withContext(Dispatchers.IO) {
        // Guests are an account concept: the built-in calendar has no server to
        // invite anyone to, so the list is simply empty rather than an error.
        if (!providerAvailable) return@withContext emptyList()
        val out = mutableListOf<Guest>()
        runCatching {
            resolver.query(
                Attendees.CONTENT_URI,
                arrayOf(Attendees.ATTENDEE_NAME, Attendees.ATTENDEE_EMAIL, Attendees.ATTENDEE_STATUS, Attendees.ATTENDEE_RELATIONSHIP),
                "${Attendees.EVENT_ID} = ?", arrayOf(eventId.toString()), null,
            )?.use { c ->
                while (c.moveToNext()) {
                    out += Guest(
                        name = c.getString(0) ?: c.getString(1) ?: "",
                        email = c.getString(1) ?: "",
                        status = c.getInt(2),
                        isOrganizer = c.getInt(3) == Attendees.RELATIONSHIP_ORGANIZER,
                    )
                }
            }
        }
        out
    }

    // ----------------------------------------------------------------- write

    suspend fun save(draft: EventDraft, scope: SaveScope): Long = withContext(Dispatchers.IO) {
        if (!providerAvailable) return@withContext local.save(draft, scope)
        if (draft.isNew) insertNew(draft) else updateExisting(draft, scope)
    }

    /**
     * A calendar id in a draft is only a hint.
     *
     * The list the editor was built from can be minutes old, and in that time an
     * account can be removed, a calendar deleted, or a calendar can turn out to
     * be read-only (CAL_ACCESS_READER). Writing into any of those throws out of
     * the provider with a message no user should have to read, so the target is
     * re-resolved here, once, before anything is written.
     */
    private fun writableCalendar(preferred: Long): Long {
        val all = queryCalendars()
        all.firstOrNull { it.id == preferred && it.canWrite }?.let { return it.id }
        all.firstOrNull { it.canWrite }?.let {
            Log.w(TAG, "calendar $preferred is gone or read-only, writing to ${it.id} instead")
            return it.id
        }
        return createLocalCalendar() ?: preferred
    }

    private fun insertNew(draft: EventDraft): Long {
        val values = baseValues(draft, writableCalendar(draft.calendarId))
        if (draft.originalId != null && draft.originalInstanceTime != null) {
            values.put(Events.ORIGINAL_ID, draft.originalId)
            values.put(Events.ORIGINAL_INSTANCE_TIME, draft.originalInstanceTime)
            values.put(Events.STATUS, Events.STATUS_CONFIRMED)
        }
        val id = insertEvent(values)
        writeExtras(id, draft)
        return id
    }

    private fun updateExisting(draft: EventDraft, scope: SaveScope): Long {
        val calendarId = writableCalendar(draft.calendarId)
        if (scope == SaveScope.ALL) {
            val values = baseValues(draft, calendarId)
            val rows = resolver.update(
                ContentUris.withAppendedId(Events.CONTENT_URI, draft.id), values, null, null,
            )
            if (rows == 0) {
                // The row is gone — another app deleted it while the editor was
                // open. Re-create it rather than losing what was typed.
                Log.w(TAG, "event ${draft.id} no longer exists, inserting it again")
                val id = insertEvent(values)
                writeExtras(id, draft)
                return id
            }
            writeExtras(draft.id, draft)
            return draft.id
        }
        // "Only this event": keep the series and store an override row.
        val values = baseValues(draft, calendarId)
        values.put(Events.ORIGINAL_ID, draft.originalId ?: draft.id)
        values.put(Events.ORIGINAL_INSTANCE_TIME, draft.originalInstanceTime ?: draft.start)
        draft.originalSyncId?.let { values.put(Events.ORIGINAL_SYNC_ID, it) }
        values.put(Events.STATUS, Events.STATUS_CONFIRMED)
        val id = insertEvent(values)
        writeExtras(id, draft)
        return id
    }

    /**
     * Inserts the event; if the provider rejects the full row, retries with only
     * the columns the contract requires, then re-applies the rest by update.
     *
     * The AOSP provider accepts everything [baseValues] writes. Other builds
     * (Samsung's is the one that matters here) have been seen to refuse some
     * optional columns from a non-sync-adapter caller, and the only thing the
     * user sees is "could not save". Losing a description is better than losing
     * the event, and the rejected columns are re-applied immediately after.
     */
    private fun insertEvent(values: ContentValues): Long {
        try {
            val uri = resolver.insert(Events.CONTENT_URI, values)
                ?: throw IllegalStateException("the provider returned no row")
            return ContentUris.parseId(uri)
        } catch (e: Exception) {
            Log.e(TAG, "event insert rejected, retrying with required columns only", e)
        }

        val minimal = ContentValues()
        for (key in REQUIRED_EVENT_COLUMNS) {
            when (val v = values.get(key)) {
                null -> Unit
                is Long -> minimal.put(key, v)
                is Int -> minimal.put(key, v)
                is String -> minimal.put(key, v)
                else -> minimal.put(key, v.toString())
            }
        }
        val uri = resolver.insert(Events.CONTENT_URI, minimal)
            ?: throw IllegalStateException("the provider rejected the event")

        val id = ContentUris.parseId(uri)
        val rest = ContentValues(values).apply { REQUIRED_EVENT_COLUMNS.forEach { remove(it) } }
        if (rest.size() > 0) {
            runCatching {
                resolver.update(
                    ContentUris.withAppendedId(Events.CONTENT_URI, id), rest, null, null,
                )
            }.onFailure { Log.w(TAG, "optional columns not applied after fallback", it) }
        }
        return id
    }

    /** Reminders and guests are never allowed to fail the event itself. */
    private fun writeExtras(eventId: Long, draft: EventDraft) {
        runCatching { writeReminders(eventId, draft.reminders) }
            .onFailure { Log.w(TAG, "reminders not written for $eventId", it) }
        runCatching { writeGuests(eventId, draft.guests) }
            .onFailure { Log.w(TAG, "guests not written for $eventId", it) }
    }

    private fun baseValues(draft: EventDraft, calendarId: Long): ContentValues {
        val zone = if (draft.allDay) ZoneOffset.UTC else runCatching {
            ZoneId.of(draft.timeZone)
        }.getOrDefault(ZoneId.systemDefault())

        val start = if (draft.allDay) {
            LocalDate.ofInstant(java.time.Instant.ofEpochMilli(draft.start), DateX.zone())
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else draft.start
        var end = if (draft.allDay) {
            LocalDate.ofInstant(java.time.Instant.ofEpochMilli(draft.end), DateX.zone())
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else draft.end
        if (end <= start) end = start + if (draft.allDay) DateX.MILLIS_PER_DAY else 3_600_000L

        return ContentValues().apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.TITLE, draft.title.ifBlank { "(No title)" })
            put(Events.EVENT_LOCATION, draft.location)
            put(Events.DESCRIPTION, draft.description)
            put(Events.DTSTART, start)
            put(Events.DTEND, end)
            put(Events.ALL_DAY, if (draft.allDay) 1 else 0)
            put(Events.EVENT_TIMEZONE, if (draft.allDay) "UTC" else zone.id)
            put(Events.EVENT_END_TIMEZONE, if (draft.allDay) "UTC" else zone.id)
            // A null rrule must not become an empty string: the provider treats
            // "" as a rule and some builds reject it.
            if (!draft.rrule.isNullOrBlank()) put(Events.RRULE, draft.rrule)
            put(Events.AVAILABILITY, draft.availability)
            put(Events.ACCESS_LEVEL, draft.accessLevel)
            put(Events.STATUS, Events.STATUS_CONFIRMED)
            put(Events.HAS_ALARM, if (draft.reminders.isNotEmpty()) 1 else 0)
            if (draft.guests.isNotEmpty()) {
                put(Events.HAS_ATTENDEE_DATA, 1)
                put(Events.SELF_ATTENDEE_STATUS, draft.selfStatus)
            }
        }
    }

    private fun writeReminders(eventId: Long, reminders: List<ReminderSpec>) {
        resolver.delete(Reminders.CONTENT_URI, "${Reminders.EVENT_ID} = ?", arrayOf(eventId.toString()))
        reminders.forEach { r ->
            runCatching {
                resolver.insert(Reminders.CONTENT_URI, ContentValues().apply {
                    put(Reminders.EVENT_ID, eventId)
                    put(Reminders.MINUTES, r.minutes)
                    put(Reminders.METHOD, r.method)
                })
            }
        }
    }

    private fun writeGuests(eventId: Long, guests: List<Guest>) {
        if (guests.isEmpty()) return
        guests.forEach { g ->
            if (g.email.isBlank()) return@forEach
            runCatching {
                resolver.insert(Attendees.CONTENT_URI, ContentValues().apply {
                    put(Attendees.EVENT_ID, eventId)
                    put(Attendees.ATTENDEE_NAME, g.name)
                    put(Attendees.ATTENDEE_EMAIL, g.email)
                    put(Attendees.ATTENDEE_RELATIONSHIP, if (g.isOrganizer) Attendees.RELATIONSHIP_ORGANIZER else Attendees.RELATIONSHIP_ATTENDEE)
                    put(Attendees.ATTENDEE_TYPE, Attendees.TYPE_REQUIRED)
                    put(Attendees.ATTENDEE_STATUS, Attendees.ATTENDEE_STATUS_INVITED)
                })
            }
        }
    }

    suspend fun delete(draft: EventDraft, scope: DeleteScope, instanceStart: Long) =
        withContext(Dispatchers.IO) {
            if (!providerAvailable) {
                local.delete(draft, scope, instanceStart)
                return@withContext
            }
            when (scope) {
                DeleteScope.ALL -> {
                    resolver.delete(
                        Events.CONTENT_URI, "${Events.ORIGINAL_ID} = ?", arrayOf(draft.id.toString()),
                    )
                    resolver.delete(
                        ContentUris.withAppendedId(Events.CONTENT_URI, draft.id), null, null,
                    )
                }

                DeleteScope.THIS -> {
                    val values = ContentValues().apply {
                        put(Events.CALENDAR_ID, draft.calendarId)
                        put(Events.TITLE, draft.title)
                        put(Events.DTSTART, instanceStart)
                        put(Events.DTEND, instanceStart + 1)
                        put(Events.ALL_DAY, if (draft.allDay) 1 else 0)
                        put(Events.EVENT_TIMEZONE, if (draft.allDay) "UTC" else draft.timeZone)
                        put(Events.ORIGINAL_ID, draft.originalId ?: draft.id)
                        put(Events.ORIGINAL_INSTANCE_TIME, instanceStart)
                        draft.originalSyncId?.let { put(Events.ORIGINAL_SYNC_ID, it) }
                        put(Events.STATUS, Events.STATUS_CANCELED)
                    }
                    resolver.insert(Events.CONTENT_URI, values)
                }

                DeleteScope.THIS_AND_FOLLOWING -> {
                    val until = instanceStart - 1000L
                    val newRule = com.ys.calendar.domain.Recurrence.truncate(draft.rrule, until)
                    resolver.update(
                        ContentUris.withAppendedId(Events.CONTENT_URI, draft.id),
                        ContentValues().apply {
                            put(Events.RRULE, newRule)
                            put(Events.DIRTY, 1)
                        },
                        null, null,
                    )
                    resolver.delete(
                        Events.CONTENT_URI,
                        "${Events.ORIGINAL_ID} = ? AND ${Events.ORIGINAL_INSTANCE_TIME} >= ?",
                        arrayOf(draft.id.toString(), instanceStart.toString()),
                    )
                }
            }
        }

    // ---------------------------------------------------------------- search

    suspend fun search(query: String): List<EventItem> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        if (!providerAvailable) return@withContext runCatching { local.search(query) }.getOrDefault(emptyList())
        val like = "%${query.trim()}%"
        val projection = arrayOf(
            Events._ID, Events.CALENDAR_ID, Events.TITLE, Events.EVENT_LOCATION,
            Events.DTSTART, Events.DTEND, Events.ALL_DAY, Events.RRULE, Events.EVENT_TIMEZONE,
        )
        val out = mutableListOf<EventItem>()
        runCatching {
            resolver.query(
                Events.CONTENT_URI,
                projection,
                "(${Events.TITLE} LIKE ? OR ${Events.EVENT_LOCATION} LIKE ? OR ${Events.DESCRIPTION} LIKE ?)" +
                    " AND ${Events.DELETED} = 0 AND ${Events.STATUS} != ${Events.STATUS_CANCELED}",
                arrayOf(like, like, like),
                "${Events.DTSTART} DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val start = c.getLong(4)
                    val end = if (c.isNull(5)) start + 3_600_000L else c.getLong(5)
                    out += EventItem(
                        key = "s:${c.getLong(0)}",
                        eventId = c.getLong(0),
                        calendarId = c.getLong(1),
                        calendarName = "",
                        title = c.getString(2) ?: "(No title)",
                        location = c.getString(3),
                        start = start,
                        end = end,
                        allDay = c.getInt(6) == 1,
                        color = 0,
                        rrule = c.getString(7),
                        timeZone = c.getString(8),
                    )
                }
            }
        }
        out
    }

    suspend fun setVisibleCalendars(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        ids.forEach { id -> setCalendarVisible(id, true) }
    }

    /**
     * First-run convenience only: if the device has calendars but every one of
     * them is hidden, show them all so the app does not open on an empty grid.
     * A user who deliberately hid some of them is left alone.
     */
    suspend fun revealAllCalendarsIfNothingVisible() = withContext(Dispatchers.IO) {
        val all = calendars()
        if (all.isNotEmpty() && all.none { it.visible }) {
            all.forEach { setCalendarVisible(it.id, true) }
        }
    }
}

internal fun Cursor.longOr(index: Int, fallback: Long = 0L): Long =
    if (isNull(index)) fallback else getLong(index)

internal fun Cursor.intOr(index: Int, fallback: Int = 0): Int =
    if (isNull(index)) fallback else getInt(index)

internal fun Uri.withId(id: Long): Uri = ContentUris.withAppendedId(this, id)

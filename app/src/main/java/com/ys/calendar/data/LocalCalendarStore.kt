package com.ys.calendar.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import com.ys.calendar.core.DateX
import com.ys.calendar.domain.Recurrence
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * A calendar that belongs to this app, for devices where the system Calendar
 * Provider cannot be used at all.
 *
 * The provider is the right place for calendar data: it is what makes an event
 * written here visible in Etar, Google Calendar and Samsung Calendar, and it is
 * what [CalendarRepository] uses whenever it can. But it is a system app, and on
 * a de-Googled or stripped ROM it may be missing, disabled, or refuse every
 * write. Before this class, that meant an empty screen and "could not save the
 * event" with no way forward.
 *
 * So: same shapes, same rows, one SQLite file in the app's own storage. It is
 * only opened when [CalendarRepository] has established that the provider is not
 * usable — an ordinary phone never touches it.
 */
class LocalCalendarStore(context: Context) {

    companion object {
        /** The single calendar this store creates. */
        const val CALENDAR_ID = 1L
        private const val DB_NAME = "ys_calendar_local.db"
        private const val DB_VERSION = 1
        private const val DEFAULT_COLOR = 0xFF3482FF.toInt()
    }

    private val helper = Helper(context.applicationContext)

    // ------------------------------------------------------------- calendars

    /** Creates the local calendar if this is the first run. Returns its id. */
    fun ensureCalendar(): Long {
        val db = helper.writableDatabase
        val exists = db.rawQuery("SELECT _id FROM calendars WHERE _id = ?", arrayOf(CALENDAR_ID.toString()))
            .use { it.moveToFirst() }
        if (exists) return CALENDAR_ID
        val values = ContentValues().apply {
            put("_id", CALENDAR_ID)
            put("name", "My calendar")
            put("color", DEFAULT_COLOR)
            put("visible", 1)
            put("access", CalendarContract.Calendars.CAL_ACCESS_OWNER)
        }
        db.insertWithOnConflict("calendars", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        return CALENDAR_ID
    }

    fun calendars(): List<CalendarInfo> {
        ensureCalendar()
        val out = mutableListOf<CalendarInfo>()
        helper.readableDatabase.rawQuery(
            "SELECT _id, name, color, visible, access FROM calendars ORDER BY _id",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out += CalendarInfo(
                    id = c.getLong(0),
                    name = c.getString(1) ?: "My calendar",
                    accountName = ACCOUNT_LOCAL,
                    accountType = CalendarContract.ACCOUNT_TYPE_LOCAL,
                    color = c.getInt(2),
                    visible = c.getInt(3) == 1,
                    syncable = false,
                    isPrimary = true,
                    accessLevel = c.getInt(4),
                    owner = ACCOUNT_LOCAL,
                    timeZone = TimeZone.getDefault().id,
                )
            }
        }
        return out
    }

    fun setVisible(id: Long, visible: Boolean) {
        helper.writableDatabase.update(
            "calendars",
            ContentValues().apply { put("visible", if (visible) 1 else 0) },
            "_id = ?",
            arrayOf(id.toString()),
        )
    }

    // ------------------------------------------------------------- instances

    fun instances(
        start: Long,
        end: Long,
        calendarIds: Collection<Long>,
        includeDeclined: Boolean,
    ): List<EventItem> {
        if (calendarIds.isEmpty()) return emptyList()
        val ids = calendarIds.joinToString(",") { it.toString() }
        val rows = mutableListOf<Row>()
        helper.readableDatabase.rawQuery(
            "SELECT $COLUMNS FROM events WHERE calendar_id IN ($ids) ORDER BY dtstart",
            null,
        ).use { c -> while (c.moveToNext()) rows += Row(c) }

        val overrides = rows.filter { it.originalId != null }.groupBy { it.originalId!! }
        val out = mutableListOf<EventItem>()

        rows.filter { it.originalId == null }.forEach { row ->
            val suppressed = overrides[row.id].orEmpty().mapNotNull { it.originalInstanceTime }.toSet()
            val starts = RecurrenceExpander.expand(
                dtStart = row.dtStart,
                duration = row.dtEnd - row.dtStart,
                allDay = row.allDay,
                timeZone = row.timeZone,
                rrule = row.rrule,
                from = start,
                to = end,
            )
            starts.filter { it !in suppressed }.forEach { s -> out += row.toItem(s) }
        }

        // A detached occurrence ("this event only") is a row of its own.
        rows.filter { it.originalId != null && it.status != Events.STATUS_CANCELED }.forEach { row ->
            if (row.dtStart < end && row.dtEnd > start) out += row.toItem(row.dtStart)
        }

        return out.sortedBy { it.start }
    }

    // ------------------------------------------------------------------ read

    fun event(id: Long): EventDraft? {
        helper.readableDatabase.rawQuery(
            "SELECT $COLUMNS FROM events WHERE _id = ?", arrayOf(id.toString()),
        ).use { c -> if (c.moveToFirst()) return Row(c).toDraft() }
        return null
    }

    fun reminders(eventId: Long): List<ReminderSpec> {
        val out = mutableListOf<ReminderSpec>()
        helper.readableDatabase.rawQuery(
            "SELECT minutes, method FROM reminders WHERE event_id = ? ORDER BY minutes",
            arrayOf(eventId.toString()),
        ).use { c ->
            while (c.moveToNext()) out += ReminderSpec(c.getInt(0), c.getInt(1))
        }
        return out
    }

    fun search(query: String): List<EventItem> {
        val like = "%${query.trim()}%"
        val out = mutableListOf<EventItem>()
        helper.readableDatabase.rawQuery(
            "SELECT $COLUMNS FROM events WHERE status != ? AND " +
                "(title LIKE ? OR location LIKE ? OR description LIKE ?) ORDER BY dtstart DESC LIMIT 200",
            arrayOf(Events.STATUS_CANCELED.toString(), like, like, like),
        ).use { c -> while (c.moveToNext()) out += Row(c).toItem(c.getLong(5)) }
        return out
    }

    // ----------------------------------------------------------------- write

    fun save(draft: EventDraft, scope: SaveScope): Long {
        val db = helper.writableDatabase
        val calendarId = if (draft.calendarId > 0) draft.calendarId else ensureCalendar()
        val values = draft.toValues(calendarId)

        val id = when {
            draft.isNew -> db.insertOrThrow("events", null, values)

            scope == SaveScope.ALL -> {
                val rows = db.update("events", values, "_id = ?", arrayOf(draft.id.toString()))
                if (rows == 0) db.insertOrThrow("events", null, values) else draft.id
            }

            // "Only this event": the series stays and the occurrence becomes a row
            // of its own, cancelled at the original position by original_instance_time.
            else -> {
                values.put("original_id", draft.originalId ?: draft.id)
                values.put("original_instance_time", draft.originalInstanceTime ?: draft.start)
                db.insertOrThrow("events", null, values)
            }
        }

        writeReminders(db, id, draft.reminders)
        return id
    }

    fun delete(draft: EventDraft, scope: DeleteScope, instanceStart: Long) {
        val db = helper.writableDatabase
        when (scope) {
            DeleteScope.ALL -> {
                db.delete("events", "original_id = ?", arrayOf(draft.id.toString()))
                db.delete("events", "_id = ?", arrayOf(draft.id.toString()))
                db.delete("reminders", "event_id = ?", arrayOf(draft.id.toString()))
            }

            DeleteScope.THIS -> {
                val values = draft.toValues(draft.calendarId)
                values.put("dtstart", instanceStart)
                values.put("dtend", instanceStart + 1)
                values.put("status", Events.STATUS_CANCELED)
                values.put("original_id", draft.originalId ?: draft.id)
                values.put("original_instance_time", instanceStart)
                values.putNull("rrule")
                db.insert("events", null, values)
            }

            DeleteScope.THIS_AND_FOLLOWING -> {
                db.update(
                    "events",
                    ContentValues().apply {
                        put("rrule", Recurrence.truncate(draft.rrule, instanceStart - 1000L))
                    },
                    "_id = ?",
                    arrayOf(draft.id.toString()),
                )
                db.delete(
                    "events",
                    "original_id = ? AND original_instance_time >= ?",
                    arrayOf(draft.id.toString(), instanceStart.toString()),
                )
            }
        }
    }

    private fun writeReminders(db: SQLiteDatabase, eventId: Long, reminders: List<ReminderSpec>) {
        db.delete("reminders", "event_id = ?", arrayOf(eventId.toString()))
        reminders.forEach { r ->
            db.insert("reminders", null, ContentValues().apply {
                put("event_id", eventId)
                put("minutes", r.minutes)
                put("method", r.method)
            })
        }
        db.update(
            "events",
            ContentValues().apply { put("has_alarm", if (reminders.isEmpty()) 0 else 1) },
            "_id = ?",
            arrayOf(eventId.toString()),
        )
    }

    // ------------------------------------------------------------------ rows

    private val COLUMNS =
        "_id, calendar_id, title, location, description, dtstart, dtend, all_day, " +
            "timezone, rrule, availability, status, original_id, original_instance_time"

    private class Row(c: Cursor) {
        val id = c.getLong(0)
        val calendarId = c.getLong(1)
        val title = c.getString(2) ?: ""
        val location = c.getString(3) ?: ""
        val description = c.getString(4) ?: ""
        val dtStart = c.getLong(5)
        val dtEnd = c.getLong(6)
        val allDay = c.getInt(7) == 1
        val timeZone = c.getString(8) ?: "UTC"
        val rrule = c.getString(9)
        val availability = c.getInt(10)
        val status = c.getInt(11)
        val originalId = if (c.isNull(12)) null else c.getLong(12)
        val originalInstanceTime = if (c.isNull(13)) null else c.getLong(13)

        fun toItem(start: Long) = EventItem(
            key = "$id:$start",
            eventId = id,
            calendarId = calendarId,
            calendarName = "",
            title = title.ifBlank { "(No title)" },
            location = location.takeIf { it.isNotBlank() },
            start = start,
            end = start + (dtEnd - dtStart),
            allDay = allDay,
            color = 0,
            rrule = rrule,
            timeZone = timeZone,
        )

        fun toDraft() = EventDraft(
            id = id,
            calendarId = calendarId,
            title = title,
            location = location,
            description = description,
            allDay = allDay,
            start = dtStart,
            end = dtEnd,
            timeZone = timeZone,
            rrule = rrule,
            availability = availability,
            originalId = originalId,
            originalInstanceTime = originalInstanceTime,
            accessLevel = Events.ACCESS_DEFAULT,
        )
    }

    private fun EventDraft.toValues(calendarId: Long): ContentValues {
        val zone = if (allDay) ZoneOffset.UTC else runCatching {
            ZoneId.of(timeZone)
        }.getOrDefault(ZoneId.systemDefault())

        val start = if (allDay) {
            LocalDate.ofInstant(Instant.ofEpochMilli(this.start), DateX.zone())
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else this.start
        var end = if (allDay) {
            LocalDate.ofInstant(Instant.ofEpochMilli(this.end), DateX.zone())
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else this.end
        if (end <= start) end = start + if (allDay) DateX.MILLIS_PER_DAY else 3_600_000L

        return ContentValues().apply {
            put("calendar_id", calendarId)
            put("title", title.ifBlank { "(No title)" })
            put("location", location)
            put("description", description)
            put("dtstart", start)
            put("dtend", end)
            put("all_day", if (allDay) 1 else 0)
            put("timezone", if (allDay) "UTC" else zone.id)
            if (rrule.isNullOrBlank()) putNull("rrule") else put("rrule", rrule)
            put("availability", availability)
            put("status", Events.STATUS_CONFIRMED)
            put("has_alarm", if (reminders.isEmpty()) 0 else 1)
        }
    }

    // ------------------------------------------------------------------ db

    private class Helper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE calendars (
                    _id INTEGER PRIMARY KEY,
                    name TEXT NOT NULL,
                    color INTEGER NOT NULL DEFAULT 0,
                    visible INTEGER NOT NULL DEFAULT 1,
                    access INTEGER NOT NULL DEFAULT 700
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE events (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    calendar_id INTEGER NOT NULL,
                    title TEXT,
                    location TEXT,
                    description TEXT,
                    dtstart INTEGER NOT NULL,
                    dtend INTEGER NOT NULL,
                    all_day INTEGER NOT NULL DEFAULT 0,
                    timezone TEXT,
                    rrule TEXT,
                    availability INTEGER NOT NULL DEFAULT 0,
                    status INTEGER NOT NULL DEFAULT 1,
                    original_id INTEGER,
                    original_instance_time INTEGER,
                    has_alarm INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE reminders (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    event_id INTEGER NOT NULL,
                    minutes INTEGER NOT NULL,
                    method INTEGER NOT NULL DEFAULT 1
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX events_start ON events (dtstart)")
            db.execSQL("CREATE INDEX events_calendar ON events (calendar_id)")
            db.execSQL("CREATE INDEX reminders_event ON reminders (event_id)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}

/** Account name used by the built-in calendar; also what the UI shows as "On this device". */
internal const val ACCOUNT_LOCAL = "local"

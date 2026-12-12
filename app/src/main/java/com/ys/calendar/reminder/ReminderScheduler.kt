package com.ys.calendar.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ys.calendar.core.DateX
import com.ys.calendar.data.CalendarRepository
import com.ys.calendar.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local reminder engine.
 *
 * Reminders are read from the Calendar Provider (so an alarm set by Google
 * Calendar or Etar shows up here too) and turned into exact AlarmManager
 * alarms for the next two weeks. Recurring events are expanded by the provider,
 * which means a weekly stand-up gets one alarm per occurrence rather than a
 * hand-rolled rule evaluator.
 */
object ReminderScheduler {

    private const val TAG = "Reminders"
    private const val HORIZON_DAYS = 14L
    private const val PREFS = "ys_reminders"
    private const val KEY_IDS = "scheduled_ids"

    fun enqueueReschedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "ys_reschedule_reminders",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ReminderWorker>().build(),
        )
    }

    suspend fun reschedule(context: Context) = withContext(Dispatchers.IO) {
        val repo = CalendarRepository(context)
        if (!repo.hasPermission()) return@withContext
        val calendars = repo.calendars().filter { it.visible }
        if (calendars.isEmpty()) return@withContext

        // The switch in Settings is the one that counts. It used to be read from
        // a private preference nothing ever wrote, so turning reminders off left
        // the alarms armed.
        val settings = SettingsRepository(context).current()
        cancelAll(context)
        if (!settings.notificationsEnabled) return@withContext

        val now = System.currentTimeMillis()
        val horizon = now + HORIZON_DAYS * DateX.MILLIS_PER_DAY
        val items = repo.instances(now - 3_600_000L, horizon, calendars.map { it.id })
        if (items.isEmpty()) return@withContext

        val byEvent = items.groupBy { it.eventId }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val ids = mutableListOf<Int>()
        var scheduled = 0

        byEvent.forEach { (eventId, occurrences) ->
            val reminders = repo.reminders(eventId).filter {
                it.method == CalendarContract.Reminders.METHOD_ALERT ||
                    it.method == CalendarContract.Reminders.METHOD_DEFAULT
            }
            if (reminders.isEmpty()) return@forEach
            val detail = repo.event(eventId)
            val calendar = calendars.firstOrNull { it.id == detail?.calendarId }

            occurrences.forEach { occ ->
                reminders.forEach { reminder ->
                    val trigger = occ.start - reminder.minutes * 60_000L
                    if (trigger <= now) return@forEach
                    val intent = Intent(context, ReminderReceiver::class.java).apply {
                        putExtra(ReminderReceiver.EXTRA_EVENT_ID, eventId)
                        putExtra(ReminderReceiver.EXTRA_TITLE, occ.title)
                        putExtra(ReminderReceiver.EXTRA_LOCATION, occ.location ?: "")
                        putExtra(ReminderReceiver.EXTRA_START, occ.start)
                        putExtra(ReminderReceiver.EXTRA_ALL_DAY, occ.allDay)
                        putExtra(ReminderReceiver.EXTRA_MINUTES, reminder.minutes)
                        putExtra(ReminderReceiver.EXTRA_COLOR, calendar?.color ?: 0xFF3482FF.toInt())
                        putExtra(ReminderReceiver.EXTRA_NOTIF_ID, requestCode(eventId, occ.start, reminder.minutes))
                    }
                    val pi = PendingIntent.getBroadcast(
                        context,
                        requestCode(eventId, occ.start, reminder.minutes),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    runCatching {
                        if (canExact(context, alarmManager)) {
                            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                        } else {
                            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, trigger, 600_000L, pi)
                        }
                        ids += requestCode(eventId, occ.start, reminder.minutes)
                        scheduled++
                    }
                }
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_IDS, ids.joinToString(","))
            .apply()
        Log.i(TAG, "scheduled $scheduled alarms")
    }

    /**
     * Cancels everything the last sweep armed.
     *
     * PendingIntent identity is (request code, intent filter) — the extras do not
     * take part in the match — so a bare intent with the same component is enough
     * to find the alarm again. Without this, deleting an event or switching
     * reminders off left alarms queued that fired on a row which no longer
     * existed.
     */
    fun cancelAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_IDS, null).orEmpty()
        if (raw.isNotBlank()) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val bare = Intent(context, ReminderReceiver::class.java)
            raw.split(',').mapNotNull { it.trim().toIntOrNull() }.forEach { code ->
                val pi = PendingIntent.getBroadcast(
                    context, code, bare,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                }
            }
        }
        prefs.edit().remove(KEY_IDS).apply()
    }

    private fun canExact(context: Context, am: AlarmManager): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true

    private fun requestCode(eventId: Long, start: Long, minutes: Int): Int =
        (eventId * 31 + start / 60_000 + minutes).toInt()
}

class ReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ReminderScheduler.reschedule(applicationContext)
        return Result.success()
    }
}

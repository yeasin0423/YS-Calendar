package com.ys.calendar.reminder

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ys.calendar.MainActivity
import com.ys.calendar.R
import com.ys.calendar.core.DateX
import com.ys.calendar.core.ReminderText

class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_EVENT_ID = "event_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_LOCATION = "location"
        const val EXTRA_START = "start"
        const val EXTRA_ALL_DAY = "all_day"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_COLOR = "color"
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"
        const val ACTION_SNOOZE = "com.ys.calendar.SNOOZE"
        const val ACTION_DISMISS = "com.ys.calendar.DISMISS"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_NOTIF_ID, 0)
            .let { if (it == 0) (System.currentTimeMillis() % 100000).toInt() else it }
        when (intent.action) {
            ACTION_DISMISS -> {
                NotificationManagerCompat.from(context).cancel(id)
                return
            }

            ACTION_SNOOZE -> {
                NotificationManagerCompat.from(context).cancel(id)
                scheduleSnooze(context, intent, id)
                return
            }
        }

        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val start = intent.getLongExtra(EXTRA_START, 0L)
        val allDay = intent.getBooleanExtra(EXTRA_ALL_DAY, false)
        val location = intent.getStringExtra(EXTRA_LOCATION).orEmpty()
        val color = intent.getIntExtra(EXTRA_COLOR, 0xFF3482FF.toInt())
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, 0L)
        val minutes = intent.getIntExtra(EXTRA_MINUTES, 10)

        // Permission and the user's own "off" switch are different failures with
        // the same symptom, so both are logged: a reminder that is dropped here
        // must leave a trace, otherwise the report is "no alarm" and the log is
        // empty — which is exactly what happened before 1.7.
        if (!Notifications.canPost(context)) {
            android.util.Log.w(
                "Reminders",
                "reminder for event $eventId not shown: " +
                    "permission=${Notifications.hasPermission(context)} " +
                    "enabled=${NotificationManagerCompat.from(context).areNotificationsEnabled()}",
            )
            return
        }

        Notifications.ensureChannel(context)

        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_EVENT, eventId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismiss = PendingIntent.getBroadcast(
            context, id + 1,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_DISMISS
                putExtra(EXTRA_NOTIF_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            context, id + 2,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(EXTRA_NOTIF_ID, id)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_START, start)
                putExtra(EXTRA_ALL_DAY, allDay)
                putExtra(EXTRA_LOCATION, location)
                putExtra(EXTRA_COLOR, color)
                putExtra(EXTRA_MINUTES, minutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // DateX.zone() returns a non-null ZoneId, so the "!= null" guard that
        // used to sit in front of this was always true and the compiler said so.
        val use24h = android.text.format.DateFormat.is24HourFormat(context)
        val whenText = if (allDay) "All day" else DateX.timeRange(start, start + 3_600_000L, use24h)
        val body = buildString {
            append(whenText)
            if (location.isNotBlank()) append(" · ").append(location)
            if (minutes > 0) append(" · ").append(ReminderText.inShort(minutes))
        }

        val notification = NotificationCompat.Builder(context, Notifications.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setColor(color)
            .setColorized(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Snooze 10 min", snooze)
            .addAction(0, "Dismiss", dismiss)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    /** Re-arms the same notification ten minutes from now. */
    private fun scheduleSnooze(context: Context, intent: Intent, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val fireAt = System.currentTimeMillis() + 10 * 60_000L
        val retry = Intent(intent).apply {
            action = null
            removeExtra(EXTRA_SNOOZE_MINUTES)
            putExtra(EXTRA_NOTIF_ID, id)
        }
        val pi = PendingIntent.getBroadcast(
            context, id + 3, retry,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, fireAt, pi)
            } else {
                alarmManager.setWindow(android.app.AlarmManager.RTC_WAKEUP, fireAt, 600_000L, pi)
            }
        }
    }
}

package com.ys.calendar.icon

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ys.calendar.reminder.ReminderScheduler

/**
 * Woken by the system whenever the date can have changed, and once on boot.
 * Both the icon and the reminder alarms are refreshed here because these are
 * exactly the moments when either can be stale.
 */
class DateChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        DynamicIcon.apply(context)
        IconUpdateScheduler.ensureScheduled(context)

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> ReminderScheduler.enqueueReschedule(context)
        }
    }
}

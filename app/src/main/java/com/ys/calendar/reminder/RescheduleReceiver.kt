package com.ys.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Re-arms reminders after a reboot, a clock change or an app update. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.enqueueReschedule(context)
    }
}

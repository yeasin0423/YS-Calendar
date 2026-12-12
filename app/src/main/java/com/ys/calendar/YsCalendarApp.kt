package com.ys.calendar

import android.app.Application
import android.content.Context
import androidx.lifecycle.ProcessLifecycleOwner
import com.ys.calendar.data.CalendarRepository
import com.ys.calendar.data.SettingsRepository
import com.ys.calendar.icon.DynamicIcon
import com.ys.calendar.icon.IconUpdateScheduler
import com.ys.calendar.reminder.Notifications
import com.ys.calendar.reminder.ReminderScheduler

class AppContainer(context: Context) {
    val calendarRepository = CalendarRepository(context)
    val settingsRepository = SettingsRepository(context)
}

class YsCalendarApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // None of this is needed to draw the first frame: the icon is refreshed
        // by the launcher's own read of the alias, the midnight job fires
        // tonight and the reminder sweep runs in a worker. Doing it inline meant
        // WorkManager's first getInstance() — which opens its database — ran on
        // the main thread before the activity was even created.
        Thread({
            runCatching { Notifications.ensureChannel(this) }
            runCatching {
                DynamicIcon.apply(this)
                IconUpdateScheduler.ensureScheduled(this)
                ReminderScheduler.enqueueReschedule(this)
            }
        }, "ys-startup").apply { priority = Thread.MIN_PRIORITY }.start()
    }
}

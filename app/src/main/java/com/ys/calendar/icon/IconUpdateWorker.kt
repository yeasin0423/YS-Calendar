package com.ys.calendar.icon

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ys.calendar.reminder.ReminderScheduler
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Midnight safety net for the launcher icon. */
class IconUpdateWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        DynamicIcon.apply(applicationContext)
        IconUpdateScheduler.ensureScheduled(applicationContext)
        // Reminders are armed two weeks ahead, so the horizon has to be pushed
        // forward by something that runs without the app being opened. This job
        // already wakes up once a day; making it re-arm reminders is the
        // difference between "reminders work for a fortnight" and "they work".
        ReminderScheduler.enqueueReschedule(applicationContext)
        return Result.success()
    }
}

object IconUpdateScheduler {

    private const val PERIODIC = "ys_icon_daily"
    private const val NEXT = "ys_icon_next_midnight"

    /** Schedules a one-shot just after the next local midnight, plus a daily repeat. */
    fun ensureScheduled(context: Context) {
        val wm = WorkManager.getInstance(context)
        val now = LocalDateTime.now()
        var next = LocalDateTime.of(LocalDate.now().plusDays(1), LocalTime.of(0, 5))
        if (next.isBefore(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next)

        wm.enqueueUniqueWork(
            NEXT,
            androidx.work.ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<IconUpdateWorker>()
                .setInitialDelay(delay.toMinutes().coerceAtLeast(1), TimeUnit.MINUTES)
                .build(),
        )
        wm.enqueueUniquePeriodicWork(
            PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<IconUpdateWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delay.toMinutes().coerceAtLeast(1), TimeUnit.MINUTES)
                .build(),
        )
    }
}

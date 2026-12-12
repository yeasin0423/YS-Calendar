package com.ys.calendar.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Notification plumbing shared by the app and the reminder receiver.
 *
 * Two separate things can stop a reminder from ever being seen, and the app used
 * to conflate them:
 *
 *  - the **channel** not existing yet — created here at startup, so the toggle
 *    is visible in the system settings before the first alarm fires;
 *  - the **POST_NOTIFICATIONS** runtime permission, which Android 13 introduced.
 *    Nothing in the app ever asked for it, so on a fresh install every reminder
 *    was posted into the void: `notify()` succeeded, the notification was
 *    dropped, and no exception was raised anywhere. Enabling it by hand in the
 *    system settings made reminders work with no code change — which is exactly
 *    the report we got.
 */
object Notifications {

    const val CHANNEL = "ys_reminders"
    const val CHANNEL_NAME = "Event reminders"

    private const val PREFS = "ys_notifications"
    private const val KEY_ASKED = "asked_for_permission"

    /** Creates the channel once. Safe to call on every start. */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alerts for the reminders you set on your events"
                enableVibration(true)
            },
        )
    }

    /** True when the runtime permission is granted (always true below Android 13). */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * True when a notification would actually be shown: permission granted *and*
     * the user has not switched the app (or the channel) off in system settings.
     */
    fun canPost(context: Context): Boolean =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * True while the automatic prompt has not been answered yet.
     *
     * Deliberately does not record anything: the flag is written in the result
     * callback, so a request that never reached the screen (a dialog already
     * showing, an activity that was not resumed yet) is retried on the next
     * launch instead of being marked as "asked" and lost.
     */
    fun shouldAsk(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        if (hasPermission(context)) return false
        return !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ASKED, false)
    }

    /** Records that the system dialog has been shown and answered. */
    fun markAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ASKED, true).apply()
    }

    /** Opens this app's notification page in system settings. */
    fun openSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:${context.packageName}"))
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** True when the app may schedule exact alarms (Android 12+ gates this). */
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        return am.canScheduleExactAlarms()
    }

    /** Opens the "Alarms & reminders" page for this app. */
    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

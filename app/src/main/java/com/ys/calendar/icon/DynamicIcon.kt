package com.ys.calendar.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import java.time.LocalDate

/**
 * Keeps the launcher icon showing today's date.
 *
 * Android gives an app no way to draw its own launcher icon at runtime, so the
 * app ships 217 pre-rendered adaptive icons (31 days x 7 weekdays) behind 217
 * activity-aliases, and simply enables the one that matches today. The swap is
 * a single PackageManager call, costs nothing at runtime, and works on every
 * launcher from API 26 up.
 *
 * Called from three places so the date is never stale:
 *   1. every app launch (cheap no-op when already correct),
 *   2. a manifest receiver for DATE_CHANGED / BOOT_COMPLETED / TIME_SET,
 *   3. a WorkManager job that fires just after local midnight, for devices
 *      where the DATE_CHANGED broadcast is not delivered.
 */
object DynamicIcon {

    private const val PREFS = "ys_icon"
    private const val KEY_APPLIED = "applied_alias"
    private const val KEY_LAST_DAY = "last_day"
    private const val TAG = "DynamicIcon"

    private val WEEKDAY_TAGS = arrayOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")

    fun aliasFor(date: LocalDate): String {
        val wd = WEEKDAY_TAGS[date.dayOfWeek.value % 7]
        return "alias.d${date.dayOfMonth}_$wd"
    }

    fun fullAlias(context: Context, date: LocalDate): String =
        "${context.packageName}.${aliasFor(date)}"

    /**
     * Points the launcher at [date]'s icon. Safe to call on every resume: it
     * returns immediately when the right alias is already live.
     */
    fun apply(context: Context, date: LocalDate = LocalDate.now()): Boolean {
        val pm = context.packageManager
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val target = fullAlias(context, date)
        val previous = prefs.getString(KEY_APPLIED, null)
            ?: context.getString(com.ys.calendar.R.string.default_icon_alias)

        if (target == previous && prefs.getLong(KEY_LAST_DAY, -1L) == date.toEpochDay()) {
            return false
        }

        return try {
            if (target != previous) {
                pm.setComponentEnabledSetting(
                    ComponentName(context.packageName, target),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
                runCatching {
                    pm.setComponentEnabledSetting(
                        ComponentName(context.packageName, previous),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            prefs.edit()
                .putString(KEY_APPLIED, target)
                .putLong(KEY_LAST_DAY, date.toEpochDay())
                .apply()
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Could not update the launcher icon", t)
            false
        }
    }

    /** Forces the icon to [date]; used by the icon preview in Appearance. */
    fun force(context: Context, date: LocalDate) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_LAST_DAY).apply()
        apply(context, date)
    }

    fun currentlyApplied(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_APPLIED, null)
}

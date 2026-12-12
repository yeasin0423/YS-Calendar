package com.ys.calendar.data

import android.content.Context
import android.text.format.DateFormat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("ys_calendar_settings")

data class Settings(
    val themeMode: Int = 0,              // 0 system, 1 light, 2 dark
    val accentIndex: Int = 0,
    val useSystemAccent: Boolean = true,
    val weekStart: Int = 0,              // 0 = Sunday
    val showWeekNumbers: Boolean = false,
    val defaultView: Int = 0,            // 0 month, 1 week, 2 day, 3 agenda
    val defaultReminder: Int = 10,       // minutes, -1 = none
    val defaultDuration: Int = 60,       // minutes
    val showDeclined: Boolean = false,
    val holidayCountry: String = "",
    val notificationsEnabled: Boolean = true,
    val use24Hour: Boolean = true,
    val followSystemClock: Boolean = true,
    val lastCalendarId: Long = -1L,
    val setupDone: Boolean = false,
    val haptics: Boolean = true,
) {
    fun is24Hour(context: Context): Boolean =
        if (followSystemClock) DateFormat.is24HourFormat(context) else use24Hour
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val theme = intPreferencesKey("theme_mode")
        val accent = intPreferencesKey("accent_index")
        val systemAccent = booleanPreferencesKey("system_accent")
        val weekStart = intPreferencesKey("week_start")
        val weekNumbers = booleanPreferencesKey("week_numbers")
        val defaultView = intPreferencesKey("default_view")
        val defaultReminder = intPreferencesKey("default_reminder")
        val defaultDuration = intPreferencesKey("default_duration")
        val showDeclined = booleanPreferencesKey("show_declined")
        val holidays = stringPreferencesKey("holiday_country")
        val notifications = booleanPreferencesKey("notifications")
        val use24h = booleanPreferencesKey("use_24h")
        val followSystem = booleanPreferencesKey("follow_system_clock")
        val lastCalendar = longPreferencesKey("last_calendar")
        val setupDone = booleanPreferencesKey("setup_done")
        val haptics = booleanPreferencesKey("haptics")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            themeMode = p[Keys.theme] ?: 0,
            accentIndex = p[Keys.accent] ?: 0,
            useSystemAccent = p[Keys.systemAccent] ?: true,
            weekStart = p[Keys.weekStart] ?: 0,
            showWeekNumbers = p[Keys.weekNumbers] ?: false,
            defaultView = p[Keys.defaultView] ?: 0,
            defaultReminder = p[Keys.defaultReminder] ?: 10,
            defaultDuration = p[Keys.defaultDuration] ?: 60,
            showDeclined = p[Keys.showDeclined] ?: false,
            holidayCountry = p[Keys.holidays] ?: "",
            notificationsEnabled = p[Keys.notifications] ?: true,
            use24Hour = p[Keys.use24h] ?: true,
            followSystemClock = p[Keys.followSystem] ?: true,
            lastCalendarId = p[Keys.lastCalendar] ?: -1L,
            setupDone = p[Keys.setupDone] ?: false,
            haptics = p[Keys.haptics] ?: true,
        )
    }

    /** One-shot read for callers that are not a Composable (workers, receivers). */
    suspend fun current(): Settings = settings.first()

    suspend fun setThemeMode(value: Int) = put { it[Keys.theme] = value }
    suspend fun setAccent(index: Int) = put { it[Keys.accent] = index }
    suspend fun setSystemAccent(value: Boolean) = put { it[Keys.systemAccent] = value }
    suspend fun setWeekStart(value: Int) = put { it[Keys.weekStart] = value }
    suspend fun setWeekNumbers(value: Boolean) = put { it[Keys.weekNumbers] = value }
    suspend fun setDefaultView(value: Int) = put { it[Keys.defaultView] = value }
    suspend fun setDefaultReminder(value: Int) = put { it[Keys.defaultReminder] = value }
    suspend fun setDefaultDuration(value: Int) = put { it[Keys.defaultDuration] = value }
    suspend fun setShowDeclined(value: Boolean) = put { it[Keys.showDeclined] = value }
    suspend fun setHolidayCountry(value: String) = put { it[Keys.holidays] = value }
    suspend fun setNotifications(value: Boolean) = put { it[Keys.notifications] = value }
    suspend fun setUse24Hour(value: Boolean) = put { it[Keys.use24h] = value }
    suspend fun setFollowSystemClock(value: Boolean) = put { it[Keys.followSystem] = value }
    suspend fun setLastCalendar(id: Long) = put { it[Keys.lastCalendar] = id }
    suspend fun setSetupDone(value: Boolean) = put { it[Keys.setupDone] = value }
    suspend fun setHaptics(value: Boolean) = put { it[Keys.haptics] = value }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}

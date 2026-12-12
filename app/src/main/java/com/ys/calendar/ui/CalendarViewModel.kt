package com.ys.calendar.ui

import android.app.Application
import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ys.calendar.YsCalendarApp
import com.ys.calendar.core.DateX
import com.ys.calendar.data.CalendarAccount
import com.ys.calendar.data.CalendarInfo
import com.ys.calendar.data.EventItem
import com.ys.calendar.data.HolidayCountry
import com.ys.calendar.data.Holidays
import com.ys.calendar.data.Settings
import com.ys.calendar.icon.DynamicIcon
import com.ys.calendar.reminder.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

enum class ViewMode { MONTH, WEEK, DAY, AGENDA }

/**
 * @Immutable because every list in it is replaced, never mutated. Without the
 * annotation Compose cannot prove it (List is an interface, so it is treated as
 * unstable) and re-runs the whole screen — top bar, bottom bar and all three
 * pager pages — on every state change, including a single tap on a date.
 */
@androidx.compose.runtime.Immutable
data class CalendarUiState(
    val settings: Settings = Settings(),
    val calendars: List<CalendarInfo> = emptyList(),
    val accounts: List<CalendarAccount> = emptyList(),
    val events: List<EventItem> = emptyList(),
    val holidays: List<EventItem> = emptyList(),
    val selectedDay: Long = DateX.today().toEpochDay(),
    val anchor: YearMonth = YearMonth.now(),
    val mode: ViewMode = ViewMode.MONTH,
    val loading: Boolean = true,
    val hasPermission: Boolean = false,
    val today: Long = DateX.today().toEpochDay(),
) {
    val visibleCalendars: List<CalendarInfo> get() = calendars.filter { it.visible }
    val hasAnyCalendar: Boolean get() = calendars.isNotEmpty()
    val canWrite: Boolean get() = calendars.any { it.canWrite }

    /**
     * Day -> everything that touches it, built once per state.
     *
     * The agenda asks for 120 consecutive days and the day panel asks again on
     * every tap; each of those used to filter and sort the whole event list.
     * One pass here replaces a hundred and twenty of them.
     */
    private val dayIndex: Map<Long, List<EventItem>> by lazy(LazyThreadSafetyMode.NONE) {
        val map = HashMap<Long, MutableList<EventItem>>()
        (holidays + events).forEach { e ->
            val zone = if (e.allDay) ZoneOffset.UTC else ZoneId.systemDefault()
            val s = DateX.epochDay(e.start, zone)
            val last = DateX.epochDay((e.end - 1).coerceAtLeast(e.start), zone)
            // A malformed row can claim a decade; do not index a decade.
            val end = minOf(last, s + 400)
            for (d in s..end) map.getOrPut(d) { mutableListOf() } += e
        }
        map.mapValues { (_, list) ->
            list.sortWith(compareBy({ !it.isHoliday }, { !it.allDay }, { it.start }, { it.title.lowercase() }))
            list
        }
    }

    fun holidaysOn(day: Long): List<EventItem> =
        dayIndex[day]?.filter { it.isHoliday } ?: emptyList()

    fun eventsOn(day: Long, includeHolidays: Boolean = true): List<EventItem> {
        val all = dayIndex[day] ?: return emptyList()
        return if (includeHolidays) all else all.filter { !it.isHoliday }
    }
}

fun EventItem.coversDay(day: Long): Boolean {
    val zone = if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()
    val s = DateX.epochDay(start, zone)
    val e = DateX.epochDay((end - 1).coerceAtLeast(start), zone)
    return day in s..e
}

class CalendarViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as YsCalendarApp).container.calendarRepository
    private val settingsRepo = (app as YsCalendarApp).container.settingsRepository

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var observer: ContentObserver? = null

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                val modeChanged = _state.value.settings.defaultView != s.defaultView &&
                    _state.value.settings.defaultView == 0
                _state.update { it.copy(settings = s) }
                if (modeChanged) Unit
                reload()
            }
        }
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val next = DateX.millisAtStartOfDay(DateX.today().toEpochDay() + 1)
                delay((next - now).coerceIn(1000L, 3_600_000L))
                val today = DateX.today().toEpochDay()
                if (_state.value.today != today) {
                    _state.update { it.copy(today = today, selectedDay = if (it.selectedDay < today) today else it.selectedDay) }
                    DynamicIcon.apply(getApplication())
                    reload()
                }
            }
        }
        registerObserver()
        // Prefs check plus two PackageManager calls on the first launch of the
        // day: cheap, but not on the frame that opens the app.
        viewModelScope.launch(Dispatchers.IO) { DynamicIcon.apply(getApplication()) }
        viewModelScope.launch { bootstrap() }
    }

    private fun registerObserver() {
        if (!repo.hasPermission()) return
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                viewModelScope.launch { reload() }
            }
        }
        runCatching {
            getApplication<Application>().contentResolver.registerContentObserver(
                CalendarContract.CONTENT_URI, true, obs,
            )
        }
        observer = obs
    }

    private suspend fun bootstrap() {
        val granted = repo.hasPermission()
        _state.update { it.copy(hasPermission = granted) }
        if (!granted) {
            _state.update { it.copy(loading = false) }
            return
        }
        repo.ensureWritableCalendar()
        if (!_state.value.settings.setupDone) {
            repo.revealAllCalendarsIfNothingVisible()
            settingsRepo.setSetupDone(true)
        }
        loadCalendars()
        reload()
        ReminderScheduler.enqueueReschedule(getApplication())
    }

    fun onPermissionResult(granted: Boolean) {
        _state.update { it.copy(hasPermission = granted) }
        if (granted) {
            viewModelScope.launch {
                repo.ensureWritableCalendar()
                loadCalendars()
                reload()
                // The first sweep in Application.onCreate ran before this grant,
                // found no permission and returned. Without this, a reminder set
                // on the very first run would stay unarmed until the next start.
                ReminderScheduler.enqueueReschedule(getApplication())
            }
            registerObserver()
        }
    }

    private suspend fun loadCalendars() {
        val cals = repo.calendars()
        _state.update {
            it.copy(
                calendars = cals,
                accounts = cals.groupBy { c -> c.accountType to c.accountName }
                    .map { (k, l) -> CalendarAccount(k.second, k.first, l.size) }
                    .sortedWith(compareBy({ !it.isLocal }, { it.name.lowercase() })),
            )
        }
    }

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val s = _state.value
            if (!s.hasPermission) return@launch
            _state.update { it.copy(loading = it.events.isEmpty()) }
            val (from, to) = rangeFor(s.anchor, s.mode, s.selectedDay)
            val ids = s.calendars.filter { it.visible }.map { it.id }
            val events = runCatching {
                repo.instances(from, to, ids, includeDeclined = s.settings.showDeclined)
            }.getOrDefault(emptyList())
            // Colour lookup, holiday expansion and the sort all used to run on
            // the main thread between two frames.
            val (decorated, holidays) = withContext(Dispatchers.Default) {
                val byId = s.calendars.associateBy { it.id }
                val colored = events.map { e ->
                    e.copy(
                        calendarName = byId[e.calendarId]?.name ?: "",
                        color = byId[e.calendarId]?.color ?: 0xFF3482FF.toInt(),
                    )
                }
                colored to buildHolidays(s, from, to)
            }
            _state.update { it.copy(events = decorated, holidays = holidays, loading = false) }
        }
    }

    private fun buildHolidays(s: CalendarUiState, from: Long, to: Long): List<EventItem> {
        val country = HolidayCountry.from(s.settings.holidayCountry)
        if (country == HolidayCountry.NONE) return emptyList()
        val startDate = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(from), ZoneId.systemDefault())
        val endDate = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(to), ZoneId.systemDefault())
        return Holidays.between(country, startDate, endDate).map { h ->
            EventItem(
                key = "h:${h.date}:${h.name}",
                eventId = -1,
                calendarId = -1,
                calendarName = "Holidays",
                title = h.name,
                location = null,
                start = h.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                end = h.date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                allDay = true,
                color = 0xFFE0574F.toInt(),
                rrule = null,
                timeZone = "UTC",
                isHoliday = true,
                readOnly = true,
            )
        }
    }

    private fun rangeFor(anchor: YearMonth, mode: ViewMode, selectedDay: Long): Pair<Long, Long> = when (mode) {
        ViewMode.MONTH -> {
            val grid = DateX.monthGrid(anchor.year, anchor.monthValue, _state.value.settings.weekStart)
            DateX.millisAtStartOfDay(grid.first() - 7) to DateX.millisAtStartOfDay(grid.last() + 8)
        }

        ViewMode.WEEK -> {
            val start = DateX.weekStartOf(selectedDay, _state.value.settings.weekStart)
            DateX.millisAtStartOfDay(start - 1) to DateX.millisAtStartOfDay(start + 8)
        }

        ViewMode.DAY -> DateX.millisAtStartOfDay(selectedDay - 1) to DateX.millisAtStartOfDay(selectedDay + 2)

        ViewMode.AGENDA -> DateX.millisAtStartOfDay(selectedDay) to DateX.millisAtStartOfDay(selectedDay + 120)
    }

    // -------------------------------------------------------------- actions

    fun setMode(mode: ViewMode) {
        if (_state.value.mode == mode) return
        _state.update {
            it.copy(
                mode = mode,
                anchor = if (mode == ViewMode.MONTH) YearMonth.from(LocalDate.ofEpochDay(it.selectedDay)) else it.anchor,
            )
        }
        reload()
    }

    fun setAnchor(anchor: YearMonth, selected: Long? = null) {
        _state.update { current ->
            val day = selected ?: current.selectedDay
            val inMonth = YearMonth.from(LocalDate.ofEpochDay(day)) == anchor
            current.copy(
                anchor = anchor,
                // Swiping to another month moves the selection to its first day,
                // the way One UI does, instead of leaving a stale off-screen day.
                selectedDay = if (inMonth) day else anchor.atDay(1).toEpochDay(),
            )
        }
        reload()
    }

    fun selectDay(day: Long) {
        _state.update { it.copy(selectedDay = day) }
        if (_state.value.mode == ViewMode.DAY || _state.value.mode == ViewMode.WEEK) reload()
    }

    fun goToday() {
        val today = DateX.today()
        _state.update { it.copy(selectedDay = today.toEpochDay(), anchor = YearMonth.from(today), today = today.toEpochDay()) }
        reload()
    }

    fun shift(delta: Int) {
        val s = _state.value
        when (s.mode) {
            ViewMode.MONTH -> {
                val ym = s.anchor.plusMonths(delta.toLong())
                _state.update { it.copy(anchor = ym, selectedDay = keepDayInMonth(it.selectedDay, ym)) }
            }

            ViewMode.WEEK -> _state.update { it.copy(selectedDay = it.selectedDay + 7L * delta) }
            ViewMode.DAY -> _state.update { it.copy(selectedDay = it.selectedDay + delta) }
            ViewMode.AGENDA -> Unit
        }
        val ns = _state.value
        if (ns.mode == ViewMode.MONTH) {
            _state.update { it.copy(anchor = YearMonth.from(LocalDate.ofEpochDay(it.selectedDay))) }
        }
        reload()
    }

    private fun keepDayInMonth(day: Long, ym: YearMonth): Long {
        val d = LocalDate.ofEpochDay(day)
        val dayOfMonth = d.dayOfMonth.coerceAtMost(ym.lengthOfMonth())
        return ym.atDay(dayOfMonth).toEpochDay()
    }

    fun toggleCalendar(calendar: CalendarInfo) {
        viewModelScope.launch {
            repo.setCalendarVisible(calendar.id, !calendar.visible)
            loadCalendars()
            reload()
        }
    }

    fun refreshCalendars() {
        viewModelScope.launch {
            loadCalendars()
            reload()
        }
    }

    fun syncAccount(account: CalendarAccount) {
        repo.requestSync(account)
        viewModelScope.launch {
            delay(1200)
            loadCalendars()
            reload()
        }
    }

    fun onDataChanged() {
        viewModelScope.launch {
            loadCalendars()
            reload()
            ReminderScheduler.enqueueReschedule(getApplication())
        }
    }

    // ------------------------------------------------------------- settings

    fun updateSettings(block: suspend (com.ys.calendar.data.SettingsRepository) -> Unit) {
        viewModelScope.launch {
            block(settingsRepo)
            // Reminder-related settings (the on/off switch above all) change what
            // should be armed, and the sweep reads them, so run it again.
            ReminderScheduler.enqueueReschedule(getApplication())
        }
    }

    override fun onCleared() {
        observer?.let { runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(it) } }
        super.onCleared()
    }
}

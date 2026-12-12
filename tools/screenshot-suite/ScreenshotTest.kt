package com.ys.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.ys.calendar.core.DateX
import com.ys.calendar.data.CalendarAccount
import com.ys.calendar.data.CalendarInfo
import com.ys.calendar.data.EventDraft
import com.ys.calendar.data.EventItem
import com.ys.calendar.data.ReminderSpec
import com.ys.calendar.data.Settings
import com.ys.calendar.ui.CalendarUiState
import com.ys.calendar.ui.ViewMode
import com.ys.calendar.ui.components.AppIconBadge
import com.ys.calendar.ui.screens.AboutScreen
import com.ys.calendar.ui.screens.AppearanceScreen
import com.ys.calendar.ui.screens.CalendarScreen
import com.ys.calendar.ui.screens.CalendarsScreen
import com.ys.calendar.ui.screens.EventEditorScreen
import com.ys.calendar.ui.screens.HolidaysScreen
import com.ys.calendar.ui.screens.SettingsScreen
import com.ys.calendar.ui.theme.YsTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Renders the main surfaces to PNG so the One UI work can be reviewed without a
 * device. Run with `./gradlew recordPaparazziDebug`.
 */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false),
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false,
        maxPercentDifference = 100.0,
    )

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 24)

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val work = CalendarInfo(
        id = 1, name = "Work", accountName = "yeasin@gmail.com",
        accountType = "com.google", color = 0xFF3482FF.toInt(), visible = true,
        syncable = true, isPrimary = true, accessLevel = 700,
        owner = "yeasin@gmail.com", timeZone = "Asia/Dhaka",
    )
    private val personal = CalendarInfo(
        id = 2, name = "Personal", accountName = "yeasin@gmail.com",
        accountType = "com.google", color = 0xFF12A150.toInt(), visible = true,
        syncable = true, isPrimary = false, accessLevel = 700,
        owner = "yeasin@gmail.com", timeZone = "Asia/Dhaka",
    )
    private val family = CalendarInfo(
        id = 3, name = "Family", accountName = "local",
        accountType = "LOCAL", color = 0xFFE8457E.toInt(), visible = true,
        syncable = true, isPrimary = false, accessLevel = 700,
        owner = "local", timeZone = "Asia/Dhaka",
    )

    private fun events(): List<EventItem> = listOf(
        EventItem("1", 1, 1, "Work", "Design review", "Studio 4", millis(2026, 12, 24, 10), millis(2026, 12, 24, 11, 30), false, 0xFF3482FF.toInt(), null, "Asia/Dhaka"),
        EventItem("2", 2, 1, "Work", "Sprint planning", null, millis(2026, 12, 24, 13), millis(2026, 12, 24, 14), false, 0xFF3482FF.toInt(), "FREQ=WEEKLY", "Asia/Dhaka"),
        EventItem("3", 3, 2, "Personal", "Dentist", "Dhanmondi", millis(2026, 12, 24, 16), millis(2026, 12, 24, 17), false, 0xFF12A150.toInt(), null, "Asia/Dhaka"),
        EventItem("4", 4, 3, "Family", "Dinner at Ammu's", null, millis(2026, 12, 24, 20), millis(2026, 12, 24, 22), false, 0xFFE8457E.toInt(), null, "Asia/Dhaka"),
        EventItem("5", 5, 2, "Personal", "Flight to Chattogram", "HSIA", millis(2026, 12, 25, 7), millis(2026, 12, 25, 9), false, 0xFF12A150.toInt(), null, "Asia/Dhaka"),
        EventItem("6", 6, 3, "Family", "Nani's birthday", null, millis(2026, 12, 26), millis(2026, 12, 27), true, 0xFFE8457E.toInt(), "FREQ=YEARLY", "UTC"),
        EventItem("7", 7, 1, "Work", "Year end wrap-up", null, millis(2026, 12, 28, 15), millis(2026, 12, 28, 17), false, 0xFF3482FF.toInt(), null, "Asia/Dhaka"),
        EventItem("8", 8, 2, "Personal", "Gym", null, millis(2026, 12, 22, 6, 30), millis(2026, 12, 22, 7, 30), false, 0xFF12A150.toInt(), "FREQ=DAILY", "Asia/Dhaka"),
        EventItem("9", 9, 2, "Personal", "Gym", null, millis(2026, 12, 23, 6, 30), millis(2026, 12, 23, 7, 30), false, 0xFF12A150.toInt(), "FREQ=DAILY", "Asia/Dhaka"),
        EventItem("10", 10, 2, "Personal", "Gym", null, millis(2026, 12, 24, 6, 30), millis(2026, 12, 24, 7, 30), false, 0xFF12A150.toInt(), "FREQ=DAILY", "Asia/Dhaka"),
        EventItem("11", 11, 1, "Work", "1:1 with Rafi", null, millis(2026, 12, 24, 15), millis(2026, 12, 24, 15, 30), false, 0xFF3482FF.toInt(), null, "Asia/Dhaka"),
        EventItem("12", 12, 1, "Work", "Retro", null, millis(2026, 12, 24, 15, 15), millis(2026, 12, 24, 16), false, 0xFF3482FF.toInt(), null, "Asia/Dhaka"),
        EventItem("13", 13, 3, "Family", "Eid shopping", null, millis(2026, 12, 20, 11), millis(2026, 12, 20, 13), false, 0xFFE8457E.toInt(), null, "Asia/Dhaka"),
    )

    private fun holidays(): List<EventItem> = listOf(
        EventItem(
            key = "h1", eventId = -1, calendarId = -1, calendarName = "Holidays",
            title = "Christmas Day", location = null,
            start = millis(2026, 12, 25), end = millis(2026, 12, 26),
            allDay = true, color = 0xFFE0574F.toInt(), rrule = null, timeZone = "UTC",
            isHoliday = true, readOnly = true,
        ),
        EventItem(
            key = "h2", eventId = -1, calendarId = -1, calendarName = "Holidays",
            title = "Victory Day", location = null,
            start = millis(2026, 12, 16), end = millis(2026, 12, 17),
            allDay = true, color = 0xFFE0574F.toInt(), rrule = null, timeZone = "UTC",
            isHoliday = true, readOnly = true,
        ),
    )

    private fun state(
        mode: ViewMode = ViewMode.MONTH,
        settings: Settings = Settings(holidayCountry = "BD", defaultView = mode.ordinal),
    ) = CalendarUiState(
        settings = settings,
        calendars = listOf(work, personal, family),
        accounts = listOf(
            CalendarAccount("yeasin@gmail.com", "com.google", 2),
            CalendarAccount("local", "LOCAL", 1),
        ),
        events = events(),
        holidays = holidays(),
        selectedDay = today.toEpochDay(),
        anchor = YearMonth.of(2026, 12),
        mode = mode,
        loading = false,
        hasPermission = true,
        today = today.toEpochDay(),
    )

    @Composable
    private fun Frame(dark: Boolean, accent: Int = 0, content: @Composable () -> Unit) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.ys.calendar.ui.screens.LocalSheetPreview provides true,
        ) {
        YsTheme(darkTheme = dark, accentIndex = accent) {
            Column(Modifier.fillMaxSize().background(com.ys.calendar.ui.theme.LocalYsColors.current.page)) {
                content()
            }
        }
        }
    }

    private fun Calendar(state: CalendarUiState) = @Composable {
        CalendarScreen(
            state = state,
            onSelectDay = {},
            onMonthChange = {},
            onModeChange = {},
            onOpenEvent = {},
            onCreateAt = {},
            onShift = {},
            onToday = {},
            onSearch = {},
            onSettings = {},
            onCalendars = {},
            onHolidays = {},
            onPickDate = {},
        )
    }

    @Test
    fun monthLight() {
        paparazzi.snapshot { Frame(dark = false) { Calendar(state())() } }
    }

    @Test
    fun monthNarrow() {
        // 360 dp wide: the tightest common phone, where the top bar title and
        // the six-row grid have the least room.
        paparazzi.unsafeUpdateConfig(
            DeviceConfig.NEXUS_5.copy(softButtons = false),
        )
        paparazzi.snapshot { Frame(dark = false) { Calendar(state())() } }
    }

    /** The common case the layout has to survive: one event, no crowd. */
    @Test
    fun monthSparse() {
        val s = state().copy(selectedDay = LocalDate.of(2026, 12, 28).toEpochDay())
        paparazzi.snapshot { Frame(dark = false) { Calendar(s)() } }
    }

    /** A day with nothing on it: the empty panel must fill, not shrink the grid. */
    @Test
    fun monthEmptyDay() {
        val s = state().copy(selectedDay = LocalDate.of(2026, 12, 31).toEpochDay())
        paparazzi.snapshot { Frame(dark = false) { Calendar(s)() } }
    }

    /** Seven events on one day: the panel must scroll, not shrink the grid. */
    @Test
    fun monthBusy() {
        paparazzi.snapshot { Frame(dark = false) { Calendar(state())() } }
    }

    @Test
    fun monthDark() {
        paparazzi.snapshot { Frame(dark = true) { Calendar(state())() } }
    }

    @Test
    fun weekLight() {
        paparazzi.snapshot { Frame(dark = false) { Calendar(state(ViewMode.WEEK))() } }
    }

    @Test
    fun agendaLight() {
        paparazzi.snapshot { Frame(dark = false) { Calendar(state(ViewMode.AGENDA))() } }
    }

    @Test
    fun editorLight() {
        val draft = EventDraft(
            id = 42,
            calendarId = 1,
            title = "Design review",
            location = "Studio 4, Level 7",
            description = "Walk through the new month grid and the icon set.",
            allDay = false,
            start = millis(2026, 12, 24, 10),
            end = millis(2026, 12, 24, 11, 30),
            rrule = "FREQ=WEEKLY;BYDAY=TH",
            reminders = listOf(ReminderSpec(10)),
        )
        paparazzi.snapshot {
            Frame(dark = false) {
                EventEditorScreen(
                    state = state(),
                    repo = com.ys.calendar.data.CalendarRepository(paparazzi.context),
                    eventId = 42,
                    presetStart = draft.start,
                    presetAllDay = false,
                    onClose = {},
                    onSaved = {},
                    previewDraft = draft,
                )
            }
        }
    }

    @Test
    fun settingsLight() {
        paparazzi.snapshot {
            Frame(dark = false) {
                SettingsScreen(
                    settings = Settings(holidayCountry = "BD"),
                    scroll = androidx.compose.foundation.ScrollState(0),
                    onBack = {}, onAppearance = {}, onCalendars = {}, onHolidays = {}, onAbout = {},
                    onDefaultView = {}, onWeekStart = {}, onWeekNumbers = {}, onShowDeclined = {},
                    onDefaultReminder = {}, onDefaultDuration = {}, onNotifications = {}, onClockFormat = {},
                )
            }
        }
    }

    @Test
    fun appearanceDark() {
        paparazzi.snapshot {
            Frame(dark = true) {
                AppearanceScreen(
                    settings = Settings(accentIndex = 0, themeMode = 2),
                    scroll = androidx.compose.foundation.ScrollState(0),
                    onBack = {}, onTheme = {}, onAccent = {}, onSystemAccent = {},
                )
            }
        }
    }

    @Test
    fun calendarsLight() {
        paparazzi.snapshot {
            Frame(dark = false) {
                CalendarsScreen(
                    scroll = androidx.compose.foundation.ScrollState(0),
                    calendars = listOf(work, personal, family),
                    accounts = listOf(
                        CalendarAccount("yeasin@gmail.com", "com.google", 2),
                        CalendarAccount("local", "LOCAL", 1),
                    ),
                    onBack = {}, onToggle = {}, onSync = {}, onRefresh = {},
                )
            }
        }
    }

    @Test
    fun holidaysLight() {
        paparazzi.snapshot {
            Frame(dark = false) {
                HolidaysScreen(
                    scroll = androidx.compose.foundation.ScrollState(0),
                    selected = "BD", onBack = {}, onPick = {},
                )
            }
        }
    }

    @Test
    fun aboutLight() {
        paparazzi.snapshot {
            Frame(dark = false) { AboutScreen(scroll = androidx.compose.foundation.ScrollState(0), onBack = {}) }
        }
    }

    @Test
    fun dayLight() {
        paparazzi.snapshot { Frame(dark = false) { Calendar(state(ViewMode.DAY))() } }
    }

    @Test
    fun searchLight() {
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.SearchScreen(
                    use24h = true,
                    onBack = {},
                    onOpenEvent = {},
                    search = { events() },
                )
            }
        }
    }

    @Test
    fun datePickerSheet() {
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.DatePickerSheet(
                    initial = today,
                    weekStart = 0,
                    today = today,
                    onDismiss = {},
                    onPick = {},
                )
            }
        }
    }

    @Test
    fun timePickerSheet() {
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.TimePickerSheet(
                    initial = java.time.LocalTime.of(9, 30),
                    use24h = false,
                    onDismiss = {},
                    onPick = {},
                )
            }
        }
    }

    @Test
    fun repeatSheet() {
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.RecurrenceSheet(
                    rrule = "FREQ=WEEKLY;BYDAY=TH",
                    start = millis(2026, 12, 24, 10),
                    allDay = false,
                    weekStart = 0,
                    onDismiss = {},
                    onPick = {},
                )
            }
        }
    }

    @Test
    fun launcherIcon() {
        paparazzi.snapshot {
            Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFFDDE1E6))) {
                Column(Modifier.padding(12.dp)) {
                    listOf(
                        R.drawable.ic_fg_d24_thu,
                        R.drawable.ic_fg_d1_sun,
                        R.drawable.ic_fg_d31_sat,
                        R.drawable.ic_fg_d9_wed,
                        R.drawable.ic_fg_d2_mon,
                    ).forEach { res ->
                        // How a launcher really draws an adaptive icon: the 108 dp
                        // canvas is scaled up by 1.5x so its central 72 dp safe
                        // zone fills the 96 dp tile, then the mask is applied.
                        Box(
                            Modifier
                                .padding(vertical = 8.dp)
                                .size(96.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                                .background(com.ys.calendar.ui.components.IconFace),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(res),
                                contentDescription = null,
                                modifier = Modifier.requiredSize(144.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    /** The same five icons under a circular mask, which is what One UI uses. */
    @Test
    fun launcherIconCircle() {
        paparazzi.snapshot {
            Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFFDDE1E6))) {
                listOf(
                    R.drawable.ic_fg_d24_thu,
                    R.drawable.ic_fg_d1_sun,
                    R.drawable.ic_fg_d31_sat,
                    R.drawable.ic_fg_d9_wed,
                    R.drawable.ic_fg_d2_mon,
                    R.drawable.ic_fg_d11_tue,
                ).chunked(3).forEach { row ->
                    Row(Modifier.padding(start = 16.dp, top = 10.dp)) {
                        row.forEach { res ->
                            Box(
                                Modifier
                                    .padding(end = 12.dp)
                                    .size(96.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(com.ys.calendar.ui.components.IconFace),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.res.painterResource(res),
                                    contentDescription = null,
                                    modifier = Modifier.requiredSize(144.dp),
                                )
                            }
                        }
                    }
                }
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIconBadge(size = 96.dp, date = today, showHairline = false, masked = true)
                    Spacer(Modifier.size(14.dp))
                    AppIconBadge(size = 56.dp, date = today, showHairline = false, masked = true)
                }
            }
        }
    }

    @Test
    fun launchSplash() {
        paparazzi.snapshot {
            Frame(dark = false) {
                Box(
                    Modifier.fillMaxSize().background(com.ys.calendar.ui.theme.LocalYsColors.current.page),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIconBadge(size = 104.dp, date = today, showHairline = false, masked = true)
                }
            }
        }
    }

    @Test
    fun iconSheet() {
        paparazzi.snapshot {
            Frame(dark = false) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    AppIconBadge(size = 72.dp, date = today)
                }
            }
        }
    }

    // ------------------------------------------------------------- landscape

    private fun landscape() {
        paparazzi.unsafeUpdateConfig(
            DeviceConfig.PIXEL_5.copy(
                orientation = com.android.resources.ScreenOrientation.LANDSCAPE,
                softButtons = false,
            ),
        )
    }

    @Test
    fun monthLandscape() {
        landscape()
        paparazzi.snapshot { Frame(dark = false) { Calendar(state())() } }
    }

    @Test
    fun monthLandscapeDark() {
        landscape()
        paparazzi.snapshot { Frame(dark = true) { Calendar(state())() } }
    }

    @Test
    fun weekLandscape() {
        landscape()
        paparazzi.snapshot { Frame(dark = false) { Calendar(state(ViewMode.WEEK))() } }
    }

    @Test
    fun dayLandscape() {
        landscape()
        paparazzi.snapshot { Frame(dark = false) { Calendar(state(ViewMode.DAY))() } }
    }

    @Test
    fun agendaLandscape() {
        landscape()
        paparazzi.snapshot { Frame(dark = false) { Calendar(state(ViewMode.AGENDA))() } }
    }

    @Test
    fun settingsLandscape() {
        landscape()
        paparazzi.snapshot {
            Frame(dark = false) {
                SettingsScreen(
                    settings = Settings(holidayCountry = "BD"),
                    scroll = androidx.compose.foundation.ScrollState(0),
                    onBack = {}, onAppearance = {}, onCalendars = {}, onHolidays = {}, onAbout = {},
                    onDefaultView = {}, onWeekStart = {}, onWeekNumbers = {}, onShowDeclined = {},
                    onDefaultReminder = {}, onDefaultDuration = {}, onNotifications = {}, onClockFormat = {},
                )
            }
        }
    }

    @Test
    fun timePickerLandscape() {
        landscape()
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.TimePickerSheet(
                    initial = java.time.LocalTime.of(9, 30),
                    use24h = false,
                    onDismiss = {},
                    onPick = {},
                )
            }
        }
    }

    @Test
    fun repeatSheetLandscape() {
        landscape()
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.RecurrenceSheet(
                    rrule = "FREQ=WEEKLY;BYDAY=TH",
                    start = millis(2026, 12, 24, 10),
                    allDay = false,
                    weekStart = 0,
                    onDismiss = {},
                    onPick = {},
                )
            }
        }
    }

    @Test
    fun editorLandscape() {
        landscape()
        val draft = EventDraft(
            id = 42,
            calendarId = 1,
            title = "Design review",
            location = "Studio 4, Level 7",
            description = "Walk through the new month grid and the icon set.",
            allDay = false,
            start = millis(2026, 12, 24, 10),
            end = millis(2026, 12, 24, 11, 30),
            rrule = "FREQ=WEEKLY;BYDAY=TH",
            reminders = listOf(ReminderSpec(10)),
        )
        paparazzi.snapshot {
            Frame(dark = false) {
                EventEditorScreen(
                    state = state(),
                    repo = com.ys.calendar.data.CalendarRepository(paparazzi.context),
                    eventId = 42,
                    presetStart = draft.start,
                    presetAllDay = false,
                    onClose = {},
                    onSaved = {},
                    previewDraft = draft,
                )
            }
        }
    }

    @Test
    fun searchLandscape() {
        landscape()
        paparazzi.snapshot {
            Frame(dark = false) {
                com.ys.calendar.ui.screens.SearchScreen(
                    use24h = true,
                    onBack = {},
                    onOpenEvent = {},
                    search = { events() },
                )
            }
        }
    }
}

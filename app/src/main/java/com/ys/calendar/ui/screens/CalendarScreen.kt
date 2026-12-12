package com.ys.calendar.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.core.DateX
import com.ys.calendar.data.EventItem
import com.ys.calendar.ui.CalendarUiState
import com.ys.calendar.ui.ViewMode
import com.ys.calendar.ui.coversDay
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.theme.LocalYsColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEKDAY_HEADER_H = 34.dp

private const val PAGER_CENTER = 1200
private const val PAGER_COUNT = 2401

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onSelectDay: (Long) -> Unit,
    onMonthChange: (YearMonth) -> Unit,
    onModeChange: (ViewMode) -> Unit,
    onOpenEvent: (EventItem) -> Unit,
    onCreateAt: (Long) -> Unit,
    onShift: (Int) -> Unit,
    onToday: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onCalendars: () -> Unit,
    onHolidays: () -> Unit,
    onPickDate: () -> Unit,
) {
    val c = LocalYsColors.current
    val baseMonth = remember { YearMonth.now() }
    val pagerState = rememberPagerState(initialPage = PAGER_CENTER) { PAGER_COUNT }
    var jumpOpen by remember { mutableStateOf(false) }
    SyncPagerWithAnchor(
        pagerState = pagerState,
        anchor = state.anchor,
        baseMonth = baseMonth,
        centerPage = PAGER_CENTER,
        onMonthSettled = onMonthChange,
    )

    Box(Modifier.fillMaxSize().background(c.page)) {
        Column(Modifier.fillMaxSize()) {
            CalendarTopBar(
                state = state,
                onToday = onToday,
                onSearch = onSearch,
                onSettings = onSettings,
                onCalendars = onCalendars,
                onHolidays = onHolidays,
                onPickDate = { jumpOpen = true },
                onShift = onShift,
            )

            AnimatedContent(
                targetState = state.mode,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 28 })
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "mode",
                modifier = Modifier.weight(1f),
            ) { mode ->
                when (mode) {
                    ViewMode.MONTH -> MonthBody(
                        state = state,
                        pagerState = pagerState,
                        baseMonth = baseMonth,
                        onSelectDay = onSelectDay,
                        onOpenEvent = onOpenEvent,
                    )

                    ViewMode.WEEK -> WeekBody(state, onSelectDay, onOpenEvent, onCreateAt)
                    ViewMode.DAY -> DayBody(state, onOpenEvent, onCreateAt)
                    ViewMode.AGENDA -> AgendaBody(state, onSelectDay, onOpenEvent)
                }
            }

            BottomBar(
                selected = state.mode,
                onSelect = onModeChange,
                onCreate = { onCreateAt(defaultNewEventStart(state)) },
            )
        }

        if (jumpOpen) {
            DatePickerSheet(
                initial = LocalDate.ofEpochDay(state.selectedDay),
                weekStart = state.settings.weekStart,
                today = LocalDate.ofEpochDay(state.today),
                onDismiss = { jumpOpen = false },
                onPick = { date ->
                    jumpOpen = false
                    onSelectDay(date.toEpochDay())
                    onMonthChange(YearMonth.from(date))
                },
            )
        }
    }
}

private fun defaultNewEventStart(state: CalendarUiState): Long {
    val day = state.selectedDay
    val base = DateX.millisAtStartOfDay(day)
    val now = System.currentTimeMillis()
    if (day == state.today) {
        val minutes = ((now - DateX.millisAtStartOfDay(state.today)) / 60_000L).toInt()
        val rounded = ((minutes + 14) / 15) * 15
        return base + rounded.coerceIn(0, 23 * 60) * 60_000L
    }
    return base + 9 * 60 * 60_000L
}

@Composable
private fun CalendarTopBar(
    state: CalendarUiState,
    onToday: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onCalendars: () -> Unit,
    onHolidays: () -> Unit,
    onPickDate: () -> Unit,
    onShift: (Int) -> Unit,
) {
    val c = LocalYsColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val title = when (state.mode) {
        ViewMode.MONTH -> DateX.monthYear(YearMonth.from(LocalDate.ofEpochDay(state.selectedDay)).atDay(1))
        // Compact on purpose: five icon buttons share this row, and a full
        // "December 2026" was being ellipsised on a 360 dp phone.
        ViewMode.WEEK -> {
            val s = DateX.weekStartOf(state.selectedDay, state.settings.weekStart)
            val start = LocalDate.ofEpochDay(s)
            val end = start.plusDays(6)
            if (start.month == end.month) {
                "${start.dayOfMonth} – ${end.dayOfMonth} ${DateX.monthShort(end)}"
            } else if (start.year == end.year) {
                "${start.dayOfMonth} ${DateX.monthShort(start)} – ${end.dayOfMonth} ${DateX.monthShort(end)}"
            } else {
                "${start.dayOfMonth} ${DateX.monthShort(start)} ${start.year} – " +
                    "${end.dayOfMonth} ${DateX.monthShort(end)} ${end.year}"
            }
        }

        ViewMode.DAY -> {
            val d = LocalDate.ofEpochDay(state.selectedDay)
            "${d.dayOfMonth} ${DateX.monthShort(d)}"
        }
        ViewMode.AGENDA -> "Agenda"
    }
    val subtitle = when (state.mode) {
        ViewMode.MONTH -> null
        ViewMode.WEEK -> {
            val s = DateX.weekStartOf(state.selectedDay, state.settings.weekStart)
            val start = LocalDate.ofEpochDay(s)
            val end = start.plusDays(6)
            val week = start.get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear())
            "Week $week"
        }

        ViewMode.DAY -> DateX.dayLongWithYear(LocalDate.ofEpochDay(state.selectedDay))
        ViewMode.AGENDA -> "Your next 4 months"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 10.dp, top = 2.dp, bottom = 0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(interactionSource = null, indication = ripple()) { onPickDate() }
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.ink,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (state.mode == ViewMode.MONTH) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = YsIcons.ChevronDown,
                            contentDescription = "Jump to date",
                            tint = c.inkFaint,
                            modifier = Modifier.size(18.dp).padding(top = 4.dp),
                        )
                    }
                }
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkMuted,
                        maxLines = 1,
                    )
                }
            }
            if (state.mode == ViewMode.WEEK || state.mode == ViewMode.DAY) {
                TopBarIcon(YsIcons.ChevronLeft, "Previous") { onShift(-1) }
                TopBarIcon(YsIcons.ChevronRight, "Next") { onShift(1) }
            }
            TopBarIcon(YsIcons.Today, "Today", prominent = true, onClick = onToday)
            Box {
                TopBarIcon(YsIcons.MoreVert, "More", prominent = true) { menuOpen = true }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = RoundedCornerShape(22.dp),
                    containerColor = c.card,
                    modifier = Modifier.width(248.dp),
                ) {
                    MenuRow("Search", YsIcons.Search) { menuOpen = false; onSearch() }
                    MenuRow("Go to date", YsIcons.GoTo) { menuOpen = false; onPickDate() }
                    MenuRow("Calendars", YsIcons.Month) { menuOpen = false; onCalendars() }
                    MenuRow("Holidays", YsIcons.Flag) { menuOpen = false; onHolidays() }
                    MenuRow("Settings", YsIcons.Settings) { menuOpen = false; onSettings() }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

/**
 * A menu row sized for a thumb, not for Material's 48 dp minimum: 54 dp tall,
 * 18 sp label, 22 dp glyph. DropdownMenuItem is deliberately not used — it
 * pins the height and the type size, and both were too small here.
 */
@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val c = LocalYsColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = ripple(), onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp, color = c.ink)
    }
}

@Composable
private fun TopBarIcon(
    icon: ImageVector,
    description: String,
    prominent: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalYsColors.current
    Box(
        modifier = Modifier
            .size(if (prominent) 44.dp else 38.dp)
            .clip(CircleShape)
            .clickable(interactionSource = null, indication = ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = c.ink,
            modifier = Modifier.size(if (prominent) 23.dp else 20.dp),
        )
    }
}

@Composable
private fun MonthBody(
    state: CalendarUiState,
    pagerState: androidx.compose.foundation.pager.PagerState,
    baseMonth: YearMonth,
    onSelectDay: (Long) -> Unit,
    onOpenEvent: (EventItem) -> Unit,
) {
    // One pass over the events builds everything the grid asks for. The cells
    // are drawn on every swipe, so this must not sort or allocate per cell.
    val barsByDay = remember(state.events) {
        val colors = HashMap<Long, MutableList<Color>>()
        val seen = HashMap<Long, MutableSet<Long>>()
        state.events
            .sortedBy { it.start }
            .forEach { e ->
                val zone = if (e.allDay) ZoneOffset.UTC else java.time.ZoneId.systemDefault()
                val s = DateX.epochDay(e.start, zone)
                val en = DateX.epochDay((e.end - 1).coerceAtLeast(e.start), zone)
                for (d in s..en) {
                    val ids = seen.getOrPut(d) { HashSet() }
                    if (ids.add(e.calendarId)) {
                        colors.getOrPut(d) { mutableListOf() } += Color(e.color)
                    }
                }
            }
        colors
    }
    val holidaysByDay = remember(state.holidays) {
        state.holidays.groupBy { DateX.epochDay(it.start, ZoneOffset.UTC) }
    }
    val barsFor: (Long) -> List<Color> = remember(barsByDay) {
        { day -> barsByDay[day] ?: emptyList() }
    }
    val labelFor: (Long) -> String? = remember(holidaysByDay) {
        { day -> holidaysByDay[day]?.firstOrNull()?.title }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The weekday strip is the same in both layouts, so it is taken off the
        // top before the grid is measured. 34 dp = 12 dp above the labels, a
        // 16 dp line and 6 dp below them.
        val headerH = WEEKDAY_HEADER_H
        if (maxWidth > maxHeight) {
            // Landscape, and any window wider than it is tall: the grid would
            // have been squeezed to five unreadable rows under the day panel.
            // Side by side, the grid keeps all six rows and the panel keeps a
            // full-height column of its own.
            val rowH = ((maxHeight - headerH) / 6f).coerceIn(24.dp, 64.dp)
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1.05f).fillMaxHeight()) {
                    WeekdayHeader(
                        weekStart = state.settings.weekStart,
                        showWeekNumbers = state.settings.showWeekNumbers,
                    )
                    MonthPager(
                        pagerState = pagerState,
                        baseMonth = baseMonth,
                        centerPage = PAGER_CENTER,
                        state = state,
                        barsFor = barsFor,
                        labelFor = labelFor,
                        onSelect = onSelectDay,
                        modifier = Modifier.fillMaxWidth().height(rowH * 6),
                    )
                    Spacer(Modifier.weight(1f))
                }
                DayPanel(
                    state = state,
                    onOpenEvent = onOpenEvent,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                )
            }
        } else {
            // The grid is measured from the window, never from the events:
            // six rows of a height derived from the column width, capped so the
            // panel below always keeps at least 152 dp to scroll in. That is
            // what makes the calendar area fixed — a day with eight events used
            // to push the rows up and squash them.
            val column = (maxWidth - 12.dp) / 7f
            val preferred = (column * 1.32f).coerceIn(38.dp, 74.dp)
            val gridMax = (maxHeight - headerH - 152.dp).coerceAtLeast(30.dp * 6)
            val gridH = minOf(preferred * 6, gridMax)
            Column(Modifier.fillMaxSize()) {
                WeekdayHeader(
                    weekStart = state.settings.weekStart,
                    showWeekNumbers = state.settings.showWeekNumbers,
                )
                MonthPager(
                    pagerState = pagerState,
                    baseMonth = baseMonth,
                    centerPage = PAGER_CENTER,
                    state = state,
                    barsFor = barsFor,
                    labelFor = labelFor,
                    onSelect = onSelectDay,
                    modifier = Modifier.fillMaxWidth().height(gridH),
                )
                Spacer(Modifier.height(6.dp))
                DayPanel(
                    state = state,
                    onOpenEvent = onOpenEvent,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DayPanel(
    state: CalendarUiState,
    onOpenEvent: (EventItem) -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
) {
    val c = LocalYsColors.current
    val use24h = state.settings.is24Hour(androidx.compose.ui.platform.LocalContext.current)
    val date = LocalDate.ofEpochDay(state.selectedDay)
    val items = remember(state.events, state.holidays, state.selectedDay) {
        state.eventsOn(state.selectedDay)
    }
    val isToday = state.selectedDay == state.today
    val holidayName = remember(state.holidays, state.selectedDay) {
        state.holidaysOn(state.selectedDay).firstOrNull()?.title
    }

    // The panel fills whatever the grid left behind and scrolls inside itself.
    // It never measures its own content into the page, which is what used to
    // move the calendar when a day gained an event.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.headlineLarge,
                fontSize = 28.sp,
                color = if (isToday) c.accent else c.ink,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = DateX.weekdayShort(state.selectedDay)
                        .replaceFirstChar { it.uppercase() } + ", " + DateX.monthShort(date),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.inkMuted,
                )
                Text(
                    text = holidayName ?: when (items.size) {
                        0 -> "No events"
                        1 -> "1 event"
                        else -> "${items.size} events"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (holidayName != null) c.holiday else c.inkMuted,
                    maxLines = 1,
                )
            }
        }

        if (items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nothing scheduled", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap + below to add an event",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkFaint,
                    )
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp)) {
                itemsIndexed(items, key = { _, it -> it.key }) { index, item ->
                    EventRow(
                        item = item,
                        use24h = use24h,
                        onClick = { onOpenEvent(item) },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    if (index != items.lastIndex) {
                        com.ys.calendar.ui.components.YsHairline(startInset = 29.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekBody(
    state: CalendarUiState,
    onSelectDay: (Long) -> Unit,
    onOpenEvent: (EventItem) -> Unit,
    onCreateAt: (Long) -> Unit,
) {
    val c = LocalYsColors.current
    val days = remember(state.selectedDay, state.settings.weekStart) {
        DateX.weekDays(state.selectedDay, state.settings.weekStart)
    }
    // Holidays are pulled out of the all-day chips and printed full width
    // below the strip: one day column is ~42 dp wide, which cannot hold
    // "Christmas Day" however it is wrapped.
    val allDayEvents = remember(state.events) { state.events.filter { it.allDay } }
    val weekHolidays = remember(state.holidays, days) {
        days.mapNotNull { d ->
            state.holidays.firstOrNull { it.coversDay(d) }?.let { d to it.title }
        }
    }
    Column(Modifier.fillMaxSize()) {
        WeekdayStrip(days, state.selectedDay, state.today, onSelectDay)
        AllDayBand(days, allDayEvents, onOpenEvent)
        HolidayRibbon(weekHolidays)
        TimeGrid(
            days = days,
            events = state.events,
            use24h = state.settings.is24Hour(androidx.compose.ui.platform.LocalContext.current),
            today = state.today,
            onOpen = onOpenEvent,
            onCreateAt = onCreateAt,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Full holiday names for the visible week, since a day column cannot hold them. */
@Composable
private fun HolidayRibbon(items: List<Pair<Long, String>>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    val c = LocalYsColors.current
    val label = items.joinToString("   ·   ") { (day, name) ->
        val date = LocalDate.ofEpochDay(day)
        "${DateX.weekdayShort(day).take(3)} ${date.dayOfMonth} · $name"
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 58.dp, end = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(c.holiday))
        Spacer(Modifier.width(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            color = c.holiday,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DayBody(
    state: CalendarUiState,
    onOpenEvent: (EventItem) -> Unit,
    onCreateAt: (Long) -> Unit,
) {
    val days = remember(state.selectedDay) { listOf(state.selectedDay) }
    val allDay = remember(state.events, state.holidays) { state.events + state.holidays }
    Column(Modifier.fillMaxSize()) {
        // Same breathing room under the title as the month and week views get
        // from their weekday row.
        Spacer(Modifier.height(8.dp))
        AllDayBand(days, allDay.filter { it.allDay && it.coversDay(state.selectedDay) }, onOpenEvent)
        TimeGrid(
            days = days,
            events = state.events,
            use24h = state.settings.is24Hour(androidx.compose.ui.platform.LocalContext.current),
            today = state.today,
            onOpen = onOpenEvent,
            onCreateAt = onCreateAt,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AgendaBody(
    state: CalendarUiState,
    onSelectDay: (Long) -> Unit,
    onOpenEvent: (EventItem) -> Unit,
) {
    val c = LocalYsColors.current
    val entries = remember(state.events, state.holidays, state.selectedDay) {
        buildAgenda(state)
    }
    if (entries.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            com.ys.calendar.ui.components.YsBadge(YsIcons.Agenda, size = 56.dp)
            Spacer(Modifier.height(14.dp))
            Text("Nothing coming up", style = MaterialTheme.typography.titleLarge, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                "Events from the next four months appear here",
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkMuted,
            )
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(bottom = 16.dp), contentPadding = PaddingValues(top = 8.dp)) {
        entries.forEach { (day, items) ->
            item(key = "h$day") {
                DayHeader(
                    day = day,
                    today = state.today,
                    isHoliday = items.any { it.isHoliday },
                    modifier = Modifier.clickable { onSelectDay(day) },
                )
            }
            itemsIndexed(items, key = { i, it -> "e${it.key}$day$i" }) { index, item ->
                EventRow(
                    item = item,
                    use24h = state.settings.is24Hour(androidx.compose.ui.platform.LocalContext.current),
                    onClick = { onOpenEvent(item) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                if (index != items.lastIndex) {
                    com.ys.calendar.ui.components.YsHairline(startInset = 29.dp)
                }
            }
            item(key = "s$day") { Spacer(Modifier.height(6.dp)) }
        }
    }
}

private fun buildAgenda(state: CalendarUiState): List<Pair<Long, List<EventItem>>> {
    val out = mutableListOf<Pair<Long, List<EventItem>>>()
    var day = state.selectedDay
    val limit = state.selectedDay + 120
    while (day <= limit) {
        val items = state.eventsOn(day)
        if (items.isNotEmpty()) out += day to items
        day++
    }
    return out
}

@Composable
private fun BottomBar(
    selected: ViewMode,
    onSelect: (ViewMode) -> Unit,
    onCreate: () -> Unit,
) {
    val c = LocalYsColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.card)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            Triple(ViewMode.MONTH, YsIcons.Month, "Month"),
            Triple(ViewMode.WEEK, YsIcons.Week, "Week"),
            Triple(ViewMode.DAY, YsIcons.Day, "Day"),
            Triple(ViewMode.AGENDA, YsIcons.Agenda, "Agenda"),
        ).forEach { (mode, icon, label) ->
            val active = mode == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(interactionSource = null, indication = ripple()) { onSelect(mode) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(50.dp)
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(if (active) c.accentSoft else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (active) c.accent else c.inkFaint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) c.accent else c.inkFaint,
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 8.dp, end = 6.dp)
                .size(46.dp)
                .shadow(6.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(c.accent)
                .clickable(interactionSource = null, indication = ripple(), onClick = onCreate),
            contentAlignment = Alignment.Center,
        ) {
            Icon(YsIcons.Plus, "New event", tint = c.onAccent, modifier = Modifier.size(23.dp))
        }
    }
}

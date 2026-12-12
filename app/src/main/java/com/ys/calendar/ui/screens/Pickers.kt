package com.ys.calendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.core.DateX
import com.ys.calendar.core.ReminderText
import com.ys.calendar.data.CalendarInfo
import com.ys.calendar.data.ReminderSpec
import com.ys.calendar.domain.Recurrence
import com.ys.calendar.domain.RecurrenceSpec
import com.ys.calendar.ui.components.ColorDot
import com.ys.calendar.ui.components.SegmentedPill
import com.ys.calendar.ui.components.YsHairline
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.components.YsPrimaryButton
import com.ys.calendar.reminder.Notifications
import com.ys.calendar.ui.theme.LocalYsColors
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * Renders sheets inline instead of in a dialog window. Only used by the
 * screenshot tests: layoutlib cannot capture a separate dialog window, so the
 * sheet bodies are laid out directly on the page.
 */
val LocalSheetPreview = androidx.compose.runtime.staticCompositionLocalOf { false }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YsSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalYsColors.current
    if (LocalSheetPreview.current) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(c.card)
                .padding(top = 14.dp),
        ) { content() }
        return
    }
    // A sheet is capped at 90% of the window and scrolls inside itself. In
    // landscape the repeat and time pickers are taller than the window, and an
    // uncapped sheet simply lost its top half off the screen.
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.card,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.wellStrong)
                )
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState()),
        ) { content() }
    }
}

@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = LocalYsColors.current.ink,
        modifier = modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
    )
}

/** One UI's wheel: two (or three) snapping columns with a centre band. */
@Composable
fun WheelColumn(
    items: List<String>,
    initialIndex: Int,
    onIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Int = 44,
    visibleCount: Int = 5,
) {
    val c = LocalYsColors.current
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex.coerceAtLeast(0))
    val fling = rememberSnapFlingBehavior(state)
    val pad = itemHeight * (visibleCount / 2)

    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }
            .collect { if (it != initialIndex) onIndexChange(it) }
    }

    Box(modifier.height((itemHeight * visibleCount).dp)) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(itemHeight.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.well)
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = pad.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(items.size) { index ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(itemHeight.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = items[index],
                        style = MaterialTheme.typography.headlineSmall,
                        fontSize = 20.sp,
                        color = c.ink,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Date picker: a month grid in a sheet, with Today / Tomorrow shortcuts. */
@Composable
fun DatePickerSheet(
    initial: LocalDate,
    weekStart: Int,
    today: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val c = LocalYsColors.current
    var month by remember { mutableStateOf(YearMonth.from(initial)) }
    var selected by remember { mutableStateOf(initial.toEpochDay()) }

    YsSheet(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = DateX.monthYear(month.atDay(1)),
                style = MaterialTheme.typography.headlineSmall,
                color = c.ink,
                modifier = Modifier.weight(1f),
            )
            SheetArrow(YsIcons.ChevronLeft) { month = month.minusMonths(1) }
            SheetArrow(YsIcons.ChevronRight) { month = month.plusMonths(1) }
        }
        WeekdayHeader(weekStart = weekStart, topPadding = 10.dp)
        MonthGrid(
            month = month,
            weekStart = weekStart,
            selected = selected,
            today = today.toEpochDay(),
            modifier = Modifier.height(252.dp),
            onSelect = {
                selected = it
                onPick(LocalDate.ofEpochDay(it))
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickChip("Today") { onPick(today) }
            QuickChip("Tomorrow") { onPick(today.plusDays(1)) }
            QuickChip("Next week") { onPick(today.plusWeeks(1)) }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    val c = LocalYsColors.current
    Box(
        Modifier
            .clip(CircleShape)
            .background(c.well)
            .clickable(interactionSource = null, indication = ripple(), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.ink)
    }
}

@Composable
private fun SheetArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val c = LocalYsColors.current
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(interactionSource = null, indication = ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = c.ink, modifier = Modifier.size(19.dp))
    }
}

/** Time picker: wheel columns, 24h or 12h depending on the user's clock format. */
@Composable
fun TimePickerSheet(
    initial: LocalTime,
    use24h: Boolean,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit,
) {
    val c = LocalYsColors.current
    val hour24 = initial.hour
    val isPm = hour24 >= 12
    val displayHour = if (use24h) hour24 else ((hour24 + 11) % 12) + 1

    var hour by remember { mutableIntStateOf(displayHour) }
    // Every minute, not every fifth. The 5-minute grid was the picker's own
    // convention, not the provider's: an event at 18:37 is perfectly legal, and
    // truncating the initial value meant opening the sheet on an existing 18:37
    // event and pressing Done silently moved it to 18:35.
    var minute by remember { mutableIntStateOf(initial.minute.coerceIn(0, 59)) }
    var pm by remember { mutableStateOf(isPm) }

    val hourItems = if (use24h) (0..23).map { it.toString().padStart(2, '0') }
    else (1..12).map { it.toString() }
    val minuteItems = (0..59).map { it.toString().padStart(2, '0') }

    YsSheet(onDismiss = onDismiss) {
        SheetTitle("Set time")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WheelColumn(
                items = hourItems,
                initialIndex = (if (use24h) hour else hour - 1).coerceIn(0, hourItems.lastIndex),
                onIndexChange = { hour = if (use24h) it else it + 1 },
                modifier = Modifier.weight(1f),
            )
            Text(":", style = MaterialTheme.typography.displayMedium, color = c.inkMuted)
            WheelColumn(
                items = minuteItems,
                initialIndex = minute.coerceIn(0, minuteItems.lastIndex),
                onIndexChange = { minute = it },
                modifier = Modifier.weight(1f),
            )
            if (!use24h) {
                Column(Modifier.width(66.dp).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "AM", true to "PM").forEach { (value, label) ->
                        val active = pm == value
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) c.accent else c.well)
                                .clickable(interactionSource = null, indication = ripple()) { pm = value }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) c.onAccent else c.ink,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        YsPrimaryButton(
            text = "Done",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            onClick = {
                val h = if (use24h) hour else {
                    val base = hour % 12
                    if (pm) base + 12 else base
                }
                onPick(LocalTime.of(h.coerceIn(0, 23), minute))
            },
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** Repeat picker with the presets Etar offers plus a custom builder. */
@Composable
fun RecurrenceSheet(
    rrule: String?,
    start: Long,
    allDay: Boolean,
    weekStart: Int,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    val c = LocalYsColors.current
    var custom by remember { mutableStateOf(false) }
    val spec = remember(rrule) { RecurrenceSpec.parse(rrule) }

    if (!custom) {
        YsSheet(onDismiss = onDismiss) {
            SheetTitle("Repeat")
            Column(Modifier.padding(bottom = 12.dp)) {
                Recurrence.presetLabels.forEachIndexed { index, label ->
                    val active = index != 6 &&
                        Recurrence.sameShape(rrule, Recurrence.preset(index, start, allDay, weekStart))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(interactionSource = null, indication = ripple()) {
                                if (index == 6) custom = true
                                else onPick(Recurrence.preset(index, start, allDay, weekStart))
                            }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) {
                            Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(19.dp))
                        }
                    }
                    if (index != Recurrence.presetLabels.lastIndex) {
                        YsHairline(startInset = 24.dp)
                    }
                }
            }
        }
        return
    }

    var freq by remember { mutableStateOf(spec?.freq ?: RecurrenceSpec.Freq.WEEKLY) }
    var interval by remember { mutableIntStateOf(spec?.interval ?: 1) }
    var days by remember { mutableStateOf(spec?.byDay?.toSet() ?: emptySet<DayOfWeek>()) }
    var endMode by remember { mutableIntStateOf(if (spec?.count != null) 2 else if (spec?.until != null) 1 else 0) }
    var count by remember { mutableIntStateOf(spec?.count ?: 10) }

    YsSheet(onDismiss = onDismiss) {
        SheetTitle("Custom repeat")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                RecurrenceSpec.Freq.DAILY to "Day",
                RecurrenceSpec.Freq.WEEKLY to "Week",
                RecurrenceSpec.Freq.MONTHLY to "Month",
                RecurrenceSpec.Freq.YEARLY to "Year",
            ).forEach { (f, label) ->
                val active = freq == f
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) c.accent else c.well)
                        .clickable(interactionSource = null, indication = ripple()) { freq = f }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) c.onAccent else c.ink,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Every", style = MaterialTheme.typography.titleMedium, color = c.ink)
            Spacer(Modifier.width(12.dp))
            Stepper(interval) { interval = it.coerceIn(1, 99) }
            Spacer(Modifier.weight(1f))
            Text(
                text = when (freq) {
                    RecurrenceSpec.Freq.DAILY -> if (interval == 1) "day" else "days"
                    RecurrenceSpec.Freq.WEEKLY -> if (interval == 1) "week" else "weeks"
                    RecurrenceSpec.Freq.MONTHLY -> if (interval == 1) "month" else "months"
                    RecurrenceSpec.Freq.YEARLY -> if (interval == 1) "year" else "years"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkMuted,
            )
        }
        if (freq == RecurrenceSpec.Freq.WEEKLY) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DayOfWeek.entries.forEach { d ->
                    val active = d in days
                    Box(
                        Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(if (active) c.accent else c.well)
                            .clickable(interactionSource = null, indication = ripple()) {
                                days = if (active) days - d else days + d
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            d.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) c.onAccent else c.ink,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        YsHairline(startInset = 20.dp)
        listOf("Never ends", "Ends after", "Ends on date").forEachIndexed { i, label ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = null, indication = ripple()) { endMode = i }
                    .padding(horizontal = 24.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
                if (i == 2 && endMode == 2) {
                    Stepper(count) { count = it.coerceIn(1, 999) }
                }
                if (endMode == i) {
                    Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(19.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        YsPrimaryButton(
            text = "Done",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            onClick = {
                val built = RecurrenceSpec(
                    freq = freq,
                    interval = interval,
                    byDay = if (freq == RecurrenceSpec.Freq.WEEKLY) days.toList() else emptyList(),
                    byMonthDay = if (freq == RecurrenceSpec.Freq.MONTHLY)
                        listOf(LocalDate.ofEpochDay(DateX.epochDay(start)).dayOfMonth) else emptyList(),
                    count = if (endMode == 2) count else null,
                    until = null,
                    weekStart = weekStart,
                ).toRule(allDay)
                onPick(built)
            },
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit) {
    val c = LocalYsColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(c.well)
                .clickable(interactionSource = null, indication = ripple()) { onChange(value - 1) },
            contentAlignment = Alignment.Center,
        ) { Icon(YsIcons.Minus, null, tint = c.ink, modifier = Modifier.size(15.dp)) }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = c.ink,
            modifier = Modifier.width(40.dp),
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(c.well)
                .clickable(interactionSource = null, indication = ripple()) { onChange(value + 1) },
            contentAlignment = Alignment.Center,
        ) { Icon(YsIcons.Plus, null, tint = c.ink, modifier = Modifier.size(15.dp)) }
    }
}

/**
 * The offsets Etar and Google Calendar offer out of the box. They are shortcuts,
 * not the allowed set: `Reminders.MINUTES` is an arbitrary int, and the picker
 * below accepts anything from "at the time" to four weeks before, so 7 or 36
 * minutes is a normal choice rather than a missing feature.
 */
private val REMINDER_PRESETS = listOf(0, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080)

/** Sentinel used by the settings sheet for the "Custom…" row. */
const val REMINDER_CUSTOM = Int.MIN_VALUE

/** The preset list, worded the same way everywhere. */
fun reminderPresetOptions(): List<Pair<Int, String>> =
    REMINDER_PRESETS.map { it to ReminderText.before(it) }

@Composable
fun ReminderSheet(
    selected: List<ReminderSpec>,
    onDismiss: () -> Unit,
    onPick: (List<ReminderSpec>) -> Unit,
) {
    val c = LocalYsColors.current
    val context = LocalContext.current
    var current by remember { mutableStateOf(selected.map { it.minutes }.toSet()) }
    var custom by remember { mutableStateOf(false) }

    // Presets first, then whatever custom offsets this event already carries, so
    // reopening the sheet shows 7 minutes as 7 minutes instead of dropping it.
    val rows = remember(current) {
        (REMINDER_PRESETS + current.filter { it !in REMINDER_PRESETS }).distinct().sorted()
    }
    val blocked = remember { !Notifications.canPost(context) }

    YsSheet(onDismiss = onDismiss) {
        SheetTitle("Reminders")
        if (blocked) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.accent.copy(alpha = 0.10f))
                    .clickable(interactionSource = null, indication = ripple()) {
                        Notifications.openSettings(context)
                    }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(YsIcons.Bell, null, tint = c.accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Notifications are off for this app — reminders will not appear",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
                Text("Fix", style = MaterialTheme.typography.labelLarge, color = c.accent)
            }
        }
        Column(Modifier.heightIn(max = 420.dp).padding(bottom = 8.dp)) {
            LazyColumn {
                items(rows) { minutes ->
                    val active = minutes in current
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(interactionSource = null, indication = ripple()) {
                                current = if (active) current - minutes else current + minutes
                            }
                            .padding(horizontal = 24.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            ReminderText.before(minutes),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(19.dp))
                    }
                    YsHairline(startInset = 24.dp)
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(interactionSource = null, indication = ripple()) { custom = true }
                            .padding(horizontal = 24.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(YsIcons.Plus, null, tint = c.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Custom time…",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        YsPrimaryButton(
            text = "Done",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            onClick = { onPick(current.sorted().map { ReminderSpec(it) }) },
        )
        Spacer(Modifier.height(12.dp))
    }

    if (custom) {
        CustomReminderDialog(
            onDismiss = { custom = false },
            onAdd = { minutes ->
                current = current + minutes
                custom = false
            },
        )
    }
}

/**
 * Number + unit, because "how many minutes" is not a list.
 *
 * The cap is four weeks: past that the offset is usually a date, not a reminder,
 * and the provider would keep an alarm armed for a month for no reason.
 */
@Composable
fun CustomReminderDialog(
    onDismiss: () -> Unit,
    onAdd: (Int) -> Unit,
) {
    val c = LocalYsColors.current
    var text by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(1) }   // 0 minutes, 1 hours, 2 days
    val factor = intArrayOf(1, 60, 1440)[unit]
    val number = text.toIntOrNull()
    val minutes = number?.times(factor)
    val valid = minutes != null && minutes in 0..40320

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(c.card)
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Text("Custom reminder", style = MaterialTheme.typography.headlineSmall, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                "Any offset, in minutes, hours or days",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkMuted,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.well)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (text.isEmpty()) {
                        Text("0", style = MaterialTheme.typography.titleLarge, color = c.inkFaint)
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { raw -> text = raw.filter { it.isDigit() }.take(5) },
                        textStyle = MaterialTheme.typography.titleLarge.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(10.dp))
                SegmentedPill(
                    items = listOf("min", "hours", "days"),
                    selectedIndex = unit,
                    onSelect = { unit = it },
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (valid) ReminderText.before(minutes!!) else "Enter a number up to 4 weeks",
                style = MaterialTheme.typography.bodyMedium,
                color = if (valid) c.inkMuted else c.inkFaint,
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Cancel",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.inkMuted,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(interactionSource = null, indication = ripple(), onClick = onDismiss)
                        .padding(vertical = 14.dp),
                    textAlign = TextAlign.Center,
                )
                YsPrimaryButton(
                    text = "Add",
                    modifier = Modifier.weight(1f),
                    enabled = valid,
                    onClick = { if (valid) onAdd(minutes!!) },
                )
            }
        }
    }
}

@Composable
fun CalendarPickerSheet(
    calendars: List<CalendarInfo>,
    selectedId: Long,
    onDismiss: () -> Unit,
    onPick: (CalendarInfo) -> Unit,
) {
    val c = LocalYsColors.current
    YsSheet(onDismiss = onDismiss) {
        SheetTitle("Calendar")
        Column(Modifier.padding(bottom = 16.dp)) {
            calendars.filter { it.canWrite }.forEach { cal ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = null, indication = ripple()) { onPick(cal) }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorDot(Color(cal.color), size = 14.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cal.name, style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(cal.accountLabel, style = MaterialTheme.typography.bodySmall, color = c.inkMuted)
                    }
                    if (cal.id == selectedId) {
                        Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

/** Generic single-choice sheet used by availability, delete scope and settings. */
@Composable
fun ChoiceSheet(
    title: String,
    options: List<Pair<Int, String>>,
    selected: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val c = LocalYsColors.current
    YsSheet(onDismiss = onDismiss) {
        SheetTitle(title)
        Column(Modifier.padding(bottom = 16.dp)) {
            options.forEach { (value, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = null, indication = ripple()) { onPick(value) }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        fontWeight = if (value == selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (value == selected) {
                        Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

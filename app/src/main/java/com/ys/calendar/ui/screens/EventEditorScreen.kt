package com.ys.calendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.core.DateX
import com.ys.calendar.data.CalendarInfo
import com.ys.calendar.data.CalendarRepository
import com.ys.calendar.data.DeleteScope
import com.ys.calendar.data.EventDraft
import com.ys.calendar.data.Guest
import com.ys.calendar.data.ReminderSpec
import com.ys.calendar.data.SaveScope
import com.ys.calendar.domain.Recurrence
import com.ys.calendar.ui.CalendarUiState
import com.ys.calendar.ui.components.ColorDot
import com.ys.calendar.ui.components.YsCard
import com.ys.calendar.ui.components.YsHairline
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.theme.LocalYsColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

private enum class EditorSheet {
    None, StartDate, StartTime, EndDate, EndTime, Repeat, Reminder, Calendar,
    Availability, Privacy, Zone, Delete,
}

@Composable
fun EventEditorScreen(
    state: CalendarUiState,
    repo: CalendarRepository,
    eventId: Long,
    presetStart: Long,
    presetAllDay: Boolean,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    previewDraft: EventDraft? = null,
) {
    val c = LocalYsColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val use24h = state.settings.is24Hour(androidx.compose.ui.platform.LocalContext.current)
    val writable = remember(state.calendars) { state.calendars.filter { it.canWrite } }
    var draft by remember { mutableStateOf<EventDraft?>(null) }
    var sheet by remember { mutableStateOf(EditorSheet.None) }
    var askScope by remember { mutableStateOf(false) }
    var savedOnce by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    LaunchedEffect(eventId, writable, previewDraft) {
        if (previewDraft != null) {
            draft = previewDraft
            return@LaunchedEffect
        }
        if (draft != null) return@LaunchedEffect
        if (eventId != 0L) {
            val existing = repo.event(eventId)
            if (existing != null) {
                val isInstance = presetStart > 0 && presetStart != existing.start
                val span = (existing.end - existing.start).coerceAtLeast(1_800_000L)
                draft = existing.copy(
                    start = if (isInstance) presetStart else existing.start,
                    end = if (isInstance) presetStart + span else existing.end,
                    allDay = if (isInstance) presetAllDay else existing.allDay,
                    // Remembering the tapped occurrence is what lets "this event
                    // only" write the override against the right instance.
                    originalInstanceTime = if (isInstance && existing.rrule != null) presetStart else existing.originalInstanceTime,
                    reminders = repo.reminders(eventId),
                    guests = repo.guests(eventId),
                )
                return@LaunchedEffect
            }
        }
        val cal = writable.firstOrNull { it.id == state.settings.lastCalendarId }
            ?: writable.firstOrNull()
            ?: return@LaunchedEffect
        val start = presetStart
        val duration = state.settings.defaultDuration * 60_000L
        draft = EventDraft(
            calendarId = cal.id,
            start = start,
            end = start + duration,
            allDay = presetAllDay,
            timeZone = java.util.TimeZone.getDefault().id,
            reminders = if (state.settings.defaultReminder >= 0)
                listOf(ReminderSpec(state.settings.defaultReminder)) else emptyList(),
        )
    }

    val d = draft
    if (d == null) {
        Column(
            Modifier.fillMaxSize().background(c.page).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (writable.isEmpty()) "No writable calendar" else "Loading…",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (writable.isEmpty())
                    "Add a calendar account in Android settings, or create a local calendar from the Calendars screen."
                else "",
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkMuted,
            )
        }
        return
    }

    fun update(block: (EventDraft) -> EventDraft) {
        draft = block(draft ?: return)
    }

    fun persist(saveScope: SaveScope) {
        val current = draft ?: return
        val fixed = current.copy(
            end = if (current.end <= current.start) current.start + if (current.allDay) DateX.MILLIS_PER_DAY else 3_600_000L else current.end,
            title = current.title.trim(),
        )
        scope.launch {
            val result = runCatching { repo.save(fixed, saveScope) }
            val error = result.exceptionOrNull()
            if (error == null) {
                onSaved()
            } else {
                // The provider's own words, not a generic sentence: "cannot
                // insert into a read-only calendar" is actionable, "could not
                // save" is not.
                android.util.Log.e("YsCalendar", "save failed", error)
                android.widget.Toast.makeText(
                    context,
                    "Could not save: " + (error.message ?: error.javaClass.simpleName),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(c.page)) {
        EditorTopBar(
            isNew = d.isNew,
            onClose = onClose,
            onSave = {
                if (!d.isNew && d.rrule != null && !savedOnce) askScope = true
                else persist(SaveScope.ALL)
            },
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(bottom = 40.dp),
        ) {
            // ---- title ------------------------------------------------------
            Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp)) {
                if (d.title.isEmpty()) {
                    Text(
                        "Add title",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.inkFaint,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                BasicTextField(
                    value = d.title,
                    onValueChange = { v -> update { it.copy(title = v) } },
                    textStyle = MaterialTheme.typography.headlineLarge.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocus)
                        .padding(vertical = 6.dp),
                )
            }
            Spacer(Modifier.height(10.dp))

            // ---- when -------------------------------------------------------
            YsCard(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("All day", style = MaterialTheme.typography.titleMedium, color = c.ink, modifier = Modifier.weight(1f))
                    Switch(
                        checked = d.allDay,
                        onCheckedChange = { on ->
                            update { cur ->
                                if (on) {
                                    val day = DateX.epochDay(cur.start)
                                    val endDay = DateX.epochDay(cur.end).let { if (it <= day) day + 1 else it }
                                    cur.copy(
                                        allDay = true,
                                        start = DateX.millisAtStartOfDay(day, ZoneOffset.UTC),
                                        end = DateX.millisAtStartOfDay(endDay, ZoneOffset.UTC),
                                    )
                                } else {
                                    val day = DateX.epochDay(cur.start)
                                    val base = DateX.millisAtStartOfDay(day) + 9 * 3_600_000L
                                    cur.copy(allDay = false, start = base, end = base + 3_600_000L)
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = c.accent,
                            checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = c.inkFaint,
                            uncheckedTrackColor = c.wellStrong,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                YsHairline()
                TimeField(
                    label = "Starts",
                    millis = d.start,
                    allDay = d.allDay,
                    use24h = use24h,
                    onDate = { sheet = EditorSheet.StartDate },
                    onTime = { sheet = EditorSheet.StartTime },
                )
                YsHairline()
                TimeField(
                    label = "Ends",
                    millis = d.end,
                    allDay = d.allDay,
                    use24h = use24h,
                    onDate = { sheet = EditorSheet.EndDate },
                    onTime = { sheet = EditorSheet.EndTime },
                )
            }

            Spacer(Modifier.height(14.dp))

            // ---- options ----------------------------------------------------
            YsCard(Modifier.padding(horizontal = 16.dp)) {
                EditorRow(
                    icon = YsIcons.Repeat,
                    label = "Repeat",
                    value = Recurrence.describe(d.rrule, d.start, d.allDay),
                    onClick = { sheet = EditorSheet.Repeat },
                )
                YsHairline()
                EditorRow(
                    icon = YsIcons.Bell,
                    label = "Reminder",
                    value = reminderLabel(d.reminders),
                    onClick = { sheet = EditorSheet.Reminder },
                )
                YsHairline()
                EditorRow(
                    icon = YsIcons.Month,
                    label = "Calendar",
                    value = writable.firstOrNull { it.id == d.calendarId }?.name ?: "—",
                    dot = Color(writable.firstOrNull { it.id == d.calendarId }?.color ?: 0xFF3482FF.toInt()),
                    onClick = { sheet = EditorSheet.Calendar },
                )
                YsHairline()
                EditorRow(
                    icon = YsIcons.Clock,
                    label = "Availability",
                    value = if (d.availability == android.provider.CalendarContract.Events.AVAILABILITY_FREE) "Free" else "Busy",
                    onClick = { sheet = EditorSheet.Availability },
                )
                YsHairline()
                EditorRow(
                    icon = YsIcons.Lock,
                    label = "Privacy",
                    value = when (d.accessLevel) {
                        android.provider.CalendarContract.Events.ACCESS_PUBLIC -> "Public"
                        android.provider.CalendarContract.Events.ACCESS_PRIVATE -> "Private"
                        else -> "Default"
                    },
                    onClick = { sheet = EditorSheet.Privacy },
                )
                YsHairline()
                EditorRow(
                    icon = YsIcons.Globe,
                    label = "Time zone",
                    value = if (d.allDay) "Local date" else zoneLabel(d.timeZone),
                    onClick = { if (!d.allDay) sheet = EditorSheet.Zone },
                )
            }

            Spacer(Modifier.height(14.dp))

            // ---- notes ------------------------------------------------------
            YsCard(Modifier.padding(horizontal = 16.dp)) {
                EditorField(
                    icon = YsIcons.Place,
                    value = d.location,
                    placeholder = "Add location",
                    onChange = { v -> update { it.copy(location = v) } },
                    singleLine = true,
                )
                YsHairline()
                EditorField(
                    icon = YsIcons.Agenda,
                    value = d.description,
                    placeholder = "Add notes",
                    onChange = { v -> update { it.copy(description = v) } },
                    minHeight = 96.dp,
                )
            }

            Spacer(Modifier.height(14.dp))

            // ---- guests -----------------------------------------------------
            YsCard(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(YsIcons.Person, null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("Guests", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (d.guests.isEmpty()) "Just you" else "${d.guests.size + 1}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted,
                    )
                }
                d.guests.forEach { guest ->
                    YsHairline()
                    Row(
                        Modifier.fillMaxWidth().padding(start = 50.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = guest.name.ifBlank { guest.email },
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.ink,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Text(
                                text = guestStatus(guest.status),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted,
                                maxLines = 1,
                            )
                        }
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(interactionSource = null, indication = ripple()) {
                                    update { cur -> cur.copy(guests = cur.guests.filterNot { it.email == guest.email }) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(YsIcons.Close, "Remove", tint = c.inkFaint, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                YsHairline()
                GuestField(
                    onAdd = { email ->
                        update { cur ->
                            if (cur.guests.any { it.email.equals(email, true) }) cur
                            else cur.copy(guests = cur.guests + Guest(name = email, email = email))
                        }
                    },
                )
            }

            if (!d.isNew) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .clickable(interactionSource = null, indication = ripple()) { sheet = EditorSheet.Delete }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Delete event", style = MaterialTheme.typography.titleMedium, color = c.sunday)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .clickable(interactionSource = null, indication = ripple()) {
                            // A copy is a brand new row: no id, no instance
                            // override, no series link.
                            draft = d.copy(
                                id = 0L,
                                originalId = null,
                                originalInstanceTime = null,
                                originalSyncId = null,
                                selfStatus = android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_NONE,
                            )
                        }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(YsIcons.Copy, null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Duplicate as new event", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    // ------------------------------------------------------------- sheets
    when (sheet) {
        EditorSheet.StartDate -> DatePickerSheet(
            initial = editorDate(d.start, d.allDay),
            weekStart = state.settings.weekStart,
            today = DateX.today(),
            onDismiss = { sheet = EditorSheet.None },
            onPick = { date ->
                sheet = EditorSheet.None
                update { cur ->
                    val duration = (cur.end - cur.start).coerceAtLeast(if (cur.allDay) DateX.MILLIS_PER_DAY else 1_800_000L)
                    val newStart = combine(date, cur.start, cur.allDay)
                    cur.copy(start = newStart, end = newStart + duration)
                }
            },
        )

        EditorSheet.EndDate -> DatePickerSheet(
            initial = editorDate(d.end, d.allDay),
            weekStart = state.settings.weekStart,
            today = DateX.today(),
            onDismiss = { sheet = EditorSheet.None },
            onPick = { date ->
                sheet = EditorSheet.None
                update { cur ->
                    val newEnd = combine(date, cur.end, cur.allDay)
                    cur.copy(end = if (newEnd <= cur.start) cur.start + DateX.MILLIS_PER_DAY else newEnd)
                }
            },
        )

        EditorSheet.StartTime -> TimePickerSheet(
            initial = editorTime(d.start),
            use24h = use24h,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { time ->
                sheet = EditorSheet.None
                update { cur ->
                    val date = DateX.localDate(DateX.epochDay(cur.start))
                    val newStart = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val duration = (cur.end - cur.start).coerceAtLeast(1_800_000L)
                    cur.copy(start = newStart, end = newStart + duration)
                }
            },
        )

        EditorSheet.EndTime -> TimePickerSheet(
            initial = editorTime(d.end),
            use24h = use24h,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { time ->
                sheet = EditorSheet.None
                update { cur ->
                    val date = DateX.localDate(DateX.epochDay(cur.end))
                    var newEnd = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    if (newEnd <= cur.start) newEnd += DateX.MILLIS_PER_DAY
                    cur.copy(end = newEnd)
                }
            },
        )

        EditorSheet.Repeat -> RecurrenceSheet(
            rrule = d.rrule,
            start = d.start,
            allDay = d.allDay,
            weekStart = state.settings.weekStart,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { rule ->
                sheet = EditorSheet.None
                update { it.copy(rrule = rule) }
            },
        )

        EditorSheet.Reminder -> ReminderSheet(
            selected = d.reminders,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { list ->
                sheet = EditorSheet.None
                update { it.copy(reminders = list) }
            },
        )

        EditorSheet.Calendar -> CalendarPickerSheet(
            calendars = state.calendars,
            selectedId = d.calendarId,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { cal: CalendarInfo ->
                sheet = EditorSheet.None
                update { it.copy(calendarId = cal.id) }
            },
        )

        EditorSheet.Availability -> ChoiceSheet(
            title = "Show me as",
            options = listOf(
                android.provider.CalendarContract.Events.AVAILABILITY_BUSY to "Busy",
                android.provider.CalendarContract.Events.AVAILABILITY_FREE to "Free",
            ),
            selected = d.availability,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { v ->
                sheet = EditorSheet.None
                update { it.copy(availability = v) }
            },
        )

        EditorSheet.Privacy -> ChoiceSheet(
            title = "Privacy",
            options = listOf(
                android.provider.CalendarContract.Events.ACCESS_DEFAULT to "Default",
                android.provider.CalendarContract.Events.ACCESS_PUBLIC to "Public",
                android.provider.CalendarContract.Events.ACCESS_PRIVATE to "Private",
            ),
            selected = d.accessLevel,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { v ->
                sheet = EditorSheet.None
                update { it.copy(accessLevel = v) }
            },
        )

        EditorSheet.Zone -> ZoneSheet(
            current = d.timeZone,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { id ->
                sheet = EditorSheet.None
                update { it.copy(timeZone = id) }
            },
        )

        EditorSheet.Delete -> ChoiceSheet(
            title = "Delete event",
            options = buildList {
                add(0 to "This event")
                if (d.rrule != null) {
                    add(1 to "This and following events")
                    add(2 to "All events")
                }
            },
            selected = -1,
            onDismiss = { sheet = EditorSheet.None },
            onPick = { choice ->
                sheet = EditorSheet.None
                scope.launch {
                    val deleteScope = when (choice) {
                        0 -> if (d.rrule == null) DeleteScope.ALL else DeleteScope.THIS
                        1 -> DeleteScope.THIS_AND_FOLLOWING
                        else -> DeleteScope.ALL
                    }
                    val result = runCatching { repo.delete(d, deleteScope, d.start) }
                    val error = result.exceptionOrNull()
                    if (error == null) {
                        onSaved()
                    } else {
                        android.util.Log.e("YsCalendar", "delete failed", error)
                        android.widget.Toast.makeText(
                            context,
                            "Could not delete: " + (error.message ?: error.javaClass.simpleName),
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            },
        )

        EditorSheet.None -> Unit
    }

    if (askScope) {
        AlertDialog(
            onDismissRequest = { askScope = false },
            containerColor = c.card,
            shape = RoundedCornerShape(26.dp),
            title = { Text("Edit repeating event", color = c.ink) },
            text = { Text("Do you want to change only this event, or every event in the series?", color = c.inkMuted) },
            confirmButton = {
                TextButton(onClick = { askScope = false; savedOnce = true; persist(SaveScope.THIS) }) {
                    Text("This event", color = c.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { askScope = false; savedOnce = true; persist(SaveScope.ALL) }) {
                    Text("All events", color = c.accent)
                }
            },
        )
    }
}

@Composable
private fun EditorTopBar(isNew: Boolean, onClose: () -> Unit, onSave: () -> Unit) {
    val c = LocalYsColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(interactionSource = null, indication = ripple(), onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(YsIcons.Close, "Close", tint = c.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isNew) "New event" else "Edit event",
            style = MaterialTheme.typography.titleLarge,
            color = c.ink,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(interactionSource = null, indication = ripple(), onClick = onSave)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text("Save", style = MaterialTheme.typography.titleMedium, color = c.accent)
        }
    }
}

@Composable
private fun TimeField(
    label: String,
    millis: Long,
    allDay: Boolean,
    use24h: Boolean,
    onDate: () -> Unit,
    onTime: () -> Unit,
) {
    val c = LocalYsColors.current
    val date = editorDate(millis, allDay)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = c.inkMuted, modifier = Modifier.width(62.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(interactionSource = null, indication = ripple(), onClick = onDate)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = DateX.dayMediumYear(date),
                style = MaterialTheme.typography.titleMedium,
                color = c.ink,
            )
        }
        Spacer(Modifier.weight(1f))
        if (!allDay) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.well)
                    .clickable(interactionSource = null, indication = ripple(), onClick = onTime)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Text(
                    text = DateX.time(millis, use24h),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.accent,
                )
            }
        }
    }
}

@Composable
private fun EditorRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    dot: Color? = null,
) {
    val c = LocalYsColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(interactionSource = null, indication = ripple(), onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = c.ink)
        Spacer(Modifier.weight(1f))
        if (dot != null) {
            ColorDot(dot, size = 10.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
            maxLines = 1,
            modifier = Modifier.widthIn(max = 200.dp),
        )
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(YsIcons.ChevronRight, null, tint = c.inkFaint, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun EditorField(
    icon: ImageVector,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    singleLine: Boolean = false,
    minHeight: androidx.compose.ui.unit.Dp = 24.dp,
) {
    val c = LocalYsColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Icon(icon, null, tint = c.inkMuted, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).heightIn(min = minHeight)) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.inkFaint)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                singleLine = singleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (singleLine) KeyboardType.Text else KeyboardType.Text,
                    imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun editorDate(millis: Long, allDay: Boolean): LocalDate =
    if (allDay) LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC)
    else LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

private fun editorTime(millis: Long): LocalTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).toLocalTime()

private fun combine(date: LocalDate, millis: Long, allDay: Boolean): Long =
    if (allDay) date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    else date.atTime(editorTime(millis)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun reminderLabel(list: List<ReminderSpec>): String = when {
    list.isEmpty() -> "None"
    list.size == 1 -> com.ys.calendar.core.ReminderText.before(list.first().minutes)
    else -> "${list.size} reminders"
}

private fun zoneLabel(id: String): String = runCatching {
    java.util.TimeZone.getTimeZone(id).getDisplayName(false, java.util.TimeZone.SHORT)
}.getOrDefault(id)

@Composable
private fun GuestField(onAdd: (String) -> Unit) {
    val c = LocalYsColors.current
    var text by remember { mutableStateOf("") }
    Row(
        Modifier.fillMaxWidth().padding(start = 50.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text("Add guest email", style = MaterialTheme.typography.bodyLarge, color = c.inkFaint)
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onDone = {
                        val v = text.trim()
                        if (v.contains("@")) {
                            onAdd(v)
                            text = ""
                        }
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val ready = text.contains("@")
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (ready) c.accentSoft else Color.Transparent)
                .clickable(enabled = ready) {
                    onAdd(text.trim())
                    text = ""
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                YsIcons.Plus,
                "Add",
                tint = if (ready) c.accent else c.inkFaint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun guestStatus(status: Int): String = when (status) {
    android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED -> "Accepted"
    android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED -> "Declined"
    android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_INVITED -> "Invited"
    android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_TENTATIVE -> "Maybe"
    else -> "Not replied"
}

/**
 * A searchable list of every time zone the platform knows. Etar ships the same
 * thing; a fixed shortlist would be wrong for most of the world.
 */
@Composable
private fun ZoneSheet(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val c = LocalYsColors.current
    var query by remember { mutableStateOf("") }
    val zones = remember(query) {
        val all = java.time.ZoneId.getAvailableZoneIds().sorted()
        val q = query.trim()
        if (q.isEmpty()) all else all.filter { it.contains(q, ignoreCase = true) }
    }
    YsSheet(onDismiss = onDismiss) {
        SheetTitle("Time zone")
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
            if (query.isEmpty()) {
                Text("Search zones", style = MaterialTheme.typography.bodyLarge, color = c.inkFaint)
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                cursorBrush = SolidColor(c.accent),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.well)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
        LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 6.dp)) {
            items(zones, key = { it }) { id ->
                val selected = id == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = null, indication = ripple()) { onPick(id) }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = id.replace('_', ' '),
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.ink,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

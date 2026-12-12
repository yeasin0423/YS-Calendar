package com.ys.calendar.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ys.calendar.core.DateX
import com.ys.calendar.core.ReminderText
import com.ys.calendar.data.CalendarAccount
import com.ys.calendar.data.CalendarInfo
import com.ys.calendar.data.HolidayCountry
import com.ys.calendar.data.Settings
import com.ys.calendar.ui.components.ColorDot
import com.ys.calendar.ui.components.YsCard
import com.ys.calendar.ui.components.YsGroup
import com.ys.calendar.ui.components.YsHairline
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.components.YsRow
import com.ys.calendar.ui.components.YsSwitchRow
import com.ys.calendar.reminder.Notifications
import com.ys.calendar.ui.theme.AccentSeeds
import com.ys.calendar.ui.theme.LocalYsColors
import java.time.LocalDate

@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = LocalYsColors.current
    Column(Modifier.fillMaxSize().background(c.page)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).clickable(interactionSource = null, indication = ripple(), onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(YsIcons.ArrowBack, "Back", tint = c.ink, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.ink)
        }
        content()
    }
}

@Composable
fun SettingsScreen(
    settings: Settings,
    scroll: ScrollState,
    onBack: () -> Unit,
    onAppearance: () -> Unit,
    onCalendars: () -> Unit,
    onHolidays: () -> Unit,
    onAbout: () -> Unit,
    onDefaultView: (Int) -> Unit,
    onWeekStart: (Int) -> Unit,
    onWeekNumbers: (Boolean) -> Unit,
    onShowDeclined: (Boolean) -> Unit,
    onDefaultReminder: (Int) -> Unit,
    onDefaultDuration: (Int) -> Unit,
    onNotifications: (Boolean) -> Unit,
    onClockFormat: (Boolean) -> Unit,
) {
    var sheet by remember { mutableStateOf(0) }
    val c = LocalYsColors.current
    val context = LocalContext.current

    // Re-read on every resume, so the two rows below are correct after the user
    // comes back from the system settings they were sent to.
    var alerts by remember { mutableStateOf(alertStatus(context)) }
    LifecycleResumeEffect(Unit) {
        alerts = alertStatus(context)
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        alerts = alertStatus(context)
    }
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        else Notifications.openSettings(context)
    }

    SettingsScaffold("Settings", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 30.dp)) {
            YsGroup("Appearance") {
                YsRow(
                    title = "Theme and colour",
                    subtitle = listOf("Follow system", "Light", "Dark").getOrElse(settings.themeMode) { "Follow system" },
                    leadingIcon = YsIcons.Palette,
                    showChevron = true,
                    onClick = onAppearance,
                )
            }
            YsGroup("Calendar view") {
                YsRow(
                    title = "Default view",
                    subtitle = listOf("Month", "Week", "Day", "Agenda").getOrElse(settings.defaultView) { "Month" },
                    leadingIcon = YsIcons.Month,
                    showChevron = true,
                    onClick = { sheet = 1 },
                )
                YsHairline()
                YsRow(
                    title = "Week starts on",
                    subtitle = java.time.DayOfWeek.of(if (settings.weekStart == 0) 7 else settings.weekStart)
                        .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()),
                    leadingIcon = YsIcons.Week,
                    showChevron = true,
                    onClick = { sheet = 2 },
                )
                YsHairline()
                YsSwitchRow(
                    title = "Show week numbers",
                    checked = settings.showWeekNumbers,
                    onCheckedChange = onWeekNumbers,
                    leadingIcon = YsIcons.Agenda,
                )
                YsHairline()
                YsSwitchRow(
                    title = "Show declined events",
                    checked = settings.showDeclined,
                    onCheckedChange = onShowDeclined,
                    leadingIcon = YsIcons.Person,
                )
            }
            YsGroup("New events") {
                YsRow(
                    title = "Default reminder",
                    subtitle = if (settings.defaultReminder < 0) "None"
                    else ReminderText.before(settings.defaultReminder),
                    leadingIcon = YsIcons.Bell,
                    showChevron = true,
                    onClick = { sheet = 3 },
                )
                YsHairline()
                YsRow(
                    title = "Default duration",
                    subtitle = if (settings.defaultDuration >= 60) "${settings.defaultDuration / 60} hour"
                    else "${settings.defaultDuration} minutes",
                    leadingIcon = YsIcons.Clock,
                    showChevron = true,
                    onClick = { sheet = 4 },
                )
            }
            YsGroup("Alerts") {
                YsSwitchRow(
                    title = "Event reminders",
                    subtitle = "Notify me when a reminder is due",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { v ->
                        // Turning reminders on while the system has them blocked
                        // used to be a silent no-op: the switch went on, nothing
                        // was ever posted.
                        if (v && !alerts.notifications) askNotifications()
                        onNotifications(v)
                    },
                    leadingIcon = YsIcons.Bell,
                )
                YsHairline()
                YsRow(
                    title = "Notification permission",
                    subtitle = when {
                        !alerts.permission -> "Not granted — tap to allow"
                        !alerts.notifications -> "Allowed, but notifications are switched off"
                        else -> "Allowed"
                    },
                    leadingIcon = YsIcons.Bell,
                    showChevron = true,
                    onClick = {
                        if (!alerts.permission && Build.VERSION.SDK_INT >= 33) askNotifications()
                        else Notifications.openSettings(context)
                    },
                )
                YsHairline()
                YsRow(
                    title = "Exact alarms",
                    subtitle = if (alerts.exact) "Reminders fire on the minute"
                    else "Approximate — reminders can be up to 10 minutes late",
                    leadingIcon = YsIcons.Clock,
                    showChevron = true,
                    onClick = { Notifications.openExactAlarmSettings(context) },
                )
                YsHairline()
                YsSwitchRow(
                    title = "24-hour time",
                    subtitle = if (settings.followSystemClock) "Following the system clock format" else null,
                    checked = settings.is24Hour(androidx.compose.ui.platform.LocalContext.current),
                    onCheckedChange = onClockFormat,
                    leadingIcon = YsIcons.Clock,
                )
            }
            YsGroup("Data") {
                YsRow(
                    title = "Calendars",
                    subtitle = "Accounts, visibility and sync",
                    leadingIcon = YsIcons.Month,
                    showChevron = true,
                    onClick = onCalendars,
                )
                YsHairline()
                YsRow(
                    title = "Holidays",
                    subtitle = HolidayCountry.from(settings.holidayCountry).label,
                    leadingIcon = YsIcons.Flag,
                    showChevron = true,
                    onClick = onHolidays,
                )
            }
            YsGroup("About") {
                YsRow(
                    title = "YS Calendar",
                    subtitle = "Version ${com.ys.calendar.BuildConfig.VERSION_NAME}",
                    leadingIcon = YsIcons.Info,
                    showChevron = true,
                    onClick = onAbout,
                )
            }
            Text(
                text = "Calendar data stays on this device and in the accounts you added.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkFaint,
                modifier = Modifier.padding(horizontal = 34.dp, vertical = 18.dp),
            )
        }
    }

    when (sheet) {
        1 -> ChoiceSheet(
            "Default view",
            listOf(0 to "Month", 1 to "Week", 2 to "Day", 3 to "Agenda"),
            settings.defaultView,
            { sheet = 0 },
            { sheet = 0; onDefaultView(it) },
        )

        2 -> ChoiceSheet(
            "Week starts on",
            (0..6).map { i ->
                i to java.time.DayOfWeek.of(if (i == 0) 7 else i)
                    .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
            },
            settings.weekStart,
            { sheet = 0 },
            { sheet = 0; onWeekStart(it) },
        )

        3 -> {
            // A custom default already in use has to appear in the list, or the
            // sheet opens with nothing ticked.
            val options = buildList {
                add(-1 to "None")
                addAll(reminderPresetOptions())
                if (settings.defaultReminder > 0 && none { it.first == settings.defaultReminder }) {
                    add(settings.defaultReminder to ReminderText.before(settings.defaultReminder))
                }
                add(REMINDER_CUSTOM to "Custom time…")
            }
            ChoiceSheet(
                "Default reminder",
                options,
                settings.defaultReminder,
                { sheet = 0 },
                { v -> if (v == REMINDER_CUSTOM) sheet = 5 else { sheet = 0; onDefaultReminder(v) } },
            )
        }

        5 -> CustomReminderDialog(
            onDismiss = { sheet = 0 },
            onAdd = { minutes -> sheet = 0; onDefaultReminder(minutes) },
        )

        4 -> ChoiceSheet(
            "Default duration",
            listOf(30 to "30 minutes", 60 to "1 hour", 90 to "1 hour 30 minutes", 120 to "2 hours"),
            settings.defaultDuration,
            { sheet = 0 },
            { sheet = 0; onDefaultDuration(it) },
        )

        else -> Unit
    }
}

@Composable
fun AppearanceScreen(
    settings: Settings,
    scroll: ScrollState,
    onBack: () -> Unit,
    onTheme: (Int) -> Unit,
    onAccent: (Int) -> Unit,
    onSystemAccent: (Boolean) -> Unit,
) {
    val c = LocalYsColors.current
    SettingsScaffold("Appearance", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 30.dp)) {
            YsGroup("Theme") {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "System", 1 to "Light", 2 to "Dark").forEach { (value, label) ->
                        ThemeCard(
                            label = label,
                            selected = settings.themeMode == value,
                            modifier = Modifier.weight(1f),
                            onClick = { onTheme(value) },
                        )
                    }
                }
            }
            YsGroup("Accent colour") {
                Column(Modifier.padding(16.dp)) {
                    AccentSeeds.chunked(5).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            row.forEachIndexed { index, option ->
                                val globalIndex = AccentSeeds.indexOf(option)
                                AccentSwatch(
                                    color = option.light,
                                    label = option.name,
                                    selected = settings.accentIndex == globalIndex && !settings.useSystemAccent,
                                    onClick = { onAccent(globalIndex) },
                                )
                            }
                            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                YsHairline()
                YsSwitchRow(
                    title = "Match system wallpaper",
                    subtitle = "Use the device's dynamic colour (Android 12+)",
                    checked = settings.useSystemAccent,
                    onCheckedChange = onSystemAccent,
                    leadingIcon = YsIcons.Palette,
                )
            }
            YsGroup("App icon") {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconPreview()
                    Spacer(Modifier.width(18.dp))
                    Column {
                        Text("Live date icon", style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "The launcher icon shows today's date and updates itself at midnight, " +
                                "even if the app is never opened.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted,
                        )
                    }
                }
            }
        }
    }
}

/** Delegates to the shared badge so the preview and the real icon never drift. */
@Composable
fun AppIconPreview(size: androidx.compose.ui.unit.Dp = 64.dp, date: LocalDate = DateX.today()) {
    com.ys.calendar.ui.components.AppIconBadge(size = size, date = date)
}

@Composable
private fun ThemeCard(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalYsColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) c.accent else c.hairline,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(interactionSource = null, indication = ripple(), onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when (label) {
                        "Light" -> Color(0xFFF3F4F7)
                        "Dark" -> Color(0xFF0A0A0C)
                        else -> Color(0xFF6E7076)
                    }
                ),
        ) {
            if (label == "System") {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Color(0xFFF3F4F7), Color(0xFF0A0A0C))))
                )
            }
            Box(
                Modifier
                    .padding(6.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (label == "Dark") Color(0xFF2A2C31) else Color(0xFFD9DBE1))
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) c.accent else c.inkMuted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun AccentSwatch(color: Color, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalYsColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = null, indication = ripple(), onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(color)
                .then(if (selected) Modifier.border(2.5.dp, c.ink, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(YsIcons.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.5.sp,
            color = if (selected) c.ink else c.inkMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
fun CalendarsScreen(
    scroll: ScrollState,
    calendars: List<CalendarInfo>,
    accounts: List<CalendarAccount>,
    onBack: () -> Unit,
    onToggle: (CalendarInfo) -> Unit,
    onSync: (CalendarAccount) -> Unit,
    onRefresh: () -> Unit,
) {
    val c = LocalYsColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    SettingsScaffold("Calendars", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 30.dp)) {
            if (calendars.isEmpty()) {
                Text(
                    "No calendars yet. Add a Google account in Android settings, then come back here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.inkMuted,
                    modifier = Modifier.padding(24.dp),
                )
            }
            accounts.forEach { account ->
                val list = calendars.filter { it.accountType == account.type && it.accountName == account.name }
                YsGroup(account.label) {
                    list.forEachIndexed { index, cal ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(interactionSource = null, indication = ripple()) { onToggle(cal) }
                                .padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ColorDot(Color(cal.color), size = 13.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cal.name, style = MaterialTheme.typography.titleMedium, color = c.ink)
                                if (!cal.canWrite) {
                                    Text(
                                        "Read only",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkFaint,
                                    )
                                }
                            }
                            Switch(
                                checked = cal.visible,
                                onCheckedChange = { onToggle(cal) },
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
                        if (index != list.lastIndex) YsHairline()
                    }
                    if (!account.isLocal) {
                        YsHairline()
                        YsRow(
                            title = "Sync now",
                            subtitle = "Pull the latest events from ${account.name}",
                            leadingIcon = YsIcons.Sync,
                            onClick = { onSync(account) },
                        )
                    }
                }
            }
            YsGroup("Accounts") {
                YsRow(
                    title = "Add an account",
                    subtitle = "Google, Exchange or any calendar sync adapter",
                    leadingIcon = YsIcons.Person,
                    showChevron = true,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_ADD_ACCOUNT).apply {
                                    putExtra(
                                        android.provider.Settings.EXTRA_ACCOUNT_TYPES,
                                        arrayOf("com.google", "com.android.exchange"),
                                    )
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    },
                )
                YsHairline()
                YsRow(
                    title = "Refresh calendars",
                    subtitle = "Re-read calendars from the device",
                    leadingIcon = YsIcons.Sync,
                    onClick = onRefresh,
                )
            }
            Text(
                "YS Calendar reads and writes the same Calendar Provider data as every other " +
                    "calendar app on this device, so nothing is duplicated or locked in.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkFaint,
                modifier = Modifier.padding(horizontal = 34.dp, vertical = 18.dp),
            )
        }
    }
}

@Composable
fun HolidaysScreen(
    scroll: ScrollState,
    selected: String,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
) {
    val c = LocalYsColors.current
    SettingsScaffold("Holidays", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 30.dp)) {
            YsGroup("Show public holidays") {
                HolidayCountry.entries.forEachIndexed { index, country ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(interactionSource = null, indication = ripple()) { onPick(country.code) }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            country.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected == country.code) {
                            Icon(YsIcons.Check, null, tint = c.accent, modifier = Modifier.size(19.dp))
                        }
                    }
                    if (index != HolidayCountry.entries.lastIndex) YsHairline()
                }
            }
            Text(
                "Holidays are computed on the device — no network, no downloads. Islamic and " +
                    "lunar holidays come from a built-in table and may differ by a day from local " +
                    "moon sightings.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkFaint,
                modifier = Modifier.padding(horizontal = 34.dp, vertical = 18.dp),
            )
        }
    }
}

@Composable
fun AboutScreen(scroll: ScrollState, onBack: () -> Unit) {
    val c = LocalYsColors.current
    SettingsScaffold("About", onBack) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            AppIconPreview(size = 96.dp)
            Spacer(Modifier.height(16.dp))
            Text("YS Calendar", style = MaterialTheme.typography.headlineMedium, color = c.ink)
            Text("Version ${com.ys.calendar.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
            Spacer(Modifier.height(24.dp))
            YsCard(Modifier.fillMaxWidth()) {
                YsRow(
                    title = "Built with",
                    subtitle = "Kotlin · Jetpack Compose · Calendar Provider",
                    leadingIcon = YsIcons.Info,
                )
                YsHairline()
                YsRow(
                    title = "Design",
                    subtitle = "One UI inspired surfaces, type scale and motion",
                    leadingIcon = YsIcons.Palette,
                )
                YsHairline()
                YsRow(
                    title = "Dynamic icon",
                    subtitle = "217 date-stamped adaptive icons, swapped at midnight",
                    leadingIcon = YsIcons.Month,
                )
                YsHairline()
                YsRow(
                    title = "Reference",
                    subtitle = "Functionality modelled on Etar (LineageOS)",
                    leadingIcon = YsIcons.Agenda,
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "A from-scratch implementation. No Etar source code is used; the Calendar " +
                    "Provider is the shared contract.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(30.dp))
        }
    }
}


private data class AlertStatus(
    val permission: Boolean,
    val notifications: Boolean,
    val exact: Boolean,
)

private fun alertStatus(context: android.content.Context) = AlertStatus(
    permission = Notifications.hasPermission(context),
    notifications = Notifications.canPost(context),
    exact = Notifications.canScheduleExact(context),
)

package com.ys.calendar

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import androidx.compose.foundation.isSystemInDarkTheme
import com.ys.calendar.core.DateX
import com.ys.calendar.reminder.Notifications
import com.ys.calendar.ui.CalendarUiState
import com.ys.calendar.ui.CalendarViewModel
import com.ys.calendar.ui.ViewMode
import com.ys.calendar.ui.components.AppIconBadge
import com.ys.calendar.ui.components.YsBadge
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.components.YsPrimaryButton
import com.ys.calendar.ui.screens.AboutScreen
import com.ys.calendar.ui.screens.AppearanceScreen
import com.ys.calendar.ui.screens.CalendarScreen
import com.ys.calendar.ui.screens.CalendarsScreen
import com.ys.calendar.ui.screens.EventEditorScreen
import com.ys.calendar.ui.screens.HolidaysScreen
import com.ys.calendar.ui.screens.SearchScreen
import com.ys.calendar.ui.screens.SettingsScreen
import com.ys.calendar.ui.theme.LocalYsColors
import com.ys.calendar.ui.theme.YsTheme
import java.time.YearMonth

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_EVENT = "open_event"
        const val EXTRA_NEW_EVENT_START = "new_event_start"
    }

    private val viewModel: CalendarViewModel by viewModels()
    private var pendingEventId by mutableStateOf<Long?>(null)
    private var pendingNewStart by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readIntent(intent)

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val dark = when (state.settings.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            val view = LocalView.current
            LaunchedEffect(dark) {
                val window = (view.context as? ComponentActivity)?.window ?: return@LaunchedEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            YsTheme(
                darkTheme = dark,
                accentIndex = state.settings.accentIndex,
                useSystemAccent = state.settings.useSystemAccent,
            ) {
                AppRoot(
                    state = state,
                    vm = viewModel,
                    pendingEventId = pendingEventId,
                    pendingNewStart = pendingNewStart,
                    onConsumed = { pendingEventId = null; pendingNewStart = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_INSERT -> {
                pendingNewStart = intent.getLongExtra(
                    android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                    DateX.millisAtStartOfDay(DateX.today().toEpochDay()) + 9 * 3_600_000L,
                )
            }

            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                val id = intent.getLongExtra("_id", -1L)
                if (id > 0) pendingEventId = id
            }
        }
        val open = intent.getLongExtra(EXTRA_OPEN_EVENT, -1L)
        if (open > 0) pendingEventId = open
    }
}

private sealed interface Nav {
    data object Home : Nav
    data class Editor(val eventId: Long, val start: Long, val allDay: Boolean) : Nav
    data object Settings : Nav
    data object Appearance : Nav
    data object Calendars : Nav
    data object Holidays : Nav
    data object About : Nav
    data object Search : Nav
}

@Composable
private fun AppRoot(
    state: CalendarUiState,
    vm: CalendarViewModel,
    pendingEventId: Long?,
    pendingNewStart: Long?,
    onConsumed: () -> Unit,
) {
    val c = LocalYsColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = (context.applicationContext as YsCalendarApp).container.calendarRepository
    var stack by remember { mutableStateOf<List<Nav>>(listOf(Nav.Home)) }

    // Scroll positions live here, not inside the screens. AnimatedContent
    // disposes the outgoing screen, so a screen that owned its own ScrollState
    // would jump back to the top every time you returned to it.
    val scrollRegistry = remember { mutableMapOf<String, ScrollState>() }
    fun scrollFor(key: String): ScrollState = scrollRegistry.getOrPut(key) { ScrollState(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        vm.onPermissionResult(result[Manifest.permission.READ_CALENDAR] == true)
    }

    // Android 13 made notifications a runtime permission. Nothing asked for it,
    // so every reminder was posted into a channel the user had never approved:
    // notify() returned normally, the notification was dropped, and the app
    // looked like it had no reminder engine at all. Asked once, right after the
    // calendar permission, because two dialogs at the same instant is how a
    // first-run flow gets denied twice.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        Notifications.markAsked(context)
    }
    LaunchedEffect(state.hasPermission) {
        if (state.hasPermission && Notifications.shouldAsk(context)) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // A notification or an INSERT intent opens straight into the editor.
    LaunchedEffect(pendingEventId, pendingNewStart) {
        if (pendingEventId != null && pendingEventId > 0) {
            stack = listOf(Nav.Home, Nav.Editor(pendingEventId, 0L, false))
            onConsumed()
        } else if (pendingNewStart != null) {
            stack = listOf(Nav.Home, Nav.Editor(0L, pendingNewStart, false))
            onConsumed()
        }
    }

    BackHandler(enabled = stack.size > 1) {
        stack = stack.dropLast(1)
    }

    Box(Modifier.fillMaxSize().background(c.page)) {
        AnimatedContent(
            targetState = stack.last(),
            transitionSpec = {
                val forward = stack.size >= 1
                (slideInHorizontally(tween(240)) { if (forward) it / 5 else -it / 5 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(200)) { if (forward) -it / 8 else it / 8 } + fadeOut(tween(140)))
            },
            label = "nav",
        ) { nav ->
            when (nav) {
                Nav.Home -> if (state.hasPermission) {
                    CalendarScreen(
                        state = state,
                        onSelectDay = vm::selectDay,
                        onMonthChange = { vm.setAnchor(it) },
                        onModeChange = vm::setMode,
                        onOpenEvent = { item ->
                            if (item.eventId > 0) {
                                stack = stack + Nav.Editor(item.eventId, item.start, item.allDay)
                            }
                        },
                        onCreateAt = { start ->
                            stack = stack + Nav.Editor(0L, start, false)
                        },
                        onShift = vm::shift,
                        onToday = vm::goToday,
                        onSearch = { stack = stack + Nav.Search },
                        onSettings = { stack = stack + Nav.Settings },
                        onCalendars = { stack = stack + Nav.Calendars },
                        onHolidays = { stack = stack + Nav.Holidays },
                        onPickDate = { },
                    )
                } else {
                    PermissionGate(
                        onRequest = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR,
                                )
                            )
                        },
                        onRetry = { vm.onPermissionResult(repo.hasPermission()) },
                    )
                }

                is Nav.Editor -> EventEditorScreen(
                    state = state,
                    repo = repo,
                    eventId = nav.eventId,
                    presetStart = nav.start,
                    presetAllDay = nav.allDay,
                    onClose = { stack = stack.dropLast(1) },
                    onSaved = {
                        vm.onDataChanged()
                        stack = stack.dropLast(1)
                    },
                )

                Nav.Settings -> SettingsScreen(
                    settings = state.settings,
                    scroll = scrollFor("settings"),
                    onBack = { stack = stack.dropLast(1) },
                    onAppearance = { stack = stack + Nav.Appearance },
                    onCalendars = { stack = stack + Nav.Calendars },
                    onHolidays = { stack = stack + Nav.Holidays },
                    onAbout = { stack = stack + Nav.About },
                    onDefaultView = { v -> vm.updateSettings { it.setDefaultView(v) }; vm.setMode(ViewMode.entries[v]) },
                    onWeekStart = { v -> vm.updateSettings { it.setWeekStart(v) }; vm.refreshCalendars() },
                    onWeekNumbers = { v -> vm.updateSettings { it.setWeekNumbers(v) } },
                    onShowDeclined = { v -> vm.updateSettings { it.setShowDeclined(v) }; vm.reload() },
                    onDefaultReminder = { v -> vm.updateSettings { it.setDefaultReminder(v) } },
                    onDefaultDuration = { v -> vm.updateSettings { it.setDefaultDuration(v) } },
                    onNotifications = { v -> vm.updateSettings { it.setNotifications(v) } },
                    onClockFormat = { v ->
                        vm.updateSettings {
                            it.setFollowSystemClock(false)
                            it.setUse24Hour(v)
                        }
                    },
                )

                Nav.Appearance -> AppearanceScreen(
                    settings = state.settings,
                    scroll = scrollFor("appearance"),
                    onBack = { stack = stack.dropLast(1) },
                    onTheme = { v -> vm.updateSettings { it.setThemeMode(v) } },
                    onAccent = { v -> vm.updateSettings { it.setAccent(v); it.setSystemAccent(false) } },
                    onSystemAccent = { v -> vm.updateSettings { it.setSystemAccent(v) } },
                )

                Nav.Calendars -> CalendarsScreen(
                    scroll = scrollFor("calendars"),
                    calendars = state.calendars,
                    accounts = state.accounts,
                    onBack = { stack = stack.dropLast(1) },
                    onToggle = vm::toggleCalendar,
                    onSync = vm::syncAccount,
                    onRefresh = vm::refreshCalendars,
                )

                Nav.Holidays -> HolidaysScreen(
                    scroll = scrollFor("holidays"),
                    selected = state.settings.holidayCountry,
                    onBack = { stack = stack.dropLast(1) },
                    onPick = { code -> vm.updateSettings { it.setHolidayCountry(code) }; vm.reload() },
                )

                Nav.About -> AboutScreen(scroll = scrollFor("about"), onBack = { stack = stack.dropLast(1) })

                Nav.Search -> SearchScreen(
                    use24h = state.settings.is24Hour(context),
                    onBack = { stack = stack.dropLast(1) },
                    onOpenEvent = { item ->
                        stack = stack.dropLast(1) + Nav.Editor(item.eventId, item.start, item.allDay)
                    },
                    search = { q -> repo.search(q) },
                )
            }
        }

        // Android 12+ owns the launch animation: the starting window is painted
        // by the system from the alias icon, before this process even starts, so
        // the date badge is on screen from the first millisecond. Drawing a
        // second badge here would pop in on top of it at a different size.
        // Before 12 there is no starting window at all, so the badge below is
        // the only thing between the tap and the first frame.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) LaunchSplash()
    }
}

/**
 * Launch badge for API 26–30, where the system paints no starting window.
 *
 * It draws the same date badge the launcher is showing, so the app is never
 * represented by a stock calendar glyph, and fades out as soon as the first
 * frame is composed.
 */
@Composable
private fun LaunchSplash() {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        // Long enough to cover the first measure, short enough not to be felt
        // as a delay: 420 ms read as lag on a cold start.
        delay(220)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = fadeOut(tween(260)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(LocalYsColors.current.page),
            contentAlignment = Alignment.Center,
        ) {
            AppIconBadge(
                size = 104.dp,
                modifier = Modifier.shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    clip = false,
                ),
                showHairline = true,
                masked = true,
            )
        }
    }
}

@Composable
private fun PermissionGate(onRequest: () -> Unit, onRetry: () -> Unit) {
    val c = LocalYsColors.current
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(60.dp))
        AppIconBadge(size = 88.dp)
        Spacer(Modifier.height(26.dp))
        Text(
            "Your calendar, in one place",
            style = MaterialTheme.typography.headlineMedium,
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "YS Calendar reads and writes the calendars already on this device — Google, " +
                "Exchange, local and anything else that syncs through Android. Nothing is " +
                "uploaded anywhere.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        YsPrimaryButton(text = "Allow calendar access", onClick = onRequest)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Already allowed? Tap to check again",
                style = MaterialTheme.typography.labelLarge,
                color = c.accent,
                modifier = Modifier.padding(8.dp),
            )
        }
        Spacer(Modifier.height(40.dp))
    }
}

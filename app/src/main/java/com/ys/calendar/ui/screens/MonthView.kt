package com.ys.calendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.core.DateX
import com.ys.calendar.ui.theme.LocalYsColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Everything one date needs to draw itself, resolved once per month instead of
 * once per frame.
 *
 * The grid used to call LocalDate.ofEpochDay three times per cell inside
 * composition — 42 allocations per page, three pages live in the pager, and
 * every tap on a date re-ran all of it. Computing the cell list in a `remember`
 * keyed on the month turns that into 42 allocations per month shown.
 */
@Immutable
data class MonthCell(
    val day: Long,
    val dayOfMonth: Int,
    val inMonth: Boolean,
    val isSunday: Boolean,
    val isSaturday: Boolean,
    val bars: List<Color>,
    val hasHoliday: Boolean,
)

/**
 * The month grid.
 *
 * Always six rows, so the pager never resizes mid-swipe — the same decision
 * that keeps the mode switch in YS Calculator from re-measuring the keypad.
 *
 * The grid is given a fixed height by its parent (see [MonthBody]): the panel
 * below it owns whatever is left over and scrolls inside itself, so a day with
 * eight events cannot push the calendar around.
 */
@Composable
fun MonthGrid(
    month: YearMonth,
    weekStart: Int,
    selected: Long,
    today: Long,
    modifier: Modifier = Modifier,
    barsFor: (Long) -> List<Color> = { emptyList() },
    labelFor: (Long) -> String? = { null },
    showWeekNumbers: Boolean = false,
    onSelect: (Long) -> Unit,
) {
    val c = LocalYsColors.current
    val cells = remember(month, weekStart, barsFor, labelFor) {
        val year = month.year
        val monthValue = month.monthValue
        DateX.monthGrid(year, monthValue, weekStart).map { day ->
            val date = LocalDate.ofEpochDay(day)
            val dow = date.dayOfWeek
            MonthCell(
                day = day,
                dayOfMonth = date.dayOfMonth,
                inMonth = date.year == year && date.monthValue == monthValue,
                isSunday = dow == DayOfWeek.SUNDAY,
                isSaturday = dow == DayOfWeek.SATURDAY,
                bars = barsFor(day),
                hasHoliday = labelFor(day) != null,
            )
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        // The cell sizes itself to the row it was given, so the same grid works
        // at 72 dp in portrait, 42 dp in landscape and 42 dp inside the date
        // picker — without a single hard-coded cell height.
        val rowH = if (maxHeight != Dp.Infinity) maxHeight / 6 else 56.dp
        val circle = (rowH - 14.dp).coerceIn(20.dp, 34.dp)
        val maxBars = when {
            rowH >= 54.dp -> 3
            rowH >= 34.dp -> 1
            else -> 0
        }
        Column {
            repeat(6) { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (showWeekNumbers) {
                        val week = LocalDate.ofEpochDay(cells[row * 7].day)
                            .get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear())
                        Text(
                            text = week.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = c.inkFaint,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.width(20.dp),
                        )
                    }
                    repeat(7) { col ->
                        val cell = cells[row * 7 + col]
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            DayCell(
                                cell = cell,
                                selected = cell.day == selected,
                                today = cell.day == today,
                                circle = circle,
                                maxBars = maxBars,
                                onClick = { onSelect(cell.day) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    cell: MonthCell,
    selected: Boolean,
    today: Boolean,
    circle: Dp,
    maxBars: Int,
    onClick: () -> Unit,
) {
    val c = LocalYsColors.current
    val dim = if (cell.inMonth) 1f else 0.32f
    // Static sizes: an animateDpAsState per cell meant 126 live animations in
    // the pager for a 2 dp change nobody could see.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(circle)
                .clip(CircleShape)
                .then(
                    when {
                        today -> Modifier.background(c.accent)
                        selected -> Modifier.background(
                            if (c.isDark) c.wellStrong else c.accentSoft
                        )
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = if (circle < 30.dp) 14.5.sp else 16.5.sp,
                color = when {
                    today -> c.onAccent
                    !cell.inMonth -> c.inkFaint
                    cell.isSunday -> c.sunday
                    cell.isSaturday -> c.saturday
                    else -> c.ink
                },
                modifier = Modifier.alpha(dim),
            )
        }
        if (maxBars > 0) {
            Spacer(Modifier.height(3.dp))
            if (cell.inMonth && cell.bars.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    cell.bars.take(maxBars).forEach { col ->
                        Box(
                            Modifier
                                .width(16.dp)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(col)
                        )
                    }
                }
            } else if (cell.inMonth && cell.hasHoliday) {
                // A holiday with no events of its own: a dot instead of the name.
                // The name was unreadable at cell width and is already spelled
                // out in the day panel header below the grid.
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(c.holiday)
                )
            }
        }
    }
}

/** SUN MON TUE ... rotated so the configured first day of week leads. */
@Composable
fun WeekdayHeader(
    weekStart: Int,
    modifier: Modifier = Modifier,
    showWeekNumbers: Boolean = false,
    topPadding: Dp = 12.dp,
) {
    val c = LocalYsColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = topPadding, bottom = 6.dp),
    ) {
        if (showWeekNumbers) Spacer(Modifier.width(20.dp))
        repeat(7) { i ->
            val dow = DateX.fromSundayIndex(weekStart + i)
            val color = when (dow) {
                DayOfWeek.SUNDAY -> c.sunday
                DayOfWeek.SATURDAY -> c.saturday
                else -> c.inkMuted
            }
            Text(
                text = DateX.weekdayShort(dow).uppercase().take(3),
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontSize = 11.5.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Paged month grids. */
@Composable
fun MonthPager(
    pagerState: PagerState,
    baseMonth: YearMonth,
    centerPage: Int,
    state: com.ys.calendar.ui.CalendarUiState,
    barsFor: (Long) -> List<Color>,
    labelFor: (Long) -> String?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        beyondViewportPageCount = 1,
    ) { page ->
        val month = baseMonth.plusMonths((page - centerPage).toLong())
        MonthGrid(
            month = month,
            weekStart = state.settings.weekStart,
            selected = state.selectedDay,
            today = state.today,
            barsFor = barsFor,
            labelFor = labelFor,
            showWeekNumbers = state.settings.showWeekNumbers,
            onSelect = onSelect,
        )
    }
}

/** Keeps the pager and the view model's anchor month in step. */
@Composable
fun SyncPagerWithAnchor(
    pagerState: PagerState,
    anchor: YearMonth,
    baseMonth: YearMonth,
    centerPage: Int,
    onMonthSettled: (YearMonth) -> Unit,
) {
    LaunchedEffect(pagerState.settledPage) {
        val month = baseMonth.plusMonths((pagerState.settledPage - centerPage).toLong())
        if (month != anchor) onMonthSettled(month)
    }
    LaunchedEffect(anchor) {
        val target = centerPage + ChronoUnit.MONTHS.between(baseMonth, anchor).toInt()
        if (target != pagerState.currentPage) pagerState.scrollToPage(target)
    }
}

@Composable
fun MonthTitle(month: YearMonth, modifier: Modifier = Modifier) {
    val c = LocalYsColors.current
    val date = month.atDay(1)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = DateX.monthYear(date),
            style = MaterialTheme.typography.displayMedium,
            color = c.ink,
            maxLines = 1,
        )
    }
}

fun monthOf(day: Long): YearMonth = YearMonth.from(LocalDate.ofEpochDay(day))

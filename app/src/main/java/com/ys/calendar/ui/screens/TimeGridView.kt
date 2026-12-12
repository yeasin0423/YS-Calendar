package com.ys.calendar.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.core.DateX
import com.ys.calendar.data.EventItem
import com.ys.calendar.ui.coversDay
import com.ys.calendar.ui.theme.LocalYsColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private val HOUR_HEIGHT = 58.dp
private val LABEL_WIDTH = 56.dp

data class PlacedEvent(
    val item: EventItem,
    val startMin: Int,
    val endMin: Int,
    val lane: Int,
    val lanes: Int,
)

/**
 * Lays a day's timed events out in columns.
 *
 * Events are clustered by overlap first, then each cluster is packed into lanes;
 * a cluster's lane count is shared by all its members so two 10:00 meetings sit
 * side by side at half width instead of covering each other.
 */
fun layoutDay(events: List<EventItem>, day: Long): List<PlacedEvent> {
    val zone = ZoneId.systemDefault()
    val dayStart = DateX.millisAtStartOfDay(day, zone)
    val timed = events.filter { !it.allDay && !it.isHoliday }
        .map { e ->
            val s = ((e.start - dayStart) / 60_000L).toInt().coerceIn(0, 1440)
            val en = ((e.end - dayStart) / 60_000L).toInt().coerceIn(s + 15, 1440)
            Triple(e, s, en)
        }
        .sortedWith(compareBy({ it.second }, { it.third }))
    if (timed.isEmpty()) return emptyList()

    val out = mutableListOf<PlacedEvent>()
    var cluster = mutableListOf<Triple<EventItem, Int, Int>>()
    var clusterEnd = -1

    fun flush() {
        if (cluster.isEmpty()) return
        val laneEnds = mutableListOf<Int>()
        val laneOf = mutableMapOf<String, Int>()
        cluster.forEach { (e, s, en) ->
            var lane = laneEnds.indexOfFirst { it <= s }
            if (lane == -1) {
                laneEnds += en
                lane = laneEnds.lastIndex
            } else {
                laneEnds[lane] = en
            }
            laneOf[e.key] = lane
        }
        val lanes = laneEnds.size
        cluster.forEach { (e, s, en) ->
            out += PlacedEvent(e, s, en, laneOf[e.key] ?: 0, lanes)
        }
        cluster = mutableListOf()
        clusterEnd = -1
    }

    timed.forEach { t ->
        if (cluster.isNotEmpty() && t.second >= clusterEnd) flush()
        cluster += t
        clusterEnd = maxOf(clusterEnd, t.third)
    }
    flush()
    return out
}

@Composable
fun WeekdayStrip(
    days: List<Long>,
    selected: Long,
    today: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalYsColors.current
    // 10 dp of air under the month/week title, matching the month grid: the
    // strip used to sit flush against the header and read as part of it.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = LABEL_WIDTH, end = 6.dp, top = 10.dp, bottom = 4.dp),
    ) {
        days.forEach { day ->
            val date = LocalDate.ofEpochDay(day)
            val isToday = day == today
            val isSelected = day == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(day) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    // Three letters, not two: "SU" and "SA" were a coin toss on
                    // a seven-column strip.
                    text = DateX.weekdayShort(day).uppercase().take(3),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = when (date.dayOfWeek) {
                        java.time.DayOfWeek.SUNDAY -> c.sunday
                        java.time.DayOfWeek.SATURDAY -> c.saturday
                        else -> c.inkMuted
                    },
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isToday -> c.accent
                                isSelected -> if (c.isDark) c.wellStrong else c.accentSoft
                                else -> Color.Transparent
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.sp,
                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isToday -> c.onAccent
                            isSelected -> c.ink
                            else -> c.ink
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun AllDayBand(
    days: List<Long>,
    allDay: List<EventItem>,
    onOpen: (EventItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalYsColors.current
    if (allDay.isEmpty()) return
    val perDay = days.associateWith { d -> allDay.filter { it.coversDay(d) } }
    val rows = (perDay.values.maxOfOrNull { it.size } ?: 0).coerceAtMost(2)
    Column(modifier = modifier.fillMaxWidth().padding(start = LABEL_WIDTH, end = 6.dp)) {
        repeat(rows) { rowIndex ->
            Row(Modifier.fillMaxWidth().height(30.dp)) {
                var i = 0
                while (i < days.size) {
                    val item = perDay[days[i]].orEmpty().getOrNull(rowIndex)
                    if (item == null) {
                        Box(Modifier.weight(1f).fillMaxHeight())
                        i++
                    } else {
                        // A multi-day event gets one chip that spans its columns,
                        // instead of being cut into "Ch…" on every day it covers.
                        var span = 1
                        while (i + span < days.size &&
                            perDay[days[i + span]].orEmpty().getOrNull(rowIndex)?.key == item.key
                        ) span++
                        Box(Modifier.weight(span.toFloat()).fillMaxHeight().padding(1.dp)) {
                            AllDayChip(
                                item = item,
                                onClick = { onOpen(item) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        i += span
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
}

@Composable
fun TimeGrid(
    days: List<Long>,
    events: List<EventItem>,
    use24h: Boolean,
    today: Long,
    onOpen: (EventItem) -> Unit,
    onCreateAt: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalYsColors.current
    val density = LocalDensity.current
    val hourPx = with(density) { HOUR_HEIGHT.toPx() }
    val scroll = rememberScrollState()
    val nowMinutes = remember { LocalTime.now().let { it.hour * 60 + it.minute } }
    val narrow = days.size > 3

    // A 10dp pad above the grid keeps the 12 AM label from being clipped by the
    // all-day band.
    val headroom = 22.dp
    val hourLabels = remember(use24h) { List(24) { DateX.hourLabel(it, use24h) } }

    // Open on something useful: the first event of the day, otherwise the
    // current hour (for today) or the start of the working day.
    LaunchedEffect(days.firstOrNull()) {
        val day = days.firstOrNull() ?: return@LaunchedEffect
        val firstStart = events
            .filter { !it.allDay && !it.isHoliday && it.coversDay(day) }
            .minOfOrNull { ((it.start - DateX.millisAtStartOfDay(day)) / 60_000L).toInt() }
        val minutes = when {
            firstStart != null -> (firstStart - 30).coerceAtLeast(0)
            day == today -> (nowMinutes - 60).coerceAtLeast(0)
            else -> 8 * 60
        }
        scroll.scrollTo((hourPx * (minutes / 60f)).toInt().coerceAtLeast(0))
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val colDp = (maxWidth - LABEL_WIDTH) / days.size

        // Labels and grid share one scroll container. They used to be two
        // scrollables pinned together through a shared ScrollState, which cost
        // a second layout pass per frame and let them drift apart by a pixel.
        Row(Modifier.fillMaxWidth().verticalScroll(scroll)) {
            Column(Modifier.width(LABEL_WIDTH).padding(end = 8.dp)) {
                Spacer(Modifier.height(headroom))
                Column(Modifier.offset(y = (-6).dp)) {
                    hourLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.5.sp,
                            color = c.inkMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.height(HOUR_HEIGHT).fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        )
                    }
                }
            }

            // The grid keeps its own headroom so that hour line 0 sits exactly
            // under the 12 AM label, which carries the same headroom above it.
            Column(Modifier.weight(1f)) {
                Spacer(Modifier.height(headroom))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(HOUR_HEIGHT * 24)
                        .pointerInput(days, colDp, hourPx) {
                            detectTapGestures { offset ->
                                val minutes = ((offset.y / hourPx) * 60).toInt().coerceIn(0, 1439)
                                val col = (offset.x / with(density) { colDp.toPx() })
                                    .toInt().coerceIn(0, days.lastIndex)
                                val day = days.getOrNull(col) ?: return@detectTapGestures
                                onCreateAt(DateX.millisAtStartOfDay(day) + minutes / 30 * 30 * 60_000L)
                            }
                        },
                ) {
                Canvas(Modifier.fillMaxSize()) {
                    for (h in 0..24) {
                        val y = h * hourPx
                        drawLine(
                            color = c.hairline,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = if (h == 0 || h == 24) 1.4f else 1f,
                        )
                    }
                    days.forEachIndexed { i, _ ->
                        if (i > 0) {
                            val x = size.width / days.size * i
                            drawLine(
                                color = c.hairline,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f,
                            )
                        }
                    }
                }

                days.forEachIndexed { index, day ->
                    val placed = remember(events, day) {
                        layoutDay(events.filter { it.coversDay(day) }, day)
                    }
                    Box(
                        Modifier
                            .offset(x = colDp * index)
                            .width(colDp)
                            .fillMaxHeight(),
                    ) {
                        placed.forEach { p ->
                            val top = HOUR_HEIGHT * (p.startMin / 60f)
                            val height = (HOUR_HEIGHT * ((p.endMin - p.startMin) / 60f))
                                .coerceAtLeast(20.dp)
                            val laneW = colDp / p.lanes
                            Box(
                                Modifier
                                    .offset(x = laneW * p.lane + 1.dp, y = top)
                                    .width(laneW - 6.dp)
                                    .height(height - 2.dp),
                            ) {
                                TimeEventBlock(
                                    item = p.item,
                                    use24h = use24h,
                                    narrow = narrow,
                                    onClick = { onOpen(p.item) },
                                )
                            }
                        }
                    }
                }

                if (today in days) {
                    val col = days.indexOf(today)
                    val y = HOUR_HEIGHT * (nowMinutes / 60f)
                    Box(
                        Modifier
                            .offset(x = colDp * col, y = y - 3.dp)
                            .width(colDp)
                            .height(6.dp),
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(c.sunday, radius = 3.2f, center = Offset(1.5f, size.height / 2))
                            drawLine(
                                color = c.sunday,
                                start = Offset(3f, size.height / 2),
                                end = Offset(size.width, size.height / 2),
                                strokeWidth = 1.6f,
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeEventBlock(item: EventItem, use24h: Boolean, narrow: Boolean = false, onClick: () -> Unit) {
    val c = LocalYsColors.current
    val base = Color(item.color)
    val compact = item.duration <= 30 * 60_000L
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(9.dp))
            .background(base.copy(alpha = if (c.isDark) 0.30f else 0.16f))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(base)
        )
        Column(Modifier.padding(horizontal = if (narrow) 3.dp else 5.dp, vertical = 3.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (narrow) 10.sp else 11.sp,
                lineHeight = if (narrow) 11.5.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.ink,
                maxLines = when {
                    compact -> 1
                    narrow -> 2
                    else -> 3
                },
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact && !narrow) {
                Text(
                    text = DateX.time(item.start, use24h),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = c.inkMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

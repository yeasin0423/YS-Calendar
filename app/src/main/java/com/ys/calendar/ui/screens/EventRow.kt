package com.ys.calendar.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.core.DateX
import com.ys.calendar.data.EventItem
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.theme.LocalYsColors
import java.time.LocalDate
import java.time.ZoneId

/**
 * One event, as it appears in every list in the app: a colour rail, a title and
 * one muted metadata line. Samsung keeps this row deliberately flat — no card,
 * no shadow — because a day can hold a dozen of them.
 */
@Composable
fun EventRow(
    item: EventItem,
    use24h: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDayLabel: Boolean = false,
) {
    val c = LocalYsColors.current
    val rail = if (item.isHoliday) c.holiday else Color(item.color)
    val titleColor = if (item.isHoliday) c.holiday else c.ink
    // Built once per row, not once per scroll frame.
    val meta = remember(item, use24h, showDayLabel) { buildString {
        if (item.isHoliday) {
            append("Holiday")
        } else if (item.allDay) {
            append("All day")
        } else {
            append(DateX.timeRange(item.start, item.end, use24h))
        }
        if (showDayLabel) {
            val d = LocalDate.ofInstant(
                java.time.Instant.ofEpochMilli(item.start),
                if (item.allDay) java.time.ZoneOffset.UTC else ZoneId.systemDefault(),
            )
            append(" · ").append(DateX.dayMedium(d))
        }
        item.location?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
    } }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = null, indication = ripple(), enabled = !item.isHoliday, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(38.dp)
                .clip(CircleShape)
                .background(rail),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isRecurring) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = YsIcons.Repeat,
                        contentDescription = "Repeats",
                        tint = c.inkFaint,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (item.selfStatus == android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Declined",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkFaint,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = c.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A compact row for the week/day all-day band. */
@Composable
fun AllDayChip(item: EventItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalYsColors.current
    val base = if (item.isHoliday) c.holiday else Color(item.color)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(base.copy(alpha = if (c.isDark) 0.28f else 0.16f))
            .clickable(enabled = !item.isHoliday, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 10.5.sp,
            lineHeight = 12.5.sp,
            color = if (item.isHoliday) c.holiday else c.ink,
            // Two lines: a single line inside one day column was showing
            // "Christ…" for a holiday that has nowhere else to be read.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Header for a day inside the agenda list: "Today · Sunday, 24 December". */
@Composable
fun DayHeader(day: Long, today: Long, isHoliday: Boolean, modifier: Modifier = Modifier) {
    val c = LocalYsColors.current
    val date = LocalDate.ofEpochDay(day)
    val relative = DateX.relativeDayLabel(day, LocalDate.ofEpochDay(today))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = relative ?: DateX.weekdayShort(day).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelLarge,
            color = if (relative != null) c.accent else if (isHoliday) c.holiday else c.inkMuted,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = DateX.dayMonth(date),
            style = MaterialTheme.typography.labelLarge,
            color = c.inkFaint,
        )
    }
}

/** Small "no events" line used inside a day section. */
@Composable
fun NoEventsRow(text: String = "No events", modifier: Modifier = Modifier) {
    val c = LocalYsColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = c.inkFaint,
        modifier = modifier.padding(start = 30.dp, top = 6.dp, bottom = 14.dp),
    )
}

package com.ys.calendar.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ys.calendar.core.DateX
import java.time.LocalDate

/**
 * The launcher icon, live.
 *
 * This does not redraw the icon from type — it draws the very same vector the
 * launcher is showing ([IconVectors] maps the date to the generated drawable),
 * so the splash, the permission screen and the home screen can never disagree
 * with the icon on the home screen about a glyph, a weight or a margin.
 *
 * The vector is a 108 dp adaptive layer whose visible content sits in the
 * central 72 dp. A launcher scales that canvas by 1.5 and masks it, so the same
 * thing happens here: the layer is drawn 1.5x and clipped to the tile.
 */
@Composable
fun AppIconBadge(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
    date: LocalDate = DateX.today(),
    showHairline: Boolean = true,
    masked: Boolean = false,
) {
    val shape = if (masked) CircleShape else RoundedCornerShape(size * 0.225f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(IconFace)
            .then(if (showHairline) Modifier.border(1.dp, IconHairline, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(IconVectors.foreground(date.dayOfMonth, date.dayOfWeek.value)),
            contentDescription = null,
            modifier = Modifier.requiredSize(size * 1.5f),
        )
    }
}

// Kept in one place so the vector generator (tools/gen_icons.py) and the
// Compose preview can never drift apart.
val IconFace = Color(0xFFEDEEF1)
val IconHairline = Color(0xFFDCDEE3)
val IconWeekday = Color(0xFF3482FF)
val IconDay = Color(0xFF1A1A1A)

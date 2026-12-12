package com.ys.calendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ys.calendar.data.EventItem
import com.ys.calendar.ui.components.YsIcons
import com.ys.calendar.ui.theme.LocalYsColors
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    use24h: Boolean,
    onBack: () -> Unit,
    onOpenEvent: (EventItem) -> Unit,
    search: suspend (String) -> List<EventItem>,
) {
    val c = LocalYsColors.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<EventItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
            return@LaunchedEffect
        }
        searching = true
        delay(220)
        results = runCatching { search(query) }.getOrDefault(emptyList())
        searching = false
    }

    Column(Modifier.fillMaxSize().background(c.page)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(YsIcons.ArrowBack, "Back", tint = c.ink, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(4.dp))
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.card)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(YsIcons.Search, null, tint = c.inkFaint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search events", style = MaterialTheme.typography.bodyLarge, color = c.inkFaint)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
        }

        when {
            query.isBlank() -> Hint("Search by title, place or note")
            searching -> Hint("Searching…")
            results.isEmpty() -> Hint("No matches for \u201C$query\u201D")
            else -> {
                Text(
                    text = "${results.size} result${if (results.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.inkMuted,
                    modifier = Modifier.padding(start = 22.dp, top = 8.dp, bottom = 4.dp),
                )
                LazyColumn(Modifier.fillMaxSize()) {
                    items(results, key = { it.key }) { item ->
                        EventRow(
                            item = item,
                            use24h = use24h,
                            onClick = { onOpenEvent(item) },
                            showDayLabel = true,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    val c = LocalYsColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.inkFaint)
    }
}

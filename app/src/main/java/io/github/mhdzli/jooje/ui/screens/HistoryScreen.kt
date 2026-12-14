package io.github.mhdzli.jooje.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.ui.components.rememberNow
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(events: List<Event>, onEdit: (Event) -> Unit) {
    // Selected type names; empty means "all".
    var filter by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val zone = ZoneId.systemDefault()
    val shown = remember(events, filter) {
        events.filter { filter.isEmpty() || it.type.name in filter }
    }
    val byDay = remember(shown) {
        shown.groupBy { Instant.ofEpochMilli(it.startTime).atZone(zone).toLocalDate() }
    }
    val now by rememberNow(30_000)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = filter.isEmpty(), onClick = { filter = emptyList() }, label = { Text(stringResource(R.string.filter_all)) })
            EventType.entries.forEach { type ->
                val on = type.name in filter
                FilterChip(
                    selected = on,
                    onClick = { filter = if (on) filter - type.name else filter + type.name },
                    label = { Text(Fmt.emoji(type) + " " + Fmt.typeName(LocalResources.current, type)) },
                )
            }
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (events.isEmpty()) R.string.history_empty else R.string.history_empty_filtered),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                byDay.forEach { (date, dayEvents) ->
                    stickyHeader(key = "h$date") {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                Fmt.dayHeader(date),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                    items(dayEvents, key = { it.id }) { e ->
                        HistoryRow(e, now, onEdit)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(e: Event, now: Long, onEdit: (Event) -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val time = if (e.type.timed && e.endTime != null) {
        res.getString(R.string.time_range, Fmt.time(context, e.startTime), Fmt.time(context, e.endTime))
    } else {
        Fmt.time(context, e.startTime)
    }
    ListItem(
        modifier = Modifier.clickable { onEdit(e) },
        leadingContent = { Text(Fmt.emoji(e.type), style = MaterialTheme.typography.headlineSmall) },
        supportingContent = Fmt.details(res, e, now).takeIf { it.isNotEmpty() }?.let { { Text(it, maxLines = 2) } },
        trailingContent = { Text(time, style = MaterialTheme.typography.bodyMedium) },
    ) { Text(Fmt.typeName(res, e.type)) }
}

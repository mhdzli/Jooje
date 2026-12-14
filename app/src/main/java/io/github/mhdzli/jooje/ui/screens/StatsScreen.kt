package io.github.mhdzli.jooje.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.domain.DailyStats
import io.github.mhdzli.jooje.domain.DayTotals
import io.github.mhdzli.jooje.ui.charts.ScheduleChart
import io.github.mhdzli.jooje.ui.charts.WeekBarChart
import io.github.mhdzli.jooje.ui.components.SectionCard
import io.github.mhdzli.jooje.ui.components.rememberNow
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle

@Composable
fun StatsScreen(events: List<Event>) {
    val now by rememberNow(60_000)
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val days = remember(events, now) { DailyStats.range(events, today, 7, zone, now) }
    val labels = days.map { it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) }

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Legend()
        Metric(stringResource(R.string.stats_feeds), days, labels, 0) { it.feeds.toDouble() }
        Metric(stringResource(R.string.stats_bottle), days, labels, 0) { it.bottleMl }
        Metric(stringResource(R.string.stats_sleep), days, labels, 1) { it.sleepHours }
        Metric(stringResource(R.string.stats_diapers), days, labels, 0) { it.diapers.toDouble() }

        SectionCard(stringResource(R.string.stats_schedule)) {
            val rows = days.map { it.date }.reversed()
            ScheduleChart(
                events = events,
                days = rows,
                dayLabels = rows.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) },
                now = now,
                description = stringResource(R.string.stats_schedule),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(MaterialTheme.colorScheme.tertiary, stringResource(R.string.legend_sleep))
                LegendItem(MaterialTheme.colorScheme.primary, stringResource(R.string.legend_feed))
                LegendItem(MaterialTheme.colorScheme.secondary, stringResource(R.string.legend_diaper))
            }
        }
    }
}

/** A 7-day bar chart with today's value compared with the average of the 6 days before it. */
@Composable
private fun Metric(title: String, days: List<DayTotals>, labels: List<String>, decimals: Int, value: (DayTotals) -> Double) {
    val values = days.map(value)
    val average = values.dropLast(1).average()
    SectionCard(title) {
        Text(
            stringResource(R.string.stats_today_vs_avg, Fmt.number(values.last(), decimals), Fmt.number(average, 1)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(8.dp))
        WeekBarChart(values, labels, average, description = title, decimals = decimals)
    }
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LegendItem(MaterialTheme.colorScheme.primary, stringResource(R.string.legend_today))
        LegendItem(MaterialTheme.colorScheme.secondary, stringResource(R.string.legend_average), dashed = true)
    }
}

@Composable
private fun LegendItem(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 16.dp, height = 10.dp)) {
            if (dashed) {
                drawLine(color, start = center.copy(x = 0f), end = center.copy(x = size.width), strokeWidth = 3.dp.toPx())
            } else {
                drawRect(color)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

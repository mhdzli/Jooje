package io.github.mhdzli.jooje.ui.screens

import android.content.Context
import android.content.Intent
import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.domain.BabyStatus
import io.github.mhdzli.jooje.domain.DailyStats
import io.github.mhdzli.jooje.domain.DayTotals
import io.github.mhdzli.jooje.ui.components.SectionCard
import io.github.mhdzli.jooje.ui.components.rememberNow
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TodayScreen(
    baby: Baby,
    events: List<Event>,
    onNew: (EventType) -> Unit,
    onEdit: (Event) -> Unit,
    onStop: (Event) -> Unit,
) {
    val context = LocalContext.current
    val res = LocalResources.current
    val now by rememberNow(1000)
    val status = BabyStatus.of(events)
    val today = LocalDate.now()
    val totals = DailyStats.forDay(events, today, ZoneId.systemDefault(), now)

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        status.runningTimers.forEach { timer -> RunningTimer(timer, now, onEdit, onStop) }

        StatusRow(status, now)

        Text(stringResource(R.string.quick_log), style = MaterialTheme.typography.titleMedium)
        EventType.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { type ->
                    QuickLogButton(type, Modifier.weight(1f)) { onNew(type) }
                }
            }
        }

        SectionCard(stringResource(R.string.todays_totals)) { Totals(totals) }

        OutlinedButton(
            onClick = { share(context, summary(context, res, baby, today, totals, status, now)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(painterResource(R.drawable.ic_share), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.share_today))
        }
    }
}

@Composable
private fun RunningTimer(timer: Event, now: Long, onEdit: (Event) -> Unit, onStop: (Event) -> Unit) {
    val res = LocalResources.current
    ElevatedCard(
        onClick = { onEdit(timer) },
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.emoji(timer.type), style = MaterialTheme.typography.headlineMedium)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    Fmt.typeName(res, timer.type) + (timer.side?.let { " · " + Fmt.side(res, it) } ?: ""),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    Fmt.clock(now - timer.startTime),
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                )
            }
            FilledTonalButton(onClick = { onStop(timer) }) {
                Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                Text(stringResource(R.string.stop))
            }
        }
    }
}

@Composable
private fun StatusRow(status: BabyStatus, now: Long) {
    val res = LocalResources.current
    fun since(t: Long?) = t?.let { res.getString(R.string.ago, Fmt.duration(res, now - it)) } ?: res.getString(R.string.never)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusTile(stringResource(R.string.since_last_feed), since(status.lastFeed?.startTime), Modifier.weight(1f))
        StatusTile(stringResource(R.string.since_last_diaper), since(status.lastDiaper?.startTime), Modifier.weight(1f))
        val (label, value) = when {
            status.sleepingSince != null ->
                stringResource(R.string.sleeping_for) to Fmt.duration(res, now - status.sleepingSince)
            status.awakeSince != null ->
                stringResource(R.string.awake_for) to Fmt.duration(res, now - status.awakeSince)
            else -> stringResource(R.string.awake_for) to stringResource(R.string.never)
        }
        StatusTile(label, value, Modifier.weight(1f))
    }
}

@Composable
private fun StatusTile(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp).fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun QuickLogButton(type: EventType, modifier: Modifier, onClick: () -> Unit) {
    val res = LocalResources.current
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(Fmt.emoji(type), style = MaterialTheme.typography.headlineSmall)
            Text(
                Fmt.typeName(res, type),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun Totals(t: DayTotals) {
    val res = LocalResources.current
    totalLines(res, t).forEach { (label, value) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Label/value pairs shared by the Today card and the plain-text summary. */
private fun totalLines(res: Resources, t: DayTotals): List<Pair<String, String>> = buildList {
    add(res.getString(R.string.total_feeds) to Fmt.integer(t.feeds))
    if (t.breastMillis > 0) add(res.getString(R.string.total_breast) to Fmt.duration(res, t.breastMillis))
    if (t.bottleMl > 0) add(res.getString(R.string.total_bottle) to Fmt.volume(res, t.bottleMl))
    if (t.solids > 0) add(res.getString(R.string.total_solids) to Fmt.integer(t.solids))
    if (t.pumpMl > 0) add(res.getString(R.string.total_pump) to Fmt.volume(res, t.pumpMl))
    add(res.getString(R.string.total_sleep) to Fmt.duration(res, t.sleepMillis))
    add(
        res.getString(R.string.total_diapers) to
            res.getString(R.string.total_diapers_detail, t.diapers, t.wetDiapers, t.dirtyDiapers),
    )
}

private fun summary(
    context: Context,
    res: Resources,
    baby: Baby,
    date: LocalDate,
    totals: DayTotals,
    status: BabyStatus,
    now: Long,
): String = buildString {
    appendLine(res.getString(R.string.share_header, baby.name, Fmt.dayHeader(date)))
    appendLine()
    totalLines(res, totals).forEach { (label, value) -> appendLine(res.getString(R.string.share_line, label, value)) }
    status.lastFeed?.let {
        appendLine(
            res.getString(
                R.string.share_line,
                res.getString(R.string.since_last_feed),
                Fmt.time(context, it.startTime) + " (" + res.getString(R.string.ago, Fmt.duration(res, now - it.startTime)) + ")",
            ),
        )
    }
}.trimEnd()

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
}

package io.github.jooje.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.jooje.R
import io.github.jooje.data.Baby
import io.github.jooje.data.Growth
import io.github.jooje.domain.growth.GrowthAnalysis
import io.github.jooje.domain.growth.GrowthChartModel
import io.github.jooje.domain.growth.GrowthIndicator
import io.github.jooje.domain.growth.LmsTable
import io.github.jooje.ui.AppViewModel
import io.github.jooje.ui.charts.GrowthChart
import io.github.jooje.ui.components.GrowthDialog
import io.github.jooje.ui.components.SectionCard
import io.github.jooje.ui.format.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun GrowthScreen(vm: AppViewModel, baby: Baby) {
    val res = LocalResources.current
    val measurements by vm.growth.collectAsStateWithLifecycle()
    val corrected by vm.correctedAge.collectAsStateWithLifecycle()
    var indicator by rememberSaveable { mutableStateOf(GrowthIndicator.WEIGHT_FOR_AGE) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // 0 = new measurement

    // The four tables for this baby's sex, parsed off the main thread once.
    val tables by produceState<Map<GrowthIndicator, LmsTable>?>(null, baby.sex) {
        value = withContext(Dispatchers.IO) { GrowthIndicator.entries.associateWith { vm.who.table(it, baby.sex) } }
    }
    val premature = GrowthAnalysis.daysEarly(baby) > 0
    val useCorrected = corrected && premature

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GrowthIndicator.entries.forEach { ind ->
                FilterChip(selected = ind == indicator, onClick = { indicator = ind }, label = { Text(indicatorName(res, ind)) })
            }
        }

        if (premature && !indicator.byLength) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.corrected_age), style = MaterialTheme.typography.titleSmall)
                    val early = GrowthAnalysis.daysEarly(baby)
                    Text(
                        stringResource(
                            R.string.corrected_age_info,
                            stringResource(
                                R.string.weeks_days,
                                pluralStringResource(R.plurals.weeks, (early / 7).toInt(), (early / 7).toInt()),
                                pluralStringResource(R.plurals.days, (early % 7).toInt(), (early % 7).toInt()),
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = corrected, onCheckedChange = vm::setCorrectedAge)
            }
        }

        val table = tables?.get(indicator)
        if (table == null) {
            Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val model = GrowthChartModel.build(indicator, table, baby, measurements, useCorrected, LocalDate.now().toEpochDay())
            GrowthChart(
                model,
                xAxisTitle = stringResource(if (indicator.byLength) R.string.length_axis else R.string.age_axis_months),
                description = indicatorName(res, indicator),
            )
        }
        Text(stringResource(R.string.growth_source), style = MaterialTheme.typography.bodySmall)
        if (indicator.byLength) Text(stringResource(R.string.wfl_note), style = MaterialTheme.typography.bodySmall)
        Text(
            stringResource(R.string.growth_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(onClick = { editing = 0L }, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.add_measurement))
        }

        SectionCard(stringResource(R.string.measurements)) {
            if (measurements.isEmpty()) {
                Text(stringResource(R.string.no_measurements), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            measurements.sortedByDescending { it.date }.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider()
                MeasurementRow(g, baby, tables, useCorrected) { editing = g.id }
            }
        }
    }

    editing?.let { id ->
        val existing = measurements.firstOrNull { it.id == id }
        if (id == 0L || existing != null) {
            GrowthDialog(
                initial = existing ?: Growth(babyId = baby.id, date = LocalDate.now().toEpochDay()),
                onDismiss = { editing = null },
                onSave = { vm.saveGrowth(it) },
                onDelete = { vm.deleteGrowth(it) },
            )
        }
    }
}

private fun indicatorName(res: Resources, ind: GrowthIndicator) = res.getString(
    when (ind) {
        GrowthIndicator.WEIGHT_FOR_AGE -> R.string.chart_weight_for_age
        GrowthIndicator.LENGTH_FOR_AGE -> R.string.chart_length_for_age
        GrowthIndicator.HEAD_FOR_AGE -> R.string.chart_head_for_age
        GrowthIndicator.WEIGHT_FOR_LENGTH -> R.string.chart_weight_for_length
    },
)

/** One date with each value and its percentile, e.g. "Weight: 6.2 kg · 62nd percentile". */
@Composable
private fun MeasurementRow(
    g: Growth,
    baby: Baby,
    tables: Map<GrowthIndicator, LmsTable>?,
    corrected: Boolean,
    onClick: () -> Unit,
) {
    val res = LocalResources.current
    val date = LocalDate.ofEpochDay(g.date)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(
            stringResource(R.string.age_at, Fmt.date(g.date), Fmt.age(res, LocalDate.ofEpochDay(baby.birthDate), date)),
            style = MaterialTheme.typography.titleSmall,
        )
        listOf(
            GrowthIndicator.WEIGHT_FOR_AGE to g.weightKg?.let { Fmt.weight(res, it) },
            GrowthIndicator.LENGTH_FOR_AGE to g.heightCm?.let { Fmt.length(res, it) },
            GrowthIndicator.HEAD_FOR_AGE to g.headCm?.let { Fmt.length(res, it) },
        ).forEach { (ind, text) ->
            if (text == null) return@forEach
            val note = tables?.get(ind)?.let { table ->
                val value = GrowthChartModel.measurement(ind, g)!!
                val x = GrowthChartModel.xOf(ind, baby, g, corrected, table)
                val a = x?.let { GrowthAnalysis.assess(table, ind, it, value) }
                when {
                    a == null -> res.getString(R.string.outside_reference)
                    a.extreme -> Fmt.percentile(res, a.percentile) + " · " + res.getString(R.string.beyond_3sd)
                    else -> Fmt.percentile(res, a.percentile)
                }
            }
            Text(
                listOfNotNull(indicatorName(res, ind) + ": " + text, note).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

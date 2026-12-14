package io.github.mhdzli.jooje.ui.screens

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.domain.growth.ChartViewport
import io.github.mhdzli.jooje.domain.growth.GrowthAnalysis
import io.github.mhdzli.jooje.domain.growth.GrowthChartModel
import io.github.mhdzli.jooje.domain.growth.GrowthIndicator
import io.github.mhdzli.jooje.domain.growth.GrowthReference
import io.github.mhdzli.jooje.domain.growth.LmsTable
import io.github.mhdzli.jooje.ui.AppViewModel
import io.github.mhdzli.jooje.ui.charts.GrowthChart
import io.github.mhdzli.jooje.ui.components.GrowthDialog
import io.github.mhdzli.jooje.ui.components.SectionCard
import io.github.mhdzli.jooje.ui.format.Fmt
import io.github.mhdzli.jooje.ui.theme.measureColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun GrowthScreen(vm: AppViewModel, baby: Baby) {
    val res = LocalResources.current
    val measurements by vm.growth.collectAsStateWithLifecycle()
    val corrected by vm.correctedAge.collectAsStateWithLifecycle()
    val reference by vm.growthReference.collectAsStateWithLifecycle()
    var indicator by rememberSaveable { mutableStateOf(GrowthIndicator.WEIGHT_FOR_AGE) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // 0 = new measurement
    // Zoom starts afresh for each chart and each baby.
    var view by remember(indicator, baby.id, reference) { mutableStateOf(ChartViewport.FULL) }

    // The four tables for this reference and sex, parsed off the main thread once.
    val tables by produceState<Map<GrowthIndicator, LmsTable>?>(null, baby.sex, reference) {
        value = null
        value = withContext(Dispatchers.IO) {
            GrowthIndicator.entries.associateWith { vm.growthTables.table(reference, it, baby.sex) }
        }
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
            val today = LocalDate.now().toEpochDay()
            val model = remember(reference, indicator, table, baby, measurements, useCorrected, today) {
                GrowthChartModel.build(reference, indicator, table, baby, measurements, useCorrected, today)
            }
            GrowthChart(
                model,
                table = table,
                view = view,
                onViewChange = { view = it },
                description = indicatorName(res, indicator),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.growth_reference), style = MaterialTheme.typography.labelLarge)
            listOf(GrowthReference.WHO to R.string.reference_who, GrowthReference.CDC to R.string.reference_cdc)
                .forEach { (ref, label) ->
                    FilterChip(
                        selected = reference == ref,
                        onClick = { vm.setGrowthReference(ref) },
                        label = { Text(stringResource(label)) },
                    )
                }
        }
        Text(
            stringResource(if (reference == GrowthReference.WHO) R.string.growth_source_who else R.string.growth_source_cdc),
            style = MaterialTheme.typography.bodySmall,
        )
        if (reference == GrowthReference.CDC) {
            Text(stringResource(R.string.growth_reference_text), style = MaterialTheme.typography.bodySmall)
        }
        if (indicator.byLength) {
            Text(
                stringResource(if (reference == GrowthReference.WHO) R.string.wfl_note else R.string.wfl_note_cdc),
                style = MaterialTheme.typography.bodySmall,
            )
        }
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
            } else {
                Text(
                    stringResource(R.string.abbr_legend),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            measurements.sortedByDescending { it.date }.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider()
                MeasurementRow(g, baby, reference, tables, useCorrected) { editing = g.id }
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

/**
 * One measurement: the date and age, its name or note, then one line per value with
 * its percentile, e.g. "W 6.2 kg · 62nd percentile". Weight, length/height, head
 * circumference and age each have their own colour.
 */
@Composable
private fun MeasurementRow(
    g: Growth,
    baby: Baby,
    reference: GrowthReference,
    tables: Map<GrowthIndicator, LmsTable>?,
    corrected: Boolean,
    onClick: () -> Unit,
) {
    val res = LocalResources.current
    val colors = measureColors()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val date = LocalDate.ofEpochDay(g.date)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(
            buildAnnotatedString {
                append(Fmt.date(g.date))
                append("  ")
                withStyle(SpanStyle(color = colors.age, fontWeight = FontWeight.Normal)) {
                    append(res.getString(R.string.age_short, Fmt.age(res, LocalDate.ofEpochDay(baby.birthDate), date)))
                }
            },
            style = MaterialTheme.typography.titleSmall,
        )
        if (g.note.isNotBlank()) {
            Text(g.note, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        listOf(
            Triple(GrowthIndicator.WEIGHT_FOR_AGE, R.string.abbr_weight, colors.weight) to g.weightKg?.let { Fmt.weight(res, it) },
            Triple(GrowthIndicator.LENGTH_FOR_AGE, R.string.abbr_height, colors.height) to g.heightCm?.let { Fmt.length(res, it) },
            Triple(GrowthIndicator.HEAD_FOR_AGE, R.string.abbr_head, colors.head) to g.headCm?.let { Fmt.length(res, it) },
        ).forEach { (kind, text) ->
            val (ind, abbr, color) = kind
            if (text == null) return@forEach
            val note = tables?.get(ind)?.let { table ->
                val value = GrowthChartModel.measurement(ind, g)!!
                val x = GrowthChartModel.xOf(reference, ind, baby, g, corrected, table)
                val a = x?.let { GrowthAnalysis.assess(table, reference, ind, it, value) }
                when {
                    a == null -> res.getString(R.string.outside_reference)
                    a.extreme -> Fmt.percentile(res, a.percentile) + " · " + res.getString(R.string.beyond_3sd)
                    else -> Fmt.percentile(res, a.percentile)
                }
            }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(res.getString(abbr)) }
                    append(" ")
                    withStyle(SpanStyle(color = color, fontWeight = FontWeight.Medium)) { append(text) }
                    if (note != null) withStyle(SpanStyle(color = muted)) { append(" · $note") }
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

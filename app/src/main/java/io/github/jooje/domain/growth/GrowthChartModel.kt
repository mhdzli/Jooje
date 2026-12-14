package io.github.jooje.domain.growth

import io.github.jooje.data.Baby
import io.github.jooje.data.Growth
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** One measurement placed on a chart. */
data class PlottedPoint(val growth: Growth, val x: Double, val y: Double, val assessment: Assessment)

/** Everything needed to draw one growth chart, independent of the drawing code. */
data class GrowthChartModel(
    val indicator: GrowthIndicator,
    val xMin: Double,
    val xMax: Double,
    val yMin: Double,
    val yMax: Double,
    /** Percentile line -> list of (x, y), sampled across [xMin, xMax]. */
    val curves: Map<PercentileLine, List<Pair<Double, Double>>>,
    /** The ±2 SD boundaries, for shading the area beyond them. */
    val minus2: List<Pair<Double, Double>>,
    val plus2: List<Pair<Double, Double>>,
    val points: List<PlottedPoint>,
    /** Measurements of this kind that could not be placed (before due date, past 5 years...). */
    val outside: List<Growth>,
    val xTicks: List<Double>,
    val yTicks: List<Double>,
) {
    companion object {
        private const val DAYS_PER_MONTH = 365.25 / 12

        fun measurement(indicator: GrowthIndicator, g: Growth): Double? = when (indicator) {
            GrowthIndicator.WEIGHT_FOR_AGE, GrowthIndicator.WEIGHT_FOR_LENGTH -> g.weightKg
            GrowthIndicator.LENGTH_FOR_AGE -> g.heightCm
            GrowthIndicator.HEAD_FOR_AGE -> g.headCm
        }

        /** The x position of [g] on the chart, or null if it is outside the standard. */
        fun xOf(indicator: GrowthIndicator, baby: Baby, g: Growth, corrected: Boolean, table: LmsTable): Double? {
            val x = if (indicator.byLength) {
                if (GrowthAnalysis.actualAgeDays(baby, g.date) > GrowthAnalysis.WEIGHT_FOR_LENGTH_MAX_AGE_DAYS) return null
                g.heightCm ?: return null
            } else {
                GrowthAnalysis.plotAgeDays(baby, g.date, corrected).toDouble()
            }
            return x.takeIf { it >= table.minX && it <= table.maxX }
        }

        fun build(
            indicator: GrowthIndicator,
            table: LmsTable,
            baby: Baby,
            measurements: List<Growth>,
            corrected: Boolean,
            todayEpochDay: Long,
        ): GrowthChartModel {
            val points = mutableListOf<PlottedPoint>()
            val outside = mutableListOf<Growth>()
            for (g in measurements) {
                val y = measurement(indicator, g) ?: continue
                // Weight-for-length needs both values; a lone weight simply does not apply here.
                if (indicator.byLength && g.heightCm == null) continue
                val x = xOf(indicator, baby, g, corrected, table)
                val a = x?.let { GrowthAnalysis.assess(table, indicator, it, y) }
                if (x == null || a == null) outside += g else points += PlottedPoint(g, x, y, a)
            }

            // X range: the baby's age (or measured lengths) plus some room, within the table.
            val (xMin, xMax) = if (indicator.byLength) {
                val lo = points.minOfOrNull { it.x } ?: 50.0
                val hi = points.maxOfOrNull { it.x } ?: 70.0
                var a = floor((lo - 5) / 5) * 5
                var b = ceil((hi + 5) / 5) * 5
                if (b - a < 25) b = a + 25
                a = max(a, table.minX); b = min(b, table.maxX)
                if (b - a < 25) a = max(table.minX, b - 25)
                a to b
            } else {
                val age = GrowthAnalysis.plotAgeDays(baby, todayEpochDay, corrected).toDouble()
                val furthest = max(age, points.maxOfOrNull { it.x } ?: 0.0)
                // Whole months, at least 6, with about 2 months of room ahead.
                val months = ceil((furthest + 60) / DAYS_PER_MONTH).coerceAtLeast(6.0)
                val step = if (months <= 12) 1.0 else if (months <= 24) 3.0 else 6.0
                val roundedMonths = ceil(months / step) * step
                0.0 to min(roundedMonths * DAYS_PER_MONTH, table.maxX)
            }

            val samples = 160
            fun curve(z: Double) = (0..samples).mapNotNull { i ->
                val x = xMin + (xMax - xMin) * i / samples
                table.at(x)?.let { x to it.valueAt(z) }
            }
            val curves = PercentileLine.entries.associateWith { curve(it.z) }
            val minus2 = curve(-2.0)
            val plus2 = curve(2.0)

            // Y range covers ±2.5 SD and every plotted point.
            val lows = curve(-2.5).map { it.second } + points.map { it.y }
            val highs = curve(2.5).map { it.second } + points.map { it.y }
            val yStep = niceStep((highs.max() - lows.min()) / 6)
            val yMin = floor(lows.min() / yStep) * yStep
            val yMax = ceil(highs.max() / yStep) * yStep

            val xTicks = if (indicator.byLength) {
                generateSequence(ceil(xMin / 5) * 5) { it + 5 }.takeWhile { it <= xMax + 1e-9 }.toList()
            } else {
                val months = xMax / DAYS_PER_MONTH
                val step = if (months <= 12.01) 1 else if (months <= 24.01) 3 else 6
                generateSequence(0) { it + step }.takeWhile { it <= months + 1e-6 }.map { it * DAYS_PER_MONTH }.toList()
            }
            val yTicks = generateSequence(yMin) { it + yStep }.takeWhile { it <= yMax + 1e-9 }.toList()

            return GrowthChartModel(
                indicator, xMin, xMax, yMin, yMax, curves, minus2, plus2,
                points.sortedBy { it.x }, outside, xTicks, yTicks,
            )
        }

        /** A "nice" step (1, 2 or 5 times a power of ten) close to [raw]. */
        fun niceStep(raw: Double): Double {
            if (raw <= 0 || !raw.isFinite()) return 1.0
            val p = 10.0.pow(floor(kotlin.math.log10(raw)))
            val f = raw / p
            return p * when {
                f <= 1 -> 1.0
                f <= 2 -> 2.0
                f <= 5 -> 5.0
                else -> 10.0
            }
        }

        fun daysToMonths(days: Double): Double = days / DAYS_PER_MONTH
    }
}

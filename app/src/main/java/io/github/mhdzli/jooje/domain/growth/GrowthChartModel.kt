package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Growth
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
    val reference: GrowthReference,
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
    /** Label the age axis in years rather than months (long ranges). */
    val ageInYears: Boolean = false,
    /** Where one reference table hands over to the next, e.g. WHO at 5 years. */
    val junctions: List<Double> = emptyList(),
) {
    companion object {
        /** 30.4375, as WHO and CDC count months. */
        const val DAYS_PER_MONTH = 365.25 / 12

        fun measurement(indicator: GrowthIndicator, g: Growth): Double? = when (indicator) {
            GrowthIndicator.WEIGHT_FOR_AGE, GrowthIndicator.WEIGHT_FOR_LENGTH -> g.weightKg
            GrowthIndicator.LENGTH_FOR_AGE -> g.heightCm
            GrowthIndicator.HEAD_FOR_AGE -> g.headCm
        }

        /** The x position of [g] on the chart, or null if it is outside the standard. */
        fun xOf(
            reference: GrowthReference,
            indicator: GrowthIndicator,
            baby: Baby,
            g: Growth,
            corrected: Boolean,
            table: LmsTable,
        ): Double? {
            val x = if (indicator.byLength) {
                if (GrowthAnalysis.actualAgeDays(baby, g.date) > reference.weightForLengthMaxAgeDays) return null
                g.heightCm ?: return null
            } else {
                GrowthAnalysis.plotAgeDays(baby, g.date, corrected).toDouble()
            }
            return x.takeIf { it >= table.minX && it <= table.maxX }
        }

        fun build(
            reference: GrowthReference,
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
                val x = xOf(reference, indicator, baby, g, corrected, table)
                val a = x?.let { GrowthAnalysis.assess(table, reference, indicator, it, y) }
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
                // Whole months, at least 6, with about 2 months of room ahead (more for older children).
                val ahead = if (furthest > 5 * 365.25) 365.25 else 60.0
                val months = ceil((furthest + ahead) / DAYS_PER_MONTH).coerceAtLeast(6.0)
                val step = if (months <= 12) 1.0 else if (months <= 24) 3.0 else if (months <= 72) 6.0 else 12.0
                val roundedMonths = ceil(months / step) * step
                0.0 to min(roundedMonths * DAYS_PER_MONTH, table.maxX)
            }

            // Y range covers ±2.5 SD and every plotted point.
            val lows = sample(table, xMin, xMax, -2.5).map { it.second } + points.map { it.y }
            val highs = sample(table, xMin, xMax, 2.5).map { it.second } + points.map { it.y }
            val yStep = niceStep((highs.max() - lows.min()) / 6)
            val yMin = floor(lows.min() / yStep) * yStep
            val yMax = ceil(highs.max() / yStep) * yStep

            val full = GrowthChartModel(
                indicator, reference, xMin, xMax, yMin, yMax, emptyMap(), emptyList(), emptyList(),
                points.sortedBy { it.x }, outside, emptyList(), emptyList(),
            )
            return full.window(table, xMin, xMax, yMin, yMax)
        }

        private const val SAMPLES = 160

        private fun sample(table: LmsTable, from: Double, to: Double, z: Double) = (0..SAMPLES).mapNotNull { i ->
            val x = from + (to - from) * i / SAMPLES
            table.at(x)?.let { x to it.valueAt(z) }
        }

        /** Smallest step from [steps] that gives at most [maxTicks] intervals across [span]. */
        private fun pickStep(span: Double, steps: List<Double>, maxTicks: Int): Double =
            steps.firstOrNull { span / it <= maxTicks } ?: steps.last()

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

    /**
     * The same chart showing only x in [x0]..[x1] and y in [y0]..[y1]: curves are
     * sampled again across that range, so they stay smooth when zoomed in, and
     * the ticks are chosen for it. Points are kept; the drawing code clips them.
     */
    fun window(table: LmsTable, x0: Double, x1: Double, y0: Double, y1: Double): GrowthChartModel {
        val xTicks = if (indicator.byLength) {
            val step = pickStep(x1 - x0, listOf(1.0, 2.0, 5.0, 10.0), 10)
            generateSequence(ceil(x0 / step - 1e-9) * step) { it + step }.takeWhile { it <= x1 + 1e-9 }.toList()
        } else {
            val m0 = x0 / DAYS_PER_MONTH
            val m1 = x1 / DAYS_PER_MONTH
            val step = pickStep(m1 - m0, listOf(0.5, 1.0, 2.0, 3.0, 6.0, 12.0, 24.0, 60.0), 12)
            generateSequence(ceil(m0 / step - 1e-9) * step) { it + step }
                .takeWhile { it <= m1 + 1e-6 }.map { it * DAYS_PER_MONTH }.toList()
        }
        val yStep = niceStep((y1 - y0) / 6)
        val yTicks = generateSequence(ceil(y0 / yStep - 1e-9) * yStep) { it + yStep }.takeWhile { it <= y1 + 1e-9 }.toList()
        return copy(
            xMin = x0, xMax = x1, yMin = y0, yMax = y1,
            curves = PercentileLine.entries.associateWith { sample(table, x0, x1, it.z) },
            junctions = table.junctions.filter { it > x0 && it < x1 },
            ageInYears = !indicator.byLength && x1 - x0 > 72 * DAYS_PER_MONTH,
            minus2 = sample(table, x0, x1, -2.0),
            plus2 = sample(table, x0, x1, 2.0),
            xTicks = xTicks,
            yTicks = yTicks,
        )
    }

    /** This chart (built with [build]) zoomed to [view]. */
    fun zoomed(table: LmsTable, view: ChartViewport): GrowthChartModel {
        if (!view.isZoomed) return this
        val w = xMax - xMin
        val h = yMax - yMin
        return window(table, xMin + view.x0 * w, xMin + view.x1 * w, yMin + view.y0 * h, yMin + view.y1 * h)
    }
}

package io.github.jooje.domain.growth

import io.github.jooje.data.Baby
import kotlin.math.abs

/** The percentile lines drawn on the charts and their z-scores. */
enum class PercentileLine(val percentile: Int, val z: Double) {
    P3(3, -1.881),
    P15(15, -1.036),
    P50(50, 0.0),
    P85(85, 1.036),
    P97(97, 1.881),
}

data class Assessment(
    val z: Double,
    /** 0..1 */
    val percentile: Double,
    /** Beyond ±3 SD: shown with a warning rather than a precise percentile. */
    val extreme: Boolean,
)

object GrowthAnalysis {
    /** WHO standards cover birth to 5 years: day 0 to day 1826 in the tables. */
    const val MAX_AGE_DAYS = 1826L

    /** Corrected age is used until an actual age of 24 months. */
    const val CORRECTED_AGE_LIMIT_DAYS = 730L

    /** Weight-for-length applies under 2 years; after that WHO uses weight-for-height. */
    const val WEIGHT_FOR_LENGTH_MAX_AGE_DAYS = 730L

    fun assess(table: LmsTable, indicator: GrowthIndicator, x: Double, value: Double): Assessment? {
        if (value <= 0 || !value.isFinite()) return null
        val lms = table.at(x) ?: return null
        val z = if (indicator.restricted) lms.zScoreRestricted(value) else lms.zScore(value)
        return Assessment(z, Normal.cdf(z), extreme = abs(z) > 3)
    }

    /** Days the baby was born before the due date, or 0 if not premature. */
    fun daysEarly(baby: Baby): Long =
        baby.dueDate?.let { (it - baby.birthDate).coerceAtLeast(0) } ?: 0

    fun actualAgeDays(baby: Baby, epochDay: Long): Long = epochDay - baby.birthDate

    /**
     * Age to plot at: actual age, or for premature babies (when [corrected]) the
     * age minus the days born early, while the actual age is at most 24 months.
     * May be negative (a measurement before the due date), which no chart covers.
     */
    fun plotAgeDays(baby: Baby, epochDay: Long, corrected: Boolean): Long {
        val actual = actualAgeDays(baby, epochDay)
        val early = daysEarly(baby)
        return if (corrected && early > 0 && actual <= CORRECTED_AGE_LIMIT_DAYS) actual - early else actual
    }
}

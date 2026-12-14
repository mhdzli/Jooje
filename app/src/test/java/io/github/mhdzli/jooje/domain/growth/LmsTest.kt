package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LmsTest {

    /**
     * Values from the specification: L, M, S for boys' weight-for-age at
     * 9 months. (These particular numbers are the CDC 2000 reference at 9.5
     * months, not WHO's; they are used here only to check the formula.)
     */
    private val spec = Lms(l = -0.1600954, m = 9.4765003, s = 0.11218624)

    @Test
    fun fifthPercentileMatchesSpecification() {
        assertEquals(7.90, spec.valueAt(-1.645), 0.005)
    }

    @Test
    fun medianIsM() {
        assertEquals(spec.m, spec.valueAt(0.0), 1e-12)
        assertEquals(0.0, spec.zScore(spec.m), 1e-12)
    }

    @Test
    fun valueToZToValueRoundTrip() {
        val cases = listOf(spec, Lms(1.0, 49.8842, 0.03795), Lms(0.0, 3.3464, 0.14602), Lms(0.3487, 3.3464, 0.14602))
        for (lms in cases) {
            for (z in listOf(-3.0, -1.881, -1.036, -0.5, 0.0, 0.7, 1.036, 1.881, 3.0)) {
                val x = lms.valueAt(z)
                assertEquals("z=$z for $lms", z, lms.zScore(x), 1e-9)
                assertEquals(x, lms.valueAt(lms.zScore(x)), 1e-9)
            }
        }
    }

    @Test
    fun lEqualsZeroUsesExponentialForm() {
        val lms = Lms(0.0, 10.0, 0.1)
        assertEquals(10.0 * kotlin.math.exp(0.2), lms.valueAt(2.0), 1e-12)
        // A tiny non-zero L must agree with the limit.
        assertEquals(lms.valueAt(2.0), Lms(1e-7, 10.0, 0.1).valueAt(2.0), 1e-5)
    }

    @Test
    fun normalCdf() {
        // Reference values from math.erf; the spec's z values are rounded to
        // 3 decimals, so e.g. z = 1.036 is the 84.99th percentile, not exactly 85.
        assertEquals(0.5, Normal.cdf(0.0), 1e-7)
        assertEquals(0.9500151, Normal.cdf(1.645), 1e-6)
        assertEquals(0.0499849, Normal.cdf(-1.645), 1e-6)
        assertEquals(0.9700140, Normal.cdf(1.881), 1e-6)
        assertEquals(0.0299860, Normal.cdf(-1.881), 1e-6)
        assertEquals(0.8498989, Normal.cdf(1.036), 1e-6)
        assertEquals(0.1501011, Normal.cdf(-1.036), 1e-6)
        assertEquals(0.9772499, Normal.cdf(2.0), 1e-6)
        assertEquals(0.0013499, Normal.cdf(-3.0), 1e-6)
    }

    @Test
    fun percentileLinesUseSpecifiedZ() {
        for (line in PercentileLine.entries) {
            assertEquals(line.percentile / 100.0, Normal.cdf(line.z), 5e-4)
        }
    }

    // --- Checks against the SD columns WHO publishes in its "expanded tables" (who.int) ---

    private val who = whoTables

    /** WHO publishes SD values rounded to 3 decimals. */
    private fun assertSd(indicator: GrowthIndicator, sex: Sex, x: Double, expected: List<Double>) {
        val lms = who.table(indicator, sex).at(x)!!
        val zs = listOf(-3.0, -2.0, -1.0, 0.0, 1.0, 2.0, 3.0)
        for ((z, want) in zs.zip(expected)) {
            assertEquals("$indicator $sex x=$x z=$z", want, lms.valueAt(z), 0.0006)
        }
    }

    @Test
    fun whoWeightForAgeBoys() {
        assertSd(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE, 0.0, listOf(2.080, 2.459, 2.881, 3.346, 3.859, 4.419, 5.031))
        assertSd(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE, 274.0, listOf(6.391, 7.145, 7.980, 8.902, 9.920, 11.042, 12.279))
        assertSd(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE, 1826.0, listOf(12.369, 14.067, 16.039, 18.335, 21.018, 24.163, 27.861))
    }

    @Test
    fun whoWeightForAgeGirls() {
        assertSd(GrowthIndicator.WEIGHT_FOR_AGE, Sex.FEMALE, 183.0, listOf(5.088, 5.733, 6.466, 7.302, 8.254, 9.341, 10.585))
    }

    @Test
    fun whoLengthForAgeSwitchesToHeightAtTwoYears() {
        assertSd(GrowthIndicator.LENGTH_FOR_AGE, Sex.FEMALE, 730.0, listOf(76.725, 79.950, 83.175, 86.401, 89.626, 92.851, 96.077))
        assertSd(GrowthIndicator.LENGTH_FOR_AGE, Sex.FEMALE, 731.0, listOf(76.049, 79.276, 82.503, 85.730, 88.957, 92.184, 95.411))
    }

    @Test
    fun whoHeadCircumferenceBoys() {
        assertSd(GrowthIndicator.HEAD_FOR_AGE, Sex.MALE, 365.0, listOf(42.210, 43.494, 44.779, 46.064, 47.348, 48.633, 49.918))
    }

    @Test
    fun whoWeightForLengthGirls() {
        assertSd(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.FEMALE, 45.0, listOf(1.902, 2.066, 2.252, 2.461, 2.698, 2.967, 3.275))
        assertSd(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.FEMALE, 75.0, listOf(7.075, 7.687, 8.374, 9.149, 10.027, 11.026, 12.168))
    }

    @Test
    fun whoTablesCoverTheirOfficialAgeRanges() {
        val month = GrowthChartModel.DAYS_PER_MONTH
        for (sex in Sex.entries) {
            mapOf(
                GrowthIndicator.WEIGHT_FOR_AGE to 120 * month, // 10 years (WHO Reference 2007)
                GrowthIndicator.LENGTH_FOR_AGE to 228 * month, // 19 years (WHO Reference 2007)
                GrowthIndicator.HEAD_FOR_AGE to GrowthAnalysis.WHO_STANDARDS_MAX_AGE_DAYS.toDouble(), // 5 years
            ).forEach { (ind, end) ->
                val t = who.table(ind, sex)
                assertEquals(0.0, t.minX, 0.0)
                assertEquals("$ind", end, t.maxX, 1e-9)
            }
            val wfl = who.table(GrowthIndicator.WEIGHT_FOR_LENGTH, sex)
            assertEquals(45.0, wfl.minX, 1e-9)
            assertEquals(110.0, wfl.maxX, 1e-9)
        }
    }

    @Test
    fun neverExtrapolates() {
        val t = who.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE)
        assertNull(t.at(120 * GrowthChartModel.DAYS_PER_MONTH + 1))
        assertNull(who.table(GrowthIndicator.HEAD_FOR_AGE, Sex.MALE).at(1827.0))
        assertNull(t.at(-1.0))
        assertNull(who.table(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.MALE).at(110.1))
    }

    @Test
    fun weightForLengthInterpolatesBetweenTenthsOfACentimetre() {
        val t = who.table(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.MALE)
        val a = t.at(45.0)!!
        val b = t.at(45.1)!!
        val mid = t.at(45.05)!!
        assertEquals((a.m + b.m) / 2, mid.m, 1e-12)
    }

    @Test
    fun restrictedZBeyondThreeSd() {
        // Boys' weight-for-age at birth: SD2 = 4.419, SD3 = 5.031 (WHO).
        val lms = who.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE).at(0.0)!!
        val sd2 = lms.valueAt(2.0)
        val sd3 = lms.valueAt(3.0)
        val x = 5.5
        assertEquals(3 + (x - sd3) / (sd3 - sd2), lms.zScoreRestricted(x), 1e-12)
        // Inside ±3 SD the restricted and plain z-scores agree.
        assertEquals(lms.zScore(4.0), lms.zScoreRestricted(4.0), 0.0)
        // Low side: SD3neg = 2.080, SD2neg = 2.459.
        val sd3neg = lms.valueAt(-3.0)
        val sd2neg = lms.valueAt(-2.0)
        assertEquals(-3 + (1.9 - sd3neg) / (sd2neg - sd3neg), lms.zScoreRestricted(1.9), 1e-12)
        // Exactly at SD3 both give 3.
        assertEquals(3.0, lms.zScoreRestricted(sd3), 1e-9)
    }

    @Test
    fun assessmentGivesPercentileAndFlagsExtremes() {
        val t = who.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE)
        val median = GrowthAnalysis.assess(t, GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, 274.0, 8.9019)!!
        assertEquals(0.5, median.percentile, 1e-4)
        val heavy = GrowthAnalysis.assess(t, GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, 274.0, 13.0)!!
        assertTrue(heavy.extreme)
        assertNull(GrowthAnalysis.assess(t, GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, 4000.0, 30.0))
        assertNull(GrowthAnalysis.assess(t, GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, 100.0, 0.0))
    }
}

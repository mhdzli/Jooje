package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** WHO 0–19 years and CDC 2000: table joins, ranges and published values. */
class ReferencesTest {
    private val month = GrowthChartModel.DAYS_PER_MONTH

    private companion object {
        /** M of lenageinf.csv, boys, 23.5 months. */
        const val LENGTH_23_5_BOYS = 86.8381751
    }

    @Test
    fun whoStandardsHandOverToTheReference2007AtFiveYears() {
        for (sex in Sex.entries) {
            for (ind in listOf(GrowthIndicator.WEIGHT_FOR_AGE, GrowthIndicator.LENGTH_FOR_AGE)) {
                val t = whoTables.table(ind, sex)
                assertEquals(listOf(60 * month), t.junctions)
                // WHO fitted the 2007 reference separately, to join the standards closely at
                // 5 years. In WHO's own tables the medians step by under 1 % there; the largest
                // is girls' weight, 18.22 -> 18.08 kg. The chart marks the join with a dashed line.
                val before = t.at(1826.0)!!.m
                val after = t.at(60 * month)!!.m
                assertTrue("$ind $sex: $before -> $after", abs(after - before) / before < 0.01)
            }
        }
        // Rows straight from WHO's tables: anthro day 1826 and anthroplus 60 months, boys' weight.
        val wfa = whoTables.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE)
        assertEquals(18.3352, wfa.at(1826.0)!!.m, 0.0)
        assertEquals(18.3328, wfa.at(60 * month)!!.m, 0.0)
    }

    @Test
    fun whoReference2007PublishedValues() {
        // WHO 2007 height-for-age, girls 15 years (180 months): median 161.7 cm (WHO chart tables).
        val hfa = whoTables.table(GrowthIndicator.LENGTH_FOR_AGE, Sex.FEMALE).at(180 * month)!!
        assertEquals(161.7, hfa.m, 0.05)
        // Boys 10 years (120 months): median weight 31.2 kg.
        val wfa = whoTables.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE).at(120 * month)!!
        assertEquals(31.2, wfa.m, 0.05)
    }

    @Test
    fun cdcSpecExampleBoysWeightAtNinePointFiveMonths() {
        val lms = cdcTables.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE).at(9.5 * month)!!
        assertEquals(-0.1600954, lms.l, 0.0)
        assertEquals(9.476500305, lms.m, 0.0)
        assertEquals(0.11218624, lms.s, 0.0)
        assertEquals(7.90, lms.valueAt(-1.6448536), 0.005) // CDC's P5 column: 7.90075516
    }

    @Test
    fun cdcUsesInfantChartsUntilTwoYearsThenTwoToTwenty() {
        val t = cdcTables.table(GrowthIndicator.LENGTH_FOR_AGE, Sex.MALE)
        assertEquals(listOf(24 * month), t.junctions)
        assertEquals(86.45220101, t.at(24 * month)!!.m, 0.0) // statage.csv, 24 months (standing height)
        assertEquals(LENGTH_23_5_BOYS, t.at(23.5 * month)!!.m, 0.0) // lenageinf.csv, 23.5 months (recumbent)
        assertEquals(240 * month, t.maxX, 1e-9)
        assertEquals(240 * month, cdcTables.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.FEMALE).maxX, 1e-9)
        assertEquals(36 * month, cdcTables.table(GrowthIndicator.HEAD_FOR_AGE, Sex.FEMALE).maxX, 1e-9)
        val wfl = cdcTables.table(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.FEMALE)
        assertEquals(45.0, wfl.minX, 0.0)
        assertEquals(103.5, wfl.maxX, 0.0)
        assertNull(wfl.at(104.0))
    }

    @Test
    fun restrictedZScoreOnlyWithWho() {
        assertTrue(GrowthReference.WHO.restricted(GrowthIndicator.WEIGHT_FOR_AGE))
        assertFalse(GrowthReference.WHO.restricted(GrowthIndicator.LENGTH_FOR_AGE))
        GrowthIndicator.entries.forEach { assertFalse(GrowthReference.CDC.restricted(it)) }
        val t = cdcTables.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE)
        val a = GrowthAnalysis.assess(t, GrowthReference.CDC, GrowthIndicator.WEIGHT_FOR_AGE, 300.0, 16.0)!!
        assertEquals(t.at(300.0)!!.zScore(16.0), a.z, 0.0)
        assertTrue(a.extreme)
    }

    @Test
    fun weightForLengthAgeLimitDependsOnReference() {
        val baby = Baby(id = 1, name = "B", birthDate = 20_000, sex = Sex.MALE)
        val g = Growth(babyId = 1, date = 20_800, weightKg = 12.0, heightCm = 88.0) // 800 days old
        val who = whoTables.table(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.MALE)
        val cdc = cdcTables.table(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.MALE)
        assertNull(GrowthChartModel.xOf(GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_LENGTH, baby, g, false, who))
        assertEquals(88.0, GrowthChartModel.xOf(GrowthReference.CDC, GrowthIndicator.WEIGHT_FOR_LENGTH, baby, g, false, cdc)!!, 0.0)
    }

    @Test
    fun everyTableLoadsForBothSexes() {
        for (ref in GrowthReference.entries) for (ind in GrowthIndicator.entries) for (sex in Sex.entries) {
            val t = testTables.table(ref, ind, sex)
            assertTrue("$ref $ind $sex", t.maxX > t.minX)
        }
    }
}

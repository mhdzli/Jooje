package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthChartModelTest {
    private val who = whoTables
    private val wfa = who.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.MALE)
    private val wfl = who.table(GrowthIndicator.WEIGHT_FOR_LENGTH, Sex.MALE)
    private val birth = 20_000L
    private val baby = Baby(id = 1, name = "B", birthDate = birth, sex = Sex.MALE)
    private val preterm = baby.copy(dueDate = birth + 42)

    private fun g(day: Long, kg: Double? = null, cm: Double? = null) = Growth(babyId = 1, date = birth + day, weightKg = kg, heightCm = cm)

    @Test
    fun pointsArePlacedAtAgeWithPercentile() {
        val m = GrowthChartModel.build(GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, wfa, baby, listOf(g(274, kg = 8.9019)), false, birth + 280)
        assertEquals(1, m.points.size)
        assertEquals(274.0, m.points[0].x, 0.0)
        assertEquals(0.5, m.points[0].assessment.percentile, 1e-4)
        assertTrue(m.xMax >= 274 + 60)
        assertTrue(m.xMax <= 120 * GrowthChartModel.DAYS_PER_MONTH)
        assertTrue(m.yMin <= m.points[0].y && m.points[0].y <= m.yMax)
        assertEquals(PercentileLine.entries.size, m.curves.size)
    }

    @Test
    fun correctedAgeShiftsPointsAndExcludesBeforeDueDate() {
        val list = listOf(g(20, kg = 2.5), g(100, kg = 5.0))
        val actual = GrowthChartModel.build(GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, wfa, preterm, list, false, birth + 120)
        val corrected = GrowthChartModel.build(GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, wfa, preterm, list, true, birth + 120)
        assertEquals(listOf(20.0, 100.0), actual.points.map { it.x })
        assertEquals(listOf(58.0), corrected.points.map { it.x })
        assertEquals(1, corrected.outside.size) // day 20 is before the due date
    }

    @Test
    fun weightPastTenYearsIsOutsideAndCurvesStopThere() {
        val tenYears = 120 * GrowthChartModel.DAYS_PER_MONTH
        val list = listOf(g(1900, kg = 19.0), g(3700, kg = 32.0))
        val m = GrowthChartModel.build(GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_AGE, wfa, baby, list, false, birth + 3750)
        assertEquals(listOf(1900.0), m.points.map { it.x }) // 5.2 years: WHO Reference 2007
        assertEquals(1, m.outside.size)
        assertEquals(tenYears, m.xMax, 1e-9)
        assertTrue(m.curves.values.all { c -> c.all { it.first <= tenYears + 1e-9 } })
        assertTrue(m.ageInYears)
        assertEquals(listOf(1826.25), m.junctions) // where the 0–5 standards hand over
    }

    @Test
    fun weightForLengthNeedsBothValuesAndAgeUnderTwo() {
        val list = listOf(
            g(100, kg = 6.0, cm = 62.0),
            g(120, kg = 6.5), // no length
            g(800, kg = 12.0, cm = 88.0), // over 2 years
        )
        val m = GrowthChartModel.build(GrowthReference.WHO, GrowthIndicator.WEIGHT_FOR_LENGTH, wfl, baby, list, false, birth + 800)
        assertEquals(listOf(62.0), m.points.map { it.x })
        assertEquals(1, m.outside.size)
        assertTrue(m.xMin >= 45.0 && m.xMax <= 110.0 && m.xMax - m.xMin >= 25.0)
    }

    @Test
    fun niceSteps() {
        assertEquals(1.0, GrowthChartModel.niceStep(0.9), 1e-12)
        assertEquals(2.0, GrowthChartModel.niceStep(1.3), 1e-12)
        assertEquals(5.0, GrowthChartModel.niceStep(4.2), 1e-12)
        assertEquals(10.0, GrowthChartModel.niceStep(7.0), 1e-12)
        assertEquals(0.5, GrowthChartModel.niceStep(0.31), 1e-12)
    }
}

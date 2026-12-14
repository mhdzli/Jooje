package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CorrectedAgeTest {
    private val birth = LocalDate.of(2026, 1, 1).toEpochDay()

    /** Born 8 weeks (56 days) early. */
    private val preterm = Baby(id = 1, name = "P", birthDate = birth, sex = Sex.FEMALE, dueDate = birth + 56)
    private val term = Baby(id = 2, name = "T", birthDate = birth, sex = Sex.MALE)

    @Test
    fun correctedAgeSubtractsWeeksBornEarly() {
        assertEquals(56L, GrowthAnalysis.daysEarly(preterm))
        assertEquals(100L, GrowthAnalysis.plotAgeDays(preterm, birth + 100, corrected = false))
        assertEquals(44L, GrowthAnalysis.plotAgeDays(preterm, birth + 100, corrected = true))
    }

    @Test
    fun correctedAgeStopsAfterTwoYears() {
        assertEquals(730L - 56, GrowthAnalysis.plotAgeDays(preterm, birth + 730, corrected = true))
        assertEquals(731L, GrowthAnalysis.plotAgeDays(preterm, birth + 731, corrected = true))
    }

    @Test
    fun beforeDueDateIsNegative() {
        assertEquals(-26L, GrowthAnalysis.plotAgeDays(preterm, birth + 30, corrected = true))
    }

    @Test
    fun termBabyIgnoresToggle() {
        assertEquals(100L, GrowthAnalysis.plotAgeDays(term, birth + 100, corrected = true))
        // A due date before the birth date is not "premature".
        val late = term.copy(dueDate = birth - 7)
        assertEquals(0L, GrowthAnalysis.daysEarly(late))
        assertEquals(100L, GrowthAnalysis.plotAgeDays(late, birth + 100, corrected = true))
    }
}

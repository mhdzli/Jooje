package io.github.mhdzli.jooje.domain

import com.ibm.icu.util.Calendar
import com.ibm.icu.util.GregorianCalendar
import com.ibm.icu.util.TimeZone
import com.ibm.icu.util.ULocale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PersianCalendarTest {
    @Test
    fun knownNowruzDates() {
        // First of Farvardin, as published in Iran's official calendars.
        mapOf(
            1399 to LocalDate.of(2020, 3, 20),
            1400 to LocalDate.of(2021, 3, 21),
            1401 to LocalDate.of(2022, 3, 21),
            1402 to LocalDate.of(2023, 3, 21),
            1403 to LocalDate.of(2024, 3, 20),
            1404 to LocalDate.of(2025, 3, 21),
            1405 to LocalDate.of(2026, 3, 21),
        ).forEach { (year, date) ->
            assertEquals("Nowruz $year", date.toEpochDay(), PersianCalendar.toEpochDay(year, 1, 1))
            assertEquals(PersianDate(year, 1, 1), PersianDate.of(date))
        }
    }

    @Test
    fun knownDates() {
        assertEquals(PersianDate(1405, 9, 23), PersianDate.of(LocalDate.of(2026, 12, 14)))
        assertEquals(PersianDate(1348, 10, 11), PersianDate.of(LocalDate.of(1970, 1, 1)))
        assertEquals(PersianDate(1403, 12, 30), PersianDate.of(LocalDate.of(2025, 3, 20)))
    }

    @Test
    fun leapYears() {
        listOf(1391, 1395, 1399, 1403, 1408).forEach { assertTrue("$it", PersianCalendar.isLeapYear(it)) }
        listOf(1400, 1401, 1402, 1404, 1405, 1406, 1407).forEach { assertFalse("$it", PersianCalendar.isLeapYear(it)) }
        assertEquals(30, PersianCalendar.monthLength(1403, 12))
        assertEquals(29, PersianCalendar.monthLength(1404, 12))
    }

    /** Every day from 1900 to 2100, both directions, against ICU's Persian calendar. */
    @Test
    fun matchesIcuEveryDay1900To2100() {
        val icu = Calendar.getInstance(TimeZone.GMT_ZONE, ULocale("fa_IR@calendar=persian"))
        val greg = GregorianCalendar(TimeZone.GMT_ZONE)
        greg.gregorianChange = java.util.Date(Long.MIN_VALUE)
        var day = LocalDate.of(1900, 1, 1).toEpochDay()
        val end = LocalDate.of(2100, 12, 31).toEpochDay()
        val mismatches = mutableListOf<String>()
        while (day <= end) {
            icu.timeInMillis = day * 86_400_000L
            val expected = PersianDate(icu.get(Calendar.EXTENDED_YEAR), icu.get(Calendar.MONTH) + 1, icu.get(Calendar.DATE))
            val actual = PersianDate.ofEpochDay(day)
            if (expected != actual && mismatches.size < 20) mismatches += "${LocalDate.ofEpochDay(day)}: ICU $expected, ours $actual"
            assertEquals(day, actual.toEpochDay())
            day++
        }
        assertTrue(mismatches.joinToString("\n"), mismatches.isEmpty())
    }
}

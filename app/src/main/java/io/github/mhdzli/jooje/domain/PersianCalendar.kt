package io.github.mhdzli.jooje.domain

import java.time.LocalDate

/** A date in the Persian (Solar Hijri) calendar. [month] is 1 (Farvardin) to 12 (Esfand). */
data class PersianDate(val year: Int, val month: Int, val day: Int) {
    fun toEpochDay(): Long = PersianCalendar.toEpochDay(year, month, day)

    companion object {
        fun ofEpochDay(epochDay: Long): PersianDate = PersianCalendar.fromEpochDay(epochDay)
        fun of(date: LocalDate): PersianDate = ofEpochDay(date.toEpochDay())
    }
}

/**
 * Conversion between the Gregorian and Persian (Solar Hijri, the official calendar
 * of Iran and Afghanistan) calendars.
 *
 * Uses Kazimierz M. Borkowski's algorithm ("The Persian calendar for 3000 years",
 * Earth, Moon and Planets 74, 1996), the one used by the widely used jalaali
 * libraries. Its leap years follow the astronomical vernal equinox in Tehran, so it
 * agrees with the official calendar. Valid for Persian years -61 to 3177.
 */
object PersianCalendar {
    /** Years at which the pattern of leap years changes. */
    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
    )

    const val MIN_YEAR = -61
    const val MAX_YEAR = 3177

    private class YearInfo(val leapIndex: Int, val gregorianYear: Int, val marchDay: Int)

    /** For Persian year [jy]: its position in the leap cycle and the March day of Nowruz. */
    private fun yearInfo(jy: Int): YearInfo {
        require(jy in MIN_YEAR..MAX_YEAR) { "Persian year $jy is out of range" }
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        for (i in 1 until BREAKS.size) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += jump / 33 * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = jy - jp
        leapJ += n / 33 * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1
        val leapG = gy / 4 - (gy / 100 + 1) * 3 / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + (jump + 4) / 33 * 33
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return YearInfo(leap, gy, march)
    }

    fun isLeapYear(year: Int): Boolean = yearInfo(year).leapIndex == 0

    fun monthLength(year: Int, month: Int): Int = when (month) {
        in 1..6 -> 31
        in 7..11 -> 30
        12 -> if (isLeapYear(year)) 30 else 29
        else -> throw IllegalArgumentException("Month $month is out of range")
    }

    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        require(day in 1..monthLength(year, month)) { "Day $day is out of range" }
        val info = yearInfo(year)
        val nowruz = LocalDate.of(info.gregorianYear, 3, info.marchDay).toEpochDay()
        val daysBeforeMonth = if (month <= 7) (month - 1) * 31 else 6 * 31 + (month - 7) * 30
        return nowruz + daysBeforeMonth + day - 1
    }

    fun fromEpochDay(epochDay: Long): PersianDate {
        val gy = LocalDate.ofEpochDay(epochDay).year
        var jy = gy - 621
        val info = yearInfo(jy)
        var k = (epochDay - LocalDate.of(gy, 3, info.marchDay).toEpochDay()).toInt()
        if (k >= 0) {
            if (k <= 185) return PersianDate(jy, 1 + k / 31, k % 31 + 1)
            k -= 186
        } else {
            // Before Nowruz: the last months of the previous Persian year.
            jy -= 1
            k += 179
            if (info.leapIndex == 1) k += 1
        }
        return PersianDate(jy, 7 + k / 30, k % 30 + 1)
    }
}

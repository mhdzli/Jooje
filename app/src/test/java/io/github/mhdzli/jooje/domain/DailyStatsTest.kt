package io.github.mhdzli.jooje.domain

import io.github.mhdzli.jooje.data.DiaperKind
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.data.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DailyStatsTest {
    private val zone = ZoneId.of("Europe/London")
    private val day1 = LocalDate.of(2026, 3, 10)
    private val day2 = day1.plusDays(1)
    private val hour = 3_600_000L

    private fun at(date: LocalDate, h: Int, m: Int = 0): Long =
        LocalDateTime.of(date, java.time.LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()

    private fun ev(type: EventType, start: Long, end: Long? = null, ml: Double? = null, diaper: DiaperKind? = null) =
        Event(babyId = 1, type = type, startTime = start, endTime = end, amountMl = ml, diaperKind = diaper)

    @Test
    fun sleepAcrossMidnightIsSplitBetweenDays() {
        val night = ev(EventType.SLEEP, at(day1, 22), at(day2, 6))
        val now = at(day2, 12)
        assertEquals(2 * hour, DailyStats.forDay(listOf(night), day1, zone, now).sleepMillis)
        assertEquals(6 * hour, DailyStats.forDay(listOf(night), day2, zone, now).sleepMillis)
    }

    @Test
    fun runningSleepCountsUntilNow() {
        val running = ev(EventType.SLEEP, at(day1, 23))
        val now = at(day2, 1, 30)
        assertEquals(1 * hour, DailyStats.forDay(listOf(running), day1, zone, now).sleepMillis)
        assertEquals(90 * 60_000L, DailyStats.forDay(listOf(running), day2, zone, now).sleepMillis)
        // A timer can't count before it started, even if the clock goes backwards.
        assertEquals(0L, DailyStats.forDay(listOf(running), day1, zone, at(day1, 22)).sleepMillis)
    }

    @Test
    fun sleepOnDaylightSavingDayUsesRealDayLength() {
        // Clocks go forward on 2026-03-29 in London: that day has 23 hours.
        val dst = LocalDate.of(2026, 3, 29)
        val allDay = ev(EventType.SLEEP, at(dst.minusDays(1), 12), at(dst.plusDays(1), 12))
        assertEquals(23 * hour, DailyStats.forDay(listOf(allDay), dst, zone, at(dst.plusDays(2), 0)).sleepMillis)
    }

    @Test
    fun feedsBottlesAndDiapers() {
        val events = listOf(
            ev(EventType.BREAST, at(day1, 1), at(day1, 1, 20)).copy(side = Side.LEFT),
            ev(EventType.BOTTLE, at(day1, 4), ml = 120.0),
            ev(EventType.BOTTLE, at(day1, 8), ml = 90.5),
            ev(EventType.SOLID, at(day1, 12)),
            ev(EventType.PUMP, at(day1, 13), ml = 60.0),
            ev(EventType.DIAPER, at(day1, 5), diaper = DiaperKind.WET),
            ev(EventType.DIAPER, at(day1, 9), diaper = DiaperKind.DIRTY),
            ev(EventType.DIAPER, at(day1, 14), diaper = DiaperKind.BOTH),
            ev(EventType.BOTTLE, at(day2, 0, 5), ml = 100.0), // next day
        )
        val t = DailyStats.forDay(events, day1, zone, at(day2, 12))
        assertEquals(3, t.feeds)
        assertEquals(210.5, t.bottleMl, 1e-9)
        assertEquals(20 * 60_000L, t.breastMillis)
        assertEquals(1, t.solids)
        assertEquals(60.0, t.pumpMl, 1e-9)
        assertEquals(3, t.diapers)
        assertEquals(2, t.wetDiapers)
        assertEquals(2, t.dirtyDiapers)
    }

    @Test
    fun breastfeedAcrossMidnightCountsOnceButSplitsDuration() {
        val feed = ev(EventType.BREAST, at(day1, 23, 50), at(day2, 0, 15))
        val now = at(day2, 12)
        val a = DailyStats.forDay(listOf(feed), day1, zone, now)
        val b = DailyStats.forDay(listOf(feed), day2, zone, now)
        assertEquals(1, a.feeds)
        assertEquals(0, b.feeds)
        assertEquals(10 * 60_000L, a.breastMillis)
        assertEquals(15 * 60_000L, b.breastMillis)
    }

    @Test
    fun rangeIsOldestFirst() {
        val days = DailyStats.range(emptyList(), day2, 7, zone, at(day2, 12))
        assertEquals(7, days.size)
        assertEquals(day2.minusDays(6), days.first().date)
        assertEquals(day2, days.last().date)
    }

    @Test
    fun statusReportsLastEventsAndSleepState() {
        val events = listOf(
            ev(EventType.BOTTLE, at(day1, 4), ml = 100.0),
            ev(EventType.BREAST, at(day1, 7), at(day1, 7, 15)),
            ev(EventType.DIAPER, at(day1, 6), diaper = DiaperKind.WET),
            ev(EventType.SLEEP, at(day1, 8), at(day1, 9)),
            ev(EventType.SOLID, at(day1, 10)),
        )
        val awake = BabyStatus.of(events)
        assertEquals(at(day1, 7), awake.lastFeed!!.startTime)
        assertEquals(at(day1, 6), awake.lastDiaper!!.startTime)
        assertEquals(at(day1, 9), awake.awakeSince)
        assertNull(awake.sleepingSince)

        val asleep = BabyStatus.of(events + ev(EventType.SLEEP, at(day1, 11)))
        assertEquals(at(day1, 11), asleep.sleepingSince)
        assertNull(asleep.awakeSince)
        assertEquals(1, asleep.runningTimers.size)
    }
}

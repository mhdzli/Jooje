package io.github.mhdzli.jooje.domain

import io.github.mhdzli.jooje.data.DiaperKind
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import java.time.LocalDate
import java.time.ZoneId

/** Totals for one calendar day in the user's time zone. */
data class DayTotals(
    val date: LocalDate,
    /** Breast and bottle feeds that started on this day. */
    val feeds: Int = 0,
    val breastMillis: Long = 0,
    val bottleMl: Double = 0.0,
    val solids: Int = 0,
    val pumpMl: Double = 0.0,
    /** Sleep inside this day only: a night's sleep is split at midnight. */
    val sleepMillis: Long = 0,
    val diapers: Int = 0,
    val wetDiapers: Int = 0,
    val dirtyDiapers: Int = 0,
) {
    val sleepHours: Double get() = sleepMillis / 3_600_000.0
}

object DailyStats {

    /** Milliseconds of [start, end) that fall inside [from, to). */
    fun overlap(start: Long, end: Long, from: Long, to: Long): Long =
        (minOf(end, to) - maxOf(start, from)).coerceAtLeast(0)

    fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Long, Long> =
        date.atStartOfDay(zone).toInstant().toEpochMilli() to
            date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * Totals for [date]. Counts and volumes go to the day an event started on.
     * Durations (sleep, breastfeeding) are clipped to the day, so sleep from
     * 22:00 to 06:00 adds 2 h to one day and 6 h to the next. A running timer
     * counts up to [now].
     */
    fun forDay(events: List<Event>, date: LocalDate, zone: ZoneId, now: Long): DayTotals {
        val (from, to) = dayBounds(date, zone)
        var t = DayTotals(date)
        for (e in events) {
            val startsToday = e.startTime in from until to
            if (e.type.timed) {
                val end = e.endTime ?: maxOf(now, e.startTime)
                val ms = overlap(e.startTime, end, from, to)
                when (e.type) {
                    EventType.SLEEP -> t = t.copy(sleepMillis = t.sleepMillis + ms)
                    EventType.BREAST -> t = t.copy(breastMillis = t.breastMillis + ms)
                    else -> Unit
                }
            }
            if (!startsToday) continue
            t = when (e.type) {
                EventType.BREAST -> t.copy(feeds = t.feeds + 1)
                EventType.BOTTLE -> t.copy(feeds = t.feeds + 1, bottleMl = t.bottleMl + (e.amountMl ?: 0.0))
                EventType.SOLID -> t.copy(solids = t.solids + 1)
                EventType.PUMP -> t.copy(pumpMl = t.pumpMl + (e.amountMl ?: 0.0))
                EventType.DIAPER -> t.copy(
                    diapers = t.diapers + 1,
                    wetDiapers = t.wetDiapers + if (e.diaperKind != DiaperKind.DIRTY) 1 else 0,
                    dirtyDiapers = t.dirtyDiapers + if (e.diaperKind == DiaperKind.DIRTY || e.diaperKind == DiaperKind.BOTH) 1 else 0,
                )
                else -> t
            }
        }
        return t
    }

    /** [days] consecutive days ending with [lastDay], oldest first. */
    fun range(events: List<Event>, lastDay: LocalDate, days: Int, zone: ZoneId, now: Long): List<DayTotals> =
        (days - 1 downTo 0).map { forDay(events, lastDay.minusDays(it.toLong()), zone, now) }
}

/** What the Today screen shows at the top: how long since things happened. */
data class BabyStatus(
    val lastFeed: Event?,
    val lastDiaper: Event?,
    /** Start of the running sleep, or null when awake. */
    val sleepingSince: Long?,
    /** End of the last finished sleep when awake, or null if unknown. */
    val awakeSince: Long?,
    val runningTimers: List<Event>,
) {
    companion object {
        /** [events] may be in any order. */
        fun of(events: List<Event>): BabyStatus {
            val running = events.filter { it.isRunning }.sortedBy { it.startTime }
            val sleeping = running.lastOrNull { it.type == EventType.SLEEP }
            return BabyStatus(
                lastFeed = events.filter { it.type.isFeed }.maxByOrNull { it.startTime },
                lastDiaper = events.filter { it.type == EventType.DIAPER }.maxByOrNull { it.startTime },
                sleepingSince = sleeping?.startTime,
                awakeSince = if (sleeping != null) null else
                    events.filter { it.type == EventType.SLEEP && it.endTime != null }.maxOfOrNull { it.endTime!! },
                runningTimers = running,
            )
        }
    }
}

package io.github.jooje.ui.format

import android.content.Context
import android.content.res.Resources
import android.text.format.DateFormat
import io.github.jooje.R
import io.github.jooje.data.DiaperKind
import io.github.jooje.data.Event
import io.github.jooje.data.EventType
import io.github.jooje.data.Side
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToLong

/**
 * All user-visible formatting. Values are stored in metric units; every unit
 * display goes through [volume], [weight], [length] and [temperature] so an
 * imperial option only needs changes here (and in the editors' input parsing).
 */
object Fmt {
    fun number(value: Double, maxFraction: Int = 1): String =
        NumberFormat.getNumberInstance().apply {
            maximumFractionDigits = maxFraction
            minimumFractionDigits = 0
        }.format(value)

    fun volume(res: Resources, ml: Double) = res.getString(R.string.unit_ml, number(ml, 1))
    fun weight(res: Resources, kg: Double) = res.getString(R.string.unit_kg, number(kg, 3))
    fun length(res: Resources, cm: Double) = res.getString(R.string.unit_cm, number(cm, 1))
    fun temperature(res: Resources, c: Double) = res.getString(R.string.unit_celsius, number(c, 1))

    /** "2 h 15 min", "45 min", "<1 min", "3 d 4 h". */
    fun duration(res: Resources, millis: Long): String {
        val minutes = (millis.coerceAtLeast(0) / 60_000.0).toLong()
        val h = minutes / 60
        val m = minutes % 60
        return when {
            minutes < 1 -> res.getString(R.string.duration_less_than_min)
            h >= 48 -> res.getString(R.string.duration_days_h, (h / 24).toInt(), (h % 24).toInt())
            h == 0L -> res.getString(R.string.duration_min, m.toInt())
            m == 0L -> res.getString(R.string.duration_h, h.toInt())
            else -> res.getString(R.string.duration_h_min, h.toInt(), m.toInt())
        }
    }

    /** Running-timer clock: "1:05:09" or "05:09". */
    fun clock(millis: Long): String {
        val s = (millis.coerceAtLeast(0) / 1000)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }

    fun hours(value: Double) = number(value, 1)

    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** Short time honouring the phone's 12/24-hour setting. */
    fun time(context: Context, epochMillis: Long): String =
        DateFormat.getTimeFormat(context).format(java.util.Date(epochMillis))

    fun date(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

    fun dateOf(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

    fun dayHeader(date: LocalDate): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))

    fun typeName(res: Resources, type: EventType): String = res.getString(
        when (type) {
            EventType.BREAST -> R.string.type_breast
            EventType.BOTTLE -> R.string.type_bottle
            EventType.SOLID -> R.string.type_solid
            EventType.PUMP -> R.string.type_pump
            EventType.DIAPER -> R.string.type_diaper
            EventType.SLEEP -> R.string.type_sleep
            EventType.TEMPERATURE -> R.string.type_temperature
            EventType.MEDICINE -> R.string.type_medicine
            EventType.NOTE -> R.string.type_note
        },
    )

    /** Emoji are rendered by the system font, so no icon assets are needed per type. */
    fun emoji(type: EventType): String = when (type) {
        EventType.BREAST -> "🤱"
        EventType.BOTTLE -> "🍼"
        EventType.SOLID -> "🥣"
        EventType.PUMP -> "🥛"
        EventType.DIAPER -> "🧷"
        EventType.SLEEP -> "😴"
        EventType.TEMPERATURE -> "🌡️"
        EventType.MEDICINE -> "💊"
        EventType.NOTE -> "📝"
    }

    fun side(res: Resources, side: Side): String = res.getString(
        when (side) {
            Side.LEFT -> R.string.side_left
            Side.RIGHT -> R.string.side_right
            Side.BOTH -> R.string.side_both
        },
    )

    fun diaper(res: Resources, kind: DiaperKind): String = res.getString(
        when (kind) {
            DiaperKind.WET -> R.string.diaper_wet
            DiaperKind.DIRTY -> R.string.diaper_dirty
            DiaperKind.BOTH -> R.string.diaper_both
        },
    )

    /** One-line details of an entry, e.g. "Left · 15 min" or "120 ml · after nap". */
    fun details(res: Resources, e: Event, now: Long): String {
        val parts = mutableListOf<String>()
        e.side?.let { parts += side(res, it) }
        e.diaperKind?.let { parts += diaper(res, it) }
        e.amountMl?.let { parts += volume(res, it) }
        if (e.type == EventType.TEMPERATURE) e.value?.let { parts += temperature(res, it) }
        if (e.type.timed) {
            parts += if (e.endTime == null) res.getString(R.string.running) + " · " + duration(res, now - e.startTime)
            else duration(res, e.endTime - e.startTime)
        }
        if (e.note.isNotBlank()) parts += e.note.trim().lineSequence().first()
        return parts.joinToString(" · ")
    }

    /** "62nd", "3rd", "0.4th"; the suffix strings can be replaced per language. */
    fun ordinal(res: Resources, value: Double): String {
        val whole = value >= 1 && value <= 99
        val text = if (whole) value.roundToLong().toString() else number(value, 1)
        if (!whole) return res.getString(R.string.ordinal_th, text)
        val n = value.roundToLong()
        val id = when {
            n % 100 in 11..13 -> R.string.ordinal_th
            n % 10 == 1L -> R.string.ordinal_st
            n % 10 == 2L -> R.string.ordinal_nd
            n % 10 == 3L -> R.string.ordinal_rd
            else -> R.string.ordinal_th
        }
        return res.getString(id, text)
    }

    /** "62nd percentile", "below 0.1st percentile" etc. [p] is 0..1. */
    fun percentile(res: Resources, p: Double): String {
        val pct = p * 100
        return when {
            pct < 0.1 -> res.getString(R.string.percentile_below)
            pct > 99.9 -> res.getString(R.string.percentile_above)
            else -> res.getString(R.string.percentile, ordinal(res, pct))
        }
    }

    /** Age as "3 mo 12 d" (under 2 years) or "2 y 4 mo". */
    fun age(res: Resources, birth: LocalDate, at: LocalDate): String {
        val p = java.time.Period.between(birth, at)
        val months = p.years * 12 + p.months
        return if (months < 24) res.getString(R.string.age_months_days, months, p.days)
        else res.getString(R.string.age_years_months, p.years, p.months)
    }
}

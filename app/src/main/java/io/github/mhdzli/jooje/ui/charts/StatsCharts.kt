package io.github.mhdzli.jooje.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mhdzli.jooje.domain.DailyStats
import io.github.mhdzli.jooje.data.Event
import io.github.mhdzli.jooje.data.EventType
import io.github.mhdzli.jooje.domain.growth.GrowthChartModel
import io.github.mhdzli.jooje.ui.format.Fmt
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil

/**
 * Bars for 7 days, oldest first; the last bar (today) is highlighted and a
 * dashed line marks the average of the previous 6 days.
 */
@Composable
fun WeekBarChart(values: List<Double>, labels: List<String>, average: Double, description: String, decimals: Int = 0) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val labelStyle = TextStyle(fontSize = 10.sp, color = colors.onSurfaceVariant)
    val valueStyle = TextStyle(fontSize = 10.sp, color = colors.onSurface)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = description },
    ) {
        val top = 14.dp.toPx()
        val bottom = size.height - 16.dp.toPx()
        val maxValue = (values + average).maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val step = GrowthChartModel.niceStep(maxValue / 3)
        val yMax = ceil(maxValue / step) * step
        fun y(v: Double) = (bottom - v / yMax * (bottom - top)).toFloat()

        val slot = size.width / values.size
        val barWidth = slot * 0.6f
        values.forEachIndexed { i, v ->
            val today = i == values.lastIndex
            val x = slot * i + (slot - barWidth) / 2
            val h = bottom - y(v)
            drawRoundRect(
                color = if (today) colors.primary else colors.primary.copy(alpha = 0.35f),
                topLeft = Offset(x, bottom - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            if (v > 0) {
                val t = measurer.measure(Fmt.number(v, decimals), valueStyle)
                drawText(t, topLeft = Offset(slot * i + slot / 2 - t.size.width / 2, bottom - h - t.size.height))
            }
            val l = measurer.measure(labels[i], labelStyle)
            drawText(l, topLeft = Offset(slot * i + slot / 2 - l.size.width / 2, bottom + 2.dp.toPx()))
        }
        if (average > 0) {
            drawLine(
                colors.secondary,
                Offset(0f, y(average)),
                Offset(size.width, y(average)),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }
        drawLine(colors.outline, Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = 1f)
    }
}

/**
 * One row per day (newest at the top) across 24 hours: sleep as blocks,
 * feeds as dots and diapers as ticks.
 */
@Composable
fun ScheduleChart(events: List<Event>, days: List<LocalDate>, dayLabels: List<String>, now: Long, description: String) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val labelStyle = TextStyle(fontSize = 10.sp, color = colors.onSurfaceVariant)
    val zone = ZoneId.systemDefault()
    val rowHeight = 26.dp
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(rowHeight * days.size + 20.dp)
            .semantics { contentDescription = description },
    ) {
        val left = 36.dp.toPx()
        val right = size.width - 4.dp.toPx()
        val rowH = rowHeight.toPx()
        val hours = listOf(0, 6, 12, 18, 24)

        days.forEachIndexed { row, date ->
            val (from, to) = DailyStats.dayBounds(date, zone)
            fun x(t: Long) = left + ((t - from).toFloat() / (to - from)) * (right - left)
            val yTop = row * rowH
            val mid = yTop + rowH / 2

            drawRect(colors.surfaceVariant.copy(alpha = 0.5f), Offset(left, yTop + 3), Size(right - left, rowH - 6))
            val l = measurer.measure(dayLabels[row], labelStyle)
            drawText(l, topLeft = Offset(0f, mid - l.size.height / 2))

            for (e in events) {
                val end = e.endTime ?: if (e.type.timed) now else e.startTime
                if (end < from || e.startTime >= to) continue
                when {
                    e.type == EventType.SLEEP -> {
                        val a = x(maxOf(e.startTime, from))
                        val b = x(minOf(end, to))
                        drawRect(colors.tertiary, Offset(a, yTop + 5), Size(maxOf(b - a, 2f), rowH - 10))
                    }
                    e.type.isFeed || e.type == EventType.SOLID -> if (e.startTime >= from) {
                        drawCircle(colors.primary, radius = 3.5.dp.toPx(), center = Offset(x(e.startTime), mid))
                    }
                    e.type == EventType.DIAPER -> if (e.startTime >= from) {
                        val xx = x(e.startTime)
                        drawLine(colors.secondary, Offset(xx, yTop + 4), Offset(xx, yTop + rowH - 4), strokeWidth = 2.dp.toPx())
                    }
                    else -> Unit
                }
            }
        }
        val bottom = days.size * rowH
        hours.forEach { h ->
            val xx = left + h / 24f * (right - left)
            drawLine(colors.outlineVariant, Offset(xx, 0f), Offset(xx, bottom), strokeWidth = 1f)
            val t = measurer.measure(Fmt.integer(h), labelStyle)
            drawText(t, topLeft = Offset((xx - t.size.width / 2).coerceIn(left, right - t.size.width), bottom + 2.dp.toPx()))
        }
    }
}

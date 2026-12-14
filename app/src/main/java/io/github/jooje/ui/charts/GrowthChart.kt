package io.github.jooje.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jooje.domain.growth.GrowthChartModel
import io.github.jooje.domain.growth.PercentileLine
import io.github.jooje.ui.format.Fmt
import kotlin.math.roundToInt

/**
 * WHO percentile chart: shaded areas beyond ±2 SD, the 3rd–97th percentile
 * lines and the baby's measurements on top.
 */
@Composable
fun GrowthChart(model: GrowthChartModel, xAxisTitle: String, description: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val labelStyle = TextStyle(fontSize = 10.sp, color = colors.onSurfaceVariant)
    val curveLabelStyle = TextStyle(fontSize = 10.sp, color = colors.primary)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(320.dp)
            .semantics { contentDescription = description },
    ) {
        val left = 36.dp.toPx()
        val right = size.width - 24.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 36.dp.toPx()

        fun px(x: Double) = (left + (x - model.xMin) / (model.xMax - model.xMin) * (right - left)).toFloat()
        fun py(y: Double) = (bottom - (y - model.yMin) / (model.yMax - model.yMin) * (bottom - top)).toFloat()
        fun yClamped(y: Double) = py(y.coerceIn(model.yMin, model.yMax))

        // Shading beyond ±2 SD.
        val shade = colors.error.copy(alpha = 0.08f)
        if (model.plus2.isNotEmpty()) {
            val above = Path().apply {
                moveTo(px(model.plus2.first().first), top)
                model.plus2.forEach { (x, y) -> lineTo(px(x), yClamped(y)) }
                lineTo(px(model.plus2.last().first), top)
                close()
            }
            drawPath(above, shade)
            val below = Path().apply {
                moveTo(px(model.minus2.first().first), bottom)
                model.minus2.forEach { (x, y) -> lineTo(px(x), yClamped(y)) }
                lineTo(px(model.minus2.last().first), bottom)
                close()
            }
            drawPath(below, shade)
        }

        // Grid and axis labels.
        val grid = colors.outlineVariant.copy(alpha = 0.6f)
        model.yTicks.forEach { y ->
            val yy = py(y)
            drawLine(grid, Offset(left, yy), Offset(right, yy), strokeWidth = 1f)
            val t = measurer.measure(Fmt.number(y, 1), labelStyle)
            drawText(t, topLeft = Offset(left - t.size.width - 4.dp.toPx(), yy - t.size.height / 2))
        }
        model.xTicks.forEach { x ->
            val xx = px(x)
            drawLine(grid, Offset(xx, top), Offset(xx, bottom), strokeWidth = 1f)
            val label = if (model.indicator.byLength) x.roundToInt().toString()
            else GrowthChartModel.daysToMonths(x).roundToInt().toString()
            val t = measurer.measure(label, labelStyle)
            drawText(t, topLeft = Offset(xx - t.size.width / 2, bottom + 2.dp.toPx()))
        }
        val title = measurer.measure(xAxisTitle, labelStyle)
        drawText(title, topLeft = Offset((left + right) / 2 - title.size.width / 2, size.height - title.size.height))

        // Percentile lines, clipped to the plot area.
        model.curves.forEach { (line, pts) ->
            if (pts.isEmpty()) return@forEach
            val path = Path()
            pts.forEachIndexed { i, (x, y) ->
                if (i == 0) path.moveTo(px(x), yClamped(y)) else path.lineTo(px(x), yClamped(y))
            }
            val median = line == PercentileLine.P50
            val outer = line == PercentileLine.P3 || line == PercentileLine.P97
            drawPath(
                path,
                color = if (median) colors.primary else colors.primary.copy(alpha = 0.55f),
                style = Stroke(
                    width = (if (median) 2.5f else 1.5f).dp.toPx(),
                    pathEffect = if (outer) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
                ),
            )
            val (lx, ly) = pts.last()
            if (ly in model.yMin..model.yMax) {
                val t = measurer.measure(line.percentile.toString(), curveLabelStyle)
                drawText(t, topLeft = Offset(px(lx) + 3.dp.toPx(), py(ly) - t.size.height / 2))
            }
        }

        // The baby's measurements.
        val pointColor = colors.tertiary
        if (model.points.size > 1) {
            val path = Path()
            model.points.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y))
            }
            drawPath(path, pointColor, style = Stroke(width = 2.dp.toPx()))
        }
        model.points.forEach { p ->
            val c = Offset(px(p.x), py(p.y))
            drawCircle(colors.surface, radius = 6.dp.toPx(), center = c)
            drawCircle(if (p.assessment.extreme) colors.error else pointColor, radius = 4.5.dp.toPx(), center = c)
        }

        // Frame.
        drawLine(colors.outline, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())
        drawLine(colors.outline, Offset(left, top), Offset(left, bottom), strokeWidth = 1.dp.toPx())
    }
}

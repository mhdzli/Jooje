package io.github.mhdzli.jooje.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mhdzli.jooje.R
import io.github.mhdzli.jooje.domain.growth.ChartViewport
import io.github.mhdzli.jooje.domain.growth.GrowthChartModel
import io.github.mhdzli.jooje.domain.growth.LmsTable
import io.github.mhdzli.jooje.domain.growth.PercentileLine
import io.github.mhdzli.jooje.ui.format.Fmt
import kotlin.math.abs
import kotlin.math.roundToInt

/** Margins around the plot area, shared by the drawing and the gesture code. */
private val PLOT_LEFT = 36.dp
private val PLOT_RIGHT = 24.dp
private val PLOT_TOP = 8.dp
private val PLOT_BOTTOM = 36.dp

/** A touch position as fractions of the plot area: x from the left, y from the bottom. */
private fun PointerInputScope.plotFraction(p: Offset): Pair<Double, Double> {
    val w = size.width - PLOT_LEFT.toPx() - PLOT_RIGHT.toPx()
    val h = size.height - PLOT_TOP.toPx() - PLOT_BOTTOM.toPx()
    val fx = ((p.x - PLOT_LEFT.toPx()) / w).toDouble().coerceIn(0.0, 1.0)
    val fy = ((size.height - PLOT_BOTTOM.toPx() - p.y) / h).toDouble().coerceIn(0.0, 1.0)
    return fx to fy
}

/**
 * WHO percentile chart: shaded areas beyond ±2 SD, the 3rd–97th percentile
 * lines and the baby's measurements on top.
 *
 * Zoom: pinch with two fingers, double-tap, or the buttons below the chart. When
 * zoomed in, one finger moves the view; when not, a one-finger drag is left to the
 * screen, so the page still scrolls over the chart.
 */
@Composable
fun GrowthChart(
    model: GrowthChartModel,
    table: LmsTable,
    view: ChartViewport,
    onViewChange: (ChartViewport) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val labelStyle = TextStyle(fontSize = 10.sp, color = colors.onSurfaceVariant)
    val curveLabelStyle = TextStyle(fontSize = 10.sp, color = colors.primary)
    val shown = remember(model, table, view) { model.zoomed(table, view) }
    val xAxisTitle = stringResource(
        when {
            model.indicator.byLength -> R.string.length_axis
            shown.ageInYears -> R.string.age_axis_years
            else -> R.string.age_axis_months
        },
    )
    // The gesture handlers live as long as the chart; they read the latest values through these.
    val currentView by rememberUpdatedState(view)
    val setView by rememberUpdatedState(onViewChange)

    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(320.dp)
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { p ->
                        val v = currentView
                        val (fx, fy) = plotFraction(p)
                        setView(if (v.zoom >= ChartViewport.MAX_ZOOM - 1e-6) ChartViewport.FULL else v.zoomBy(2.0, fx, fy))
                    })
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val fingers = event.changes.count { it.pressed }
                            if (fingers >= 2 || currentView.isZoomed) {
                                val w = size.width - PLOT_LEFT.toPx() - PLOT_RIGHT.toPx()
                                val h = size.height - PLOT_TOP.toPx() - PLOT_BOTTOM.toPx()
                                var v = currentView
                                val zoom = event.calculateZoom()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (abs(zoom - 1f) > 1e-4f && centroid.isSpecified) {
                                    val (fx, fy) = plotFraction(centroid)
                                    v = v.zoomBy(zoom.toDouble(), fx, fy)
                                }
                                val pan = event.calculatePan()
                                if (v.isZoomed) v = v.panBy(-pan.x / w.toDouble(), pan.y / h.toDouble())
                                if (v != currentView) setView(v)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val left = PLOT_LEFT.toPx()
            val right = size.width - PLOT_RIGHT.toPx()
            val top = PLOT_TOP.toPx()
            val bottom = size.height - PLOT_BOTTOM.toPx()
            val m = shown

            fun px(x: Double) = (left + (x - m.xMin) / (m.xMax - m.xMin) * (right - left)).toFloat()
            fun py(y: Double) = (bottom - (y - m.yMin) / (m.yMax - m.yMin) * (bottom - top)).toFloat()

            // Grid and axis labels.
            val grid = colors.outlineVariant.copy(alpha = 0.6f)
            m.yTicks.forEach { tick ->
                val y = if (abs(tick) < 1e-9) 0.0 else tick // no "-0" from rounding
                val yy = py(y)
                drawLine(grid, Offset(left, yy), Offset(right, yy), strokeWidth = 1f)
                val t = measurer.measure(Fmt.number(y, 2), labelStyle)
                drawText(t, topLeft = Offset(left - t.size.width - 4.dp.toPx(), yy - t.size.height / 2))
            }
            m.xTicks.forEach { tick ->
                val x = if (abs(tick) < 1e-9) 0.0 else tick
                val xx = px(x)
                drawLine(grid, Offset(xx, top), Offset(xx, bottom), strokeWidth = 1f)
                val label = when {
                    m.indicator.byLength -> Fmt.number(x, 1)
                    m.ageInYears -> Fmt.number(GrowthChartModel.daysToMonths(x) / 12, 1)
                    else -> Fmt.number(GrowthChartModel.daysToMonths(x), 1)
                }
                val t = measurer.measure(label, labelStyle)
                drawText(t, topLeft = Offset(xx - t.size.width / 2, bottom + 2.dp.toPx()))
            }
            val title = measurer.measure(xAxisTitle, labelStyle)
            drawText(title, topLeft = Offset((left + right) / 2 - title.size.width / 2, size.height - title.size.height))

            clipRect(left, top, right, bottom) {
                // Shading beyond ±2 SD.
                val shade = colors.error.copy(alpha = 0.08f)
                if (m.plus2.isNotEmpty()) {
                    val above = Path().apply {
                        moveTo(px(m.plus2.first().first), top)
                        m.plus2.forEach { (x, y) -> lineTo(px(x), py(y)) }
                        lineTo(px(m.plus2.last().first), top)
                        close()
                    }
                    drawPath(above, shade)
                    val below = Path().apply {
                        moveTo(px(m.minus2.first().first), bottom)
                        m.minus2.forEach { (x, y) -> lineTo(px(x), py(y)) }
                        lineTo(px(m.minus2.last().first), bottom)
                        close()
                    }
                    drawPath(below, shade)
                }

                // Where one reference table hands over to the next (e.g. WHO at 5 years).
                m.junctions.forEach { x ->
                    drawLine(
                        colors.outline,
                        Offset(px(x), top),
                        Offset(px(x), bottom),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                    )
                }

                // Percentile lines.
                m.curves.forEach { (line, pts) ->
                    if (pts.isEmpty()) return@forEach
                    val path = Path()
                    pts.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(px(x), py(y)) else path.lineTo(px(x), py(y)) }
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
                }

                // The baby's measurements.
                val pointColor = colors.tertiary
                if (m.points.size > 1) {
                    val path = Path()
                    m.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y)) }
                    drawPath(path, pointColor, style = Stroke(width = 2.dp.toPx()))
                }
                m.points.forEach { p ->
                    val c = Offset(px(p.x), py(p.y))
                    drawCircle(colors.surface, radius = 6.dp.toPx(), center = c)
                    drawCircle(if (p.assessment.extreme) colors.error else pointColor, radius = 4.5.dp.toPx(), center = c)
                }
            }

            // Percentile numbers at the right end of each line, just outside the plot area.
            m.curves.forEach { (line, pts) ->
                val (lx, ly) = pts.lastOrNull() ?: return@forEach
                if (ly in m.yMin..m.yMax) {
                    val t = measurer.measure(Fmt.integer(line.percentile), curveLabelStyle)
                    drawText(t, topLeft = Offset(px(lx) + 3.dp.toPx(), py(ly) - t.size.height / 2))
                }
            }

            // Frame.
            drawLine(colors.outline, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())
            drawLine(colors.outline, Offset(left, top), Offset(left, bottom), strokeWidth = 1.dp.toPx())
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.zoom_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (view.isZoomed) {
                TextButton(onClick = { onViewChange(ChartViewport.FULL) }) { Text(stringResource(R.string.zoom_reset)) }
            }
            IconButton(onClick = { onViewChange(view.zoomBy(0.5)) }, enabled = view.isZoomed) {
                Icon(painterResource(R.drawable.ic_zoom_out), contentDescription = stringResource(R.string.zoom_out))
            }
            IconButton(onClick = { onViewChange(view.zoomBy(2.0)) }, enabled = view.zoom < ChartViewport.MAX_ZOOM - 1e-6) {
                Icon(painterResource(R.drawable.ic_zoom_in), contentDescription = stringResource(R.string.zoom_in))
            }
        }
    }
}

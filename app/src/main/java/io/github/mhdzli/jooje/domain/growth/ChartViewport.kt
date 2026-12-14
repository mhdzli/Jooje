package io.github.mhdzli.jooje.domain.growth

/**
 * The visible part of a chart, as fractions of the full range on each axis:
 * (0, 1, 0, 1) shows everything. Both axes zoom together.
 */
data class ChartViewport(val x0: Double = 0.0, val x1: Double = 1.0, val y0: Double = 0.0, val y1: Double = 1.0) {
    val zoom: Double get() = 1.0 / (x1 - x0)
    val isZoomed: Boolean get() = zoom > 1.0001

    /**
     * Zooms by [factor] (> 1 zooms in) keeping the point at [fx], [fy] where it is.
     * [fx] and [fy] are 0..1 across the visible area, with [fy] = 0 at the bottom.
     */
    fun zoomBy(factor: Double, fx: Double = 0.5, fy: Double = 0.5): ChartViewport {
        val newZoom = (zoom * factor).coerceIn(1.0, MAX_ZOOM)
        val w = 1.0 / newZoom
        val ax = x0 + fx * (x1 - x0)
        val ay = y0 + fy * (y1 - y0)
        return ChartViewport(ax - fx * w, ax - fx * w + w, ay - fy * w, ay - fy * w + w).clamped()
    }

    /** Moves the view by [dx], [dy] in fractions of the visible width and height. */
    fun panBy(dx: Double, dy: Double): ChartViewport {
        val w = x1 - x0
        val h = y1 - y0
        return copy(x0 = x0 + dx * w, x1 = x1 + dx * w, y0 = y0 + dy * h, y1 = y1 + dy * h).clamped()
    }

    /** Keeps the view inside the full chart. */
    private fun clamped(): ChartViewport {
        fun fit(a: Double, b: Double): Pair<Double, Double> {
            val w = (b - a).coerceAtMost(1.0)
            val start = a.coerceIn(0.0, 1.0 - w)
            return start to start + w
        }
        val (nx0, nx1) = fit(x0, x1)
        val (ny0, ny1) = fit(y0, y1)
        return ChartViewport(nx0, nx1, ny0, ny1)
    }

    companion object {
        const val MAX_ZOOM = 8.0
        val FULL = ChartViewport()
    }
}

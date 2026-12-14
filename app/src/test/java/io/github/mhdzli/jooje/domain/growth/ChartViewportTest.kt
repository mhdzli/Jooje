package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Baby
import io.github.mhdzli.jooje.data.Growth
import io.github.mhdzli.jooje.data.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartViewportTest {
    private val eps = 1e-12

    @Test
    fun zoomKeepsTheFocusPointInPlace() {
        val v = ChartViewport.FULL.zoomBy(2.0, fx = 0.25, fy = 0.75)
        assertEquals(2.0, v.zoom, eps)
        // The point at 25 % / 75 % of the old view is still at 25 % / 75 % of the new one.
        assertEquals(0.25, v.x0 + 0.25 * (v.x1 - v.x0), eps)
        assertEquals(0.75, v.y0 + 0.75 * (v.y1 - v.y0), eps)
    }

    @Test
    fun zoomIsLimitedAndStaysInsideTheChart() {
        var v = ChartViewport.FULL
        repeat(10) { v = v.zoomBy(2.0, 1.0, 0.0) }
        assertEquals(ChartViewport.MAX_ZOOM, v.zoom, 1e-9)
        assertEquals(1.0, v.x1, eps)
        assertEquals(0.0, v.y0, eps)
        assertEquals(ChartViewport.FULL, v.zoomBy(0.001))
        assertFalse(ChartViewport.FULL.zoomBy(0.5).isZoomed)
    }

    @Test
    fun panStopsAtTheEdges() {
        val v = ChartViewport.FULL.zoomBy(4.0) // 0.375..0.625
        assertEquals(0.5, v.panBy(0.5, 0.0).x0, eps)
        val far = v.panBy(100.0, -100.0)
        assertEquals(1.0, far.x1, eps)
        assertEquals(0.0, far.y0, eps)
        assertEquals(0.25, far.x1 - far.x0, eps)
        assertEquals(ChartViewport.FULL, ChartViewport.FULL.panBy(0.3, 0.3))
    }

    @Test
    fun zoomedModelResamplesCurvesInsideTheWindow() {
        val table = whoTables.table(GrowthIndicator.WEIGHT_FOR_AGE, Sex.FEMALE)
        val baby = Baby(id = 1, name = "B", birthDate = 20_000, sex = Sex.FEMALE)
        val full = GrowthChartModel.build(
            GrowthReference.WHO,
            GrowthIndicator.WEIGHT_FOR_AGE, table, baby, listOf(Growth(babyId = 1, date = 20_100, weightKg = 5.5)), false, 20_300,
        )
        assertSame(full, full.zoomed(table, ChartViewport.FULL))
        val z = full.zoomed(table, ChartViewport(0.5, 0.75, 0.25, 0.5))
        val w = full.xMax - full.xMin
        assertEquals(full.xMin + 0.5 * w, z.xMin, 1e-9)
        assertEquals(full.xMin + 0.75 * w, z.xMax, 1e-9)
        z.curves.values.forEach { c ->
            assertTrue(c.size > 100)
            assertTrue(c.all { it.first >= z.xMin - 1e-9 && it.first <= z.xMax + 1e-9 })
        }
        assertTrue(z.xTicks.all { it >= z.xMin - 1e-6 && it <= z.xMax + 1e-6 })
        assertTrue(z.yTicks.all { it >= z.yMin - 1e-9 && it <= z.yMax + 1e-9 })
        assertTrue(z.xTicks.size >= 2 && z.yTicks.size >= 2)
        assertEquals(full.points, z.points)
    }
}

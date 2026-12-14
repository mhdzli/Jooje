package io.github.jooje.domain.growth

import io.github.jooje.data.Sex
import java.io.InputStream

/**
 * WHO Child Growth Standards indicators bundled in assets/who/.
 *
 * @param asset file prefix in assets/who ("wfa_boys.csv", ...).
 * @param byLength the table is indexed by length in cm instead of age in days.
 * @param restricted use WHO's restricted z-score beyond ±3 SD (weight-based indicators).
 */
enum class GrowthIndicator(val asset: String, val byLength: Boolean, val restricted: Boolean) {
    WEIGHT_FOR_AGE("wfa", byLength = false, restricted = true),
    LENGTH_FOR_AGE("lhfa", byLength = false, restricted = false),
    HEAD_FOR_AGE("hcfa", byLength = false, restricted = false),
    WEIGHT_FOR_LENGTH("wfl", byLength = true, restricted = true),
}

/** A table of LMS values ordered by x (age in days, or length in cm). */
class LmsTable(
    private val x: DoubleArray,
    private val l: DoubleArray,
    private val m: DoubleArray,
    private val s: DoubleArray,
) {
    init {
        require(x.isNotEmpty() && x.size == l.size && x.size == m.size && x.size == s.size)
        require((1 until x.size).all { x[it] > x[it - 1] }) { "x must increase" }
    }

    val minX: Double get() = x.first()
    val maxX: Double get() = x.last()

    /**
     * LMS at [at], linearly interpolated between rows. Returns null outside the
     * table: the standards are never extrapolated (e.g. past 5 years).
     */
    fun at(at: Double): Lms? {
        if (at < minX - EPS || at > maxX + EPS) return null
        var lo = 0
        var hi = x.size - 1
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (x[mid] <= at) lo = mid else hi = mid
        }
        if (at <= x[lo] + EPS) return Lms(l[lo], m[lo], s[lo])
        if (at >= x[hi] - EPS) return Lms(l[hi], m[hi], s[hi])
        val f = (at - x[lo]) / (x[hi] - x[lo])
        fun lerp(a: DoubleArray) = a[lo] + (a[hi] - a[lo]) * f
        return Lms(lerp(l), lerp(m), lerp(s))
    }

    companion object {
        private const val EPS = 1e-9

        /** Parses the "x,L,M,S" CSV produced by tools/anthro_to_csv.py. */
        fun parseCsv(text: String): LmsTable {
            val rows = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.drop(1)
                .map { line -> line.split(',').map { it.toDouble() } }.toList()
            return LmsTable(
                DoubleArray(rows.size) { rows[it][0] },
                DoubleArray(rows.size) { rows[it][1] },
                DoubleArray(rows.size) { rows[it][2] },
                DoubleArray(rows.size) { rows[it][3] },
            )
        }
    }
}

/** Loads (once) and caches the WHO tables. [open] opens a file under assets/who/. */
class WhoReference(private val open: (String) -> InputStream) {
    private val cache = HashMap<Pair<GrowthIndicator, Sex>, LmsTable>()

    @Synchronized
    fun table(indicator: GrowthIndicator, sex: Sex): LmsTable = cache.getOrPut(indicator to sex) {
        val name = "${indicator.asset}_${if (sex == Sex.MALE) "boys" else "girls"}.csv"
        LmsTable.parseCsv(open(name).bufferedReader().use { it.readText() })
    }
}

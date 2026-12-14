package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Sex
import java.io.InputStream

/**
 * The charts. Ages are in days and lengths in cm in every table.
 *
 * @param byLength the table is indexed by length in cm instead of age in days.
 * @param restricted WHO uses its restricted z-score beyond ±3 SD for weight-based
 *   indicators; applied only with references whose [GrowthReference.whoMethod] is set.
 */
enum class GrowthIndicator(val byLength: Boolean, val restricted: Boolean) {
    WEIGHT_FOR_AGE(byLength = false, restricted = true),
    LENGTH_FOR_AGE(byLength = false, restricted = false),
    HEAD_FOR_AGE(byLength = false, restricted = false),
    WEIGHT_FOR_LENGTH(byLength = true, restricted = true),
}

/**
 * A growth reference: which tables make up each chart. A chart may join several
 * tables one after another (for example WHO's 0–5 standards and its 5–19 reference);
 * each table is used up to where the next one starts.
 *
 * @param files per indicator, the table files under assets/ without "_boys.csv" / "_girls.csv".
 * @param whoMethod use WHO's restricted z-score beyond ±3 SD for weight-based indicators.
 * @param weightForLengthMaxAgeDays weight-for-length is used for measurements up to this age.
 */
enum class GrowthReference(
    private val files: Map<GrowthIndicator, List<String>>,
    val whoMethod: Boolean,
    val weightForLengthMaxAgeDays: Long,
) {
    /** WHO Child Growth Standards (0–5 years) and WHO Reference 2007 (5–19 years). */
    WHO(
        mapOf(
            GrowthIndicator.WEIGHT_FOR_AGE to listOf("who/wfa", "who/wfa2007"),
            GrowthIndicator.LENGTH_FOR_AGE to listOf("who/lhfa", "who/lhfa2007"),
            GrowthIndicator.HEAD_FOR_AGE to listOf("who/hcfa"),
            GrowthIndicator.WEIGHT_FOR_LENGTH to listOf("who/wfl"),
        ),
        whoMethod = true,
        weightForLengthMaxAgeDays = 730, // after 2 years WHO uses weight-for-height
    ),

    /** CDC 2000 growth charts (United States): infant charts to 24 months, then 2–20 years. */
    CDC(
        mapOf(
            GrowthIndicator.WEIGHT_FOR_AGE to listOf("cdc/wfa_infant", "cdc/wfa_child"),
            GrowthIndicator.LENGTH_FOR_AGE to listOf("cdc/lhfa_infant", "cdc/lhfa_child"),
            GrowthIndicator.HEAD_FOR_AGE to listOf("cdc/hcfa_infant"),
            GrowthIndicator.WEIGHT_FOR_LENGTH to listOf("cdc/wfl_infant"),
        ),
        whoMethod = false,
        weightForLengthMaxAgeDays = 1095, // CDC's infant weight-for-length chart: birth to 36 months
    ),
    ;

    fun files(indicator: GrowthIndicator): List<String> = files.getValue(indicator)

    fun restricted(indicator: GrowthIndicator): Boolean = whoMethod && indicator.restricted
}

/**
 * A table of LMS values ordered by x (age in days, or length in cm).
 * [junctions] are the x values where one source table hands over to the next.
 */
class LmsTable(
    private val x: DoubleArray,
    private val l: DoubleArray,
    private val m: DoubleArray,
    private val s: DoubleArray,
    val junctions: List<Double> = emptyList(),
) {
    init {
        require(x.isNotEmpty() && x.size == l.size && x.size == m.size && x.size == s.size)
        require((1 until x.size).all { x[it] > x[it - 1] }) { "x must increase" }
    }

    val minX: Double get() = x.first()
    val maxX: Double get() = x.last()

    /**
     * LMS at [at], linearly interpolated between rows. Returns null outside the
     * table: references are never extrapolated (e.g. WHO weight-for-age past 10 years).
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

        /**
         * Joins [tables] in order: each is used below the start of the next one, so
         * where two overlap (CDC's infant and 2–20 year charts) the later one wins.
         */
        fun join(tables: List<LmsTable>): LmsTable {
            if (tables.size == 1) return tables[0]
            val xs = ArrayList<Double>(); val ls = ArrayList<Double>(); val ms = ArrayList<Double>(); val ss = ArrayList<Double>()
            tables.forEachIndexed { t, table ->
                val end = tables.getOrNull(t + 1)?.minX ?: Double.POSITIVE_INFINITY
                for (i in table.x.indices) {
                    if (table.x[i] >= end - EPS) break
                    xs += table.x[i]; ls += table.l[i]; ms += table.m[i]; ss += table.s[i]
                }
            }
            return LmsTable(
                xs.toDoubleArray(), ls.toDoubleArray(), ms.toDoubleArray(), ss.toDoubleArray(),
                junctions = tables.drop(1).map { it.minX },
            )
        }

        /** Parses the "x,L,M,S" CSV produced by tools/growth_tables.py. */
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

/** Loads (once) and caches the reference tables. [open] opens a file under assets/, e.g. "who/wfa_boys.csv". */
class GrowthTables(private val open: (String) -> InputStream) {
    private val cache = HashMap<Triple<GrowthReference, GrowthIndicator, Sex>, LmsTable>()

    @Synchronized
    fun table(reference: GrowthReference, indicator: GrowthIndicator, sex: Sex): LmsTable =
        cache.getOrPut(Triple(reference, indicator, sex)) {
            val suffix = if (sex == Sex.MALE) "boys" else "girls"
            LmsTable.join(
                reference.files(indicator).map { name ->
                    LmsTable.parseCsv(open("${name}_$suffix.csv").bufferedReader().use { it.readText() })
                },
            )
        }
}

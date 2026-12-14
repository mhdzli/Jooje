package io.github.mhdzli.jooje.domain.growth

import io.github.mhdzli.jooje.data.Sex
import java.io.File

/** The bundled tables, read straight from the source tree. */
val testTables = GrowthTables { File("src/main/assets/$it").inputStream() }

/** One reference's tables, with the same call shape for every test. */
class ReferenceTables(private val reference: GrowthReference) {
    fun table(indicator: GrowthIndicator, sex: Sex): LmsTable = testTables.table(reference, indicator, sex)
}

val whoTables = ReferenceTables(GrowthReference.WHO)
val cdcTables = ReferenceTables(GrowthReference.CDC)

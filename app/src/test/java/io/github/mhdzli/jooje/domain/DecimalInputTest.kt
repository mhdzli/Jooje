package io.github.mhdzli.jooje.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DecimalInputTest {
    @Test
    fun acceptsPointAndComma() {
        assertEquals(3.5, DecimalInput.parse("3.5")!!, 0.0)
        assertEquals(3.5, DecimalInput.parse("3,5")!!, 0.0)
        assertEquals(120.0, DecimalInput.parse(" 120 ")!!, 0.0)
        assertEquals(0.25, DecimalInput.parse(",25")!!, 0.0)
        assertEquals(4.0, DecimalInput.parse("4.")!!, 0.0)
        assertEquals(-1.5, DecimalInput.parse("-1,5")!!, 0.0)
    }

    @Test
    fun rejectsInvalid() {
        for (s in listOf("", "  ", "abc", "1.2.3", "1,2,3", "1.5,2", "3 5", ".", "NaN", "Infinity", "1e5")) {
            assertNull("'$s'", DecimalInput.parse(s))
        }
    }
}

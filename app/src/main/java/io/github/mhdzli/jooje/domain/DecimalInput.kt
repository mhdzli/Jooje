package io.github.mhdzli.jooje.domain

object DecimalInput {
    /** Point, comma or the Arabic decimal separator (U+066B), used in Persian too. */
    fun isSeparator(c: Char): Boolean = c == '.' || c == ',' || c == '\u066B'

    /**
     * Parses user input such as "3.5", "3,5", "۳٫۵", " 120 " or "-0,25". Digits of any
     * script are accepted, and so is the Arabic decimal separator. Returns null
     * for blank or invalid input. Thousands separators are not accepted, because
     * "1,500" is ambiguous; nobody types baby measurements that large.
     */
    fun parse(text: String): Double? {
        val t = text.trim().map { c ->
            when {
                isSeparator(c) -> '.'
                c.isDigit() -> '0' + Character.digit(c, 10)
                else -> c
            }
        }.joinToString("")
        if (t.isEmpty() || t.count { it == '.' } > 1) return null
        if (!t.matches(Regex("""[-+]?([0-9]+\.?[0-9]*|\.[0-9]+)"""))) return null
        return t.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}

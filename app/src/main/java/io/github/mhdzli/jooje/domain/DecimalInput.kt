package io.github.mhdzli.jooje.domain

object DecimalInput {
    /**
     * Parses user input such as "3.5", "3,5", " 120 " or "-0,25". Returns null
     * for blank or invalid input. Thousands separators are not accepted, because
     * "1,500" is ambiguous; nobody types baby measurements that large.
     */
    fun parse(text: String): Double? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty() || t.count { it == '.' } > 1) return null
        if (!t.matches(Regex("""[-+]?(\d+\.?\d*|\.\d+)"""))) return null
        return t.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}

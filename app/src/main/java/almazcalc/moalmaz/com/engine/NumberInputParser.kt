package almazcalc.moalmaz.com.engine

data class ParsedDataList(
    val values: List<Double>,
    val invalidTokens: List<String>
)

object NumberInputParser {

    private val thousandsRegex = Regex("^[+-]?\\d{1,3}(,\\d{3})+(\\.\\d+)?$")
    private val mixedFractionRegex = Regex("(\\d+)\\s*([½¼¾⅓⅔])")

    private val unicodeFractionValues = mapOf(
        '½' to 0.5,
        '¼' to 0.25,
        '¾' to 0.75,
        '⅓' to (1.0 / 3.0),
        '⅔' to (2.0 / 3.0)
    )

    private val unicodeFractionExpr = mapOf(
        '½' to "0.5",
        '¼' to "0.25",
        '¾' to "0.75",
        '⅓' to "(1/3)",
        '⅔' to "(2/3)"
    )

    private fun normalizeDigitsOnly(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '−', '–', '—' -> sb.append('-')
                '٫' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Normalizes Arabic/Persian digits, minus signs, Arabic decimal mark, and Unicode fraction glyphs
     * (properly expanding mixed numbers like 2½ -> (2+0.5) and 1⅓ -> (1+(1/3)) instead of concatenating!).
     */
    fun normalizeDigits(raw: String): String {
        var s = normalizeDigitsOnly(raw)
        s = mixedFractionRegex.replace(s) { m ->
            val whole = m.groupValues[1]
            val frac = unicodeFractionExpr[m.groupValues[2][0]] ?: ""
            "($whole+$frac)"
        }
        val sb = StringBuilder(s.length)
        for (ch in s) {
            val expr = unicodeFractionExpr[ch]
            if (expr != null) {
                if (expr.startsWith("(")) sb.append(expr) else sb.append("($expr)")
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Parses a single numeric input field:
     * - Supports Arabic/Persian digits (٠–٩, ۰–۹) and Arabic decimal mark (٫)
     * - Treats English thousands grouping (e.g. 1,000 or 1,250,000.5) as thousands (1000.0)
     * - Treats single decimal comma with non-3 digits (e.g. 1,5 or 2,25) as decimal point (1.5)
     * - Supports simple fractions (1/2, -3/4) and mixed Unicode fractions (2½ -> 2.5, -1⅓ -> -1.333...)
     */
    fun parseSingle(raw: String): Double? {
        val cleaned = normalizeDigitsOnly(raw).trim().replace(" ", "")
        if (cleaned.isEmpty()) return null

        // Handle signed/unsigned mixed Unicode fractions directly (e.g. "2½", "-3¼", "1⅓")
        val mixedMatch = Regex("^([+-]?)(\\d+)([½¼¾⅓⅔])$").matchEntire(cleaned)
        if (mixedMatch != null) {
            val sign = if (mixedMatch.groupValues[1] == "-") -1.0 else 1.0
            val whole = mixedMatch.groupValues[2].toDoubleOrNull() ?: return null
            val frac = unicodeFractionValues[mixedMatch.groupValues[3][0]] ?: return null
            return sign * (whole + frac)
        }

        // Handle standalone Unicode fraction (e.g. "½", "-¼")
        val singleFracMatch = Regex("^([+-]?)([½¼¾⅓⅔])$").matchEntire(cleaned)
        if (singleFracMatch != null) {
            val sign = if (singleFracMatch.groupValues[1] == "-") -1.0 else 1.0
            val frac = unicodeFractionValues[singleFracMatch.groupValues[2][0]] ?: return null
            return sign * frac
        }

        // Distinguish thousands separator (1,000 -> 1000) from decimal comma (1,5 -> 1.5)
        val normalized = when {
            thousandsRegex.matches(cleaned) -> cleaned.replace(",", "")
            cleaned.contains(',') && !cleaned.contains('.') && cleaned.count { it == ',' } == 1 -> {
                cleaned.replace(',', '.')
            }
            else -> cleaned
        }

        val unwrapped = if (normalized.startsWith("(") && normalized.endsWith(")")) {
            normalized.substring(1, normalized.length - 1)
        } else normalized

        if (unwrapped.contains('/')) {
            val parts = unwrapped.split('/')
            if (parts.size == 2) {
                val num = parts[0].toDoubleOrNull()
                val den = parts[1].toDoubleOrNull()
                if (num != null && den != null && den != 0.0) {
                    val v = num / den
                    if (v.isFinite()) return v
                }
            }
            return null
        }

        val v = unwrapped.toDoubleOrNull() ?: return null
        return if (v.isFinite()) v else null
    }

    /**
     * Parses a list of numbers for 1-Var STAT:
     * - "1,000, 2,000, 3,000" -> [1000, 2000, 3000]
     * - "1,000 2,000 3,000"   -> [1000, 2000, 3000]
     * - "1,5 2,25 3"          -> [1.5, 2.25, 3]
     * - "10, 12, 15"          -> [10, 12, 15]
     * - "10,12,15"            -> [10, 12, 15]
     */
    fun parseStatsList(raw: String): ParsedDataList {
        val norm = normalizeDigitsOnly(raw).trim()
        if (norm.isEmpty()) return ParsedDataList(emptyList(), emptyList())

        // Split by whitespace, semicolons, Arabic comma, OR comma followed by whitespace
        val primaryTokens = norm.split(Regex(",\\s+|[\\s;،]+"))
            .map { it.trim().trimEnd(',') }
            .filter { it.isNotEmpty() }

        val values = mutableListOf<Double>()
        val invalid = mutableListOf<String>()

        for (tok in primaryTokens) {
            val direct = parseSingle(tok)
            if (direct != null) {
                values.add(direct)
            } else if (tok.contains(',')) {
                // Fallback for dense comma-separated lists without spaces (e.g. "10,12,15")
                val subTokens = tok.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                for (sub in subTokens) {
                    val parsed = parseSingle(sub)
                    if (parsed != null) values.add(parsed) else invalid.add(sub)
                }
            } else {
                invalid.add(tok)
            }
        }
        return ParsedDataList(values, invalid)
    }
}

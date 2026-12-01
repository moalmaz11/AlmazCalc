package com.moalmaz.almazcalc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*
import kotlin.random.Random

/** Number and expression formatting (display, LaTeX, DMS, fractions). Moved out of MathEngine; the public API is re-exported there. */
internal object MathFormat {
    fun toExactFraction(value: Double, maxDenom: Long = 10000L): String? {
        if (value.isNaN() || value.isInfinite()) return null
        val x = abs(value)
        val tol = 1e-11 * max(1.0, x)
        if (abs(x - round(x)) <= tol) return null
        val sign = if (value < 0) "-" else ""
        var h1 = 1L
        var h2 = 0L
        var k1 = 0L
        var k2 = 1L
        var b = x
        for (i in 0 until 30) {
            val a = floor(b).toLong()
            val h = a * h1 + h2
            val k = a * k1 + k2
            if (k > maxDenom) break
            h2 = h1
            h1 = h
            k2 = k1
            k1 = k
            if (abs(x - h1.toDouble() / k1.toDouble()) <= tol) {
                return if (k1 == 1L) null else "$sign$h1/$k1"
            }
            val frac = b - a
            if (frac < 1e-13) break
            b = 1.0 / frac
        }
        return if (k1 > 1L && abs(x - h1.toDouble() / k1.toDouble()) <= tol) {
            "$sign$h1/$k1"
        } else null
    }

    fun toEngineering(value: Double, precision: Int = MathEngine.MAX_PRECISION): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (value == 0.0) return "0"
        val sign = if (value < 0) "-" else ""
        val absVal = abs(value)
        val exp3 = (floor(log10(absVal) / 3.0) * 3.0).toInt()
        val mantissa = absVal / 10.0.pow(exp3.toDouble())
        val formattedMantissa = formatDecimal(mantissa, min(precision, 11), grouped = false)
        return if (exp3 == 0) "$sign$formattedMantissa"
        else "$sign$formattedMantissa×10${toSuperscript(exp3)}"
    }

    fun toScientific(value: Double, precision: Int = MathEngine.MAX_PRECISION): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (value == 0.0) return "0"
        val decDigits = min(precision, 11)
        val formatted = String.format(java.util.Locale.US, "%.${decDigits}E", value)
        val parts = formatted.split("E")
        val mantissa = parts[0].trimEnd('0').trimEnd('.')
        val exponent = parts[1].toInt()
        return "${mantissa}×10${toSuperscript(exponent)}"
    }

    /**
     * Formats any double cleanly for direct insertion into the 2D expression editor
     * (uses ×10^n instead of raw E or uneditable superscripts).
     */

    fun formatForInput(value: Double, precision: Int = MathEngine.MAX_PRECISION): String {
        if (value.isNaN()) return "0"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (value == 0.0) return "0"
        val absVal = abs(value)
        if (absVal >= 1e13 || absVal < 1e-8) {
            val decDigits = min(precision, 11)
            val formatted = String.format(java.util.Locale.US, "%.${decDigits}E", value)
            val parts = formatted.split("E")
            val mantissa = parts[0].trimEnd('0').trimEnd('.').replace("-", "−")
            val exponent = parts[1].toInt()
            val expStr = exponent.toString().replace("-", "−")
            return "${mantissa}×10^$expStr"
        }
        val plain = BigDecimal.valueOf(value)
            .round(MathContext(MathEngine.MAX_PRECISION, RoundingMode.HALF_UP))
            .stripTrailingZeros()
            .toPlainString()
        return plain.replace("-", "−")
    }

    fun toDms(value: Double): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (abs(value) > 1e10) return formatDecimal(value, MathEngine.MAX_PRECISION)
        val sign = if (value < 0) "-" else ""
        // Round total hundredths of a second first so 59.99999999° -> 60° 0' 0" (never 60")
        val totalHundredths = round(abs(value) * 3600.0 * 100.0).toLong()
        val deg = totalHundredths / 360_000L
        val remAfterDeg = totalHundredths % 360_000L
        val min = remAfterDeg / 6_000L
        val secHundredths = remAfterDeg % 6_000L
        val sec = secHundredths / 100.0
        val secStr = formatDecimal(sec, 2, grouped = false)
        return "$sign${deg}° ${min}' ${secStr}\""
    }

    fun formatDecimal(value: Double, precision: Int = MathEngine.MAX_PRECISION, grouped: Boolean = false): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (value == 0.0) return "0"

        val absVal = abs(value)
        if (absVal >= 1e13 || absVal < 1e-8) {
            return toScientific(value, precision)
        }

        val bd = if (precision >= 12) {
            BigDecimal.valueOf(value)
                .round(MathContext(MathEngine.MAX_PRECISION, RoundingMode.HALF_UP))
                .stripTrailingZeros()
        } else {
            BigDecimal.valueOf(value)
                .setScale(precision, RoundingMode.HALF_UP)
                .stripTrailingZeros()
        }
        val plain = bd.toPlainString()

        if (!grouped) return plain
        return addDigitGrouping(plain)
    }

    fun addDigitGrouping(plain: String): String {
        val neg = plain.startsWith("-")
        val body = if (neg) plain.substring(1) else plain
        val dotIdx = body.indexOf('.')
        val intPart = if (dotIdx >= 0) body.substring(0, dotIdx) else body
        val fracPart = if (dotIdx >= 0) body.substring(dotIdx + 1) else ""

        val groupedInt = intPart.reversed().chunked(3).joinToString(" ").reversed()
        val groupedFrac = if (fracPart.isNotEmpty()) {
            "." + fracPart.chunked(3).joinToString(" ")
        } else ""

        return (if (neg) "−" else "") + groupedInt + groupedFrac
    }

    fun prettyFormatExpression(expr: String): String {
        if (expr.isBlank()) return ""
        return convertRangeToPretty(expr, 0, expr.length)
    }

    fun toLatex(expr: String): String {
        if (expr.isBlank()) return ""
        return convertRangeToLatex(expr, 0, expr.length)
    }

    fun toSuperscript(n: Int): String {
        val map = mapOf(
            '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
            '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '-' to '⁻'
        )
        return n.toString().map { map[it] ?: it }.joinToString("")
    }

    private fun convertRangeToPretty(src: String, start: Int, end: Int): String {
        val sb = StringBuilder()
        var i = start
        while (i < end) {
            if (src.regionMatches(i, "frac(", 0, 5) && i + 5 <= end) {
                val open = i + 4
                val close = MathEngine.findClosingParen(src, open, end)
                val innerEnd = if (close != -1) close else end
                val args = MathEngine.splitTopLevelRanges(src, open + 1, innerEnd)
                val num = args.getOrNull(0)?.let { convertRangeToPretty(src, it.first, it.second) } ?: ""
                val den = args.getOrNull(1)?.let { convertRangeToPretty(src, it.first, it.second) } ?: ""
                val wrapNum = if (num.any { it in setOf('+', '−', '-', '×', '÷') }) "($num)" else num
                val wrapDen = if (den.any { it in setOf('+', '−', '-', '×', '÷') }) "($den)" else den
                sb.append(wrapNum).append('/').append(wrapDen)
                i = if (close != -1) close + 1 else end
            } else {
                sb.append(src[i])
                i++
            }
        }
        return sb.toString()
    }

    private fun convertRangeToLatex(src: String, start: Int, end: Int): String {
        val sb = StringBuilder()
        var i = start
        while (i < end) {
            when {
                src.regionMatches(i, "frac(", 0, 5) && i + 5 <= end -> {
                    val open = i + 4
                    val close = MathEngine.findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val args = MathEngine.splitTopLevelRanges(src, open + 1, innerEnd)
                    val num = args.getOrNull(0)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    val den = args.getOrNull(1)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    sb.append("\\frac{").append(num).append("}{").append(den).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "√(", 0, 2) && i + 2 <= end -> {
                    val open = i + 1
                    val close = MathEngine.findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val body = convertRangeToLatex(src, open + 1, innerEnd)
                    sb.append("\\sqrt{").append(body).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "∛(", 0, 2) && i + 2 <= end -> {
                    val open = i + 1
                    val close = MathEngine.findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val body = convertRangeToLatex(src, open + 1, innerEnd)
                    sb.append("\\sqrt[3]{").append(body).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "nthroot(", 0, 8) && i + 8 <= end -> {
                    val open = i + 7
                    val close = MathEngine.findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val args = MathEngine.splitTopLevelRanges(src, open + 1, innerEnd)
                    val idx = args.getOrNull(0)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    val body = args.getOrNull(1)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    sb.append("\\sqrt[").append(idx).append("]{").append(body).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "logb(", 0, 5) && i + 5 <= end -> {
                    val open = i + 4
                    val close = MathEngine.findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val args = MathEngine.splitTopLevelRanges(src, open + 1, innerEnd)
                    val base = args.getOrNull(0)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    val arg = args.getOrNull(1)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    sb.append("\\log_{").append(base).append("}(").append(arg).append(")")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "^(", 0, 2) && i + 2 <= end -> {
                    val open = i + 1
                    val close = MathEngine.findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val exp = convertRangeToLatex(src, open + 1, innerEnd)
                    sb.append("^{").append(exp).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "⁻¹", 0, 2) && i + 2 <= end -> {
                    sb.append("^{-1}")
                    i += 2
                }
                src[i] == '²' -> { sb.append("^{2}"); i++ }
                src[i] == '³' -> { sb.append("^{3}"); i++ }
                src[i] == '×' -> { sb.append(" \\times "); i++ }
                src[i] == '÷' -> { sb.append(" \\div "); i++ }
                src[i] == '−' -> { sb.append(" - "); i++ }
                src[i] == 'π' -> { sb.append("\\pi"); i++ }
                src[i] == '∞' -> { sb.append("\\infty"); i++ }
                else -> { sb.append(src[i]); i++ }
            }
        }
        return sb.toString()
    }
}

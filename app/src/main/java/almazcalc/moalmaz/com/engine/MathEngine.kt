package almazcalc.moalmaz.com.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*
import kotlin.random.Random

enum class AngleUnit(val label: String, val symbol: String) {
    DEG("DEG", "°"),
    RAD("RAD", " rad"),
    GRAD("GRAD", " grad");

    fun next(): AngleUnit = when (this) {
        DEG -> RAD
        RAD -> GRAD
        GRAD -> DEG
    }
}

sealed class EvalResult {
    data class Success(val value: Double) : EvalResult()
    data class Error(val message: String) : EvalResult()
}

private class EvalCancelledException : RuntimeException()

private class EvalBudget(
    private val maxSteps: Int = 1_500_000,
    private val isCancelled: () -> Boolean = { false }
) {
    private var steps = 0
    fun tick(cost: Int = 1) {
        steps += cost
        if ((steps and 255) == 0 && isCancelled()) throw EvalCancelledException()
        if (steps > maxSteps) throw IllegalArgumentException("Computation Too Large")
    }
}

object MathEngine {

    const val MAX_PRECISION = 14
    private val superscriptRunRegex = Regex("[⁰¹²³⁴⁵⁶⁷⁸⁹⁻]+")

    private val superToAscii = mapOf(
        '⁰' to '0', '¹' to '1', '²' to '2', '³' to '3', '⁴' to '4',
        '⁵' to '5', '⁶' to '6', '⁷' to '7', '⁸' to '8', '⁹' to '9', '⁻' to '-'
    )

    fun toRadians(x: Double, unit: AngleUnit): Double = when (unit) {
        AngleUnit.DEG -> Math.toRadians(x)
        AngleUnit.RAD -> x
        AngleUnit.GRAD -> x * PI / 200.0
    }

    fun fromRadians(rad: Double, unit: AngleUnit): Double = when (unit) {
        AngleUnit.DEG -> Math.toDegrees(rad)
        AngleUnit.RAD -> rad
        AngleUnit.GRAD -> rad * 200.0 / PI
    }

    fun evaluate(
        rawExpression: String,
        angleUnit: AngleUnit = AngleUnit.DEG,
        variables: Map<String, Double> = emptyMap(),
        isCancelled: () -> Boolean = { false }
    ): EvalResult {
        if (isCancelled()) return EvalResult.Error("Cancelled")
        return try {
            evaluateWithBudget(rawExpression, angleUnit, variables, EvalBudget(isCancelled = isCancelled))
        } catch (e: EvalCancelledException) {
            EvalResult.Error("Cancelled")
        }
    }

    private fun expressionReferencesVar(expr: String, varName: String): Boolean {
        val escaped = Regex.escape(varName)
        val pattern = if (varName.length == 1) {
            Regex("(?<![A-Za-z_])$escaped(?![A-Za-z_])")
        } else {
            Regex("(?i)(?<![A-Za-z_])$escaped(?![A-Za-z_])")
        }
        return pattern.containsMatchIn(expr)
    }

    private fun evaluateWithBudget(
        rawExpression: String,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): EvalResult {
        val cleaned = rawExpression.trim()
        if (cleaned.isEmpty()) return EvalResult.Error("Empty")

        return try {
            budget.tick()
            val normalized = preprocess(cleaned)
            val parser = Parser(normalized, angleUnit, variables, budget)
            val value = parser.parseExpression()
            parser.skipWhitespace()
            if (parser.pos < parser.input.length) {
                return EvalResult.Error("Syntax Error")
            }
            val hasExplicitInfinity = cleaned.contains("∞") ||
                Regex("(?i)\\binf\\b").containsMatchIn(cleaned) ||
                variables.any { (k, v) -> v.isInfinite() && expressionReferencesVar(cleaned, k) }
            if (value.isNaN()) {
                EvalResult.Error("Math Error")
            } else if (value.isInfinite()) {
                if (hasExplicitInfinity) EvalResult.Success(value)
                else EvalResult.Error("Overflow / ∞")
            } else {
                val cleanZero = if (value == 0.0) 0.0 else value // avoid -0.0
                EvalResult.Success(cleanZero)
            }
        } catch (e: EvalCancelledException) {
            throw e
        } catch (e: StackOverflowError) {
            EvalResult.Error("Expression Too Deep")
        } catch (e: Exception) {
            EvalResult.Error(e.message ?: "Syntax Error")
        }
    }

    /**
     * Evaluates top-level Pol(x, y) -> (r, theta) or Rec(r, theta) -> (x, y).
     * Returns null if expression is not a standalone Pol/Rec call.
     */
    fun evaluatePolarOrRect(
        rawExpression: String,
        angleUnit: AngleUnit,
        variables: Map<String, Double>
    ): Triple<Boolean, Double, Double>? {
        val trimmed = rawExpression.replace(" ", "")
        val lower = trimmed.lowercase()
        val isPol = lower.startsWith("pol(")
        val isRec = lower.startsWith("rec(")
        if (!isPol && !isRec) return null

        val openIdx = 3
        val closeIdx = findClosingParen(trimmed, openIdx, trimmed.length)
        val innerEnd = if (closeIdx == -1) trimmed.length else {
            if (closeIdx != trimmed.lastIndex) return null
            closeIdx
        }
        val argStr = trimmed.substring(openIdx + 1, innerEnd)
        val args = splitTopLevelArgs(argStr)
        if (args.size != 2 || args[0].isBlank() || args[1].isBlank()) return null

        val a = when (val r = evaluate(args[0], angleUnit, variables)) {
            is EvalResult.Success -> r.value
            is EvalResult.Error -> return null
        }
        val b = when (val r = evaluate(args[1], angleUnit, variables)) {
            is EvalResult.Success -> r.value
            is EvalResult.Error -> return null
        }

        return if (isPol) {
            val r = hypot(a, b)
            val theta = fromRadians(atan2(b, a), angleUnit)
            Triple(true, r, theta)
        } else {
            val rad = toRadians(b, angleUnit)
            val x = a * cos(rad)
            val y = a * sin(rad)
            val tol = 1e-15 * max(abs(a), 1.0)
            val cleanX = if (abs(x) < tol) 0.0 else x
            val cleanY = if (abs(y) < tol) 0.0 else y
            Triple(false, cleanX, cleanY)
        }
    }

    fun prettyFormatExpression(expr: String): String {
        if (expr.isBlank()) return ""
        return convertRangeToPretty(expr, 0, expr.length)
    }

    private fun convertRangeToPretty(src: String, start: Int, end: Int): String {
        val sb = StringBuilder()
        var i = start
        while (i < end) {
            if (src.regionMatches(i, "frac(", 0, 5) && i + 5 <= end) {
                val open = i + 4
                val close = findClosingParen(src, open, end)
                val innerEnd = if (close != -1) close else end
                val args = splitTopLevelRanges(src, open + 1, innerEnd)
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

    fun toLatex(expr: String): String {
        if (expr.isBlank()) return ""
        return convertRangeToLatex(expr, 0, expr.length)
    }

    private fun convertRangeToLatex(src: String, start: Int, end: Int): String {
        val sb = StringBuilder()
        var i = start
        while (i < end) {
            when {
                src.regionMatches(i, "frac(", 0, 5) && i + 5 <= end -> {
                    val open = i + 4
                    val close = findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val args = splitTopLevelRanges(src, open + 1, innerEnd)
                    val num = args.getOrNull(0)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    val den = args.getOrNull(1)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    sb.append("\\frac{").append(num).append("}{").append(den).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "√(", 0, 2) && i + 2 <= end -> {
                    val open = i + 1
                    val close = findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val body = convertRangeToLatex(src, open + 1, innerEnd)
                    sb.append("\\sqrt{").append(body).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "∛(", 0, 2) && i + 2 <= end -> {
                    val open = i + 1
                    val close = findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val body = convertRangeToLatex(src, open + 1, innerEnd)
                    sb.append("\\sqrt[3]{").append(body).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "nthroot(", 0, 8) && i + 8 <= end -> {
                    val open = i + 7
                    val close = findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val args = splitTopLevelRanges(src, open + 1, innerEnd)
                    val idx = args.getOrNull(0)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    val body = args.getOrNull(1)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    sb.append("\\sqrt[").append(idx).append("]{").append(body).append("}")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "logb(", 0, 5) && i + 5 <= end -> {
                    val open = i + 4
                    val close = findClosingParen(src, open, end)
                    val innerEnd = if (close != -1) close else end
                    val args = splitTopLevelRanges(src, open + 1, innerEnd)
                    val base = args.getOrNull(0)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    val arg = args.getOrNull(1)?.let { convertRangeToLatex(src, it.first, it.second) } ?: ""
                    sb.append("\\log_{").append(base).append("}(").append(arg).append(")")
                    i = if (close != -1) close + 1 else end
                }
                src.regionMatches(i, "^(", 0, 2) && i + 2 <= end -> {
                    val open = i + 1
                    val close = findClosingParen(src, open, end)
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

    private fun findClosingParen(src: String, openIdx: Int, end: Int): Int {
        var depth = 0
        for (k in openIdx until end) {
            if (src[k] == '(') depth++
            else if (src[k] == ')') {
                depth--
                if (depth == 0) return k
            }
        }
        return -1
    }

    private fun splitTopLevelRanges(src: String, start: Int, end: Int): List<Pair<Int, Int>> {
        val ranges = mutableListOf<Pair<Int, Int>>()
        var depth = 0
        var segStart = start
        for (k in start until end) {
            when (src[k]) {
                '(' -> depth++
                ')' -> depth--
                ',' -> if (depth == 0) {
                    ranges.add(segStart to k)
                    segStart = k + 1
                }
            }
        }
        ranges.add(segStart to end)
        return ranges
    }

    private fun preprocess(expr: String): String {
        var s = NumberInputParser.normalizeDigits(expr)
            .trim()
            .replace(Regex("(?<![A-Za-z_])\\s+|\\s+(?![A-Za-z_])"), "")
            .replace(Regex("\\s+"), " ")

        // 1. Replace inverse trig & hyperbolic functions BEFORE touching superscript "⁻¹"!
        s = s
            .replace("sinh⁻¹", "asinh")
            .replace("cosh⁻¹", "acosh")
            .replace("tanh⁻¹", "atanh")
            .replace("sin⁻¹", "asin")
            .replace("cos⁻¹", "acos")
            .replace("tan⁻¹", "atan")
            .replace("cot⁻¹", "acot")
            .replace("log₂", "logtwo")

        // 2. Convert any Unicode superscript runs (e.g. ⁻⁹, ², ³, ⁻¹) into ^(...) or ^digits
        s = superscriptRunRegex.replace(s) { m ->
            val ascii = m.value.map { superToAscii[it] ?: it }.joinToString("")
            if (ascii.startsWith("-")) "^($ascii)" else "^$ascii"
        }

        // 3. Handle standalone ×10^ (at start or after operator/paren/comma) -> 1×10^
        s = Regex("(^|[+\\-*/÷×(,])×10\\^").replace(s) { "${it.groupValues[1]}1×10^" }

        // 4. Group tight-binding scientific notation (e.g. 2×10^-3 -> (2*10^(-3))) ONLY when the number
        //    is NOT itself an exponent (so 2^3×10^2 = 800 and 10^2×10^3 = 100000, not 2^300!)
        s = Regex("(?<![\\d.^])(?<!\\^[+-])(\\d+(?:\\.\\d+)?)×10\\^\\(([+-]?\\d+)\\)").replace(s) {
            "(${it.groupValues[1]}*10^(${it.groupValues[2]}))"
        }
        s = Regex("(?<![\\d.^])(?<!\\^[+-])(\\d+(?:\\.\\d+)?)×10\\^([+-]?\\d+)").replace(s) {
            "(${it.groupValues[1]}*10^(${it.groupValues[2]}))"
        }

        // 5. Normalize remaining operators and function symbols
        //    Pad √, ∛, π, ∞ with spaces so forms without parens like √x, ∛x, √π, πx parse cleanly!
        s = s
            .replace("×", "*")
            .replace("÷", "/")
            .replace("π", " pi ")
            .replace("∞", " inf ")
            .replace("∛", " cbrt ")
            .replace("√", " sqrt ")
            .replace("∫", "integ")
            .replace("Σ", "sum")
            .replace("Π", "prod")
            .replace("d/dx", "deriv")

        val opens = s.count { it == '(' }
        val closes = s.count { it == ')' }
        if (opens > closes) {
            s += ")".repeat(opens - closes)
        }
        return s
    }

    private fun splitTopLevelArgs(argStr: String): List<String> {
        val result = mutableListOf<String>()
        var depth = 0
        var start = 0
        for (i in argStr.indices) {
            when (argStr[i]) {
                '(' -> depth++
                ')' -> depth--
                ',' -> if (depth == 0) {
                    result.add(argStr.substring(start, i))
                    start = i + 1
                }
            }
        }
        result.add(argStr.substring(start))
        return result
    }

    private fun evalWithX(
        exprStr: String,
        xVal: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val vars = variables.toMutableMap()
        vars["x"] = xVal
        vars["X"] = xVal
        return when (val r = evaluateWithBudget(exprStr, angleUnit, vars, budget)) {
            is EvalResult.Success -> r.value
            is EvalResult.Error -> throw IllegalArgumentException(r.message)
        }
    }

    private fun numericalDerivative(
        exprStr: String,
        x0: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        if (!x0.isFinite()) throw IllegalArgumentException("Math Error")
        val f0 = evalWithX(exprStr, x0, angleUnit, variables, budget)
        if (!f0.isFinite()) throw IllegalArgumentException("Math Error")

        val h = max(1e-5, abs(x0) * 1e-5)
        val f1 = evalWithX(exprStr, x0 - 2 * h, angleUnit, variables, budget)
        val f2 = evalWithX(exprStr, x0 - h, angleUnit, variables, budget)
        val f3 = evalWithX(exprStr, x0 + h, angleUnit, variables, budget)
        val f4 = evalWithX(exprStr, x0 + 2 * h, angleUnit, variables, budget)
        val d1 = (f1 - 8.0 * f2 + 8.0 * f3 - f4) / (12.0 * h)
        if (!d1.isFinite()) throw IllegalArgumentException("Math Error")

        val dLeft = (f0 - f2) / h
        val dRight = (f3 - f0) / h
        val gap1 = abs(dRight - dLeft)
        val scale1 = max(1.0, max(abs(d1), max(abs(dLeft), abs(dRight))))
        if (gap1 > 1e-2 * scale1 || abs(d1) > 100.0) {
            val h2 = h * 0.25
            val f2L = evalWithX(exprStr, x0 - h2, angleUnit, variables, budget)
            val f2R = evalWithX(exprStr, x0 + h2, angleUnit, variables, budget)
            val dLeft2 = (f0 - f2L) / h2
            val dRight2 = (f2R - f0) / h2
            val gap2 = abs(dRight2 - dLeft2)
            val d2 = (f2R - f2L) / (2.0 * h2)
            if (gap1 > 1e-2 * scale1 && gap2 >= 0.5 * gap1) {
                throw IllegalArgumentException("Not Differentiable")
            }
            if (abs(d1) > 100.0 && abs(d2) > 1.5 * abs(d1)) {
                throw IllegalArgumentException("Not Differentiable")
            }
        }
        return d1
    }

    /**
     * Tanh-Sinh (Double Exponential) quadrature:
     * ~15-digit accuracy on smooth functions AND naturally integrates endpoint singularities
     * such as ∫(1/√(x), 0, 1) = 2 and ∫(ln(x), 0, 1) = -1 without evaluating directly at a or b.
     */
    private data class PanelEstimate(
        val value: Double,
        val absTotal: Double,
        val errEst: Double,
        val maxAbsValue: Double
    )

    private fun isOscillatoryTail(signs: List<Int>): Boolean {
        val tail = signs.takeLast(12).filter { it != 0 }
        if (tail.size < 4) return false
        var changes = 0
        for (i in 1 until tail.size) {
            if (tail[i] != tail[i - 1]) changes++
        }
        return changes >= 2
    }

    private fun tanhSinhPanel(
        a: Double,
        b: Double,
        checkDivergence: Boolean,
        evalFn: (Double) -> Double
    ): PanelEstimate {
        val half = 0.5 * (b - a)
        val mid = 0.5 * (a + b)
        val h = 0.0625
        var totalAll = 0.0
        var totalEven = 0.0
        var absSum = 0.0
        var validNodes = 0
        var skippedWeight = 0.0
        var firstError: String? = null
        var lastPosTail = 0.0
        var lastNegTail = 0.0
        var maxAbsValue = 0.0
        val posSigns = mutableListOf<Int>()
        val negSigns = mutableListOf<Int>()

        fun sampleNode(x: Double, weight: Double, isEven: Boolean, side: Int): Double? {
            return try {
                val v = evalFn(x)
                if (v.isFinite()) {
                    val av = abs(v)
                    if (av > maxAbsValue) maxAbsValue = av
                    val term = weight * v
                    totalAll += term
                    if (isEven) totalEven += term
                    absSum += abs(term)
                    validNodes++
                    val sgn = when {
                        v > 0.0 -> 1
                        v < 0.0 -> -1
                        else -> 0
                    }
                    if (side > 0) posSigns.add(sgn) else if (side < 0) negSigns.add(sgn)
                    abs(term)
                } else {
                    skippedWeight += weight
                    if (firstError == null) firstError = "Math Error"
                    null
                }
            } catch (e: EvalCancelledException) {
                throw e
            } catch (e: IllegalArgumentException) {
                if (e.message == "Computation Too Large") throw e
                skippedWeight += weight
                if (firstError == null) firstError = e.message ?: "Domain Error"
                null
            }
        }

        sampleNode(mid, PI / 2.0, isEven = true, side = 0)

        for (k in 1..64) {
            val t = k * h
            val sinhT = sinh(t)
            val coshT = cosh(t)
            val u = (PI / 2.0) * sinhT
            if (u > 18.0) break
            val coshU = cosh(u)
            val oneMinusX = 2.0 / (exp(2.0 * u) + 1.0)
            val w = (PI / 2.0) * coshT / (coshU * coshU)
            if (w < 1e-16) break
            val isEven = (k % 2 == 0)

            val xPos = b - half * oneMinusX
            val xNeg = a + half * oneMinusX
            if (xPos < b) {
                sampleNode(xPos, w, isEven, side = 1)?.let { lastPosTail = it }
            }
            if (xNeg > a) {
                sampleNode(xNeg, w, isEven, side = -1)?.let { lastNegTail = it }
            }
            if (skippedWeight > 1e-4) {
                throw IllegalArgumentException(firstError ?: "Domain Error")
            }
        }
        if (validNodes == 0 || skippedWeight > 1e-4) {
            throw IllegalArgumentException(firstError ?: "Domain Error")
        }
        val resFine = half * h * totalAll
        val resCoarse = half * (2.0 * h) * totalEven
        val absTotal = half * h * absSum
        if (checkDivergence && (!resFine.isFinite() || (max(lastPosTail, lastNegTail) * half * h > max(1e-12, absTotal * 1e-2)))) {
            if (isOscillatoryTail(posSigns) || isOscillatoryTail(negSigns)) {
                throw IllegalArgumentException("Did Not Converge")
            }
            throw IllegalArgumentException("Divergent / ∞")
        }
        return PanelEstimate(resFine, absTotal, abs(resFine - resCoarse), maxAbsValue)
    }

    private fun tanhSinhFinite(
        a: Double,
        b: Double,
        checkDivergence: Boolean,
        depth: Int = 0,
        panelCounter: IntArray = intArrayOf(0),
        evalFn: (Double) -> Double
    ): Double {
        panelCounter[0]++
        if (panelCounter[0] > 400) {
            throw IllegalArgumentException("Did Not Converge")
        }
        val est = tanhSinhPanel(a, b, checkDivergence, evalFn)
        val tol = max(1e-9, est.absTotal * 1e-7)
        if (est.errEst <= tol || abs(b - a) < 1e-12) {
            return est.value
        }
        if (depth >= 16) {
            if (checkDivergence) {
                if (est.maxAbsValue > 1e6) throw IllegalArgumentException("Divergent / ∞")
                if (est.errEst > max(1e-6, est.absTotal * 1e-5)) {
                    throw IllegalArgumentException("Did Not Converge")
                }
            }
            return est.value
        }
        val mid = 0.5 * (a + b)
        return tanhSinhFinite(a, mid, checkDivergence, depth + 1, panelCounter, evalFn) +
            tanhSinhFinite(mid, b, checkDivergence, depth + 1, panelCounter, evalFn)
    }

    private fun numericalIntegral(
        exprStr: String,
        aIn: Double,
        bIn: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        if (aIn.isNaN() || bIn.isNaN()) throw IllegalArgumentException("Math Error")
        if (aIn == bIn) {
            if (aIn.isInfinite()) throw IllegalArgumentException("Math Error")
            return 0.0
        }
        var a = aIn
        var b = bIn
        var sign = 1.0
        if (a > b) {
            val tmp = a; a = b; b = tmp; sign = -1.0
        }

        // Improper integrals with ∞ / -∞ via smooth rational substitution
        if (a == Double.NEGATIVE_INFINITY && b == Double.POSITIVE_INFINITY) {
            return sign * infiniteRangeIntegral {
                tanhSinhFinite(-1.0, 1.0, checkDivergence = true) { u ->
                    val d = 1.0 - u * u
                    val x = u / d
                    val fx = evalWithX(exprStr, x, angleUnit, variables, budget)
                    if (fx == 0.0) 0.0 else fx * (1.0 + u * u) / (d * d)
                }
            }
        }
        if (a.isFinite() && b == Double.POSITIVE_INFINITY) {
            return sign * infiniteRangeIntegral {
                tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                    val d = 1.0 - t
                    val x = a + t / d
                    val fx = evalWithX(exprStr, x, angleUnit, variables, budget)
                    if (fx == 0.0) 0.0 else fx / (d * d)
                }
            }
        }
        if (a == Double.NEGATIVE_INFINITY && b.isFinite()) {
            return sign * infiniteRangeIntegral {
                tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                    val d = 1.0 - t
                    val x = b - t / d
                    val fx = evalWithX(exprStr, x, angleUnit, variables, budget)
                    if (fx == 0.0) 0.0 else fx / (d * d)
                }
            }
        }

        return sign * finiteEndpointIntegral(exprStr, a, b, angleUnit, variables, budget)
    }

    /**
     * Overflow or domain failures inside an improper integral mean the tail diverges.
     */
    private inline fun infiniteRangeIntegral(block: () -> Double): Double {
        val value = try {
            block()
        } catch (e: IllegalArgumentException) {
            if (e.message == "Overflow / ∞" || e.message == "Math Error") {
                throw IllegalArgumentException("Divergent / ∞")
            }
            throw e
        }
        if (!value.isFinite()) throw IllegalArgumentException("Divergent / ∞")
        return value
    }

    /**
     * Finite-interval integral. Direct tanh-sinh first; when an endpoint behaves like a steep
     * power-law singularity (local exponent alpha > 0.05), a power substitution x = a + (m-a)t^p
     * is tried and accepted only if p = 10 and p = 14 agree. Divergent endpoints (alpha >= 0.999)
     * keep the divergence diagnosis; steep endpoints that cannot be confirmed are reported honestly.
     */
    private fun finiteEndpointIntegral(
        exprStr: String,
        a: Double,
        b: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val scale = b - a
        val alphaLeft = endpointExponent(exprStr, a, +1.0, scale, angleUnit, variables, budget)
        val alphaRight = endpointExponent(exprStr, b, -1.0, scale, angleUnit, variables, budget)
        val steepest = max(
            if (alphaLeft.isNaN()) 0.0 else alphaLeft,
            if (alphaRight.isNaN()) 0.0 else alphaRight
        )

        var directValue: Double? = null
        var directError: IllegalArgumentException? = null
        try {
            directValue = tanhSinhFinite(a, b, checkDivergence = true) { x ->
                evalWithX(exprStr, x, angleUnit, variables, budget)
            }
        } catch (e: IllegalArgumentException) {
            if (e.message == "Computation Too Large") throw e
            if (e.message != "Divergent / ∞" && e.message != "Did Not Converge") throw e
            directError = e
        }
        val direct: Double? = directValue

        if (steepest <= 0.05 || steepest >= 0.999) {
            if (direct != null) return direct
            throw directError ?: IllegalArgumentException("Divergent / ∞")
        }

        val substituted: Double? = try {
            powerSubstitutedIntegral(exprStr, a, b, angleUnit, variables, budget)
        } catch (e: IllegalArgumentException) {
            if (e.message == "Computation Too Large") throw e
            null
        }
        if (substituted != null) return substituted
        // Direct value is trustworthy while the floor-limited truncation stays below ~1e-6.
        if (direct != null && steepest < 0.55) return direct
        throw IllegalArgumentException("Did Not Converge")
    }

    /**
     * Local power-law exponent alpha of the integrand at a finite endpoint (f ~ d^(-alpha)).
     * Returns NaN when the samples are unavailable or not finite.
     */
    private fun endpointExponent(
        exprStr: String,
        endpoint: Double,
        inward: Double,
        scale: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val d1 = 1e-6 * scale
        val d2 = 1e-7 * scale
        val values: DoubleArray = try {
            doubleArrayOf(
                evalWithX(exprStr, endpoint + inward * d1, angleUnit, variables, budget),
                evalWithX(exprStr, endpoint + inward * d2, angleUnit, variables, budget)
            )
        } catch (e: IllegalArgumentException) {
            if (e.message == "Computation Too Large") throw e
            return Double.NaN
        }
        val f1 = values[0]
        val f2 = values[1]
        if (!f1.isFinite() || !f2.isFinite() || f2 == 0.0) return Double.NaN
        val ratio = abs(f1) / abs(f2)
        if (!ratio.isFinite() || ratio <= 0.0) return Double.NaN
        return -log10(ratio)
    }

    /**
     * Power substitution for steep endpoint singularities: x = a + (m-a)t^p on [a, m] and
     * x = b - (b-m)t^p on [m, b]. Accepted only when two exponents (10 and 14) agree.
     */
    private fun powerSubstitutedIntegral(
        exprStr: String,
        a: Double,
        b: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val m = 0.5 * (a + b)
        fun integrateWithPower(p: Double): Double {
            val left = tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                val fx = evalWithX(exprStr, a + (m - a) * t.pow(p), angleUnit, variables, budget)
                if (fx == 0.0) 0.0 else fx * (m - a) * p * t.pow(p - 1.0)
            }
            val right = tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                val fx = evalWithX(exprStr, b - (b - m) * t.pow(p), angleUnit, variables, budget)
                if (fx == 0.0) 0.0 else fx * (b - m) * p * t.pow(p - 1.0)
            }
            return left + right
        }
        val i10 = integrateWithPower(10.0)
        val i14 = integrateWithPower(14.0)
        if (!i14.isFinite() || abs(i10 - i14) > 1e-6 * max(1.0, abs(i14))) {
            throw IllegalArgumentException("Did Not Converge")
        }
        return i14
    }

    private fun requireIntegerLong(value: Double): Long {
        if (!value.isFinite() || abs(value - round(value)) > 1e-9 || abs(value) > 9e15) {
            throw IllegalArgumentException("Integers Only")
        }
        return round(value).toLong()
    }

    private fun summation(
        exprStr: String,
        startVal: Double,
        endVal: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val start = requireIntegerLong(startVal)
        val end = requireIntegerLong(endVal)
        if (end < start) return 0.0
        val count = end - start + 1L
        if (count < 0L || count > 10_000L) throw IllegalArgumentException("Range too large")
        var total = 0.0
        var k = start
        while (k <= end) {
            total += evalWithX(exprStr, k.toDouble(), angleUnit, variables, budget)
            k++
        }
        return total
    }

    private fun product(
        exprStr: String,
        startVal: Double,
        endVal: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val start = requireIntegerLong(startVal)
        val end = requireIntegerLong(endVal)
        if (end < start) return 1.0
        val count = end - start + 1L
        if (count < 0L || count > 10_000L) throw IllegalArgumentException("Range too large")
        var total = 1.0
        var k = start
        while (k <= end) {
            total *= evalWithX(exprStr, k.toDouble(), angleUnit, variables, budget)
            k++
        }
        return total
    }

    fun solveEquation(
        rawExpr: String,
        initialGuess: Double = 1.0,
        angleUnit: AngleUnit = AngleUnit.DEG,
        variables: Map<String, Double> = emptyMap(),
        isCancelled: () -> Boolean = { false }
    ): EvalResult {
        if (isCancelled()) return EvalResult.Error("Cancelled")
        return try {
            solveEquationWithBudget(rawExpr, initialGuess, angleUnit, variables, EvalBudget(isCancelled = isCancelled))
        } catch (e: EvalCancelledException) {
            EvalResult.Error("Cancelled")
        }
    }

    private fun solveEquationWithBudget(
        rawExpr: String,
        initialGuess: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): EvalResult {
        val equationExpr = if (rawExpr.contains("=")) {
            val parts = rawExpr.split("=")
            if (parts.size != 2) return EvalResult.Error("Invalid Equation")
            "(${parts[0]})-(${parts[1]})"
        } else {
            rawExpr
        }

        val guesses = listOf(initialGuess, 0.0, 1.0, -1.0, 2.0, -2.0, 5.0, 10.0)
        for (startGuess in guesses) {
            var x = startGuess
            try {
                for (iter in 0 until 80) {
                    val fx = evalWithX(equationExpr, x, angleUnit, variables, budget)
                    if (abs(fx) < 1e-10) {
                        val snapped = if (abs(x) < 1e-11) 0.0 else x
                        return EvalResult.Success(snapped)
                    }
                    val dfx = numericalDerivative(equationExpr, x, angleUnit, variables, budget)
                    if (abs(dfx) < 1e-14 || dfx.isNaN() || dfx.isInfinite()) break
                    val nextX = x - fx / dfx
                    if (nextX.isNaN() || nextX.isInfinite()) break
                    if (abs(nextX - x) < 1e-11) {
                        val verify = evalWithX(equationExpr, nextX, angleUnit, variables, budget)
                        if (abs(verify) < 1e-6) {
                            val snapped = if (abs(nextX) < 1e-11) 0.0 else nextX
                            return EvalResult.Success(snapped)
                        }
                    }
                    x = nextX
                }
            } catch (e: EvalCancelledException) {
                throw e
            } catch (e: IllegalArgumentException) {
                if (e.message == "Computation Too Large") return EvalResult.Error("Computation Too Large")
            } catch (e: Exception) {
            }
        }
        return EvalResult.Error("No Real Root Found")
    }

    fun factorial(n: Double): Double {
        if (n < 0.0 && n == floor(n)) throw IllegalArgumentException("Math Error")
        if (n == floor(n) && n >= 0.0 && n <= 170.0) {
            var res = 1.0
            for (i in 2..n.toInt()) res *= i
            return res
        }
        return gamma(n + 1.0)
    }

    private fun gamma(zInput: Double): Double {
        val g = 7.0
        val p = doubleArrayOf(
            0.99999999999980993,
            676.5203681218851,
            -1259.1392167224028,
            771.32342877765313,
            -176.61502916214059,
            12.507343278686905,
            -0.13857109526572012,
            9.9843695780195716e-6,
            1.5056327351493116e-7
        )
        return if (zInput < 0.5) {
            PI / (sin(PI * zInput) * gamma(1.0 - zInput))
        } else {
            val z = zInput - 1.0
            var x = p[0]
            for (i in 1 until p.size) x += p[i] / (z + i)
            val t = z + g + 0.5
            sqrt(2.0 * PI) * t.pow(z + 0.5) * exp(-t) * x
        }
    }

    fun nPr(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || r > n || n != floor(n) || r != floor(r)) {
            throw IllegalArgumentException("Math Error")
        }
        var res = 1.0
        for (i in 0 until r.toInt()) res *= (n - i)
        return res
    }

    fun nCr(n: Double, r: Double): Double {
        if (n < 0 || r < 0 || r > n || n != floor(n) || r != floor(r)) {
            throw IllegalArgumentException("Math Error")
        }
        val k = min(r.toInt(), (n - r).toInt())
        var res = 1.0
        for (i in 1..k) res = res * (n - k + i) / i
        return res
    }

    fun gcd(aIn: Long, bIn: Long): Long {
        var a = abs(aIn)
        var b = abs(bIn)
        while (b != 0L) {
            val t = b
            b = a % b
            a = t
        }
        return a
    }

    fun lcm(aIn: Long, bIn: Long): Long {
        if (aIn == 0L || bIn == 0L) return 0L
        return abs(aIn / gcd(aIn, bIn) * bIn)
    }

    fun primeFactorize(value: Double): String {
        if (value != floor(value) || value < 2.0 || value > 1e12) {
            return formatDecimal(value, 10)
        }
        var n = value.toLong()
        val factors = mutableListOf<Pair<Long, Int>>()
        var d = 2L
        while (d * d <= n) {
            var count = 0
            while (n % d == 0L) {
                n /= d
                count++
            }
            if (count > 0) factors.add(d to count)
            d = if (d == 2L) 3L else d + 2L
        }
        if (n > 1L) factors.add(n to 1)
        return factors.joinToString(" × ") { (prime, exp) ->
            if (exp == 1) "$prime" else "$prime${toSuperscript(exp)}"
        }
    }

    fun toSuperscript(n: Int): String {
        val map = mapOf(
            '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
            '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '-' to '⁻'
        )
        return n.toString().map { map[it] ?: it }.joinToString("")
    }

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

    fun toEngineering(value: Double, precision: Int = MAX_PRECISION): String {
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

    fun toScientific(value: Double, precision: Int = MAX_PRECISION): String {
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
    fun formatForInput(value: Double, precision: Int = MAX_PRECISION): String {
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
            .round(MathContext(MAX_PRECISION, RoundingMode.HALF_UP))
            .stripTrailingZeros()
            .toPlainString()
        return plain.replace("-", "−")
    }

    fun toDms(value: Double): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (abs(value) > 1e10) return formatDecimal(value, MAX_PRECISION)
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

    fun formatDecimal(value: Double, precision: Int = MAX_PRECISION, grouped: Boolean = false): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "∞" else "−∞"
        if (value == 0.0) return "0"

        val absVal = abs(value)
        if (absVal >= 1e13 || absVal < 1e-8) {
            return toScientific(value, precision)
        }

        val bd = if (precision >= 12) {
            BigDecimal.valueOf(value)
                .round(MathContext(MAX_PRECISION, RoundingMode.HALF_UP))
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

    private data class TermVal(val value: Double, val isBarePercent: Boolean = false)

    private class Parser(
        val input: String,
        val angleUnit: AngleUnit,
        val variables: Map<String, Double>,
        val budget: EvalBudget
    ) {
        var pos = 0
        private var recursionDepth = 0

        private inline fun <T> withDepthGuard(block: () -> T): T {
            if (++recursionDepth > 128) throw IllegalArgumentException("Expression Too Deep")
            return try {
                block()
            } finally {
                recursionDepth--
            }
        }

        fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun match(ch: Char): Boolean {
            skipWhitespace()
            if (pos < input.length && input[pos] == ch) {
                pos++
                return true
            }
            return false
        }

        private fun snapRelativeCancellation(a: Double, b: Double, result: Double): Double {
            val scale = max(abs(a), abs(b))
            return if (scale.isFinite() && scale > 0.0 && abs(result) <= 1e-14 * scale) 0.0 else result
        }

        fun parseExpression(): Double {
            val first = parseTerm()
            var left = first.value
            var leftWasPercent = first.isBarePercent
            while (true) {
                skipWhitespace()
                when {
                    match('+') -> {
                        val right = parseTerm()
                        val next = if (right.isBarePercent && !leftWasPercent) {
                            left + left * right.value
                        } else {
                            snapRelativeCancellation(left, right.value, left + right.value)
                        }
                        left = next
                        leftWasPercent = false
                    }
                    match('-') -> {
                        val right = parseTerm()
                        val next = if (right.isBarePercent && !leftWasPercent) {
                            left - left * right.value
                        } else {
                            snapRelativeCancellation(left, right.value, left - right.value)
                        }
                        left = next
                        leftWasPercent = false
                    }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): TermVal {
            val first = parseUnary()
            var left = first.value
            var isBarePercent = first.isBarePercent
            while (true) {
                skipWhitespace()
                when {
                    match('*') -> {
                        left *= parseUnary().value
                        isBarePercent = false
                    }
                    match('/') -> {
                        val right = parseUnary().value
                        if (right == 0.0) throw IllegalArgumentException("Division by Zero")
                        left /= right
                        isBarePercent = false
                    }
                    else -> return TermVal(left, isBarePercent)
                }
            }
        }

        private fun startsImplicitFactor(): Boolean {
            val ch = peek() ?: return false
            return ch == '(' || ch.isLetter() || ch.isDigit()
        }

        // Unary binds lower than implicit multiplication & power (-2^2 = -4, 1/2π = 1/(2π), sin 2π = sin(2π))
        private fun parseUnary(): TermVal = withDepthGuard {
            skipWhitespace()
            when {
                match('+') -> parseUnary()
                match('-') -> {
                    val v = parseUnary()
                    TermVal(-v.value, v.isBarePercent)
                }
                else -> parseImplicit()
            }
        }

        // Implicit multiplication (2π, 2(3), sin(30)cos(60)) binds tighter than explicit / and *
        private fun parseImplicit(): TermVal {
            val first = parsePower()
            var left = first.value
            var isBarePercent = first.isBarePercent
            while (true) {
                skipWhitespace()
                if (startsImplicitFactor()) {
                    left *= parsePower().value
                    isBarePercent = false
                } else {
                    return TermVal(left, isBarePercent)
                }
            }
        }

        private fun parseSignedExponent(): Double = withDepthGuard {
            skipWhitespace()
            when {
                match('+') -> parseSignedExponent()
                match('-') -> -parseSignedExponent()
                else -> parsePower().value
            }
        }

        private fun parsePower(): TermVal {
            val base = parsePostfix()
            skipWhitespace()
            return if (match('^')) {
                val exp = parseSignedExponent()
                if (base.value == 0.0 && exp < 0.0) throw IllegalArgumentException("Math Error")
                TermVal(base.value.pow(exp), isBarePercent = false)
            } else {
                base
            }
        }

        private fun parsePostfix(): TermVal {
            var value = parsePrimary()
            var endedWithPercent = false
            while (true) {
                skipWhitespace()
                when {
                    match('!') -> {
                        value = factorial(value)
                        endedWithPercent = false
                    }
                    match('%') -> {
                        value /= 100.0
                        endedWithPercent = true
                    }
                    else -> return TermVal(value, endedWithPercent)
                }
            }
        }

        private fun parsePrimary(): Double = withDepthGuard {
            budget.tick()
            skipWhitespace()
            val ch = peek() ?: throw IllegalArgumentException("Syntax Error")

            if (match('(')) {
                val value = parseExpression()
                if (!match(')')) throw IllegalArgumentException("Missing ')'")
                return@withDepthGuard value
            }

            if (ch.isDigit() || ch == '.') return@withDepthGuard parseNumber()
            if (ch.isLetter()) return@withDepthGuard parseIdentifier()

            throw IllegalArgumentException("Syntax Error")
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                if (input[pos] == '.') {
                    if (hasDot) throw IllegalArgumentException("Invalid Number")
                    hasDot = true
                }
                pos++
            }

            return input.substring(start, pos).toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid Number")
        }

        private fun extractParenthesizedRaw(): String {
            if (!match('(')) throw IllegalArgumentException("Expected '('")
            val start = pos
            var depth = 1
            while (pos < input.length && depth > 0) {
                when (input[pos]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                pos++
            }
            if (depth != 0) throw IllegalArgumentException("Missing ')'")
            return input.substring(start, pos - 1)
        }

        private fun parseArgList(): List<Double> {
            val raw = extractParenthesizedRaw()
            if (raw.isEmpty()) return emptyList()
            return splitTopLevelArgs(raw).map { arg ->
                if (arg.isBlank()) throw IllegalArgumentException("Incomplete")
                when (val r = evaluateWithBudget(arg, angleUnit, variables, budget)) {
                    is EvalResult.Success -> r.value
                    is EvalResult.Error -> throw IllegalArgumentException(r.message)
                }
            }
        }

        private val allFunctionNames = setOf(
            "sin", "cos", "tan", "cot", "csc", "sec",
            "asin", "acos", "atan", "acot",
            "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
            "sqrt", "cbrt", "log", "logtwo", "ln", "abs", "ceil", "floor", "exp",
            "frac", "logb", "nthroot", "npr", "ncr", "gcd", "lcm", "mod",
            "randint", "pol", "rec", "min", "max", "rand", "ran",
            "deriv", "integ", "sum", "prod", "solve"
        )

        private fun isKnownFunctionAhead(): Boolean {
            var idx = pos
            while (idx < input.length && input[idx].isWhitespace()) idx++
            if (idx >= input.length || !input[idx].isLetter()) return false
            val s = idx
            while (idx < input.length && (input[idx].isLetter() || input[idx] == '_')) idx++
            return input.substring(s, idx).lowercase() in allFunctionNames
        }

        private fun parseUnaryFuncArg(): Double {
            skipWhitespace()
            if (match('+')) return parseUnaryFuncArg()
            if (match('-')) return -parseUnaryFuncArg()
            var left = parsePower().value
            while (true) {
                skipWhitespace()
                if (startsImplicitFactor() && !isKnownFunctionAhead()) {
                    left *= parsePower().value
                } else {
                    break
                }
            }
            return left
        }

        private fun snapTrigZero(v: Double): Double = if (abs(v) < 1e-15) 0.0 else v

        private fun parseIdentifier(): Double {
            val start = pos
            while (pos < input.length && (input[pos].isLetter() || input[pos] == '_')) pos++
            val name = input.substring(start, pos)
            val lower = name.lowercase()

            if (lower in setOf("deriv", "integ", "sum", "prod", "solve")) {
                val raw = extractParenthesizedRaw()
                val args = splitTopLevelArgs(raw)
                return when (lower) {
                    "deriv" -> {
                        if (args.size < 2) throw IllegalArgumentException("d/dx(expr, x0)")
                        numericalDerivative(args[0], evalArg(args[1]), angleUnit, variables, budget)
                    }
                    "integ" -> {
                        if (args.size < 3) throw IllegalArgumentException("∫(expr, a, b)")
                        numericalIntegral(args[0], evalArg(args[1]), evalArg(args[2]), angleUnit, variables, budget)
                    }
                    "sum" -> {
                        if (args.size < 3) throw IllegalArgumentException("Σ(expr, a, b)")
                        summation(args[0], evalArg(args[1]), evalArg(args[2]), angleUnit, variables, budget)
                    }
                    "prod" -> {
                        if (args.size < 3) throw IllegalArgumentException("Π(expr, a, b)")
                        product(args[0], evalArg(args[1]), evalArg(args[2]), angleUnit, variables, budget)
                    }
                    "solve" -> {
                        val guess = if (args.size >= 2 && args[1].isNotBlank()) evalArg(args[1]) else 1.0
                        when (val res = solveEquationWithBudget(args[0], guess, angleUnit, variables, budget)) {
                            is EvalResult.Success -> res.value
                            is EvalResult.Error -> throw IllegalArgumentException(res.message)
                        }
                    }
                    else -> throw IllegalArgumentException("Unknown function")
                }
            }

            val singleArgFunctions = setOf(
                "sin", "cos", "tan", "cot", "csc", "sec",
                "asin", "acos", "atan", "acot",
                "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
                "sqrt", "cbrt", "log", "logtwo", "ln", "abs", "ceil", "floor", "exp"
            )
            val multiArgFunctions = setOf(
                "frac", "logb", "nthroot", "npr", "ncr", "gcd", "lcm", "mod",
                "randint", "pol", "rec", "min", "max"
            )

            if (lower == "rand" || lower == "ran") {
                skipWhitespace()
                if (peek() == '(') extractParenthesizedRaw()
                return Random.nextDouble()
            }

            if (lower in multiArgFunctions) {
                val args = parseArgList()
                return when (lower) {
                    "frac" -> {
                        requireArgs(args, 2)
                        if (args[1] == 0.0) throw IllegalArgumentException("Division by Zero")
                        args[0] / args[1]
                    }
                    "logb" -> {
                        requireArgs(args, 2)
                        if (args[0] <= 0.0 || args[0] == 1.0 || args[1] <= 0.0) throw IllegalArgumentException("Domain Error")
                        ln(args[1]) / ln(args[0])
                    }
                    "nthroot" -> {
                        requireArgs(args, 2)
                        val n = args[0]; val x = args[1]
                        if (n == 0.0) throw IllegalArgumentException("Division by Zero")
                        if (x < 0 && n % 2.0 == 1.0) -abs(x).pow(1.0 / n) else x.pow(1.0 / n)
                    }
                    "npr" -> { requireArgs(args, 2); nPr(args[0], args[1]) }
                    "ncr" -> { requireArgs(args, 2); nCr(args[0], args[1]) }
                    "gcd" -> {
                        requireArgs(args, 2)
                        gcd(requireIntegerLong(args[0]), requireIntegerLong(args[1])).toDouble()
                    }
                    "lcm" -> {
                        requireArgs(args, 2)
                        lcm(requireIntegerLong(args[0]), requireIntegerLong(args[1])).toDouble()
                    }
                    "mod" -> {
                        requireArgs(args, 2)
                        if (args[1] == 0.0) throw IllegalArgumentException("Division by Zero")
                        args[0] % args[1]
                    }
                    "randint" -> {
                        requireArgs(args, 2)
                        val aInt = requireIntegerLong(args[0]).toInt()
                        val bInt = requireIntegerLong(args[1]).toInt()
                        val lo = min(aInt, bInt)
                        val hi = max(aInt, bInt)
                        Random.nextInt(lo, hi + 1).toDouble()
                    }
                    "pol" -> { requireArgs(args, 2); hypot(args[0], args[1]) }
                    "rec" -> { requireArgs(args, 2); args[0] * cos(toRadians(args[1], angleUnit)) }
                    "min" -> args.minOrNull() ?: throw IllegalArgumentException("Missing Args")
                    "max" -> args.maxOrNull() ?: throw IllegalArgumentException("Missing Args")
                    else -> throw IllegalArgumentException("Unknown Function")
                }
            }

            if (lower in singleArgFunctions) {
                skipWhitespace()
                val x = if (peek() == '(') {
                    val args = parseArgList()
                    requireArgs(args, 1)
                    args[0]
                } else {
                    // Consumes implicit factors like `sin 2π`, but stops before another function like `sin30cos60`!
                    parseUnaryFuncArg()
                }
                return when (lower) {
                    "sin" -> snapTrigZero(sin(toRadians(x, angleUnit)))
                    "cos" -> snapTrigZero(cos(toRadians(x, angleUnit)))
                    "tan" -> {
                        val rad = toRadians(x, angleUnit)
                        if (abs(cos(rad)) < 1e-15) throw IllegalArgumentException("Math Error")
                        snapTrigZero(tan(rad))
                    }
                    "cot" -> {
                        val rad = toRadians(x, angleUnit)
                        val t = tan(rad)
                        if (abs(t) < 1e-15) throw IllegalArgumentException("Math Error")
                        snapTrigZero(1.0 / t)
                    }
                    "csc" -> {
                        val s = sin(toRadians(x, angleUnit))
                        if (abs(s) < 1e-15) throw IllegalArgumentException("Math Error")
                        1.0 / s
                    }
                    "sec" -> {
                        val c = cos(toRadians(x, angleUnit))
                        if (abs(c) < 1e-15) throw IllegalArgumentException("Math Error")
                        1.0 / c
                    }
                    "asin" -> {
                        if (x < -1.0 || x > 1.0) throw IllegalArgumentException("Domain Error")
                        fromRadians(asin(x), angleUnit)
                    }
                    "acos" -> {
                        if (x < -1.0 || x > 1.0) throw IllegalArgumentException("Domain Error")
                        fromRadians(acos(x), angleUnit)
                    }
                    "atan" -> fromRadians(atan(x), angleUnit)
                    "acot" -> fromRadians(PI / 2.0 - atan(x), angleUnit)
                    "sinh" -> sinh(x)
                    "cosh" -> cosh(x)
                    "tanh" -> tanh(x)
                    "asinh" -> asinh(x)
                    "acosh" -> {
                        if (x < 1.0) throw IllegalArgumentException("Domain Error")
                        acosh(x)
                    }
                    "atanh" -> {
                        if (x <= -1.0 || x >= 1.0) throw IllegalArgumentException("Domain Error")
                        atanh(x)
                    }
                    "sqrt" -> {
                        if (x < 0.0) throw IllegalArgumentException("Domain Error")
                        sqrt(x)
                    }
                    "cbrt" -> cbrt(x)
                    "log" -> {
                        if (x <= 0.0) throw IllegalArgumentException("Domain Error")
                        log10(x)
                    }
                    "logtwo" -> {
                        if (x <= 0.0) throw IllegalArgumentException("Domain Error")
                        log2(x)
                    }
                    "ln" -> {
                        if (x <= 0.0) throw IllegalArgumentException("Domain Error")
                        ln(x)
                    }
                    "abs" -> abs(x)
                    "ceil" -> ceil(x)
                    "floor" -> floor(x)
                    "exp" -> exp(x)
                    else -> throw IllegalArgumentException("Unknown Function")
                }
            }

            // Check exact case-sensitive variable FIRST so stored variable "E" is never shadowed by Euler's constant "e"!
            variables[name]?.let { return it }

            return when {
                name == "e" -> E
                lower == "pi" -> PI
                lower == "inf" -> Double.POSITIVE_INFINITY
                lower == "ans" -> variables["Ans"] ?: 0.0
                lower == "preans" -> variables["PreAns"] ?: 0.0
                name in setOf("A", "B", "C", "D", "E", "F", "X", "Y", "M") -> 0.0
                else -> variables[name.uppercase()]
                    ?: variables[lower]
                    ?: throw IllegalArgumentException("Unknown: $name")
            }
        }

        private fun evalArg(arg: String): Double {
            if (arg.isBlank()) throw IllegalArgumentException("Incomplete")
            return when (val r = evaluateWithBudget(arg, angleUnit, variables, budget)) {
                is EvalResult.Success -> r.value
                is EvalResult.Error -> throw IllegalArgumentException(r.message)
            }
        }

        private fun requireArgs(args: List<Double>, count: Int) {
            if (args.size < count) throw IllegalArgumentException("Missing Arguments")
        }
    }
}

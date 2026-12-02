package com.moalmaz.almazcalc.engine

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

internal class EvalCancelledException : RuntimeException()

internal class EvalBudget(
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

    internal fun evaluateWithBudget(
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

    fun prettyFormatExpression(expr: String): String = MathFormat.prettyFormatExpression(expr)


    fun toLatex(expr: String): String = MathFormat.toLatex(expr)


    internal fun findClosingParen(src: String, openIdx: Int, end: Int): Int {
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

    internal fun splitTopLevelRanges(src: String, start: Int, end: Int): List<Pair<Int, Int>> {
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

    internal fun splitTopLevelArgs(argStr: String): List<String> {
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

    internal fun evalWithX(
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

    internal fun numericalDerivative(exprStr: String, x0: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.numericalDerivative(exprStr, x0, angleUnit, variables, budget)
    internal data class PanelEstimate(
        val value: Double,
        val absTotal: Double,
        val errEst: Double,
        val maxAbsValue: Double
    )




    internal fun numericalIntegral(exprStr: String, aIn: Double, bIn: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.numericalIntegral(exprStr, aIn, bIn, angleUnit, variables, budget)

    internal fun requireIntegerLong(value: Double): Long {
        if (!value.isFinite() || abs(value - round(value)) > 1e-9 || abs(value) > 9e15) {
            throw IllegalArgumentException("Integers Only")
        }
        return round(value).toLong()
    }

    internal fun summation(exprStr: String, startVal: Double, endVal: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.summation(exprStr, startVal, endVal, angleUnit, variables, budget)

    internal fun product(exprStr: String, startVal: Double, endVal: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.product(exprStr, startVal, endVal, angleUnit, variables, budget)

    fun solveEquation(rawExpr: String, initialGuess: Double = 1.0, angleUnit: AngleUnit = AngleUnit.DEG, variables: Map<String, Double> = emptyMap(), isCancelled: () -> Boolean = { false }): EvalResult = MathCalculus.solveEquation(rawExpr, initialGuess, angleUnit, variables, isCancelled)

    internal fun solveEquationWithBudget(rawExpr: String, initialGuess: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): EvalResult = MathCalculus.solveEquationWithBudget(rawExpr, initialGuess, angleUnit, variables, budget)

    fun factorial(n: Double): Double = MathNumberTheory.factorial(n)


    fun nPr(n: Double, r: Double): Double = MathNumberTheory.nPr(n, r)

    fun nCr(n: Double, r: Double): Double = MathNumberTheory.nCr(n, r)

    fun gcd(aIn: Long, bIn: Long): Long = MathNumberTheory.gcd(aIn, bIn)

    fun lcm(aIn: Long, bIn: Long): Long = MathNumberTheory.lcm(aIn, bIn)

    fun primeFactorize(value: Double): String = MathNumberTheory.primeFactorize(value)

    fun toSuperscript(n: Int): String = MathFormat.toSuperscript(n)

    fun toExactFraction(value: Double, maxDenom: Long = 10000L): String? = MathFormat.toExactFraction(value, maxDenom)

    fun toEngineering(value: Double, precision: Int = MAX_PRECISION): String = MathFormat.toEngineering(value, precision)

    fun toScientific(value: Double, precision: Int = MAX_PRECISION): String = MathFormat.toScientific(value, precision)
    fun formatForInput(value: Double, precision: Int = MAX_PRECISION): String = MathFormat.formatForInput(value, precision)

    fun toDms(value: Double): String = MathFormat.toDms(value)

    fun formatDecimal(value: Double, precision: Int = MAX_PRECISION, grouped: Boolean = false): String = MathFormat.formatDecimal(value, precision, grouped)

    fun addDigitGrouping(plain: String): String = MathFormat.addDigitGrouping(plain)

    private data class TermVal(val value: Double, val isBarePercent: Boolean = false)

}

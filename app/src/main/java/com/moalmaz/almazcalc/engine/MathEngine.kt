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

    private fun numericalDerivative(exprStr: String, x0: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.numericalDerivative(exprStr, x0, angleUnit, variables, budget)
    internal data class PanelEstimate(
        val value: Double,
        val absTotal: Double,
        val errEst: Double,
        val maxAbsValue: Double
    )




    private fun numericalIntegral(exprStr: String, aIn: Double, bIn: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.numericalIntegral(exprStr, aIn, bIn, angleUnit, variables, budget)

    internal fun requireIntegerLong(value: Double): Long {
        if (!value.isFinite() || abs(value - round(value)) > 1e-9 || abs(value) > 9e15) {
            throw IllegalArgumentException("Integers Only")
        }
        return round(value).toLong()
    }

    private fun summation(exprStr: String, startVal: Double, endVal: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.summation(exprStr, startVal, endVal, angleUnit, variables, budget)

    private fun product(exprStr: String, startVal: Double, endVal: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): Double = MathCalculus.product(exprStr, startVal, endVal, angleUnit, variables, budget)

    fun solveEquation(rawExpr: String, initialGuess: Double = 1.0, angleUnit: AngleUnit = AngleUnit.DEG, variables: Map<String, Double> = emptyMap(), isCancelled: () -> Boolean = { false }): EvalResult = MathCalculus.solveEquation(rawExpr, initialGuess, angleUnit, variables, isCancelled)

    private fun solveEquationWithBudget(rawExpr: String, initialGuess: Double, angleUnit: AngleUnit, variables: Map<String, Double>, budget: EvalBudget): EvalResult = MathCalculus.solveEquationWithBudget(rawExpr, initialGuess, angleUnit, variables, budget)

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

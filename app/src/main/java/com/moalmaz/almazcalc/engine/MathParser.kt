package com.moalmaz.almazcalc.engine

import kotlin.math.*
import kotlin.random.Random
import com.moalmaz.almazcalc.engine.MathEngine.toRadians
import com.moalmaz.almazcalc.engine.MathEngine.fromRadians
import com.moalmaz.almazcalc.engine.MathEngine.nPr
import com.moalmaz.almazcalc.engine.MathEngine.nCr
import com.moalmaz.almazcalc.engine.MathEngine.gcd
import com.moalmaz.almazcalc.engine.MathEngine.lcm
import com.moalmaz.almazcalc.engine.MathEngine.factorial
import com.moalmaz.almazcalc.engine.MathEngine.requireIntegerLong
import com.moalmaz.almazcalc.engine.MathEngine.splitTopLevelArgs
import com.moalmaz.almazcalc.engine.MathEngine.summation
import com.moalmaz.almazcalc.engine.MathEngine.product
import com.moalmaz.almazcalc.engine.MathEngine.numericalDerivative
import com.moalmaz.almazcalc.engine.MathEngine.numericalIntegral
import com.moalmaz.almazcalc.engine.MathEngine.solveEquationWithBudget
import com.moalmaz.almazcalc.engine.MathEngine.evaluateWithBudget

internal data class TermVal(val value: Double, val isBarePercent: Boolean = false)

internal class Parser(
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

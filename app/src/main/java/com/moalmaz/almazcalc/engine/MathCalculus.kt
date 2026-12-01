package com.moalmaz.almazcalc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*
import kotlin.random.Random

/** Numerical calculus and series (integrals, derivatives, sums, products, equation solver). Moved out of MathEngine. */
internal object MathCalculus {
    internal fun numericalDerivative(
        exprStr: String,
        x0: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        if (!x0.isFinite()) throw IllegalArgumentException("Math Error")
        val f0 = MathEngine.evalWithX(exprStr, x0, angleUnit, variables, budget)
        if (!f0.isFinite()) throw IllegalArgumentException("Math Error")

        val h = max(1e-5, abs(x0) * 1e-5)
        val f1 = MathEngine.evalWithX(exprStr, x0 - 2 * h, angleUnit, variables, budget)
        val f2 = MathEngine.evalWithX(exprStr, x0 - h, angleUnit, variables, budget)
        val f3 = MathEngine.evalWithX(exprStr, x0 + h, angleUnit, variables, budget)
        val f4 = MathEngine.evalWithX(exprStr, x0 + 2 * h, angleUnit, variables, budget)
        val d1 = (f1 - 8.0 * f2 + 8.0 * f3 - f4) / (12.0 * h)
        if (!d1.isFinite()) throw IllegalArgumentException("Math Error")

        val dLeft = (f0 - f2) / h
        val dRight = (f3 - f0) / h
        val gap1 = abs(dRight - dLeft)
        val scale1 = max(1.0, max(abs(d1), max(abs(dLeft), abs(dRight))))
        if (gap1 > 1e-2 * scale1 || abs(d1) > 100.0) {
            val h2 = h * 0.25
            val f2L = MathEngine.evalWithX(exprStr, x0 - h2, angleUnit, variables, budget)
            val f2R = MathEngine.evalWithX(exprStr, x0 + h2, angleUnit, variables, budget)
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

    internal fun tanhSinhPanel(
        a: Double,
        b: Double,
        checkDivergence: Boolean,
        evalFn: (Double) -> Double
    ): MathEngine.PanelEstimate {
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
        return MathEngine.PanelEstimate(resFine, absTotal, abs(resFine - resCoarse), maxAbsValue)
    }

    internal fun tanhSinhFinite(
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

    internal fun isOscillatoryTail(signs: List<Int>): Boolean {
        val tail = signs.takeLast(12).filter { it != 0 }
        if (tail.size < 4) return false
        var changes = 0
        for (i in 1 until tail.size) {
            if (tail[i] != tail[i - 1]) changes++
        }
        return changes >= 2
    }

    internal fun numericalIntegral(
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
                    val fx = MathEngine.evalWithX(exprStr, x, angleUnit, variables, budget)
                    if (fx == 0.0) 0.0 else fx * (1.0 + u * u) / (d * d)
                }
            }
        }
        if (a.isFinite() && b == Double.POSITIVE_INFINITY) {
            return sign * infiniteRangeIntegral {
                tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                    val d = 1.0 - t
                    val x = a + t / d
                    val fx = MathEngine.evalWithX(exprStr, x, angleUnit, variables, budget)
                    if (fx == 0.0) 0.0 else fx / (d * d)
                }
            }
        }
        if (a == Double.NEGATIVE_INFINITY && b.isFinite()) {
            return sign * infiniteRangeIntegral {
                tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                    val d = 1.0 - t
                    val x = b - t / d
                    val fx = MathEngine.evalWithX(exprStr, x, angleUnit, variables, budget)
                    if (fx == 0.0) 0.0 else fx / (d * d)
                }
            }
        }

        return sign * finiteEndpointIntegral(exprStr, a, b, angleUnit, variables, budget)
    }

    /**
     * Overflow or domain failures inside an improper integral mean the tail diverges.
     */

    /**
     * Overflow or domain failures inside an improper integral mean the tail diverges.
     */
    internal inline fun infiniteRangeIntegral(block: () -> Double): Double {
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

    /**
     * Finite-interval integral. Direct tanh-sinh first; when an endpoint behaves like a steep
     * power-law singularity (local exponent alpha > 0.05), a power substitution x = a + (m-a)t^p
     * is tried and accepted only if p = 10 and p = 14 agree. Divergent endpoints (alpha >= 0.999)
     * keep the divergence diagnosis; steep endpoints that cannot be confirmed are reported honestly.
     */
    internal fun finiteEndpointIntegral(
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
                MathEngine.evalWithX(exprStr, x, angleUnit, variables, budget)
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

    /**
     * Local power-law exponent alpha of the integrand at a finite endpoint (f ~ d^(-alpha)).
     * Returns NaN when the samples are unavailable or not finite.
     */
    internal fun endpointExponent(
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
                MathEngine.evalWithX(exprStr, endpoint + inward * d1, angleUnit, variables, budget),
                MathEngine.evalWithX(exprStr, endpoint + inward * d2, angleUnit, variables, budget)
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

    /**
     * Power substitution for steep endpoint singularities: x = a + (m-a)t^p on [a, m] and
     * x = b - (b-m)t^p on [m, b]. Accepted only when two exponents (10 and 14) agree.
     */
    internal fun powerSubstitutedIntegral(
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
                val fx = MathEngine.evalWithX(exprStr, a + (m - a) * t.pow(p), angleUnit, variables, budget)
                if (fx == 0.0) 0.0 else fx * (m - a) * p * t.pow(p - 1.0)
            }
            val right = tanhSinhFinite(0.0, 1.0, checkDivergence = true) { t ->
                val fx = MathEngine.evalWithX(exprStr, b - (b - m) * t.pow(p), angleUnit, variables, budget)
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

    internal fun summation(
        exprStr: String,
        startVal: Double,
        endVal: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val start = MathEngine.requireIntegerLong(startVal)
        val end = MathEngine.requireIntegerLong(endVal)
        if (end < start) return 0.0
        val count = end - start + 1L
        if (count < 0L || count > 10_000L) throw IllegalArgumentException("Range too large")
        var total = 0.0
        var k = start
        while (k <= end) {
            total += MathEngine.evalWithX(exprStr, k.toDouble(), angleUnit, variables, budget)
            k++
        }
        return total
    }

    internal fun product(
        exprStr: String,
        startVal: Double,
        endVal: Double,
        angleUnit: AngleUnit,
        variables: Map<String, Double>,
        budget: EvalBudget
    ): Double {
        val start = MathEngine.requireIntegerLong(startVal)
        val end = MathEngine.requireIntegerLong(endVal)
        if (end < start) return 1.0
        val count = end - start + 1L
        if (count < 0L || count > 10_000L) throw IllegalArgumentException("Range too large")
        var total = 1.0
        var k = start
        while (k <= end) {
            total *= MathEngine.evalWithX(exprStr, k.toDouble(), angleUnit, variables, budget)
            k++
        }
        return total
    }

    internal fun solveEquationWithBudget(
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
                    val fx = MathEngine.evalWithX(equationExpr, x, angleUnit, variables, budget)
                    if (abs(fx) < 1e-10) {
                        val snapped = if (abs(x) < 1e-11) 0.0 else x
                        return EvalResult.Success(snapped)
                    }
                    val dfx = numericalDerivative(equationExpr, x, angleUnit, variables, budget)
                    if (abs(dfx) < 1e-14 || dfx.isNaN() || dfx.isInfinite()) break
                    val nextX = x - fx / dfx
                    if (nextX.isNaN() || nextX.isInfinite()) break
                    if (abs(nextX - x) < 1e-11) {
                        val verify = MathEngine.evalWithX(equationExpr, nextX, angleUnit, variables, budget)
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

    internal fun solveEquation(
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
}

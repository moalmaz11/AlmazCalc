package almazcalc.moalmaz.com.engine

import kotlin.math.*

data class Complex(val re: Double, val im: Double = 0.0) {
    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Complex): Complex {
        val d = o.re * o.re + o.im * o.im
        if (d == 0.0) throw IllegalArgumentException("Division by Zero")
        return Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }

    fun abs(): Double = hypot(re, im)
    fun argDeg(): Double = Math.toDegrees(atan2(im, re))
    fun argRad(): Double = atan2(im, re)
    fun conj(): Complex = Complex(re, -im)
    fun pow(n: Double): Complex {
        val r = abs()
        val theta = argRad()
        val rn = r.pow(n)
        return Complex(rn * cos(n * theta), rn * sin(n * theta))
    }

    fun format(precision: Int = 6): String {
        val r = if (abs(re) < 1e-11) 0.0 else re
        val i = if (abs(im) < 1e-11) 0.0 else im
        if (i == 0.0) return MathEngine.formatDecimal(r, precision)
        val iAbs = MathEngine.formatDecimal(abs(i), precision)
        val iTerm = if (iAbs == "1") "i" else "${iAbs}i"
        if (r == 0.0) return if (i < 0) "−$iTerm" else iTerm
        val rStr = MathEngine.formatDecimal(r, precision)
        val sign = if (i < 0) " − " else " + "
        return "$rStr$sign$iTerm"
    }

    fun formatPolar(precision: Int = 4): String {
        val rStr = MathEngine.formatDecimal(abs(), precision)
        val degStr = MathEngine.formatDecimal(argDeg(), precision)
        return "$rStr ∠ ${degStr}°"
    }
}

enum class IneqOp(val symbol: String) {
    GT(">"), LT("<"), GE("≥"), LE("≤")
}

data class StatSummary(
    val count: Int,
    val sum: Double,
    val sumSq: Double,
    val mean: Double,
    val popStdDev: Double,
    val sampleStdDev: Double,
    val popVariance: Double,
    val sampleVariance: Double,
    val minVal: Double,
    val q1: Double,
    val median: Double,
    val q3: Double,
    val maxVal: Double
)

data class TableResult(
    val rows: List<Pair<Double, String>>,
    val truncated: Boolean
)

object AdvancedModesEngine {

    private fun polyTrim(p: List<Double>, tol: Double = 1e-12): List<Double> {
        var idx = 0
        while (idx < p.lastIndex && abs(p[idx]) <= tol) idx++
        return p.subList(idx, p.size)
    }

    private fun polyMonic(p: List<Double>): List<Double> {
        val t = polyTrim(p, 1e-12)
        val lead = t.firstOrNull() ?: return listOf(0.0)
        if (abs(lead) < 1e-14) return listOf(0.0)
        return t.map { it / lead }
    }

    private fun polyDeriv(p: List<Double>): List<Double> {
        val deg = p.size - 1
        if (deg <= 0) return listOf(0.0)
        return List(deg) { i -> p[i] * (deg - i) }
    }

    private fun polyDivMod(aIn: List<Double>, bIn: List<Double>): Pair<List<Double>, List<Double>> {
        val a = aIn.toMutableList()
        val b = polyTrim(bIn, 1e-12)
        val degB = b.size - 1
        if (degB <= 0) {
            val d = b.firstOrNull() ?: 1.0
            return a.map { it / d } to listOf(0.0)
        }
        val q = mutableListOf<Double>()
        while (a.size - 1 >= degB) {
            val coef = a[0] / b[0]
            q.add(coef)
            for (i in b.indices) a[i] -= coef * b[i]
            a.removeAt(0)
        }
        return (if (q.isEmpty()) listOf(0.0) else q) to (if (a.isEmpty()) listOf(0.0) else a)
    }

    private fun polyGcd(aIn: List<Double>, bIn: List<Double>): List<Double> {
        var a = polyMonic(aIn)
        var b = polyMonic(bIn)
        val scale = max(a.maxOfOrNull { abs(it) } ?: 1.0, 1.0)
        var guard = 0
        while ((b.size > 1 || abs(b[0]) > 1e-7 * scale) && guard < 12) {
            val (_, r) = polyDivMod(a, b)
            val maxR = r.maxOfOrNull { abs(it) } ?: 0.0
            if (maxR <= 1e-7 * scale) return polyMonic(b)
            a = b
            b = polyMonic(r)
            guard++
        }
        return listOf(1.0)
    }

    private fun solveSquareFreeMonic(monic: List<Double>): List<Complex> {
        val deg = monic.size - 1
        if (deg <= 0) return emptyList()
        if (deg == 1) return listOf(Complex(-monic[1] / monic[0], 0.0))
        if (deg == 2) {
            // Numerically stable Citardauq formula (prevents catastrophic cancellation!)
            val a = monic[0]; val b = monic[1]; val c = monic[2]
            val disc = b * b - 4.0 * a * c
            return if (disc >= 0.0) {
                val s = sqrt(disc)
                val q = -0.5 * (b + (if (b >= 0.0) 1.0 else -1.0) * s)
                val x1 = if (abs(a) > 1e-18) q / a else 0.0
                val x2 = if (abs(q) > 1e-18) c / q else 0.0
                listOf(Complex(x1, 0.0), Complex(x2, 0.0))
            } else {
                val s = sqrt(-disc)
                listOf(Complex(-b / (2.0 * a), s / (2.0 * a)), Complex(-b / (2.0 * a), -s / (2.0 * a)))
            }
        }

        val maxCoeff = monic.drop(1).maxOfOrNull { abs(it) } ?: 1.0
        val radius = 1.0 + maxCoeff
        val z = Array(deg) { k ->
            val angle = 2.0 * PI * k / deg + 0.37123
            Complex(radius * cos(angle), radius * sin(angle))
        }

        fun evalPoly(x: Complex): Complex {
            var acc = Complex(monic[0], 0.0)
            for (i in 1 until monic.size) acc = acc * x + Complex(monic[i], 0.0)
            return acc
        }

        for (iter in 0 until 400) {
            var maxDelta = 0.0
            for (i in 0 until deg) {
                var denom = Complex(1.0, 0.0)
                for (j in 0 until deg) if (i != j) denom *= (z[i] - z[j])
                if (denom.abs() < 1e-18) continue
                val delta = evalPoly(z[i]) / denom
                z[i] = z[i] - delta
                maxDelta = max(maxDelta, delta.abs())
            }
            if (maxDelta < 1e-13) break
        }

        return z.map { r ->
            val cleanIm = if (abs(r.im) < 1e-7) 0.0 else r.im
            val cleanRe = if (abs(r.re) < 1e-11) 0.0 else r.re
            Complex(cleanRe, cleanIm)
        }
    }

    private fun decomposeAndSolve(f: List<Double>): List<Complex> {
        val m = polyMonic(f)
        if (m.size <= 1) return emptyList()
        if (m.size <= 3) return solveSquareFreeMonic(m)
        val g = polyGcd(m, polyDeriv(m))
        if (g.size > 1 && g.size < m.size) {
            val (q, rem) = polyDivMod(m, g)
            val maxM = max(m.maxOfOrNull { abs(it) } ?: 1.0, 1.0)
            val maxRem = rem.maxOfOrNull { abs(it) } ?: 0.0
            if (maxRem <= 1e-6 * maxM) {
                return solveSquareFreeMonic(polyMonic(q)) + decomposeAndSolve(g)
            }
        }
        return solveSquareFreeMonic(m)
    }

    fun solvePolynomial(coeffs: List<Double>): List<Complex> {
        val trimmed = coeffs.dropWhile { abs(it) < 1e-14 }
        val deg = trimmed.size - 1
        if (deg <= 0) return emptyList()
        if (deg == 1) return listOf(Complex(-trimmed[1] / trimmed[0], 0.0))
        if (deg == 2) return sortRoots(solveSquareFreeMonic(trimmed))

        val lead = trimmed[0]
        var poly = trimmed.map { it / lead }
        val roots = mutableListOf<Complex>()
        while (poly.size > 1 && abs(poly.last()) < 1e-13) {
            roots.add(Complex(0.0, 0.0))
            poly = poly.dropLast(1)
        }
        if (poly.size > 1) {
            roots.addAll(decomposeAndSolve(poly))
        }
        return sortRoots(roots)
    }

    private fun sortRoots(roots: List<Complex>): List<Complex> {
        return roots.sortedWith(
            compareBy<Complex> { if (abs(it.im) < 1e-7) 0 else 1 }
                .thenBy { it.re }
                .thenByDescending { it.im }
        )
    }

    fun solveInequality(coeffs: List<Double>, op: IneqOp, precision: Int = 5): String {
        val trimmed = coeffs.dropWhile { abs(it) < 1e-14 }
        if (trimmed.isEmpty()) {
            return if (evalIneq(0.0, op)) "x ∈ ℝ (All real numbers)" else "∅ (No real solution)"
        }
        if (trimmed.size == 1) {
            return if (evalIneq(trimmed[0], op)) "x ∈ ℝ (All real numbers)" else "∅ (No real solution)"
        }

        fun evalReal(x: Double): Double {
            var acc = 0.0
            for (c in trimmed) acc = acc * x + c
            return acc
        }

        val allRoots = solvePolynomial(trimmed)
        val realRoots = allRoots
            .filter { abs(it.im) < 1e-6 }
            .map { it.re }
            .sorted()
            .fold(mutableListOf<Double>()) { acc, r ->
                if (acc.isEmpty() || abs(r - acc.last()) > 1e-5) acc.add(r)
                acc
            }

        val inclusive = (op == IneqOp.GE || op == IneqOp.LE)
        val intervals = mutableListOf<Triple<Double?, Double?, Boolean>>()
        if (realRoots.isEmpty()) {
            return if (evalIneq(evalReal(0.0), op)) "x ∈ ℝ (All real numbers)" else "∅ (No real solution)"
        }

        intervals.add(Triple(null, realRoots.first(), evalIneq(evalReal(realRoots.first() - 1.0), op)))
        for (i in 0 until realRoots.lastIndex) {
            val mid = (realRoots[i] + realRoots[i + 1]) / 2.0
            intervals.add(Triple(realRoots[i], realRoots[i + 1], evalIneq(evalReal(mid), op)))
        }
        intervals.add(Triple(realRoots.last(), null, evalIneq(evalReal(realRoots.last() + 1.0), op)))

        // Keep (sortKey, formattedText) so isolated points appear in exact numerical order!
        val parts = mutableListOf<Pair<Double, String>>()
        var idx = 0
        while (idx < intervals.size) {
            if (!intervals[idx].third) { idx++; continue }
            val startBound = intervals[idx].first
            var endIdx = idx
            if (inclusive) {
                while (endIdx + 1 < intervals.size && intervals[endIdx + 1].third) endIdx++
            }
            val endBound = intervals[endIdx].second
            if (startBound == null && endBound == null) return "x ∈ ℝ (All real numbers)"
            val ltSym = if (inclusive) "≤" else "<"
            val gtSym = if (inclusive) "≥" else ">"
            val segment = when {
                startBound == null -> "x $ltSym ${MathEngine.formatDecimal(endBound!!, precision)}"
                endBound == null -> "x $gtSym ${MathEngine.formatDecimal(startBound, precision)}"
                else -> "${MathEngine.formatDecimal(startBound, precision)} $ltSym x $ltSym ${MathEngine.formatDecimal(endBound, precision)}"
            }
            val sortKey = startBound ?: Double.NEGATIVE_INFINITY
            parts.add(sortKey to segment)
            idx = endIdx + 1
        }

        if (inclusive) {
            for (i in realRoots.indices) {
                if (!intervals[i].third && !intervals[i + 1].third) {
                    parts.add(realRoots[i] to "x = ${MathEngine.formatDecimal(realRoots[i], precision)}")
                }
            }
        }
        if (parts.isEmpty()) return "∅ (No real solution)"
        return parts.sortedBy { it.first }.joinToString("   ∪   ") { it.second }
    }

    private fun evalIneq(v: Double, op: IneqOp): Boolean = when (op) {
        IneqOp.GT -> v > 1e-10
        IneqOp.LT -> v < -1e-10
        IneqOp.GE -> v >= -1e-10
        IneqOp.LE -> v <= 1e-10
    }

    sealed class LinearSystemResult {
        data class Unique(val solution: DoubleArray) : LinearSystemResult()
        data class Infinite(val message: String = "Infinite Solutions") : LinearSystemResult()
        data class NoSolution(val message: String = "No Solution") : LinearSystemResult()
    }

    fun solveLinearSystem(matrixA: Array<DoubleArray>, vectorB: DoubleArray): LinearSystemResult {
        val n = vectorB.size
        val aug = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) matrixA[r][c] else vectorB[r] } }
        var pivotRow = 0
        for (col in 0 until n) {
            var maxRow = pivotRow
            for (r in pivotRow + 1 until n) if (abs(aug[r][col]) > abs(aug[maxRow][col])) maxRow = r
            if (abs(aug[maxRow][col]) < 1e-12) continue
            val tmp = aug[pivotRow]; aug[pivotRow] = aug[maxRow]; aug[maxRow] = tmp
            val pivotVal = aug[pivotRow][col]
            for (c in col..n) aug[pivotRow][c] /= pivotVal
            for (r in 0 until n) {
                if (r != pivotRow) {
                    val factor = aug[r][col]
                    for (c in col..n) aug[r][c] -= factor * aug[pivotRow][c]
                }
            }
            pivotRow++
        }
        for (r in 0 until n) {
            val allZero = (0 until n).all { abs(aug[r][it]) < 1e-10 }
            if (allZero && abs(aug[r][n]) > 1e-9) return LinearSystemResult.NoSolution()
        }
        if (pivotRow < n) return LinearSystemResult.Infinite()
        return LinearSystemResult.Unique(DoubleArray(n) { r -> val v = aug[r][n]; if (abs(v) < 1e-12) 0.0 else v })
    }

    fun matrixAdd(a: Array<DoubleArray>, b: Array<DoubleArray>, sign: Double = 1.0): Array<DoubleArray> =
        Array(a.size) { r -> DoubleArray(a.size) { c -> a[r][c] + sign * b[r][c] } }

    fun matrixMultiply(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
        val n = a.size
        return Array(n) { r -> DoubleArray(n) { c -> var s = 0.0; for (k in 0 until n) s += a[r][k] * b[k][c]; s } }
    }

    fun matrixTranspose(a: Array<DoubleArray>): Array<DoubleArray> =
        Array(a.size) { r -> DoubleArray(a.size) { c -> a[c][r] } }

    fun matrixDeterminant(a: Array<DoubleArray>): Double {
        if (a.size == 2) return a[0][0] * a[1][1] - a[0][1] * a[1][0]
        if (a.size == 3) {
            return a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1]) -
                a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0]) +
                a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0])
        }
        return 0.0
    }

    fun matrixInverse(a: Array<DoubleArray>): Array<DoubleArray>? {
        val det = matrixDeterminant(a)
        if (abs(det) < 1e-12) return null
        if (a.size == 2) {
            return arrayOf(
                doubleArrayOf(a[1][1] / det, -a[0][1] / det),
                doubleArrayOf(-a[1][0] / det, a[0][0] / det)
            )
        }
        val inv = Array(3) { DoubleArray(3) }
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                val r1 = (r + 1) % 3; val r2 = (r + 2) % 3
                val c1 = (c + 1) % 3; val c2 = (c + 2) % 3
                inv[c][r] = (a[r1][c1] * a[r2][c2] - a[r1][c2] * a[r2][c1]) / det
            }
        }
        return inv
    }

    fun vectorDot(a: DoubleArray, b: DoubleArray): Double {
        var s = 0.0; for (i in a.indices) s += a[i] * b[i]; return s
    }

    fun vectorMag(a: DoubleArray): Double = sqrt(vectorDot(a, a))

    fun vectorAdd(a: DoubleArray, b: DoubleArray, sign: Double = 1.0): DoubleArray =
        DoubleArray(a.size) { i -> a[i] + sign * b[i] }

    fun vectorCross3D(a: DoubleArray, b: DoubleArray): DoubleArray {
        val ax = a[0]; val ay = a[1]; val az = if (a.size > 2) a[2] else 0.0
        val bx = b[0]; val by = b[1]; val bz = if (b.size > 2) b[2] else 0.0
        return doubleArrayOf(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx)
    }

    fun vectorAngleDeg(a: DoubleArray, b: DoubleArray): Double? {
        val ma = vectorMag(a); val mb = vectorMag(b)
        if (ma < 1e-12 || mb < 1e-12) return null
        return Math.toDegrees(acos((vectorDot(a, b) / (ma * mb)).coerceIn(-1.0, 1.0)))
    }

    fun computeStats(values: List<Double>): StatSummary? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val n = sorted.size
        val sum = sorted.sum()
        val sumSq = sorted.sumOf { it * it }
        val mean = sum / n
        val popVar = sorted.sumOf { (it - mean).pow(2) } / n
        val sampleVar = if (n > 1) sorted.sumOf { (it - mean).pow(2) } / (n - 1) else 0.0

        fun percentile(p: Double): Double {
            if (n == 1) return sorted[0]
            val idx = p * (n - 1)
            val lo = floor(idx).toInt(); val hi = ceil(idx).toInt()
            return sorted[lo] + (sorted[hi] - sorted[lo]) * (idx - lo)
        }

        return StatSummary(
            count = n, sum = sum, sumSq = sumSq, mean = mean,
            popStdDev = sqrt(popVar), sampleStdDev = sqrt(sampleVar),
            popVariance = popVar, sampleVariance = sampleVar,
            minVal = sorted.first(), q1 = percentile(0.25),
            median = percentile(0.50), q3 = percentile(0.75), maxVal = sorted.last()
        )
    }

    fun normalPdf(x: Double, mean: Double, stdDev: Double): Double {
        if (stdDev <= 0.0) throw IllegalArgumentException("σ must be > 0")
        val z = (x - mean) / stdDev
        return exp(-0.5 * z * z) / (stdDev * sqrt(2.0 * PI))
    }

    fun normalCdf(x: Double, mean: Double, stdDev: Double): Double {
        if (stdDev <= 0.0) throw IllegalArgumentException("σ must be > 0")
        val z = (x - mean) / (stdDev * sqrt(2.0))
        return 0.5 * erfcCody(-z)
    }

    /**
     * W. J. Cody (1969) Rational Chebyshev approximation for erfc(x).
     * ~15 digits of relative accuracy across all ranges including deep tails (z = -7).
     */
    private fun erfcCody(x: Double): Double {
        val ax = abs(x)
        if (ax < 0.46875) {
            val y = ax * ax
            val p = doubleArrayOf(
                3.16112374387056560e0, 1.13864154151050156e2, 3.77485237685302021e2,
                3.20937758913846947e3, 1.85777706184603153e-1
            )
            val q = doubleArrayOf(
                2.36012909523441209e1, 2.44024637934444173e2,
                1.28261652607737228e3, 2.84423683343917062e3
            )
            var num = p[4] * y
            var den = y
            for (i in 0 until 3) {
                num = (num + p[i]) * y
                den = (den + q[i]) * y
            }
            val erfVal = ax * (num + p[3]) / (den + q[3])
            return if (x >= 0.0) 1.0 - erfVal else 1.0 + erfVal
        }

        val res: Double = if (ax <= 4.0) {
            val p = doubleArrayOf(
                5.64188496988670089e-1, 8.88314979438837594e0, 6.61191906371416295e1,
                2.98635138197400131e2, 8.81952221241769090e2, 1.71204761263407058e3,
                2.05107837782607147e3, 1.23033935479799725e3, 2.15311535474403846e-8
            )
            val q = doubleArrayOf(
                1.57449261107098347e1, 1.17693950891312499e2, 5.37181101862009858e2,
                1.62138957456669019e3, 3.29079923573345963e3, 4.36261909014324716e3,
                3.43936767414372164e3, 1.23033935480374942e3
            )
            var num = p[8] * ax
            var den = ax
            for (i in 0 until 7) {
                num = (num + p[i]) * ax
                den = (den + q[i]) * ax
            }
            ((num + p[7]) / (den + q[7])) * exp(-ax * ax)
        } else {
            val y = 1.0 / (ax * ax)
            val p = doubleArrayOf(
                3.05326634961232344e-1, 3.60344899949804439e-1, 1.25781726111229246e-1,
                1.60837851487422766e-2, 6.58749161529837803e-4, 1.63153871373020978e-2
            )
            val q = doubleArrayOf(
                2.56852019228982242e0, 1.87295284992346047e0, 5.27905102951428412e-1,
                6.05183413124413191e-2, 2.33520497626869185e-3
            )
            var num = p[5] * y
            var den = y
            for (i in 0 until 4) {
                num = (num + p[i]) * y
                den = (den + q[i]) * y
            }
            val r = y * (num + p[4]) / (den + q[4])
            ((1.0 / sqrt(PI) - r) / ax) * exp(-ax * ax)
        }
        return if (x < 0.0) 2.0 - res else res
    }

    private fun logGamma(zInput: Double): Double {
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
        val z = zInput - 1.0
        var x = p[0]
        for (i in 1 until p.size) x += p[i] / (z + i)
        val t = z + 7.5
        return 0.5 * ln(2.0 * PI) + (z + 0.5) * ln(t) - t + ln(x)
    }

    fun binomialPmf(n: Int, k: Int, p: Double): Double {
        if (n < 0 || k < 0 || k > n || p < 0.0 || p > 1.0) return 0.0
        if (p == 0.0) return if (k == 0) 1.0 else 0.0
        if (p == 1.0) return if (k == n) 1.0 else 0.0
        val logChoose = logGamma(n + 1.0) - logGamma(k + 1.0) - logGamma(n - k + 1.0)
        return exp(logChoose + k * ln(p) + (n - k) * ln(1.0 - p))
    }

    fun binomialCdf(n: Int, k: Int, p: Double): Double {
        var total = 0.0
        for (i in 0..min(k, n)) total += binomialPmf(n, i, p)
        return total.coerceIn(0.0, 1.0)
    }

    fun poissonPmf(lambda: Double, k: Int): Double {
        if (lambda <= 0.0 || k < 0) return 0.0
        val logP = -lambda + k * ln(lambda) - logGamma(k + 1.0)
        return exp(logP)
    }

    fun poissonCdf(lambda: Double, k: Int): Double {
        var total = 0.0
        for (i in 0..k) total += poissonPmf(lambda, i)
        return total.coerceIn(0.0, 1.0)
    }

    fun generateTable(
        expr: String, start: Double, end: Double, step: Double,
        angleUnit: AngleUnit, variables: Map<String, Double>,
        maxRows: Int = 200
    ): TableResult {
        if (step <= 0.0 || end < start) return TableResult(emptyList(), false)
        val rows = mutableListOf<Pair<Double, String>>()
        var x = start
        var count = 0
        while (x <= end + 1e-9 && count < maxRows) {
            val cleanX = if (abs(x) < 1e-12) 0.0 else x
            val vars = variables.toMutableMap().apply { put("x", cleanX); put("X", cleanX) }
            val fx = when (val r = MathEngine.evaluate(expr, angleUnit, vars)) {
                is EvalResult.Success -> MathEngine.formatDecimal(r.value, 6)
                is EvalResult.Error -> "Error"
            }
            rows.add(cleanX to fx)
            x += step
            count++
        }
        val truncated = (x <= end + 1e-9)
        return TableResult(rows, truncated)
    }
}

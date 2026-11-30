package com.moalmaz.almazcalc

import com.moalmaz.almazcalc.engine.AngleUnit
import com.moalmaz.almazcalc.engine.EvalResult
import com.moalmaz.almazcalc.engine.MathEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.E
import kotlin.math.PI

class MathEngineTest {

    private fun eval(expr: String, unit: AngleUnit = AngleUnit.DEG, vars: Map<String, Double> = emptyMap()): Double {
        val result = MathEngine.evaluate(expr, unit, vars)
        assertTrue("Expected success for '$expr', got $result", result is EvalResult.Success)
        return (result as EvalResult.Success).value
    }

    @Test
    fun testInverseTrigAndHyperbolic() {
        assertEquals(30.0, eval("sin⁻¹(0.5)", AngleUnit.DEG), 1e-9)
        assertEquals(60.0, eval("cos⁻¹(0.5)", AngleUnit.DEG), 1e-9)
        assertEquals(45.0, eval("tan⁻¹(1)", AngleUnit.DEG), 1e-9)
        assertEquals(45.0, eval("cot⁻¹(1)", AngleUnit.DEG), 1e-9)
        assertEquals(0.0, eval("sinh⁻¹(0)", AngleUnit.DEG), 1e-9)
        assertEquals(0.0, eval("cosh⁻¹(1)", AngleUnit.DEG), 1e-9)
        assertEquals(0.0, eval("tanh⁻¹(0)", AngleUnit.DEG), 1e-9)
        assertEquals(0.5, eval("2⁻¹"), 1e-9)
    }

    @Test
    fun testUnaryMinusPowerAndImplicitPrecedence() {
        assertEquals(-4.0, eval("−2²"), 1e-9)
        assertEquals(-4.0, eval("-2^2"), 1e-9)
        assertEquals(-4.0, eval("0−2²"), 1e-9)
        assertEquals(4.0, eval("(−2)²"), 1e-9)
        assertEquals(0.125, eval("2^−3"), 1e-9)
        assertEquals(512.0, eval("2^3^2"), 1e-9)
        assertEquals(-512.0, eval("−2^3^2"), 1e-9)
        // Implicit multiplication binds tighter than division; explicit multiplication is left-to-right
        assertEquals(1.0 / (2.0 * PI), eval("1÷2π"), 1e-12)
        assertEquals(PI / 2.0, eval("1÷2×π"), 1e-12)
        assertEquals(1.0, eval("8÷2(2+2)"), 1e-12)
        assertEquals(16.0, eval("8÷2×(2+2)"), 1e-12)
        // Trig without parens binds constants (sin 2π = 0) but stops before another function (sin30cos60 = 0.25)
        assertEquals(0.0, eval("sin2π", AngleUnit.RAD), 1e-12)
        assertEquals(0.25, eval("sin30cos60", AngleUnit.DEG), 1e-12)
        assertEquals(0.5, eval("2sin30cos60", AngleUnit.DEG), 1e-12)
        // Percentage in addition/subtraction
        assertEquals(220.0, eval("200+10%"), 1e-9)
        assertEquals(180.0, eval("200−10%"), 1e-9)
        assertEquals(1.0, eval("50%+50%"), 1e-9)
        assertEquals(20.0, eval("200×10%"), 1e-9)
        assertEquals(0.1, eval("10%"), 1e-9)
    }

    @Test
    fun testScientificNotationTinyNumbersVariableEAndMixedFractions() {
        assertTrue(MathEngine.evaluate("2×10^", AngleUnit.DEG) is EvalResult.Error)
        assertEquals(2000.0, eval("2×10^3"), 1e-9)
        assertEquals(1000.0, eval("×10^3"), 1e-9)
        assertEquals(1002.0, eval("2+×10^3"), 1e-9)
        assertEquals(500.0, eval("1÷2×10^−3"), 1e-9)
        assertEquals(1e-9, eval("1×10⁻⁹"), 1e-18)
        // Tiny numbers must NOT snap to 0
        assertEquals(1e-14, eval("1×10^−14"), 1e-24)
        assertEquals(1e-14, eval("1×10^−9×1×10^−5"), 1e-24)
        assertEquals(6.62607015e-34, eval("6.62607015×10^−34"), 1e-44)
        // Trig zero & additive cancellation still snap cleanly to 0
        assertEquals(0.0, eval("sin(180)", AngleUnit.DEG), 1e-15)
        assertEquals(0.0, eval("cos(90)", AngleUnit.DEG), 1e-15)
        assertEquals(0.0, eval("0.1+0.2−0.3"), 1e-15)
        // Variable E vs Euler's constant e
        assertEquals(2000.0, eval("(1+1)×10^3"), 1e-9)
        assertEquals(5000.0, eval("Ans×10^3", vars = mapOf("Ans" to 5.0)), 1e-9)
        assertEquals(23.0, eval("2E+3", vars = mapOf("E" to 10.0)), 1e-9)
        assertEquals(E, eval("e", vars = mapOf("E" to 10.0)), 1e-12)
        assertEquals(0.0, eval("E"), 1e-12)
        // Unstored variable E (=0) must NOT be misread as scientific E in 2E+3!
        assertEquals(3.0, eval("2E+3"), 1e-12)
        // Exponents before ×10^ must NOT be absorbed as mantissa!
        assertEquals(800.0, eval("2^3×10^2"), 1e-9)
        assertEquals(100000.0, eval("10^2×10^3"), 1e-9)
        assertEquals(12.5, eval("2^−3×10^2"), 1e-9)
        // Mixed Unicode fractions must NOT concatenate (2½ = 2.5, not 20.5!)
        assertEquals(2.5, eval("2½"), 1e-12)
        assertEquals(-2.5, eval("−2½"), 1e-12)
        assertEquals(4.0 / 3.0, eval("1⅓"), 1e-12)
        assertEquals(3.25, eval("3¼"), 1e-12)
        // 0^-1 is Math Error
        val zeroNeg = MathEngine.evaluate("0^−1", AngleUnit.DEG)
        assertTrue(zeroNeg is EvalResult.Error && (zeroNeg as EvalResult.Error).message == "Math Error")
    }

    @Test
    fun testIntegralsDomainCheckSummationBudgetAndDms() {
        assertEquals(9.0, eval("∫(x^2, 0, 3)"), 1e-8)
        assertEquals(2.0, eval("∫(1÷√(x), 0, 1)"), 1e-5)
        assertEquals(-1.0, eval("∫(ln(x), 0, 1)"), 1e-6)
        // Integral over undefined subinterval MUST return error!
        assertTrue(MathEngine.evaluate("∫(√(x), -1, 1)", AngleUnit.DEG) is EvalResult.Error)
        // Full 10,000-term summation works cleanly within budget
        assertEquals(55.0, eval("Σ(x, 1, 10)"), 1e-9)
        val sum10k = eval("Σ(x^2+2x, 1, 10000)")
        assertEquals(333483345000.0, sum10k, 1.0)
        // Overflow & nested budget guards still protect against ANR
        assertTrue(MathEngine.evaluate("Σ(x, -2000000000, 2000000000)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("Σ(Σ(x, 1, 1000), 1, 1000)", AngleUnit.DEG) is EvalResult.Error)
        // Non-integer bounds / gcd rejected
        assertTrue(MathEngine.evaluate("gcd(12.9, 8)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("Σ(x, 1, 3.7)", AngleUnit.DEG) is EvalResult.Error)
        // DMS rounding carry
        assertEquals("60° 0' 0\"", MathEngine.toDms(59.99999999))
    }

    @Test
    fun testImplicitMultiplicationPolRecAndArabicDigits() {
        assertEquals(2.0 * PI, eval("π2"), 1e-9)
        assertEquals(2.0 * E, eval("e2"), 1e-9)
        assertEquals(10.0, eval("Ans2", vars = mapOf("Ans" to 5.0)), 1e-9)
        assertEquals(9.0, eval("(1+2)3"), 1e-9)
        assertEquals(25.0, eval("١٢+١٣"), 1e-9)

        val pol = MathEngine.evaluatePolarOrRect("pol(3,4)", AngleUnit.DEG, emptyMap())
        assertNotNull(pol)
        assertEquals(5.0, pol!!.second, 1e-9)
        assertEquals(53.130102354, pol.third, 1e-6)

        val rec = MathEngine.evaluatePolarOrRect("rec(5,90)", AngleUnit.DEG, emptyMap())
        assertNotNull(rec)
        assertEquals(0.0, rec!!.second, 1e-9)
        assertEquals(5.0, rec.third, 1e-9)

        assertEquals(1.0 / 3.0, eval("frac(1,3)"), 1e-9)
        assertEquals(4078.97197997695, eval("8²+200√(400+3)sin(90)"), 1e-6)
        assertEquals("\\frac{1}{3}+\\sqrt{2}", MathEngine.toLatex("frac(1,3)+√(2)"))
        assertEquals("1/3+2", MathEngine.prettyFormatExpression("frac(1,3)+2"))
        assertEquals("0.3", MathEngine.formatDecimal(0.1 + 0.2, MathEngine.MAX_PRECISION))
    }

    @Test
    fun testInfinityAndImproperIntegrals() {
        assertEquals(0.0, eval("1÷∞"), 1e-12)
        assertEquals(0.0, eval("−1÷∞"), 1e-12)
        assertEquals(0.0, eval("e^(−∞)"), 1e-12)
        assertEquals(0.0, eval("2^(−∞)"), 1e-12)
        assertEquals(90.0, eval("tan⁻¹(∞)", AngleUnit.DEG), 1e-9)
        assertEquals(-90.0, eval("tan⁻¹(−∞)", AngleUnit.DEG), 1e-9)
        assertEquals(1.0, eval("tanh(∞)"), 1e-12)
        assertEquals(Double.POSITIVE_INFINITY, eval("∞+5"), 0.0)
        assertEquals(Double.NEGATIVE_INFINITY, eval("−∞"), 0.0)
        assertTrue(MathEngine.evaluate("∞−∞", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("∞÷∞", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("0×∞", AngleUnit.DEG) is EvalResult.Error)
        // Genuine overflow without ∞ symbol still returns Overflow error
        assertTrue(MathEngine.evaluate("171!", AngleUnit.DEG) is EvalResult.Error)
        // Improper integrals with ∞ and −∞
        assertEquals(1.0, eval("∫(e^(−x), 0, ∞)"), 1e-6)
        assertEquals(PI / 2.0, eval("∫(1÷(1+x^2), 0, ∞)"), 1e-6)
        assertEquals(PI, eval("∫(1÷(1+x^2), −∞, ∞)"), 1e-6)
        assertEquals(1.0, eval("∫(1÷x^2, 1, ∞)"), 1e-6)
        // Divergent improper integral must return error
        assertTrue(MathEngine.evaluate("∫(1, 0, ∞)", AngleUnit.DEG) is EvalResult.Error)
        // LaTeX & input formatting
        assertEquals("\\infty", MathEngine.toLatex("∞"))
        assertEquals("∞", MathEngine.formatForInput(Double.POSITIVE_INFINITY))
        assertEquals("−∞", MathEngine.formatForInput(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun testDivergentFiniteIntegralsSingularDerivativesInfinityFormatsAndBareRadicals() {
        // Divergent finite-endpoint integrals MUST return Error (not 36.81!)
        assertTrue(MathEngine.evaluate("∫(1÷x, 0, 1)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("∫(1÷x^2, 0, 1)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("∫(1÷(1−x), 0, 1)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("∫(1÷x, 1, ∞)", AngleUnit.DEG) is EvalResult.Error)
        // Integrable endpoint singularities still pass accurately
        assertEquals(2.0, eval("∫(1÷√x, 0, 1)"), 1e-5)
        assertEquals(-1.0, eval("∫(ln(x), 0, 1)"), 1e-6)
        assertEquals(2.0 / 3.0, eval("∫(√x, 0, 1)"), 1e-6)
        // Singular / non-differentiable derivatives MUST return Error (not 1.25E10!)
        assertTrue(MathEngine.evaluate("d/dx(1÷x, 0)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("d/dx(ln(x), 0)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("d/dx(abs(x), 0)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("d/dx(∛x, 0)", AngleUnit.DEG) is EvalResult.Error)
        // Smooth derivatives still pass accurately
        assertEquals(6.0, eval("d/dx(x^2, 3)"), 1e-7)
        assertEquals(-0.25, eval("d/dx(1÷x, 2)"), 1e-7)
        assertEquals(0.25, eval("d/dx(√x, 4)"), 1e-7)
        // Formatting ∞ and −∞ in Engineering / Scientific / DMS must never produce "Error×10..."
        assertEquals("∞", MathEngine.toEngineering(Double.POSITIVE_INFINITY))
        assertEquals("−∞", MathEngine.toEngineering(Double.NEGATIVE_INFINITY))
        assertEquals("∞", MathEngine.toScientific(Double.POSITIVE_INFINITY))
        assertEquals("−∞", MathEngine.toScientific(Double.NEGATIVE_INFINITY))
        assertEquals("∞", MathEngine.toDms(Double.POSITIVE_INFINITY))
        assertEquals("−∞", MathEngine.toDms(Double.NEGATIVE_INFINITY))
        // Bare radicals & symbol adjacency without parentheses
        assertEquals(3.0, eval("√x", vars = mapOf("x" to 9.0)), 1e-12)
        assertEquals(3.0, eval("√9"), 1e-12)
        assertEquals(2.0, eval("∛x", vars = mapOf("x" to 8.0)), 1e-12)
        assertEquals(kotlin.math.sqrt(PI), eval("√π"), 1e-12)
        assertEquals(6.0, eval("2√x", vars = mapOf("x" to 9.0)), 1e-12)
        assertEquals(3.0 * PI, eval("πx", vars = mapOf("x" to 3.0)), 1e-12)
    }

    @Test
    fun testAdaptiveCornersInteriorPolesBareRadicalsInsideCalculusAndExactFractions() {
        // Interior corners & discontinuities handled accurately by adaptive nested Tanh-Sinh
        assertEquals(1.0, eval("∫(abs(x), −1, 1)"), 1e-9)
        assertEquals(0.29, eval("∫(abs(x−0.3), 0, 1)"), 1e-5)
        assertEquals(2.0, eval("∫(1÷√(1−x), 0, 1)"), 1e-5)
        // Upper-endpoint & interior poles MUST return Error
        assertTrue(MathEngine.evaluate("∫(1÷(1−x), 0, 1)", AngleUnit.DEG) is EvalResult.Error)
        assertTrue(MathEngine.evaluate("∫(1÷(x−0.3), 0, 1)", AngleUnit.DEG) is EvalResult.Error)
        // Bare √x and ∛x inside ∫, d/dx, Σ, and nested calls (no "Unknown: sqrtx"!)
        assertEquals(2.0, eval("∫(1÷√x, 0, 1)"), 1e-5)
        assertEquals(0.25, eval("d/dx(√x, 4)"), 1e-7)
        assertEquals(1.0 + kotlin.math.sqrt(2.0) + kotlin.math.sqrt(3.0) + 2.0, eval("Σ(√x, 1, 4)"), 1e-9)
        assertEquals(60.0, eval("sin⁻¹(√3÷2)", AngleUnit.DEG), 1e-9)
        assertEquals(PI / 2.0, eval("∫(πx, 0, 1)"), 1e-9)
        // Exact fractions: keep true rationals, reject irrationals (√2, π, e)
        assertEquals("1/3", MathEngine.toExactFraction(1.0 / 3.0))
        assertEquals("3/10", MathEngine.toExactFraction(0.1 + 0.2))
        assertEquals("-7/13", MathEngine.toExactFraction(-7.0 / 13.0))
        assertNull(MathEngine.toExactFraction(kotlin.math.sqrt(2.0)))
        assertNull(MathEngine.toExactFraction(PI))
        assertNull(MathEngine.toExactFraction(E))
    }

    @Test
    fun testJumpIntegralsOscillatoryConvergenceScopedInfinityDeepParensAndCancellation() {
        // Bounded jump discontinuity now integrates accurately (no silent 0.69935!)
        assertEquals(0.7, eval("∫(floor(x+0.7), 0, 1)"), 1e-5)
        assertEquals(0.33, eval("∫(floor(x+0.33), 0, 1)"), 1e-5)
        // Oscillatory slow-converging improper integral reports "Did Not Converge" instead of "Divergent / ∞"
        val osc = MathEngine.evaluate("∫(sin(x)÷x, 0, ∞)", AngleUnit.RAD)
        assertTrue(osc is EvalResult.Error && (osc as EvalResult.Error).message == "Did Not Converge")
        // Stored ∞ in an UNUSED variable must NOT mask genuine overflow in 171!
        val varsWithInf = mapOf("A" to Double.POSITIVE_INFINITY, "Ans" to Double.POSITIVE_INFINITY)
        val overflowCheck = MathEngine.evaluate("171!", AngleUnit.DEG, varsWithInf)
        assertTrue(overflowCheck is EvalResult.Error && (overflowCheck as EvalResult.Error).message == "Overflow / ∞")
        // Referenced variable with ∞ still succeeds cleanly
        assertEquals(Double.POSITIVE_INFINITY, eval("A+5", vars = varsWithInf), 0.0)
        assertEquals(Double.POSITIVE_INFINITY, eval("2A", vars = varsWithInf), 0.0)
        assertEquals(Double.POSITIVE_INFINITY, eval("Ans+1", vars = varsWithInf), 0.0)
        // Deeply nested parentheses must return clean Error, never StackOverflowError crash
        val deepExpr = "(".repeat(250) + "1" + ")".repeat(250)
        val deepRes = MathEngine.evaluate(deepExpr, AngleUnit.DEG)
        assertTrue(deepRes is EvalResult.Error && (deepRes as EvalResult.Error).message == "Expression Too Deep")
        // Cooperative cancellation stops evaluation cleanly
        val cancelled = MathEngine.evaluate("Σ(x, 1, 10000)", AngleUnit.DEG, isCancelled = { true })
        assertTrue(cancelled is EvalResult.Error && (cancelled as EvalResult.Error).message == "Cancelled")
    }
    @Test
    fun testSteepEndpointSingularitiesAndHonestErrors() {
        // Power-law singularities at the lower bound are integrated exactly (power substitution, accepted by agreement)
        assertEquals(5.0, eval("∫(x^(−0.8), 0, 1)"), 1e-6)
        assertEquals(10.0, eval("∫(x^(−0.9), 0, 1)"), 1e-6)
        assertEquals(20.0, eval("∫(x^(−0.95), 0, 1)"), 1e-6)
        // Steeper singularities that cannot be confirmed are reported honestly instead of as wrong digits
        val steep = MathEngine.evaluate("∫(x^(−0.99), 0, 1)", AngleUnit.DEG)
        assertTrue(steep is EvalResult.Error && (steep as EvalResult.Error).message == "Did Not Converge")
        // Divergent integrals keep their diagnosis
        assertTrue(MathEngine.evaluate("∫(1÷x, 0, 1)", AngleUnit.DEG) is EvalResult.Error)
        val divergentTail = MathEngine.evaluate("∫(e^(−x), −∞, 0)", AngleUnit.DEG)
        assertTrue(divergentTail is EvalResult.Error && (divergentTail as EvalResult.Error).message == "Divergent / ∞")
        // Ordinary integrable singularities stay exact
        assertEquals(2.0, eval("∫(1÷√x, 0, 1)"), 1e-6)
        assertEquals(-1.0, eval("∫(ln(x), 0, 1)"), 1e-6)
    }
}

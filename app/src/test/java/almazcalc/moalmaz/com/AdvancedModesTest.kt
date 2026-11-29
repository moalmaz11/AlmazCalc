package almazcalc.moalmaz.com

import almazcalc.moalmaz.com.engine.AdvancedModesEngine
import almazcalc.moalmaz.com.engine.AngleUnit
import almazcalc.moalmaz.com.engine.Complex
import almazcalc.moalmaz.com.engine.IneqOp
import almazcalc.moalmaz.com.engine.NumberInputParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AdvancedModesTest {

    @Test
    fun testQuadraticCancellationAndRepeatedPolynomialRoots() {
        val qRoots = AdvancedModesEngine.solvePolynomial(listOf(1.0, 1e8, 1.0))
        assertEquals(2, qRoots.size)
        val smallRoot = qRoots.minBy { abs(it.re) }
        assertEquals(-1e-8, smallRoot.re, 1e-16)
        assertEquals(0.0, smallRoot.im, 1e-12)

        val r3 = AdvancedModesEngine.solvePolynomial(listOf(1.0, -3.0, 3.0, -1.0))
        assertEquals(3, r3.size)
        assertTrue(r3.all { abs(it.re - 1.0) < 1e-6 && abs(it.im) < 1e-7 })

        val r4 = AdvancedModesEngine.solvePolynomial(listOf(1.0, -4.0, 6.0, -4.0, 1.0))
        assertEquals(4, r4.size)
        assertTrue(r4.all { abs(it.re - 1.0) < 1e-6 && abs(it.im) < 1e-7 })
    }

    @Test
    fun testInequalityOrderingAndTableTruncation() {
        val ineq = AdvancedModesEngine.solveInequality(listOf(1.0, -1.0, 0.0, 0.0), IneqOp.GE)
        assertTrue("Expected 'x = 0' before 'x ≥ 1', got: $ineq", ineq.indexOf("x = 0") < ineq.indexOf("x ≥ 1"))

        val tbl = AdvancedModesEngine.generateTable("x", 0.0, 100.0, 0.1, AngleUnit.DEG, emptyMap())
        assertEquals(200, tbl.rows.size)
        assertTrue(tbl.truncated)
    }

    @Test
    fun testNormalTailAccuracyAndLargePoissonBinomial() {
        val c5 = AdvancedModesEngine.normalCdf(-5.0, 0.0, 1.0)
        assertEquals(2.866515718791939e-7, c5, 1e-14)
        val c7 = AdvancedModesEngine.normalCdf(-7.0, 0.0, 1.0)
        assertEquals(1.279812543885835e-12, c7, 1e-20)

        val p50 = AdvancedModesEngine.poissonPmf(50.0, 50)
        assertFalse(p50.isNaN() || p50.isInfinite())
        assertEquals(0.056325006, p50, 1e-5)

        val b200 = AdvancedModesEngine.binomialPmf(200, 100, 0.5)
        assertFalse(b200.isNaN() || b200.isInfinite())
        assertEquals(0.056348479, b200, 1e-5)
    }

    @Test
    fun testNumberInputParserThousandsCommasFractionsAndStats() {
        // Thousands grouping vs decimal comma
        assertEquals(1000.0, NumberInputParser.parseSingle("1,000")!!, 1e-12)
        assertEquals(1250000.5, NumberInputParser.parseSingle("1,250,000.5")!!, 1e-12)
        assertEquals(1.5, NumberInputParser.parseSingle("1,5")!!, 1e-12)
        assertEquals(2.25, NumberInputParser.parseSingle("2,25")!!, 1e-12)
        // Fractions & mixed Unicode fractions
        assertEquals(0.5, NumberInputParser.parseSingle("1/2")!!, 1e-12)
        assertEquals(0.5, NumberInputParser.parseSingle("½")!!, 1e-12)
        assertEquals(2.5, NumberInputParser.parseSingle("2½")!!, 1e-12)
        assertEquals(-3.25, NumberInputParser.parseSingle("-3¼")!!, 1e-12)
        assertEquals(123.5, NumberInputParser.parseSingle("١٢٣٫٥")!!, 1e-12)
        assertNull(NumberInputParser.parseSingle("abc"))

        // Stats lists with thousands, decimal commas, and dense commas
        assertEquals(listOf(1000.0, 2000.0, 3000.0), NumberInputParser.parseStatsList("1,000, 2,000, 3,000").values)
        assertEquals(listOf(1000.0, 2000.0, 3000.0), NumberInputParser.parseStatsList("1,000 2,000 3,000").values)
        assertEquals(listOf(1.5, 2.25, 3.0), NumberInputParser.parseStatsList("1,5 2,25 3").values)
        assertEquals(listOf(10.0, 12.0, 15.0), NumberInputParser.parseStatsList("10, 12, 15").values)
        assertEquals(listOf(10.0, 12.0, 15.0), NumberInputParser.parseStatsList("10,12,15").values)
    }

    @Test
    fun testLinearSystemsComplexMatrixVector() {
        val res2 = AdvancedModesEngine.solveLinearSystem(
            arrayOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(1.0, -1.0)),
            doubleArrayOf(5.0, 1.0)
        )
        assertTrue(res2 is AdvancedModesEngine.LinearSystemResult.Unique)
        val sol2 = (res2 as AdvancedModesEngine.LinearSystemResult.Unique).solution
        assertEquals(2.0, sol2[0], 1e-8)
        assertEquals(1.0, sol2[1], 1e-8)

        assertEquals(5.0, Complex(3.0, 4.0).abs(), 1e-9)
        val m = arrayOf(doubleArrayOf(4.0, 7.0), doubleArrayOf(2.0, 6.0))
        assertEquals(10.0, AdvancedModesEngine.matrixDeterminant(m), 1e-9)
        assertNotNull(AdvancedModesEngine.matrixInverse(m))
        assertEquals(32.0, AdvancedModesEngine.vectorDot(doubleArrayOf(1.0, 2.0, 3.0), doubleArrayOf(4.0, 5.0, 6.0)), 1e-9)
    }
}

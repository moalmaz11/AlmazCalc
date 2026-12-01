package com.moalmaz.almazcalc.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTextEditingTest {

    @Test
    fun testMatchingOpenParenFindsTheMatchingParen() {
        assertEquals(0, CalculatorTextEditing.findMatchingOpenParen("(1+2)", 4))
        assertEquals(0, CalculatorTextEditing.findMatchingOpenParen("((1)+(2))", 8))
        assertEquals(1, CalculatorTextEditing.findMatchingOpenParen("((1)+(2))", 3))
        assertEquals(-1, CalculatorTextEditing.findMatchingOpenParen("1+2)", 3))
    }

    @Test
    fun testFindAllFractionsReadsTheSpanOfOneFraction() {
        val spans = CalculatorTextEditing.findAllFractions("frac(1,2)")
        assertEquals(1, spans.size)
        assertEquals(0, spans[0].start)
        assertEquals(4, spans[0].openParen)
        assertEquals(6, spans[0].comma)
        assertEquals(8, spans[0].closeParen)
    }

    @Test
    fun testInnermostFractionIsChosenForANestedCursor() {
        val expr = "frac(1,frac(2,3))"
        val inner = CalculatorTextEditing.findInnermostFraction(expr, 12)
        assertEquals(7, inner!!.start)
        assertEquals(15, inner.closeParen)
        assertEquals(0, CalculatorTextEditing.findInnermostFraction(expr, 5)!!.start)
        assertNull(CalculatorTextEditing.findInnermostFraction(expr, 2))
    }

    @Test
    fun testFractionByCloseParenIndex() {
        val expr = "frac(1,frac(2,3))"
        assertEquals(7, CalculatorTextEditing.findFractionByClose(expr, 15)!!.start)
        assertEquals(0, CalculatorTextEditing.findFractionByClose(expr, 16)!!.start)
        assertNull(CalculatorTextEditing.findFractionByClose(expr, 0))
    }

    @Test
    fun testPrecedingNumeratorStartForDigitsAndFunctions() {
        assertEquals(0, CalculatorTextEditing.findPrecedingNumeratorStart("12+", 2))
        assertEquals(3, CalculatorTextEditing.findPrecedingNumeratorStart("12+34", 5))
        assertEquals(0, CalculatorTextEditing.findPrecedingNumeratorStart("sin(2)", 6))
        assertEquals(2, CalculatorTextEditing.findPrecedingNumeratorStart("2+(3)", 5))
        assertEquals(1, CalculatorTextEditing.findPrecedingNumeratorStart("+", 1))
        assertEquals(0, CalculatorTextEditing.findPrecedingNumeratorStart("12", 0))
    }
}

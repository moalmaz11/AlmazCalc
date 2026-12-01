package com.moalmaz.almazcalc.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEditingRulesTest {

    @Test
    fun testCursorLeftMovesOneCharacter() {
        assertEquals(3, CalculatorTextEditing.cursorLeft("12+3", 4).cursor)
    }

    @Test
    fun testCursorLeftJumpsOverAFunctionToken() {
        assertEquals(0, CalculatorTextEditing.cursorLeft("sin(", 4).cursor)
    }

    @Test
    fun testCursorLeftAtStartDoesNotMove() {
        val p = CalculatorTextEditing.cursorLeft("12", 0)
        assertEquals(0, p.cursor)
        assertNull(p.justEvaluated)
    }

    @Test
    fun testCursorLeftInsideFractionJumpsToStartOrComma() {
        assertEquals(0, CalculatorTextEditing.cursorLeft("frac(1,2)", 5).cursor)
        assertEquals(6, CalculatorTextEditing.cursorLeft("frac(1,2)", 7).cursor)
    }

    @Test
    fun testCursorRightJumpsOverFracPrefix() {
        assertEquals(5, CalculatorTextEditing.cursorRight("frac(1,2)", 0).cursor)
    }

    @Test
    fun testCursorRightJumpsOverFunctionToken() {
        assertEquals(4, CalculatorTextEditing.cursorRight("sin(2)", 0).cursor)
    }

    @Test
    fun testCursorRightAtEndDoesNotMove() {
        val p = CalculatorTextEditing.cursorRight("12", 2)
        assertEquals(2, p.cursor)
        assertNull(p.justEvaluated)
    }

    @Test
    fun testBackspaceOnEmptyFieldOnlyClearsModifiers() {
        val p = CalculatorTextEditing.backspace("", 0)
        assertFalse(p.changed)
        assertEquals(false, p.isShift)
        assertEquals(false, p.isAlpha)
    }

    @Test
    fun testBackspaceRemovesOneCharacter() {
        val p = CalculatorTextEditing.backspace("12", 2)
        assertTrue(p.changed)
        assertEquals("1", p.expression)
        assertEquals(1, p.cursor)
        assertEquals(DisplayFormatMode.DECIMAL, p.formatMode)
    }

    @Test
    fun testBackspaceOnEmptyParensRemovesTheWholeFunction() {
        val p = CalculatorTextEditing.backspace("sin()", 5)
        assertTrue(p.changed)
        assertEquals("", p.expression)
        assertEquals(0, p.cursor)
    }

    @Test
    fun testBackspaceOnEmptyFractionRemovesIt() {
        val p = CalculatorTextEditing.backspace("frac(,)", 6)
        assertTrue(p.changed)
        assertEquals("", p.expression)
        assertEquals(0, p.cursor)
    }

    @Test
    fun testInsertBaseStartsFromAnsAfterAResult() {
        val b = CalculatorTextEditing.insertBase("12", 1, justEvaluated = true, isError = false, ansWhenJustEvaluated = true)
        assertEquals("Ans", b.expr)
        assertEquals(3, b.cursor)
    }

    @Test
    fun testInsertBaseStartsEmptyAfterAResultForNumbers() {
        val b = CalculatorTextEditing.insertBase("12", 1, justEvaluated = true, isError = false, ansWhenJustEvaluated = false)
        assertEquals("", b.expr)
        assertEquals(0, b.cursor)
    }

    @Test
    fun testInsertBaseClearsOnError() {
        val b = CalculatorTextEditing.insertBase("12", 1, justEvaluated = false, isError = true, ansWhenJustEvaluated = true)
        assertEquals("", b.expr)
        assertEquals(0, b.cursor)
    }

    @Test
    fun testInsertBaseClampsTheCursor() {
        val b = CalculatorTextEditing.insertBase("12", 5, justEvaluated = false, isError = false, ansWhenJustEvaluated = false)
        assertEquals("12", b.expr)
        assertEquals(2, b.cursor)
    }

    @Test
    fun testFractionInsertionWrapsTheNumberBeforeTheCursor() {
        val (expr, cursor) = CalculatorTextEditing.fractionInsertion("12", 2)
        assertEquals("frac(12,)", expr)
        assertEquals(8, cursor)
    }

    @Test
    fun testFractionInsertionOnEmptyExpression() {
        val (expr, cursor) = CalculatorTextEditing.fractionInsertion("", 0)
        assertEquals("frac(,)", expr)
        assertEquals(5, cursor)
    }
}

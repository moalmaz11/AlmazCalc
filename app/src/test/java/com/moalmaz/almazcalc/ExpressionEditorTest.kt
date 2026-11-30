package com.moalmaz.almazcalc

import com.moalmaz.almazcalc.engine.ExpressionEditor
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressionEditorTest {

    private fun insertAtEnd(expr: String, token: String): Pair<String, Int> =
        ExpressionEditor.insert(expr, expr.length, token)

    @Test
    fun testBinaryOperatorReplacesThePreviousOperator() {
        assertEquals("6−" to 2, insertAtEnd("6+", "−"))
        assertEquals("6÷" to 2, insertAtEnd("6×", "÷"))
        assertEquals("6+" to 2, insertAtEnd("6÷", "+"))
        assertEquals("6+" to 2, insertAtEnd("6−", "+"))
    }

    @Test
    fun testOperatorsDoNotPileUpWhileTyping() {
        var result = "6" to 1
        for (op in listOf("+", "−", "×", "÷", "+")) {
            result = ExpressionEditor.insert(result.first, result.second, op)
        }
        assertEquals("6+" to 2, result)
    }

    @Test
    fun testDigitsAfterOperatorAreNotAffected() {
        assertEquals("6+5" to 3, insertAtEnd("6+", "5"))
    }

    @Test
    fun testReplacementInTheMiddleKeepsTheRestOfTheExpression() {
        assertEquals("6×5" to 2, ExpressionEditor.insert("6+5", 2, "×"))
    }

    @Test
    fun testNegativeNumberAfterOperatorIsTypedThroughParenthesis() {
        var result = "6" to 1
        for (token in listOf("×", "(", "−", "5")) {
            result = ExpressionEditor.insert(result.first, result.second, token)
        }
        assertEquals("6×(−5" to 5, result)
    }

    @Test
    fun testLeadingMinusIsASignAndNotAnOperand() {
        assertEquals("−" to 1, insertAtEnd("", "−"))
        assertEquals("−5×" to 3, insertAtEnd("−5", "×"))
    }

    @Test
    fun testMultiCharacterTokensAreNeverTreatedAsOperators() {
        assertEquals("6××10^" to 6, insertAtEnd("6×", "×10^"))
    }
}

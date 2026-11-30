package com.moalmaz.almazcalc.engine

/**
 * Text-editing rules for the expression field. Pure Kotlin (no Android types) so it can be unit-tested.
 */
object ExpressionEditor {
    private const val BINARY_OPERATORS = "+−×÷"

    // A '−' right after one of these characters is a sign (a negative number), not a subtraction.
    private const val SIGN_CONTEXT = "(+−×÷^"

    /** True for the single-character operators that replace one another when typed in a row. */
    fun isBinaryOperatorToken(token: String): Boolean =
        token.length == 1 && token[0] in BINARY_OPERATORS

    /**
     * Inserts [token] at [cursor] and returns the new expression and cursor position.
     * A binary operator typed directly after another binary operator replaces it, so operators never pile up.
     */
    fun insert(expr: String, cursor: Int, token: String, cursorOffsetFromEnd: Int = 0): Pair<String, Int> {
        val pos = cursor.coerceIn(0, expr.length)
        if (isBinaryOperatorToken(token) && pos > 0) {
            val prev = pos - 1
            if (expr[prev] in BINARY_OPERATORS && !isSignMinus(expr, prev)) {
                val replaced = expr.substring(0, prev) + token + expr.substring(pos)
                return replaced to (prev + 1).coerceIn(0, replaced.length)
            }
        }
        val inserted = expr.substring(0, pos) + token + expr.substring(pos)
        val newCursor = (pos + token.length - cursorOffsetFromEnd).coerceIn(0, inserted.length)
        return inserted to newCursor
    }

    private fun isSignMinus(expr: String, index: Int): Boolean =
        expr[index] == '−' && (index == 0 || expr[index - 1] in SIGN_CONTEXT)
}

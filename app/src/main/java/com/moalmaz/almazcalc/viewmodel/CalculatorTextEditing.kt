package com.moalmaz.almazcalc.viewmodel

/**
 * Pure helpers for editing the expression text: locating fractions and parentheses and
 * finding the numerator start. They take a string and a cursor and return a result, with no state,
 * no Android types and no coroutines, so they can be unit-tested directly.
 */
data class FractionSpan(
    val start: Int,
    val openParen: Int,
    val comma: Int,
    val closeParen: Int
)

internal object CalculatorTextEditing {
    internal fun findPrecedingNumeratorStart(expr: String, cursor: Int): Int {
        if (cursor <= 0) return cursor
        val prevChar = expr[cursor - 1]
        if (prevChar == ')') {
            var depth = 0
            var i = cursor - 1
            while (i >= 0) {
                if (expr[i] == ')') depth++
                else if (expr[i] == '(') {
                    depth--
                    if (depth == 0) {
                        var fnStart = i
                        while (fnStart > 0 && (expr[fnStart - 1].isLetter() || expr[fnStart - 1] in setOf('√', '∛', '⁻', '¹', '₂'))) {
                            fnStart--
                        }
                        return fnStart
                    }
                }
                i--
            }
            return cursor
        }
        if (prevChar.isDigit() || prevChar == '.' || prevChar in setOf('π', 'e', '∞', '²', '³', '!') || prevChar.isLetter()) {
            var i = cursor - 1
            while (i >= 0 && (expr[i].isDigit() || expr[i] == '.' || expr[i].isLetter() || expr[i] in setOf('π', '∞', '²', '³', '!'))) {
                i--
            }
            return i + 1
        }
        return cursor
    }

    internal fun findAllFractions(expr: String): List<FractionSpan> {
        val list = mutableListOf<FractionSpan>()
        var i = 0
        while (i < expr.length) {
            if (expr.startsWith("frac(", i)) {
                val openIdx = i + 4
                var depth = 1
                var commaIdx = -1
                var j = openIdx + 1
                while (j < expr.length && depth > 0) {
                    when (expr[j]) {
                        '(' -> depth++
                        ')' -> depth--
                        ',' -> if (depth == 1 && commaIdx == -1) commaIdx = j
                    }
                    if (depth > 0) j++
                }
                if (depth == 0 && commaIdx != -1) list.add(FractionSpan(i, openIdx, commaIdx, j))
            }
            i++
        }
        return list
    }

    internal fun findInnermostFraction(expr: String, cursor: Int): FractionSpan? =
        findAllFractions(expr).filter { cursor >= it.openParen + 1 && cursor <= it.closeParen }.minByOrNull { it.closeParen - it.start }

    internal fun findFractionByClose(expr: String, closeIdx: Int): FractionSpan? =
        findAllFractions(expr).firstOrNull { it.closeParen == closeIdx }

    internal fun findMatchingOpenParen(expr: String, closeIdx: Int): Int {
        var depth = 0
        for (i in closeIdx downTo 0) {
            if (expr[i] == ')') depth++
            else if (expr[i] == '(') {
                depth--
                if (depth == 0) return i
            }
        }
        return -1
    }
}

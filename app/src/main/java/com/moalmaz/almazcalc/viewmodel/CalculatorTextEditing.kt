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

/**
 * The outcome of a text edit. A null field means "keep the value the state already has",
 * so the ViewModel applies exactly the same changes as the original code did.
 */
internal data class EditPatch(
    val expression: String,
    val cursor: Int,
    val changed: Boolean = false,
    val justEvaluated: Boolean? = null,
    val isError: Boolean? = null,
    val isShift: Boolean? = null,
    val isAlpha: Boolean? = null,
    val formatMode: DisplayFormatMode? = null
)

/** Where a new token or fraction is written, and the cursor position inside that text. */
internal data class InsertBase(val expr: String, val cursor: Int)

internal object CalculatorTextEditing {
    internal val atomicTokens = listOf(
        "nthroot(", "randint(", "sinh⁻¹(", "cosh⁻¹(", "tanh⁻¹(",
        "sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "cot⁻¹(",
        "PreAns", "solve(", "floor(", "ceil(", "logb(", "log₂(",
        "sinh(", "cosh(", "tanh(", "d/dx(", "nPr(", "nCr(", "gcd(", "lcm(", "mod(",
        "sin(", "cos(", "tan(", "cot(", "csc(", "sec(", "log(", "abs(", "exp(",
        "pol(", "rec(", "min(", "max(", "rand()", "×10^",
        "Ans", "ln(", "√(", "∛(", "∫(", "Σ(", "Π(", "^("
    )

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

    /** Cursor one step to the left, jumping over whole tokens and fraction parts. */
    internal fun cursorLeft(expr: String, rawCursor: Int): EditPatch {
        val cur = rawCursor.coerceIn(0, expr.length)
        if (cur == 0) return EditPatch(expr, rawCursor)
        val frac = findInnermostFraction(expr, cur)
        if (frac != null) {
            if (cur == frac.openParen + 1) return EditPatch(expr, frac.start, justEvaluated = false)
            if (cur == frac.comma + 1) return EditPatch(expr, frac.comma, justEvaluated = false)
        }
        val before = expr.substring(0, cur)
        val matched = atomicTokens.firstOrNull { before.endsWith(it) }
        val next = if (matched != null) cur - matched.length else cur - 1
        return EditPatch(expr, next.coerceAtLeast(0), justEvaluated = false)
    }

    /** Cursor one step to the right, jumping over whole tokens and fraction parts. */
    internal fun cursorRight(expr: String, rawCursor: Int): EditPatch {
        val cur = rawCursor.coerceIn(0, expr.length)
        if (cur >= expr.length) return EditPatch(expr, rawCursor)
        if (expr.startsWith("frac(", cur)) return EditPatch(expr, cur + 5, justEvaluated = false)
        val frac = findInnermostFraction(expr, cur)
        if (frac != null && cur == frac.comma) return EditPatch(expr, frac.comma + 1, justEvaluated = false)
        val matched = atomicTokens.firstOrNull { expr.startsWith(it, cur) }
        val next = if (matched != null) cur + matched.length else cur + 1
        return EditPatch(expr, next.coerceAtMost(expr.length), justEvaluated = false)
    }

    /** Backspace: removes a whole token, a fraction part, or one character, with the same rules as before. */
    internal fun backspace(expr: String, rawCursor: Int): EditPatch {
        if (expr.isEmpty()) return EditPatch(expr, rawCursor, isShift = false, isAlpha = false)
        val cursor = rawCursor.coerceIn(0, expr.length)
        if (cursor == 0) return EditPatch(expr, rawCursor)

        val frac = findInnermostFraction(expr, cursor)
        if (frac != null) {
            if (cursor == frac.comma + 1) {
                val numStr = expr.substring(frac.openParen + 1, frac.comma)
                val denStr = expr.substring(frac.comma + 1, frac.closeParen)
                return if (denStr.isEmpty()) {
                    val newExpr = expr.substring(0, frac.start) + numStr + expr.substring(frac.closeParen + 1)
                    EditPatch(newExpr, frac.start + numStr.length, changed = true,
                        justEvaluated = false, isError = false, isShift = false, isAlpha = false)
                } else {
                    EditPatch(expr, frac.comma, justEvaluated = false)
                }
            }
            if (cursor == frac.openParen + 1) {
                val numStr = expr.substring(frac.openParen + 1, frac.comma)
                val denStr = expr.substring(frac.comma + 1, frac.closeParen)
                val replacement = if (numStr.isNotEmpty()) numStr else denStr
                val newExpr = expr.substring(0, frac.start) + replacement + expr.substring(frac.closeParen + 1)
                return EditPatch(newExpr, frac.start, changed = true,
                    justEvaluated = false, isError = false, isShift = false, isAlpha = false)
            }
        }

        if (cursor >= 2 && expr[cursor - 1] == ')') {
            val matchingOpen = findMatchingOpenParen(expr, cursor - 1)
            if (matchingOpen != -1) {
                if (matchingOpen == cursor - 2) {
                    var tokStart = matchingOpen
                    while (tokStart > 0 && (expr[tokStart - 1].isLetter() || expr[tokStart - 1] in setOf('√', '∛', '^', '∫', 'Σ', 'Π', '⁻', '¹', '₂'))) {
                        tokStart--
                    }
                    if (tokStart < matchingOpen) {
                        return EditPatch(expr.removeRange(tokStart, cursor), tokStart, changed = true,
                            justEvaluated = false, isError = false, isShift = false, isAlpha = false)
                    }
                }
                val fSpan = findFractionByClose(expr, cursor - 1)
                if (fSpan != null) {
                    val numStr = expr.substring(fSpan.openParen + 1, fSpan.comma)
                    val denStr = expr.substring(fSpan.comma + 1, fSpan.closeParen)
                    if (numStr.isEmpty() && denStr.isEmpty()) {
                        return EditPatch(expr.removeRange(fSpan.start, cursor), fSpan.start, changed = true)
                    }
                    return EditPatch(expr, fSpan.closeParen, justEvaluated = false)
                }
            }
        }

        val prefixBeforeCursor = expr.substring(0, cursor)
        val matchedToken = atomicTokens.firstOrNull { prefixBeforeCursor.endsWith(it) }
        val deleteLen = matchedToken?.length ?: 1
        val startDel = (cursor - deleteLen).coerceAtLeast(0)
        var endDel = cursor
        if (matchedToken != null && matchedToken.endsWith("(") && endDel < expr.length && expr[endDel] == ')') {
            endDel++
        }
        return EditPatch(expr.removeRange(startDel, endDel), startDel, changed = true,
            justEvaluated = false, isError = false, isShift = false, isAlpha = false,
            formatMode = DisplayFormatMode.DECIMAL)
    }

    /** Where a new token or fraction is written: after "Ans" when a result was just shown, empty after an error, otherwise at the cursor. */
    internal fun insertBase(expr: String, rawCursor: Int, justEvaluated: Boolean, isError: Boolean, ansWhenJustEvaluated: Boolean): InsertBase = when {
        justEvaluated && !isError -> if (ansWhenJustEvaluated) InsertBase("Ans", 3) else InsertBase("", 0)
        isError -> InsertBase("", 0)
        else -> InsertBase(expr, rawCursor.coerceIn(0, expr.length))
    }

    /** Wraps the number before the cursor in a fraction, or inserts an empty fraction. Returns the new text and cursor. */
    internal fun fractionInsertion(baseExpr: String, baseCursor: Int): Pair<String, Int> {
        val numStart = findPrecedingNumeratorStart(baseExpr, baseCursor)
        return if (numStart < baseCursor) {
            val inserted = "frac(" + baseExpr.substring(numStart, baseCursor) + ",)"
            Pair(baseExpr.substring(0, numStart) + inserted + baseExpr.substring(baseCursor), numStart + inserted.length - 1)
        } else {
            val inserted = "frac(,)"
            Pair(baseExpr.substring(0, baseCursor) + inserted + baseExpr.substring(baseCursor), baseCursor + 5)
        }
    }
}

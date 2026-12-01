package com.moalmaz.almazcalc.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.moalmaz.almazcalc.data.AppLanguage
import com.moalmaz.almazcalc.data.CalculatorStorage
import com.moalmaz.almazcalc.data.CalculatorStore
import com.moalmaz.almazcalc.data.HistoryItem
import com.moalmaz.almazcalc.data.UserSettings
import com.moalmaz.almazcalc.engine.AngleUnit
import com.moalmaz.almazcalc.engine.EvalResult
import com.moalmaz.almazcalc.engine.ExpressionEditor
import com.moalmaz.almazcalc.engine.MathEngine
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinId
import com.moalmaz.almazcalc.util.VibrationStrength
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

enum class DisplayFormatMode {
    DECIMAL,
    FRACTION,
    ENGINEERING,
    DMS,
    PRIME_FACTOR
}


data class SessionEntry(
    val id: Long,
    val expression: String,
    val result: String,
    val numericValue: Double?,
    val formatMode: DisplayFormatMode = DisplayFormatMode.DECIMAL
)

data class CalculatorUiState(
    val expression: String = "",
    val cursorIndex: Int = 0,
    val liveResult: String = "",
    val finalResult: String = "",
    val lastNumericValue: Double? = null,
    val isError: Boolean = false,
    val justEvaluated: Boolean = false,
    val isShift: Boolean = false,
    val isAlpha: Boolean = false,
    val isHyp: Boolean = false,
    val isSecond: Boolean = false,
    val isStoPending: Boolean = false,
    val isRclPending: Boolean = false,
    val formatMode: DisplayFormatMode = DisplayFormatMode.DECIMAL,
    val settings: UserSettings = UserSettings(),
    val sessionEntries: List<SessionEntry> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val historyNavIndex: Int = -1,
    val variables: Map<String, Double> = emptyMap(),
    val statusToast: String? = null
)

class CalculatorViewModel(
    private val storage: CalculatorStore,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default,
    scopeOverride: CoroutineScope? = null
) : ViewModel() {

    companion object {
        /** The ViewModel the app uses: SharedPreferences storage, real dispatchers, and the ViewModel scope. */
        fun factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalculatorViewModel(CalculatorStorage(application.applicationContext)) }
        }
    }

    private val scope: CoroutineScope = scopeOverride ?: viewModelScope
    private val initialHistory = storage.loadHistory()
    private val idGenerator = AtomicLong(
        maxOf(System.currentTimeMillis(), initialHistory.maxOfOrNull { it.id } ?: 0L)
    )
    private var liveEvalJob: Job? = null
    private var evalJob: Job? = null

    private val _uiState = MutableStateFlow(
        CalculatorUiState(
            settings = storage.loadSettings(),
            history = initialHistory,
            variables = storage.loadVariables()
        )
    )
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()


    private fun appendHistoryDedup(current: List<HistoryItem>, expr: String, result: String): List<HistoryItem> {
        val top = current.firstOrNull()
        if (top != null && top.expression == expr && top.result == result) return current
        val item = HistoryItem(nextHistoryId(), expr, result, System.currentTimeMillis())
        return (listOf(item) + current).take(100)
    }

    private fun archiveCurrentIfCompleted(state: CalculatorUiState): List<SessionEntry> {
        if (!state.justEvaluated || state.isError) return state.sessionEntries
        val expr = state.expression.trim()
        val res = state.finalResult.trim()
        if (expr.isEmpty() || res.isEmpty()) return state.sessionEntries
        val last = state.sessionEntries.lastOrNull()
        if (last != null && last.expression == expr && last.result == res) return state.sessionEntries
        val entry = SessionEntry(
            id = nextHistoryId(),
            expression = expr,
            result = res,
            numericValue = state.lastNumericValue,
            formatMode = state.formatMode
        )
        return (state.sessionEntries + entry).takeLast(30)
    }

    fun loadSessionEntry(entry: SessionEntry) {
        evalJob?.cancel()
        _uiState.update { state ->
            val archived = archiveCurrentIfCompleted(state).filterNot { it.id == entry.id }
            state.copy(
                sessionEntries = archived,
                expression = entry.expression,
                cursorIndex = entry.expression.length,
                justEvaluated = false,
                isError = false,
                formatMode = DisplayFormatMode.DECIMAL
            )
        }
        scheduleLiveRecompute()
    }

    fun removeSessionEntry(id: Long) {
        _uiState.update { state ->
            state.copy(sessionEntries = state.sessionEntries.filterNot { it.id == id })
        }
    }

    private fun nextHistoryId(): Long {
        val now = System.currentTimeMillis()
        while (true) {
            val prev = idGenerator.get()
            val next = if (now > prev) now else prev + 1L
            if (idGenerator.compareAndSet(prev, next)) return next
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(statusToast = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(statusToast = msg) }
    }

    // --- Direct Touch Cursor Placement ---
    fun setCursorIndex(index: Int) {
        _uiState.update { state ->
            val clamped = index.coerceIn(0, state.expression.length)
            state.copy(cursorIndex = clamped, justEvaluated = false, isError = false)
        }
    }

    fun pasteText(raw: String) {
        var cleaned = raw.trim()
            .replace(" ", "")
            .replace("\n", "")
            .replace("*", "×")
            .replace("/", "÷")
        cleaned = Regex("(\\d)([eE])([+-]?\\d+)").replace(cleaned) { m ->
            "${m.groupValues[1]}×10^${m.groupValues[3]}"
        }
        cleaned = cleaned.replace("-", "−")
        if (cleaned.isNotEmpty()) {
            insertToken(cleaned)
        }
    }

    /**
     * Safely inserts a complete numeric value (from Constants, Converter, RCL, or Solver)
     * wrapped in parentheses whenever needed so it NEVER concatenates with adjacent digits
     * (e.g. `2` then speed of light `c` -> `2(299792458)` = 599584916, not `2299792458`!).
     */
    fun insertValue(rawValue: String) {
        val cleaned = rawValue.trim()
        if (cleaned.isEmpty()) return
        val state = _uiState.value

        val effectiveExpr = if (state.justEvaluated || state.isError) "" else state.expression
        val effectiveCursor = if (state.justEvaluated || state.isError) 0 else state.cursorIndex.coerceIn(0, effectiveExpr.length)

        val prevChar = if (effectiveCursor > 0) effectiveExpr[effectiveCursor - 1] else null
        val nextChar = if (effectiveCursor < effectiveExpr.length) effectiveExpr[effectiveCursor] else null

        val prevIsFactor = prevChar != null && (
            prevChar.isDigit() || prevChar == '.' || prevChar == ')' ||
                prevChar.isLetter() || prevChar in setOf('π', '²', '³', '¹', '!', '%')
            )
        val nextIsDigitOrDot = nextChar != null && (nextChar.isDigit() || nextChar == '.')
        val isSignedOrSci = cleaned.startsWith("−") || cleaned.startsWith("-") || cleaned.contains("×10^")

        val tokenToInsert = if (prevIsFactor || nextIsDigitOrDot || (isSignedOrSci && prevChar != null)) {
            "($cleaned)"
        } else {
            cleaned
        }
        insertToken(tokenToInsert)
    }

    // --- Modifier toggles ---
    fun toggleShift() {
        _uiState.update {
            it.copy(isShift = !it.isShift, isAlpha = false, isStoPending = false, isRclPending = false)
        }
    }

    fun toggleAlpha() {
        _uiState.update {
            it.copy(isAlpha = !it.isAlpha, isShift = false, isStoPending = false, isRclPending = false)
        }
    }

    fun toggleHyp() {
        _uiState.update { it.copy(isHyp = !it.isHyp, isShift = false, isAlpha = false) }
    }

    fun clearModifiers() {
        _uiState.update {
            it.copy(isShift = false, isAlpha = false, isStoPending = false, isRclPending = false)
        }
    }

    fun toggleSecond() {
        _uiState.update { it.copy(isSecond = !it.isSecond, isShift = false, isAlpha = false) }
    }

    fun startSto() {
        _uiState.update {
            it.copy(
                isStoPending = true, isRclPending = false, isShift = false, isAlpha = false,
                statusToast = "STO → Tap A, B, C, D, E, F, X, Y, or M"
            )
        }
    }

    fun startRcl() {
        _uiState.update {
            it.copy(
                isRclPending = true, isStoPending = false, isShift = false, isAlpha = false,
                statusToast = "RCL → Tap A, B, C, D, E, F, X, Y, or M"
            )
        }
    }

    private fun resolveCurrentExpressionValue(state: CalculatorUiState): Double? {
        val expr = state.expression.trim()
        if (expr.isBlank()) return null
        if (state.justEvaluated && !state.isError && state.lastNumericValue != null) {
            return state.lastNumericValue
        }
        val polRec = MathEngine.evaluatePolarOrRect(expr, state.settings.angleUnit, state.variables)
        if (polRec != null) return polRec.second
        val r = if (expr.contains("=") && !expr.startsWith("solve(")) {
            MathEngine.solveEquation(expr, 1.0, state.settings.angleUnit, state.variables)
        } else {
            MathEngine.evaluate(expr, state.settings.angleUnit, state.variables)
        }
        return when (r) {
            is EvalResult.Success -> r.value
            is EvalResult.Error -> null
        }
    }

    fun handleVariableKey(varName: String) {
        val state = _uiState.value
        if (state.isStoPending) {
            val valueToStore = resolveCurrentExpressionValue(state)
            if (valueToStore != null) {
                val updated = state.variables.toMutableMap()
                updated[varName] = valueToStore
                storage.saveVariables(updated)
                _uiState.update {
                    it.copy(
                        variables = updated,
                        isStoPending = false,
                        statusToast = "$varName = ${MathEngine.formatDecimal(valueToStore, it.settings.precision)}"
                    )
                }
            } else {
                _uiState.update { it.copy(isStoPending = false, statusToast = "Nothing to store") }
            }
            return
        }

        if (state.isRclPending) {
            val stored = state.variables[varName] ?: 0.0
            _uiState.update { it.copy(isRclPending = false) }
            insertValue(MathEngine.formatForInput(stored, state.settings.precision))
            return
        }

        insertToken(varName)
    }

    fun memoryAdd(subtract: Boolean = false) {
        val state = _uiState.value
        val value = resolveCurrentExpressionValue(state)
        if (value == null) {
            _uiState.update { it.copy(isShift = false, isAlpha = false, statusToast = "Nothing to store in M") }
            return
        }
        val currentM = state.variables["M"] ?: 0.0
        val newM = if (subtract) currentM - value else currentM + value
        val updated = state.variables.toMutableMap()
        updated["M"] = newM
        storage.saveVariables(updated)
        _uiState.update {
            it.copy(
                variables = updated, isShift = false, isAlpha = false,
                statusToast = "M = ${MathEngine.formatDecimal(newM, it.settings.precision)}"
            )
        }
    }

    fun clearVariables() {
        storage.saveVariables(emptyMap())
        var shouldRecomputeLive = false
        _uiState.update { state ->
            if (state.justEvaluated) {
                state.copy(
                    variables = emptyMap(),
                    finalResult = "",
                    liveResult = "",
                    lastNumericValue = null,
                    justEvaluated = false,
                    isError = false,
                    formatMode = DisplayFormatMode.DECIMAL,
                    isShift = false, isAlpha = false,
                    isStoPending = false, isRclPending = false,
                    statusToast = "All variables cleared"
                )
            } else {
                shouldRecomputeLive = state.expression.isNotBlank()
                state.copy(
                    variables = emptyMap(), isShift = false, isAlpha = false,
                    isStoPending = false, isRclPending = false,
                    statusToast = "All variables cleared"
                )
            }
        }
        if (shouldRecomputeLive) scheduleLiveRecompute()
    }

    // --- Smart Fraction Insertion ---
    fun insertFraction() {
        evalJob?.cancel()
        _uiState.update { state ->
            val updatedSession = archiveCurrentIfCompleted(state)
            val base = CalculatorTextEditing.insertBase(state.expression, state.cursorIndex, state.justEvaluated, state.isError, ansWhenJustEvaluated = true)
            val (newExpr, newCursor) = CalculatorTextEditing.fractionInsertion(base.expr, base.cursor)
            state.copy(
                sessionEntries = updatedSession,
                expression = newExpr, cursorIndex = newCursor,
                justEvaluated = false, isError = false,
                isShift = false, isAlpha = false, isHyp = false,
                isStoPending = false, isRclPending = false,
                formatMode = DisplayFormatMode.DECIMAL, historyNavIndex = -1
            )
        }
        scheduleLiveRecompute()
    }

    fun insertToken(token: String, cursorOffsetFromEnd: Int = 0) {
        evalJob?.cancel()
        _uiState.update { state ->
            val updatedSession = archiveCurrentIfCompleted(state)
            val isBinaryOp = token in setOf("+", "−", "×", "÷", "×10^", "^()", "^(", "^", "²", "³", "⁻¹", "!", "%")
            val base = CalculatorTextEditing.insertBase(state.expression, state.cursorIndex, state.justEvaluated, state.isError, isBinaryOp)
            val (newExpr, newCursor) = ExpressionEditor.insert(base.expr, base.cursor, token, cursorOffsetFromEnd)

            state.copy(
                sessionEntries = updatedSession,
                expression = newExpr, cursorIndex = newCursor,
                justEvaluated = false, isError = false,
                isShift = false, isAlpha = false, isHyp = false,
                isStoPending = false, isRclPending = false,
                formatMode = DisplayFormatMode.DECIMAL, historyNavIndex = -1
            )
        }
        scheduleLiveRecompute()
    }

    // --- Surgical Backspace ---
    fun backspace() {
        evalJob?.cancel()
        var changedExpr = false
        _uiState.update { state ->
            val p = CalculatorTextEditing.backspace(state.expression, state.cursorIndex)
            if (p.changed) changedExpr = true
            state.copy(
                expression = p.expression, cursorIndex = p.cursor,
                justEvaluated = p.justEvaluated ?: state.justEvaluated,
                isError = p.isError ?: state.isError,
                isShift = p.isShift ?: state.isShift,
                isAlpha = p.isAlpha ?: state.isAlpha,
                formatMode = p.formatMode ?: state.formatMode
            )
        }
        if (changedExpr) scheduleLiveRecompute()
    }

    fun clearExpression() {
        liveEvalJob?.cancel()
        evalJob?.cancel()
        _uiState.update { state ->
            val clearSessionToo = state.expression.isEmpty()
            state.copy(
                sessionEntries = if (clearSessionToo) emptyList() else state.sessionEntries,
                expression = "", cursorIndex = 0, liveResult = "", finalResult = "",
                lastNumericValue = null,
                isError = false, justEvaluated = false, isShift = false, isAlpha = false,
                isHyp = false, isStoPending = false, isRclPending = false,
                formatMode = DisplayFormatMode.DECIMAL, historyNavIndex = -1
            )
        }
    }

    fun clearAll() {
        liveEvalJob?.cancel()
        evalJob?.cancel()
        _uiState.update {
            it.copy(
                sessionEntries = emptyList(),
                expression = "", cursorIndex = 0, liveResult = "", finalResult = "",
                lastNumericValue = null,
                isError = false, justEvaluated = false, isShift = false, isAlpha = false,
                isHyp = false, isStoPending = false, isRclPending = false,
                formatMode = DisplayFormatMode.DECIMAL, historyNavIndex = -1
            )
        }
        clearVariables()
    }

    // --- D-Pad Navigation ---
    fun moveCursorLeft() {
        _uiState.update { state ->
            val p = CalculatorTextEditing.cursorLeft(state.expression, state.cursorIndex)
            state.copy(cursorIndex = p.cursor, justEvaluated = p.justEvaluated ?: state.justEvaluated)
        }
    }

    fun moveCursorRight() {
        _uiState.update { state ->
            val p = CalculatorTextEditing.cursorRight(state.expression, state.cursorIndex)
            state.copy(cursorIndex = p.cursor, justEvaluated = p.justEvaluated ?: state.justEvaluated)
        }
    }

    fun navigateUpOrNumerator() {
        var loadedHistory = false
        _uiState.update { state ->
            val frac = CalculatorTextEditing.findInnermostFraction(state.expression, state.cursorIndex)
            if (frac != null && state.cursorIndex > frac.comma && state.cursorIndex <= frac.closeParen) {
                return@update state.copy(cursorIndex = frac.comma, justEvaluated = false)
            }
            if (state.history.isEmpty()) return@update state
            val nextIdx = (state.historyNavIndex + 1).coerceAtMost(state.history.lastIndex)
            val item = state.history[nextIdx]
            loadedHistory = true
            state.copy(
                expression = item.expression, cursorIndex = item.expression.length,
                historyNavIndex = nextIdx, justEvaluated = false, isError = false
            )
        }
        if (loadedHistory) scheduleLiveRecompute()
    }

    fun navigateDownOrDenominator() {
        var loadedHistory = false
        _uiState.update { state ->
            val frac = CalculatorTextEditing.findInnermostFraction(state.expression, state.cursorIndex)
            if (frac != null && state.cursorIndex >= frac.openParen + 1 && state.cursorIndex <= frac.comma) {
                return@update state.copy(cursorIndex = frac.closeParen, justEvaluated = false)
            }
            if (state.history.isEmpty() || state.historyNavIndex <= 0) {
                return@update state.copy(historyNavIndex = -1)
            }
            val nextIdx = state.historyNavIndex - 1
            val item = state.history[nextIdx]
            loadedHistory = true
            state.copy(
                expression = item.expression, cursorIndex = item.expression.length,
                historyNavIndex = nextIdx, justEvaluated = false, isError = false
            )
        }
        if (loadedHistory) scheduleLiveRecompute()
    }

    // --- Evaluation & Formatting (runs off-main-thread for safety) ---
    fun evaluateExpression() {
        if (evalJob?.isActive == true) return
        val state = _uiState.value
        val expr = state.expression.trim()
        if (expr.isEmpty()) return

        liveEvalJob?.cancel()
        evalJob = scope.launch {
            val polRec = withContext(workDispatcher) {
                MathEngine.evaluatePolarOrRect(expr, state.settings.angleUnit, state.variables)
            }
            if (_uiState.value.expression.trim() != expr) return@launch
            if (polRec != null) {
                val (isPol, v1, v2) = polRec
                val f1 = MathEngine.formatDecimal(v1, 8, grouped = false)
                val f2 = MathEngine.formatDecimal(v2, 8, grouped = false)
                val formatted = if (isPol) {
                    "r=$f1, θ=$f2${state.settings.angleUnit.symbol}"
                } else {
                    "x=$f1, y=$f2"
                }
                val updatedVars = state.variables.toMutableMap()
                updatedVars["Ans"]?.let { prev -> updatedVars["PreAns"] = prev }
                updatedVars["Ans"] = v1
                updatedVars["X"] = v1
                updatedVars["Y"] = v2
                storage.saveVariables(updatedVars)

                val newHistory = appendHistoryDedup(_uiState.value.history, expr, formatted)
                storage.saveHistory(newHistory)

                _uiState.update {
                    it.copy(
                        finalResult = formatted, liveResult = formatted, lastNumericValue = v1,
                        isError = false, justEvaluated = true, isShift = false, isAlpha = false, isHyp = false,
                        formatMode = DisplayFormatMode.DECIMAL, variables = updatedVars, history = newHistory, historyNavIndex = -1,
                        statusToast = "Stored in X & Y"
                    )
                }
                return@launch
            }

            val evalResult = withContext(workDispatcher) {
                val cancelledCheck = { !coroutineContext.isActive }
                if (expr.contains("=") && !expr.startsWith("solve(")) {
                    MathEngine.solveEquation(expr, 1.0, state.settings.angleUnit, state.variables, cancelledCheck)
                } else {
                    MathEngine.evaluate(expr, state.settings.angleUnit, state.variables, cancelledCheck)
                }
            }
            if (!isActive) return@launch
            if (_uiState.value.expression.trim() != expr) return@launch

            when (evalResult) {
                is EvalResult.Success -> {
                    val formatted = MathEngine.formatDecimal(evalResult.value, state.settings.precision, grouped = state.settings.digitGrouping)
                    val plainFormatted = MathEngine.formatDecimal(evalResult.value, state.settings.precision, grouped = false)
                    val updatedVars = state.variables.toMutableMap()
                    updatedVars["Ans"]?.let { prev -> updatedVars["PreAns"] = prev }
                    updatedVars["Ans"] = evalResult.value
                    storage.saveVariables(updatedVars)

                    val newHistory = appendHistoryDedup(_uiState.value.history, expr, plainFormatted)
                    storage.saveHistory(newHistory)

                    _uiState.update {
                        it.copy(
                            finalResult = formatted, liveResult = formatted, lastNumericValue = evalResult.value,
                            isError = false, justEvaluated = true, isShift = false, isAlpha = false, isHyp = false,
                            formatMode = DisplayFormatMode.DECIMAL, variables = updatedVars, history = newHistory, historyNavIndex = -1
                        )
                    }
                }
                is EvalResult.Error -> {
                    _uiState.update {
                        it.copy(
                            finalResult = evalResult.message, lastNumericValue = null,
                            isError = true, justEvaluated = true, isShift = false, isAlpha = false
                        )
                    }
                }
            }
        }
    }

    fun solveCurrentExpression() {
        if (evalJob?.isActive == true) return
        val state = _uiState.value
        val expr = state.expression.trim()
        if (expr.isEmpty()) {
            insertToken("solve(,1)", cursorOffsetFromEnd = 3)
            return
        }
        liveEvalJob?.cancel()
        evalJob = scope.launch {
            val res = withContext(workDispatcher) {
                MathEngine.solveEquation(expr, 1.0, state.settings.angleUnit, state.variables) { !coroutineContext.isActive }
            }
            if (!isActive) return@launch
            if (_uiState.value.expression.trim() != expr) return@launch
            when (res) {
                is EvalResult.Success -> {
                    val formatted = "x = ${MathEngine.formatDecimal(res.value, state.settings.precision, grouped = state.settings.digitGrouping)}"
                    val plainResult = "x = ${MathEngine.formatDecimal(res.value, state.settings.precision, grouped = false)}"
                    val updatedVars = state.variables.toMutableMap().apply {
                        get("Ans")?.let { prev -> put("PreAns", prev) }
                        put("X", res.value)
                        put("Ans", res.value)
                    }
                    storage.saveVariables(updatedVars)

                    val newHistory = appendHistoryDedup(_uiState.value.history, expr, plainResult)
                    storage.saveHistory(newHistory)

                    _uiState.update {
                        it.copy(
                            finalResult = formatted, liveResult = formatted, lastNumericValue = res.value,
                            isError = false, justEvaluated = true, isShift = false, isAlpha = false,
                            variables = updatedVars, history = newHistory, historyNavIndex = -1
                        )
                    }
                }
                is EvalResult.Error -> {
                    _uiState.update {
                        it.copy(finalResult = res.message, lastNumericValue = null, isError = true, isShift = false, isAlpha = false)
                    }
                }
            }
        }
    }

    fun toggleFractionFormat() {
        _uiState.update { state ->
            val value = state.lastNumericValue ?: return@update state
            if (state.formatMode == DisplayFormatMode.FRACTION) {
                val dec = MathEngine.formatDecimal(value, state.settings.precision, grouped = state.settings.digitGrouping)
                state.copy(formatMode = DisplayFormatMode.DECIMAL, finalResult = dec, liveResult = dec)
            } else {
                val frac = MathEngine.toExactFraction(value)
                if (frac != null) state.copy(formatMode = DisplayFormatMode.FRACTION, finalResult = frac, liveResult = frac)
                else state.copy(statusToast = "Exact fraction not available")
            }
        }
    }

    fun toggleEngineeringFormat() {
        _uiState.update { state ->
            val value = state.lastNumericValue ?: return@update state
            if (state.formatMode == DisplayFormatMode.ENGINEERING) {
                val dec = MathEngine.formatDecimal(value, state.settings.precision, grouped = state.settings.digitGrouping)
                state.copy(formatMode = DisplayFormatMode.DECIMAL, finalResult = dec, liveResult = dec)
            } else {
                val eng = MathEngine.toEngineering(value, state.settings.precision)
                state.copy(formatMode = DisplayFormatMode.ENGINEERING, finalResult = eng, liveResult = eng)
            }
        }
    }

    fun toggleDmsFormat() {
        _uiState.update { state ->
            val value = state.lastNumericValue ?: return@update state
            if (state.formatMode == DisplayFormatMode.DMS) {
                val dec = MathEngine.formatDecimal(value, state.settings.precision, grouped = state.settings.digitGrouping)
                state.copy(formatMode = DisplayFormatMode.DECIMAL, finalResult = dec, liveResult = dec)
            } else {
                val dms = MathEngine.toDms(value)
                state.copy(formatMode = DisplayFormatMode.DMS, finalResult = dms, liveResult = dms)
            }
        }
    }

    fun applyPrimeFactorization() {
        _uiState.update { state ->
            val value = state.lastNumericValue ?: return@update state.copy(isShift = false)
            if (abs(value - kotlin.math.floor(value)) < 1e-9 && value >= 2.0) {
                val factored = MathEngine.primeFactorize(value)
                state.copy(formatMode = DisplayFormatMode.PRIME_FACTOR, finalResult = factored, liveResult = factored, isShift = false)
            } else {
                state.copy(isShift = false, statusToast = "FACT requires integer ≥ 2")
            }
        }
    }

    private fun scheduleLiveRecompute() {
        liveEvalJob?.cancel()
        val snap = _uiState.value
        val expr = snap.expression
        if (expr.isBlank()) {
            _uiState.update { it.copy(liveResult = "", finalResult = "", lastNumericValue = null) }
            return
        }
        val settings = snap.settings
        val vars = snap.variables
        liveEvalJob = scope.launch {
            val outcome: Pair<String, Double?> = withContext(workDispatcher) {
                val cancelledCheck = { !coroutineContext.isActive }
                val polRec = MathEngine.evaluatePolarOrRect(expr, settings.angleUnit, vars)
                if (polRec != null) {
                    val (isPol, v1, v2) = polRec
                    val f1 = MathEngine.formatDecimal(v1, 6, grouped = false)
                    val f2 = MathEngine.formatDecimal(v2, 6, grouped = false)
                    val formatted = if (isPol) "r=$f1, θ=$f2${settings.angleUnit.symbol}" else "x=$f1, y=$f2"
                    formatted to v1
                } else {
                    when (val r = MathEngine.evaluate(expr, settings.angleUnit, vars, cancelledCheck)) {
                        is EvalResult.Success -> {
                            MathEngine.formatDecimal(r.value, settings.precision, grouped = settings.digitGrouping) to r.value
                        }
                        is EvalResult.Error -> "" to null
                    }
                }
            }
            if (!isActive) return@launch
            _uiState.update { cur ->
                if (cur.expression != expr || cur.justEvaluated) return@update cur
                cur.copy(liveResult = outcome.first, lastNumericValue = outcome.second)
            }
        }
    }

    fun useHistoryExpression(item: HistoryItem) {
        evalJob?.cancel()
        _uiState.update { state ->
            state.copy(expression = item.expression, cursorIndex = item.expression.length, justEvaluated = false, isError = false)
        }
        scheduleLiveRecompute()
    }

    fun clearHistory() {
        storage.saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList(), historyNavIndex = -1) }
    }

    fun cycleAngleUnit() = updateSettings(recomputeLive = true) { it.copy(angleUnit = it.angleUnit.next()) }
    fun setAngleUnit(unit: AngleUnit) = updateSettings(recomputeLive = true) { it.copy(angleUnit = unit) }
    fun setSkin(skin: CalculatorSkinId) = updateSettings { it.copy(skin = skin) }
    fun setLanguage(lang: AppLanguage) = updateSettings { it.copy(language = lang) }
    fun setHapticEnabled(enabled: Boolean) = updateSettings { it.copy(hapticEnabled = enabled) }
    fun setVibrationStrength(strength: VibrationStrength) = updateSettings { it.copy(vibrationStrength = strength) }
    fun setKeepScreenOn(enabled: Boolean) = updateSettings { it.copy(keepScreenOn = enabled) }
    fun setDigitGrouping(enabled: Boolean) = updateSettings(reformatDisplayed = true) { it.copy(digitGrouping = enabled) }

    private fun updateSettings(
        reformatDisplayed: Boolean = false,
        recomputeLive: Boolean = false,
        transform: (UserSettings) -> UserSettings
    ) {
        var savedSettings: UserSettings? = null
        var shouldRecomputeLive = false
        _uiState.update { state ->
            val next = transform(state.settings)
            savedSettings = next
            shouldRecomputeLive = recomputeLive && !state.justEvaluated && state.expression.isNotBlank()
            if (reformatDisplayed && !state.isError && state.formatMode == DisplayFormatMode.DECIMAL && state.lastNumericValue != null) {
                val v = state.lastNumericValue
                val currentDisplay = if (state.justEvaluated) state.finalResult else state.liveResult
                val isPlainNumber = currentDisplay.isNotEmpty() &&
                    !currentDisplay.contains("=") && !currentDisplay.contains(",")
                if (isPlainNumber) {
                    val reformatted = MathEngine.formatDecimal(v, next.precision, grouped = next.digitGrouping)
                    state.copy(
                        settings = next,
                        liveResult = reformatted,
                        finalResult = if (state.justEvaluated) reformatted else state.finalResult
                    )
                } else {
                    state.copy(settings = next)
                }
            } else {
                state.copy(settings = next)
            }
        }
        savedSettings?.let { storage.saveSettings(it) }
        if (shouldRecomputeLive) scheduleLiveRecompute()
    }
}

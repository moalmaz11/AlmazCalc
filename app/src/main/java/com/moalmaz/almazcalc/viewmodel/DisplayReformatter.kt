package com.moalmaz.almazcalc.viewmodel

import com.moalmaz.almazcalc.data.UserSettings
import com.moalmaz.almazcalc.engine.MathEngine

/**
 * Pure reformat step used by CalculatorViewModel.updateSettings.
 * Re-renders a plain decimal result with the new precision and grouping.
 * Has no side effects: no storage, no coroutines, no state flow.
 */
internal fun reformatForDisplay(
    state: CalculatorUiState,
    next: UserSettings,
    reformatDisplayed: Boolean
): CalculatorUiState {
    val v = state.lastNumericValue
    if (!reformatDisplayed || state.isError || state.formatMode != DisplayFormatMode.DECIMAL || v == null) {
        return state.copy(settings = next)
    }
    val currentDisplay = if (state.justEvaluated) state.finalResult else state.liveResult
    val isPlainNumber = currentDisplay.isNotEmpty() &&
        !currentDisplay.contains("=") && !currentDisplay.contains(",")
    if (!isPlainNumber) return state.copy(settings = next)

    val reformatted = MathEngine.formatDecimal(v, next.precision, grouped = next.digitGrouping)
    return state.copy(
        settings = next,
        liveResult = reformatted,
        finalResult = if (state.justEvaluated) reformatted else state.finalResult
    )
}

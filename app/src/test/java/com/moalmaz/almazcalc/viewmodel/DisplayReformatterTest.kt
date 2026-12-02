package com.moalmaz.almazcalc.viewmodel

import com.moalmaz.almazcalc.data.UserSettings
import com.moalmaz.almazcalc.engine.MathEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayReformatterTest {

    private val base = CalculatorUiState().copy(
        liveResult = "1234.5",
        finalResult = "",
        lastNumericValue = 1234.5,
        justEvaluated = false,
        isError = false,
        formatMode = DisplayFormatMode.DECIMAL
    )

    private val next = UserSettings().copy(precision = 10, digitGrouping = true)

    @Test
    fun reformatsPlainDecimalWithNewPrecisionAndGrouping() {
        val result = reformatForDisplay(base, next, reformatDisplayed = true)
        val expected = MathEngine.formatDecimal(1234.5, next.precision, grouped = true)
        assertEquals(expected, result.liveResult)
        assertEquals(next, result.settings)
    }

    @Test
    fun errorStateKeepsDisplayButSavesSettings() {
        val state = base.copy(isError = true, liveResult = "Error")
        val result = reformatForDisplay(state, next, reformatDisplayed = true)
        assertEquals("Error", result.liveResult)
        assertEquals(next, result.settings)
    }

    @Test
    fun nonDecimalModeKeepsDisplayButSavesSettings() {
        val state = base.copy(formatMode = DisplayFormatMode.FRACTION)
        val result = reformatForDisplay(state, next, reformatDisplayed = true)
        assertEquals("1234.5", result.liveResult)
        assertEquals(next, result.settings)
    }

    @Test
    fun flagFalseKeepsDisplayButSavesSettings() {
        val result = reformatForDisplay(base, next, reformatDisplayed = false)
        assertEquals("1234.5", result.liveResult)
        assertEquals(next, result.settings)
    }
}

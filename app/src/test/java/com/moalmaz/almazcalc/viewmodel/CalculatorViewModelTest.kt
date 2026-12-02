package com.moalmaz.almazcalc.viewmodel

import kotlinx.coroutines.test.advanceUntilIdle
import com.moalmaz.almazcalc.data.CalculatorStore
import com.moalmaz.almazcalc.data.HistoryItem
import com.moalmaz.almazcalc.data.UserSettings
import com.moalmaz.almazcalc.engine.AngleUnit
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory store, so the ViewModel can be tested without Android. */
class FakeCalculatorStore(
    initialSettings: UserSettings = UserSettings(),
    initialHistory: List<HistoryItem> = emptyList(),
    initialVariables: Map<String, Double> = emptyMap()
) : CalculatorStore {
    private var currentSettings = initialSettings
    private var currentHistory = initialHistory
    private var currentVariables = initialVariables

    var savedSettings: UserSettings? = null
    var savedHistory: List<HistoryItem>? = null
    var savedVariables: Map<String, Double>? = null

    override fun loadSettings(): UserSettings = currentSettings
    override fun saveSettings(settings: UserSettings) {
        currentSettings = settings
        savedSettings = settings
    }
    override fun loadHistory(): List<HistoryItem> = currentHistory
    override fun saveHistory(items: List<HistoryItem>) {
        currentHistory = items
        savedHistory = items
    }
    override fun loadVariables(): Map<String, Double> = currentVariables
    override fun saveVariables(vars: Map<String, Double>) {
        currentVariables = vars
        savedVariables = vars
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CalculatorViewModelTest {

    private fun TestScope.newViewModel(store: FakeCalculatorStore): CalculatorViewModel =
        CalculatorViewModel(
            store,
            workDispatcher = StandardTestDispatcher(testScheduler),
            scopeOverride = this
        )

    @Test
    fun testInitLoadsSettingsHistoryAndVariablesFromTheStore() = runTest {
        val store = FakeCalculatorStore(
            initialSettings = UserSettings(angleUnit = AngleUnit.RAD),
            initialHistory = listOf(HistoryItem(1L, "2+2", "4", 0L)),
            initialVariables = mapOf("A" to 5.0)
        )
        val vm = newViewModel(store)
        assertEquals(AngleUnit.RAD, vm.uiState.value.settings.angleUnit)
        assertEquals(1, vm.uiState.value.history.size)
        assertEquals(mapOf("A" to 5.0), vm.uiState.value.variables)
    }

    @Test
    fun testTypingDigitsBuildsTheExpression() = runTest {
        val vm = newViewModel(FakeCalculatorStore())
        vm.insertToken("1")
        vm.insertToken("2")
        advanceUntilIdle()
        assertEquals("12", vm.uiState.value.expression)
        assertEquals(2, vm.uiState.value.cursorIndex)
    }

    @Test
    fun testLivePreviewShowsTheResultWhileTyping() = runTest {
        val vm = newViewModel(FakeCalculatorStore())
        vm.insertToken("2")
        vm.insertToken("+")
        vm.insertToken("3")
        advanceUntilIdle()
        assertEquals("5", vm.uiState.value.liveResult)
    }

    @Test
    fun testBackspaceRemovesTheLastCharacter() = runTest {
        val vm = newViewModel(FakeCalculatorStore())
        vm.insertToken("1")
        vm.insertToken("2")
        vm.backspace()
        advanceUntilIdle()
        assertEquals("1", vm.uiState.value.expression)
        assertEquals(1, vm.uiState.value.cursorIndex)
    }

    @Test
    fun testFractionWrapsTheNumberBeforeTheCursor() = runTest {
        val vm = newViewModel(FakeCalculatorStore())
        vm.insertToken("1")
        vm.insertToken("2")
        vm.insertFraction()
        advanceUntilIdle()
        assertEquals("frac(12,)", vm.uiState.value.expression)
        assertEquals(8, vm.uiState.value.cursorIndex)
    }

    @Test
    fun testClearAllResetsTheExpression() = runTest {
        val vm = newViewModel(FakeCalculatorStore())
        vm.insertToken("7")
        vm.clearAll()
        advanceUntilIdle()
        assertEquals("", vm.uiState.value.expression)
        assertEquals(0, vm.uiState.value.cursorIndex)
        assertEquals("", vm.uiState.value.liveResult)
    }

    @Test
    fun testClearHistorySavesAnEmptyHistory() = runTest {
        val store = FakeCalculatorStore(initialHistory = listOf(HistoryItem(1L, "2+2", "4", 0L)))
        val vm = newViewModel(store)
        vm.clearHistory()
        advanceUntilIdle()
        assertEquals(emptyList<HistoryItem>(), store.savedHistory)
        assertTrue(vm.uiState.value.history.isEmpty())
    }

    @Test
    fun testSetAngleUnitUpdatesTheStateAndSavesIt() = runTest {
        val store = FakeCalculatorStore()
        val vm = newViewModel(store)
        vm.setAngleUnit(AngleUnit.RAD)
        advanceUntilIdle()
        assertEquals(AngleUnit.RAD, vm.uiState.value.settings.angleUnit)
        assertEquals(AngleUnit.RAD, store.savedSettings?.angleUnit)
    }

    @Test
    fun testCycleAngleUnitChangesTheUnit() = runTest {
        val vm = newViewModel(FakeCalculatorStore())
        val before = vm.uiState.value.settings.angleUnit
        vm.cycleAngleUnit()
        advanceUntilIdle()
        assertNotEquals(before, vm.uiState.value.settings.angleUnit)
    }

    @Test
    fun testSetSkinPersistsTheChoice() = runTest {
        val store = FakeCalculatorStore()
        val vm = newViewModel(store)
        val chosen = CalculatorSkinId.values().first { it != CalculatorSkinId.AMOLED_PRO }
        vm.setSkin(chosen)
        advanceUntilIdle()
        assertEquals(chosen, vm.uiState.value.settings.skin)
        assertEquals(chosen, store.savedSettings?.skin)
    }
}

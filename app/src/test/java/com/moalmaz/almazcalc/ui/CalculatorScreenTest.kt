package com.moalmaz.almazcalc.ui

import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.performClick
import com.moalmaz.almazcalc.AlmazCalcRoot
import com.moalmaz.almazcalc.data.CalculatorStore
import com.moalmaz.almazcalc.data.HistoryItem
import com.moalmaz.almazcalc.data.UserSettings
import com.moalmaz.almazcalc.viewmodel.CalculatorViewModel
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class InMemoryCalculatorStore : CalculatorStore {
    override fun loadSettings(): UserSettings = UserSettings()
    override fun saveSettings(settings: UserSettings) {}
    override fun loadHistory(): List<HistoryItem> = emptyList()
    override fun saveHistory(items: List<HistoryItem>) {}
    override fun loadVariables(): Map<String, Double> = emptyMap()
    override fun saveVariables(vars: Map<String, Double>) {}
}

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalculatorScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun key(label: String) =
        composeRule.onAllNodes(hasText(label) and hasClickAction()).onFirst()

    private fun launchScreen() {
        val vm = CalculatorViewModel(InMemoryCalculatorStore(), workDispatcher = Dispatchers.Unconfined)
        composeRule.setContent { AlmazCalcRoot(vm = vm) }
    }

    @Test
    fun keypadKeysAreShownOnLaunch() {
        launchScreen()
        key("2").assertExists()
        key("+").assertExists()
        key("=").assertExists()
    }

    @Test
    fun twoPlusThreeEqualsFiveIsShownOnScreen() {
        launchScreen()
        key("2").performClick()
        key("+").performClick()
        key("3").performClick()
        key("=").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("5") and hasClickAction().not(), timeoutMillis = 5_000)
        composeRule.onAllNodes(hasText("5") and hasClickAction().not()).onFirst().assertExists()
    }
}

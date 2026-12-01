package com.moalmaz.almazcalc.data

/** Persistence used by the calculator. CalculatorStorage is the Android implementation; tests use a fake. */
interface CalculatorStore {
    fun loadSettings(): UserSettings
    fun saveSettings(settings: UserSettings)
    fun loadHistory(): List<HistoryItem>
    fun saveHistory(items: List<HistoryItem>)
    fun loadVariables(): Map<String, Double>
    fun saveVariables(vars: Map<String, Double>)
}

package com.moalmaz.almazcalc.data

import android.content.Context
import com.moalmaz.almazcalc.engine.AngleUnit
import com.moalmaz.almazcalc.engine.MathEngine
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinId
import com.moalmaz.almazcalc.util.VibrationStrength
import org.json.JSONArray
import org.json.JSONObject

data class HistoryItem(
    val id: Long,
    val expression: String,
    val result: String,
    val timestamp: Long
)

data class UserSettings(
    val skin: CalculatorSkinId = CalculatorSkinId.AMOLED_PRO,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val precision: Int = MathEngine.MAX_PRECISION,
    val hapticEnabled: Boolean = true,
    val vibrationStrength: VibrationStrength = VibrationStrength.MEDIUM,
    val keepScreenOn: Boolean = false,
    val digitGrouping: Boolean = true
)

class CalculatorStorage(context: Context) : CalculatorStore {
    private val prefs = context.getSharedPreferences("almaz_calc_prefs", Context.MODE_PRIVATE)

    override fun loadSettings(): UserSettings {
        val skinName = prefs.getString("skin", CalculatorSkinId.AMOLED_PRO.name)
        val langCode = prefs.getString("lang", AppLanguage.ENGLISH.code)
        val angleName = prefs.getString("angle", AngleUnit.DEG.name)
        val vibName = prefs.getString("vib_strength", VibrationStrength.MEDIUM.name)

        return UserSettings(
            skin = CalculatorSkinId.entries.find { it.name == skinName } ?: CalculatorSkinId.AMOLED_PRO,
            language = AppLanguage.entries.find { it.code == langCode } ?: AppLanguage.ENGLISH,
            angleUnit = AngleUnit.entries.find { it.name == angleName } ?: AngleUnit.DEG,
            precision = MathEngine.MAX_PRECISION,
            hapticEnabled = prefs.getBoolean("haptic", true),
            vibrationStrength = VibrationStrength.entries.find { it.name == vibName } ?: VibrationStrength.MEDIUM,
            keepScreenOn = prefs.getBoolean("keep_screen_on", false),
            digitGrouping = prefs.getBoolean("digit_grouping", true)
        )
    }

    override fun saveSettings(settings: UserSettings) {
        prefs.edit()
            .putString("skin", settings.skin.name)
            .putString("lang", settings.language.code)
            .putString("angle", settings.angleUnit.name)
            .putBoolean("haptic", settings.hapticEnabled)
            .putString("vib_strength", settings.vibrationStrength.name)
            .putBoolean("keep_screen_on", settings.keepScreenOn)
            .putBoolean("digit_grouping", settings.digitGrouping)
            .apply()
    }

    override fun loadHistory(): List<HistoryItem> {
        val raw = prefs.getString("history_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        HistoryItem(
                            id = obj.optLong("id", i.toLong()),
                            expression = obj.optString("expr", ""),
                            result = obj.optString("res", ""),
                            timestamp = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    override fun saveHistory(items: List<HistoryItem>) {
        val arr = JSONArray()
        items.take(100).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("expr", item.expression)
                    put("res", item.result)
                    put("ts", item.timestamp)
                }
            )
        }
        prefs.edit().putString("history_json", arr.toString()).apply()
    }

    override fun loadVariables(): Map<String, Double> {
        val raw = prefs.getString("vars_json", "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optDouble(k, 0.0)
            }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }

    override fun saveVariables(vars: Map<String, Double>) {
        val obj = JSONObject()
        vars.forEach { (k, v) ->
            if (!v.isNaN() && !v.isInfinite()) obj.put(k, v)
        }
        prefs.edit().putString("vars_json", obj.toString()).apply()
    }
}

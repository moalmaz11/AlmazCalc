package com.moalmaz.almazcalc.data

/**
 * Arabic text for the engine's error messages.
 *
 * The engine keeps stable English keys (the unit tests check them), and the UI translates them here.
 * A message that is not listed is shown unchanged, so no error is ever hidden.
 */
object EngineErrorText {
    private val arabicTexts: Map<String, String> = mapOf(
        "Math Error" to "خطأ رياضي",
        "Domain Error" to "خارج نطاق الدالة",
        "Division by Zero" to "القسمة على صفر",
        "Divergent / ∞" to "متباعد / ∞",
        "Did Not Converge" to "لا يتقارب",
        "Overflow / ∞" to "تجاوز / ∞",
        "Cancelled" to "تم الإلغاء",
        "Syntax Error" to "خطأ في الصياغة",
        "Incomplete" to "تعبير غير مكتمل",
        "Empty" to "فارغ",
        "Invalid Number" to "رقم غير صالح",
        "Missing ')'" to "ينقص ')'",
        "Expected '('" to "متوقع '('",
        "Missing Args" to "معاملات ناقصة",
        "Missing Arguments" to "معاملات ناقصة",
        "Unknown Function" to "دالة غير معروفة",
        "Unknown function" to "دالة غير معروفة",
        "Range too large" to "المدى كبير جداً",
        "σ must be > 0" to "يجب أن تكون σ أكبر من 0",
        "Not Differentiable" to "غير قابلة للاشتقاق",
        "Expression Too Deep" to "التعبير متداخل أكثر من اللازم",
        "Computation Too Large" to "الحساب كبير جداً",
        "No Real Root Found" to "لا يوجد جذر حقيقي",
        "Invalid Equation" to "معادلة غير صالحة",
        "Integers Only" to "أعداد صحيحة فقط",
    )

    fun localize(raw: String, arabic: Boolean): String {
        if (!arabic || raw.isEmpty()) return raw
        arabicTexts[raw]?.let { return it }
        if (raw.startsWith("Unknown: ")) return "غير معروف: " + raw.removePrefix("Unknown: ")
        return raw
    }
}

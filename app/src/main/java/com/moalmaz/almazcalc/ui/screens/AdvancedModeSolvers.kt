@file:OptIn(ExperimentalMaterial3Api::class)

package com.moalmaz.almazcalc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moalmaz.almazcalc.data.AppLanguage
import com.moalmaz.almazcalc.data.AppStrings
import com.moalmaz.almazcalc.data.EngineErrorText
import com.moalmaz.almazcalc.engine.AdvancedModesEngine
import com.moalmaz.almazcalc.engine.AngleUnit
import com.moalmaz.almazcalc.engine.Complex
import com.moalmaz.almazcalc.engine.IneqOp
import com.moalmaz.almazcalc.engine.MathEngine
import com.moalmaz.almazcalc.engine.NumberInputParser

@Composable
fun ModeToolBottomSheet(
    mode: CalcMode,
    language: AppLanguage,
    strings: AppStrings,
    angleUnit: AngleUnit,
    variables: Map<String, Double>,
    precision: Int,
    onInsertValue: (String) -> Unit,
    onBackToModes: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAr = language == AppLanguage.ARABIC

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToModes) { Icon(Icons.Rounded.ArrowBack, "Modes") }
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (isAr) mode.titleAr else mode.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (isAr) mode.descAr else mode.descEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, strings.close) }
            }
            HorizontalDivider()

            when {
                mode == CalcMode.CMPLX -> ComplexCalculatorContent(isAr, precision, strings)
                mode == CalcMode.STAT_DISTR -> StatDistrContent(isAr, precision)
                mode == CalcMode.BASE_N -> BaseNContent(isAr, strings)
                mode == CalcMode.TABLE -> TableGeneratorContent(isAr, angleUnit, variables)
                mode == CalcMode.MATRIX -> MatrixCalculatorContent(isAr, precision, strings)
                mode == CalcMode.VECTOR -> VectorCalculatorContent(isAr, precision, strings)
                mode.polyDegree in 2..5 && mode.ineqOp == null -> PolynomialSolverContent(mode.polyDegree, isAr, precision, strings) { onInsertValue(it); onDismiss() }
                mode.linearUnknowns in 2..4 -> LinearSystemSolverContent(mode.linearUnknowns, isAr, precision, strings)
                mode.polyDegree in 2..4 && mode.ineqOp != null -> InequalitySolverContent(mode.polyDegree, mode.ineqOp, isAr, precision, strings)
                else -> Unit
            }
        }
    }
}

private fun parseSignedDouble(raw: String): Double? = NumberInputParser.parseSingle(raw)

private fun parseNonNegInt(raw: String): Int? {
    val d = NumberInputParser.parseSingle(raw) ?: return null
    if (d < 0.0 || kotlin.math.abs(d - kotlin.math.round(d)) > 1e-9 || d > 10_000.0) return null
    return kotlin.math.round(d).toInt()
}

private fun invalidFieldMsg(isAr: Boolean): String =
    if (isAr) "يرجى تصحيح القيم غير الصالحة المحددة بالأحمر." else "Please fix the highlighted invalid fields."

@Composable
private fun ComplexCalculatorContent(isAr: Boolean, precision: Int, strings: AppStrings) {
    var a1 by remember { mutableStateOf("3") }
    var b1 by remember { mutableStateOf("4") }
    var a2 by remember { mutableStateOf("1") }
    var b2 by remember { mutableStateOf("-2") }
    var opIdx by remember { mutableIntStateOf(0) }
    val ops = listOf("z₁ + z₂", "z₁ − z₂", "z₁ × z₂", "z₁ ÷ z₂", "z₁²", "√z₁")

    val va1 = parseSignedDouble(a1); val vb1 = parseSignedDouble(b1)
    val va2 = parseSignedDouble(a2); val vb2 = parseSignedDouble(b2)
    val needsZ2 = opIdx <= 3
    val hasError = va1 == null || vb1 == null || (needsZ2 && (va2 == null || vb2 == null))

    Text("z₁ = a₁ + b₁i", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField("a₁", a1, { a1 = it }, Modifier.weight(1f))
        NumField("b₁", b1, { b1 = it }, Modifier.weight(1f))
    }
    Text("z₂ = a₂ + b₂i", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField("a₂", a2, { a2 = it }, Modifier.weight(1f))
        NumField("b₂", b2, { b2 = it }, Modifier.weight(1f))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        ops.take(4).forEachIndexed { idx, label -> FilterChip(selected = opIdx == idx, onClick = { opIdx = idx }, label = { Text(label, fontSize = 11.sp) }) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ops.drop(4).forEachIndexed { idx, label -> FilterChip(selected = opIdx == idx + 4, onClick = { opIdx = idx + 4 }, label = { Text(label, fontSize = 11.sp) }) }
    }

    if (hasError) {
        ResultBox(strings.result, listOf(invalidFieldMsg(isAr)))
    } else {
        val z1 = Complex(va1 ?: 0.0, vb1 ?: 0.0)
        val z2 = Complex(va2 ?: 0.0, vb2 ?: 0.0)
        val resultPair: Pair<String, String> = try {
            val res = when (opIdx) {
                0 -> z1 + z2; 1 -> z1 - z2; 2 -> z1 * z2; 3 -> z1 / z2; 4 -> z1.pow(2.0); else -> z1.pow(0.5)
            }
            res.format(precision.coerceAtMost(6)) to res.formatPolar(4)
        } catch (e: Exception) { EngineErrorText.localize(e.message ?: "Error", isAr) to "" }
        ResultBox(strings.result, listOf(
            "${if (isAr) "الصيغة الجبرية" else "Rectangular"}:  ${resultPair.first}",
            "${if (isAr) "الصيغة القطبية" else "Polar"}:  ${resultPair.second}",
            "|z₁| = ${MathEngine.formatDecimal(z1.abs(), 6)}   ∠z₁ = ${MathEngine.formatDecimal(z1.argDeg(), 4)}°",
            "${if (isAr) "المرافق" else "Conj"}(z₁) = ${z1.conj().format(6)}"
        ))
    }
}

@Composable
private fun StatDistrContent(isAr: Boolean, precision: Int) {
    var tab by remember { mutableIntStateOf(0) }
    TabRow(selectedTabIndex = tab) {
        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(if (isAr) "إحصاء STAT" else "1-Var STAT") })
        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(if (isAr) "التوزيعات DISTR" else "DISTR") })
    }

    if (tab == 0) {
        var dataInput by remember { mutableStateOf("10, 12, 15, 18, 20, 22, 25") }
        OutlinedTextField(
            value = dataInput, onValueChange = { dataInput = it },
            label = { Text(if (isAr) "أدخل القيم مفصولة بفاصلة أو مسافة" else "Data values (comma or space separated)") },
            modifier = Modifier.fillMaxWidth(), minLines = 2
        )
        val parsedStats = NumberInputParser.parseStatsList(dataInput)
        if (parsedStats.invalidTokens.isNotEmpty()) {
            Text(
                text = if (isAr) "تم تجاهل قيم غير صالحة: ${parsedStats.invalidTokens.joinToString("، ")}"
                else "Ignored invalid entries: ${parsedStats.invalidTokens.joinToString(", ")}",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        val summary = AdvancedModesEngine.computeStats(parsedStats.values)
        if (summary != null) {
            val p = precision.coerceAtMost(6)
            ResultBox(
                if (isAr) "ملخص الإحصاء (n = ${summary.count})" else "Statistical Summary (n = ${summary.count})",
                listOf(
                    "${if (isAr) "المتوسط (x̄)" else "Mean (x̄)"} = ${MathEngine.formatDecimal(summary.mean, p)}",
                    "Σx = ${MathEngine.formatDecimal(summary.sum, p)}   |   Σx² = ${MathEngine.formatDecimal(summary.sumSq, p)}",
                    "${if (isAr) "انحراف المجتمع (σ)" else "Pop. StdDev (σ)"} = ${MathEngine.formatDecimal(summary.popStdDev, p)}",
                    "${if (isAr) "انحراف العينة (s)" else "Sample StdDev (s)"} = ${MathEngine.formatDecimal(summary.sampleStdDev, p)}",
                    "${if (isAr) "التباين (σ²)" else "Pop. Var (σ²)"} = ${MathEngine.formatDecimal(summary.popVariance, p)}",
                    "${if (isAr) "الأصغر" else "Min"} = ${MathEngine.formatDecimal(summary.minVal, p)}   |   Q1 = ${MathEngine.formatDecimal(summary.q1, p)}",
                    "${if (isAr) "الوسيط" else "Median"} = ${MathEngine.formatDecimal(summary.median, p)}   |   Q3 = ${MathEngine.formatDecimal(summary.q3, p)}",
                    "${if (isAr) "الأكبر" else "Max"} = ${MathEngine.formatDecimal(summary.maxVal, p)}"
                )
            )
        }
    } else {
        var distType by remember { mutableIntStateOf(0) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = distType == 0, onClick = { distType = 0 }, label = { Text(if (isAr) "طبيعي" else "Normal") })
            FilterChip(selected = distType == 1, onClick = { distType = 1 }, label = { Text(if (isAr) "ذي الحدين" else "Binomial") })
            FilterChip(selected = distType == 2, onClick = { distType = 2 }, label = { Text(if (isAr) "بواسون" else "Poisson") })
        }
        when (distType) {
            0 -> {
                var xStr by remember { mutableStateOf("1.96") }
                var muStr by remember { mutableStateOf("0") }
                var sigStr by remember { mutableStateOf("1") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("x", xStr, { xStr = it }, Modifier.weight(1f))
                    NumField("μ", muStr, { muStr = it }, Modifier.weight(1f))
                    NumField("σ", sigStr, { sigStr = it }, Modifier.weight(1f))
                }
                val x = parseSignedDouble(xStr)
                val mu = parseSignedDouble(muStr)
                val sig = parseSignedDouble(sigStr)
                if (x == null || mu == null || sig == null || sig <= 0.0) {
                    ResultBox(if (isAr) "التوزيع الطبيعي N(μ, σ²)" else "Normal N(μ, σ²)", listOf(
                        if (sig != null && sig <= 0.0) (if (isAr) "يجب أن يكون σ أكبر من 0." else "σ must be greater than 0.")
                        else invalidFieldMsg(isAr)
                    ))
                } else {
                    val pdf = AdvancedModesEngine.normalPdf(x, mu, sig)
                    val cdf = AdvancedModesEngine.normalCdf(x, mu, sig)
                    ResultBox(if (isAr) "التوزيع الطبيعي N(μ, σ²)" else "Normal N(μ, σ²)", listOf(
                        "PDF f(x) = ${MathEngine.formatDecimal(pdf, 8)}",
                        "CDF P(X ≤ x) = ${MathEngine.formatDecimal(cdf, 8)}",
                        "P(X > x) = ${MathEngine.formatDecimal(1.0 - cdf, 8)}"
                    ))
                }
            }
            1 -> {
                var nStr by remember { mutableStateOf("10") }
                var kStr by remember { mutableStateOf("3") }
                var pStr by remember { mutableStateOf("0.5") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("n", nStr, { nStr = it }, Modifier.weight(1f))
                    NumField("k", kStr, { kStr = it }, Modifier.weight(1f))
                    NumField("p", pStr, { pStr = it }, Modifier.weight(1f))
                }
                val n = parseNonNegInt(nStr)
                val k = parseNonNegInt(kStr)
                val p = parseSignedDouble(pStr)
                if (n == null || k == null || p == null || k > n || p < 0.0 || p > 1.0) {
                    ResultBox(if (isAr) "توزيع ذي الحدين B(n, p)" else "Binomial B(n, p)", listOf(
                        if (isAr) "تأكد أن n, k أعداد صحيحة (0 ≤ k ≤ n) و 0 ≤ p ≤ 1." else "Ensure integers 0 ≤ k ≤ n and 0 ≤ p ≤ 1."
                    ))
                } else {
                    ResultBox(if (isAr) "توزيع ذي الحدين B(n, p)" else "Binomial B(n, p)", listOf(
                        "P(X = $k) = ${MathEngine.formatDecimal(AdvancedModesEngine.binomialPmf(n, k, p), 8)}",
                        "P(X ≤ $k) = ${MathEngine.formatDecimal(AdvancedModesEngine.binomialCdf(n, k, p), 8)}"
                    ))
                }
            }
            else -> {
                var lamStr by remember { mutableStateOf("4") }
                var kStr by remember { mutableStateOf("2") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("λ", lamStr, { lamStr = it }, Modifier.weight(1f))
                    NumField("k", kStr, { kStr = it }, Modifier.weight(1f))
                }
                val lam = parseSignedDouble(lamStr)
                val k = parseNonNegInt(kStr)
                if (lam == null || lam <= 0.0 || k == null) {
                    ResultBox(if (isAr) "توزيع بواسون Poisson(λ)" else "Poisson(λ)", listOf(
                        if (isAr) "تأكد أن λ > 0 و k عدد صحيح غير سالب." else "Ensure λ > 0 and k is a non-negative integer."
                    ))
                } else {
                    ResultBox(if (isAr) "توزيع بواسون Poisson(λ)" else "Poisson(λ)", listOf(
                        "P(X = $k) = ${MathEngine.formatDecimal(AdvancedModesEngine.poissonPmf(lam, k), 8)}",
                        "P(X ≤ $k) = ${MathEngine.formatDecimal(AdvancedModesEngine.poissonCdf(lam, k), 8)}"
                    ))
                }
            }
        }
    }
}

private fun parseBaseInput(raw: String, radix: Int): Long? {
    var s = NumberInputParser.normalizeDigits(raw).trim().replace(" ", "")
    val neg = s.startsWith("-")
    if (neg) s = s.substring(1)
    if (radix == 16 && (s.startsWith("0X") || s.startsWith("0x"))) s = s.substring(2)
    else if (radix == 2 && (s.startsWith("0B") || s.startsWith("0b"))) s = s.substring(2)
    else if (radix == 8 && (s.startsWith("0O") || s.startsWith("0o"))) s = s.substring(2)
    val parsed = s.toLongOrNull(radix) ?: return null
    return if (neg) -parsed else parsed
}

@Composable
private fun BaseNContent(isAr: Boolean, strings: AppStrings) {
    var base by remember { mutableIntStateOf(10) }
    var bitWidth by remember { mutableIntStateOf(32) }
    var inputA by remember { mutableStateOf("255") }
    var inputB by remember { mutableStateOf("15") }
    var bitOp by remember { mutableIntStateOf(0) }
    val ops = listOf("A", "A AND B", "A OR B", "A XOR B", "NOT A", "A << 1", "A >> 1")

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(10 to "DEC", 16 to "HEX", 2 to "BIN", 8 to "OCT").forEach { (radix, label) ->
            FilterChip(selected = base == radix, onClick = { base = radix }, label = { Text(label) })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(8, 16, 32, 64).forEach { bits ->
            FilterChip(selected = bitWidth == bits, onClick = { bitWidth = bits }, label = { Text("${bits}-bit", fontSize = 11.sp) })
        }
    }

    val valA = parseBaseInput(inputA, base)
    val valB = parseBaseInput(inputB, base)
    val needsB = bitOp in 1..3
    val aError = valA == null
    val bError = (needsB && valB == null) || (inputB.isNotBlank() && valB == null)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = inputA, onValueChange = { inputA = it.uppercase() },
            label = { Text(if (isAr) "A (النظام $base)" else "A (Base $base)") },
            isError = aError,
            singleLine = true, modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = inputB, onValueChange = { inputB = it.uppercase() },
            label = { Text(if (isAr) "B (النظام $base)" else "B (Base $base)") },
            isError = bError,
            singleLine = true, modifier = Modifier.weight(1f)
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ops.take(4).forEachIndexed { idx, lbl -> FilterChip(selected = bitOp == idx, onClick = { bitOp = idx }, label = { Text(lbl, fontSize = 11.sp) }) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ops.drop(4).forEachIndexed { idx, lbl -> FilterChip(selected = bitOp == idx + 4, onClick = { bitOp = idx + 4 }, label = { Text(lbl, fontSize = 11.sp) }) }
    }

    val mask: Long = when (bitWidth) {
        8 -> 0xFFL
        16 -> 0xFFFFL
        32 -> 0xFFFFFFFFL
        else -> -1L
    }

    val outVal: Long? = if (valA == null || (needsB && valB == null)) null else {
        val a = if (bitWidth == 64) valA else (valA and mask)
        val b = if (bitWidth == 64) (valB ?: 0L) else ((valB ?: 0L) and mask)
        val raw = when (bitOp) {
            0 -> a
            1 -> a and b
            2 -> a or b
            3 -> a xor b
            4 -> a.inv()
            5 -> a shl 1
            else -> a ushr 1
        }
        if (bitWidth == 64) raw else (raw and mask)
    }

    if (outVal != null) {
        val hexStr = java.lang.Long.toHexString(outVal).uppercase()
        val octStr = java.lang.Long.toOctalString(outVal)
        val binStr = java.lang.Long.toBinaryString(outVal)
        val decStr = if (bitWidth == 64) java.lang.Long.toUnsignedString(outVal) else outVal.toString()
        ResultBox("${strings.result} ($bitWidth-bit)", listOf(
            "DEC:  $decStr",
            "HEX:  $hexStr",
            "OCT:  $octStr",
            "BIN:  $binStr"
        ))
    } else {
        ResultBox(strings.result, listOf(if (isAr) "أرقام غير صالحة للنظام $base" else "Invalid digits for Base $base"))
    }
}

@Composable
private fun TableGeneratorContent(isAr: Boolean, angleUnit: AngleUnit, variables: Map<String, Double>) {
    var expr by remember { mutableStateOf("x^2 + 2x - 1") }
    var startStr by remember { mutableStateOf("-3") }
    var endStr by remember { mutableStateOf("3") }
    var stepStr by remember { mutableStateOf("1") }

    OutlinedTextField(value = expr, onValueChange = { expr = it }, label = { Text("f(x) =") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField(if (isAr) "البداية" else "Start", startStr, { startStr = it }, Modifier.weight(1f))
        NumField(if (isAr) "النهاية" else "End", endStr, { endStr = it }, Modifier.weight(1f))
        NumField(if (isAr) "الخطوة" else "Step", stepStr, { stepStr = it }, Modifier.weight(1f))
    }

    val startVal = parseSignedDouble(startStr)
    val endVal = parseSignedDouble(endStr)
    val stepVal = parseSignedDouble(stepStr)
    if (startVal == null || endVal == null || stepVal == null || stepVal <= 0.0 || endVal < startVal) {
        ResultBox(if (isAr) "تنبيه" else "Invalid Range", listOf(
            if (isAr) "تأكد من إدخال بداية ونهاية وخطوة موجبة صالحة (البداية ≤ النهاية)."
            else "Enter valid Start, End (Start ≤ End), and a positive Step."
        ))
        return
    }
    val tableResult = AdvancedModesEngine.generateTable(expr, startVal, endVal, stepVal, angleUnit, variables)
    if (tableResult.truncated) {
        Text(
            text = if (isAr) "تم عرض أول 200 صف فقط — زوّد قيمة الخطوة لعرض باقي النطاق."
            else "Showing first 200 rows only — increase Step to view the full range.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("x", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Text("f(x)", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1.5f))
            }
            HorizontalDivider()
            tableResult.rows.forEach { (x, fx) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(MathEngine.formatDecimal(x, 4), fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    Text(fx, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.5f))
                }
            }
        }
    }
}

@Composable
private fun MatrixCalculatorContent(isAr: Boolean, precision: Int, strings: AppStrings) {
    var dim by remember { mutableIntStateOf(2) }
    val matA = remember(dim) { mutableStateListOf<String>().apply { repeat(dim * dim) { add(if (it % (dim + 1) == 0) "1" else "0") } } }
    val matB = remember(dim) { mutableStateListOf<String>().apply { repeat(dim * dim) { add(if (it % (dim + 1) == 0) "2" else "1") } } }
    var op by remember { mutableIntStateOf(0) }
    val ops = listOf("A + B", "A − B", "A × B", "det(A)", "A⁻¹", "Aᵀ")

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(selected = dim == 2, onClick = { dim = 2 }, label = { Text("2 × 2") })
        FilterChip(selected = dim == 3, onClick = { dim = 3 }, label = { Text("3 × 3") })
    }
    Text(if (isAr) "المصفوفة A" else "Matrix A", fontWeight = FontWeight.Bold)
    MatrixGridEditor(dim, matA)
    if (op <= 2) { Text(if (isAr) "المصفوفة B" else "Matrix B", fontWeight = FontWeight.Bold); MatrixGridEditor(dim, matB) }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ops.take(3).forEachIndexed { idx, lbl -> FilterChip(selected = op == idx, onClick = { op = idx }, label = { Text(lbl, fontSize = 11.sp) }) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ops.drop(3).forEachIndexed { idx, lbl -> FilterChip(selected = op == idx + 3, onClick = { op = idx + 3 }, label = { Text(lbl, fontSize = 11.sp) }) }
    }

    val parsedA = matA.map { parseSignedDouble(it) }
    val parsedB = matB.map { parseSignedDouble(it) }
    if (parsedA.any { it == null } || (op <= 2 && parsedB.any { it == null })) {
        ResultBox("${strings.result} (${ops[op]})", listOf(invalidFieldMsg(isAr)))
    } else {
        val aArr = Array(dim) { r -> DoubleArray(dim) { c -> (parsedA[r * dim + c] ?: 0.0) } }
        val bArr = Array(dim) { r -> DoubleArray(dim) { c -> parsedB[r * dim + c] ?: 0.0 } }
        val p = precision.coerceAtMost(5)
        fun formatMat(m: Array<DoubleArray>) = m.map { row -> "[ " + row.joinToString(" ,  ") { MathEngine.formatDecimal(it, p) } + " ]" }
        val lines = when (op) {
            0 -> formatMat(AdvancedModesEngine.matrixAdd(aArr, bArr, 1.0))
            1 -> formatMat(AdvancedModesEngine.matrixAdd(aArr, bArr, -1.0))
            2 -> formatMat(AdvancedModesEngine.matrixMultiply(aArr, bArr))
            3 -> listOf("det(A) = ${MathEngine.formatDecimal(AdvancedModesEngine.matrixDeterminant(aArr), p)}")
            4 -> AdvancedModesEngine.matrixInverse(aArr)?.let { formatMat(it) }
                ?: listOf(if (isAr) "المصفوفة مفردة لا معكوس لها (det = 0)" else "Matrix is Singular (det = 0)")
            else -> formatMat(AdvancedModesEngine.matrixTranspose(aArr))
        }
        ResultBox("${strings.result} (${ops[op]})", lines)
    }
}

@Composable
private fun MatrixGridEditor(dim: Int, cells: MutableList<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in 0 until dim) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in 0 until dim) { val idx = r * dim + c; NumField("(${r + 1},${c + 1})", cells[idx], { cells[idx] = it }, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun VectorCalculatorContent(isAr: Boolean, precision: Int, strings: AppStrings) {
    var dim by remember { mutableIntStateOf(3) }
    val vA = remember(dim) { mutableStateListOf<String>().apply { repeat(dim) { add((it + 1).toString()) } } }
    val vB = remember(dim) { mutableStateListOf<String>().apply { repeat(dim) { add((dim - it).toString()) } } }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(selected = dim == 2, onClick = { dim = 2 }, label = { Text("2D (x, y)") })
        FilterChip(selected = dim == 3, onClick = { dim = 3 }, label = { Text("3D (x, y, z)") })
    }
    val axes = listOf("x", "y", "z")
    Text(if (isAr) "المتجه a" else "Vector a", fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in 0 until dim) NumField("a_${axes[i]}", vA[i], { vA[i] = it }, Modifier.weight(1f)) }
    Text(if (isAr) "المتجه b" else "Vector b", fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in 0 until dim) NumField("b_${axes[i]}", vB[i], { vB[i] = it }, Modifier.weight(1f)) }

    val pA = vA.map { parseSignedDouble(it) }
    val pB = vB.map { parseSignedDouble(it) }
    if (pA.any { it == null } || pB.any { it == null }) {
        ResultBox(strings.result, listOf(invalidFieldMsg(isAr)))
    } else {
        val a = DoubleArray(dim) { (pA[it] ?: 0.0) }
        val b = DoubleArray(dim) { (pB[it] ?: 0.0) }
        val p = precision.coerceAtMost(5)
        fun fmtVec(v: DoubleArray) = "(" + v.joinToString(", ") { MathEngine.formatDecimal(it, p) } + ")"
        val angle = AdvancedModesEngine.vectorAngleDeg(a, b)
        ResultBox(strings.result, listOf(
            "a + b = ${fmtVec(AdvancedModesEngine.vectorAdd(a, b, 1.0))}",
            "a − b = ${fmtVec(AdvancedModesEngine.vectorAdd(a, b, -1.0))}",
            "a · b (${if (isAr) "قياسي" else "Dot"}) = ${MathEngine.formatDecimal(AdvancedModesEngine.vectorDot(a, b), p)}",
            "a × b (${if (isAr) "اتجاهي" else "Cross"}) = ${fmtVec(AdvancedModesEngine.vectorCross3D(a, b))}",
            "|a| = ${MathEngine.formatDecimal(AdvancedModesEngine.vectorMag(a), p)}   |b| = ${MathEngine.formatDecimal(AdvancedModesEngine.vectorMag(b), p)}",
            "${if (isAr) "الزاوية θ" else "Angle θ"} = ${angle?.let { "${MathEngine.formatDecimal(it, 4)}°" } ?: if (isAr) "غير معرّفة" else "Undefined"}"
        ))
    }
}

@Composable
private fun PolynomialSolverContent(degree: Int, isAr: Boolean, precision: Int, strings: AppStrings, onInsertValue: (String) -> Unit) {
    val labels = listOf("a", "b", "c", "d", "e", "f").take(degree + 1)
    val coeffs = remember(degree) { mutableStateListOf<String>().apply { add("1"); repeat(degree - 1) { add("0") }; add("-4") } }
    val eqPreview = labels.mapIndexed { idx, lbl ->
        val pow = degree - idx
        when (pow) { 0 -> lbl; 1 -> "${lbl}x"; else -> "${lbl}x${MathEngine.toSuperscript(pow)}" }
    }.joinToString(" + ") + " = 0"

    Text(eqPreview, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    for (rowStart in 0 until coeffs.size step 2) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in rowStart until minOf(rowStart + 2, coeffs.size)) {
                val pow = degree - k
                val hint = when (pow) {
                    0 -> "${labels[k]} (${if (isAr) "حد مطلق" else "const"})"
                    1 -> "${labels[k]} (x)"
                    else -> "${labels[k]} (x${MathEngine.toSuperscript(pow)})"
                }
                NumField(hint, coeffs[k], { coeffs[k] = it }, Modifier.weight(1f))
            }
        }
    }

    val parsedCoeffs = coeffs.map { parseSignedDouble(it) }
    if (parsedCoeffs.any { it == null }) {
        ResultBox(strings.result, listOf(invalidFieldMsg(isAr)))
    } else {
        val roots = AdvancedModesEngine.solvePolynomial(parsedCoeffs.filterNotNull())
        val p = precision.coerceAtMost(6)
        val lines = if (roots.isEmpty()) {
            listOf(if (isAr) "أدخل معاملاً رئيسياً لا يساوي الصفر." else "Enter a non-zero leading coefficient.")
        } else {
            roots.mapIndexed { idx, r -> "x${idx + 1} = ${r.format(p)}" }
        }
        ResultBox("${strings.result} (${roots.size} ${if (isAr) "جذور" else "roots"})", lines)

        val firstReal = roots.firstOrNull { kotlin.math.abs(it.im) < 1e-7 }
        if (firstReal != null) {
            OutlinedButton(onClick = { onInsertValue(MathEngine.formatForInput(firstReal.re, p)) }, modifier = Modifier.fillMaxWidth()) {
                Text("${strings.useInCalculator} (x₁)")
            }
        }
    }
}

@Composable
private fun LinearSystemSolverContent(unknowns: Int, isAr: Boolean, precision: Int, strings: AppStrings) {
    val varNames = listOf("x", "y", "z", "t").take(unknowns)
    val grid = remember(unknowns) {
        mutableStateListOf<String>().apply {
            for (r in 0 until unknowns) for (c in 0..unknowns) add(when { c == unknowns -> (r + 2).toString(); c == r -> "2"; else -> "1" })
        }
    }
    for (r in 0 until unknowns) {
        Text(if (isAr) "المعادلة ${r + 1}" else "Equation ${r + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (c in 0..unknowns) {
                val idx = r * (unknowns + 1) + c
                NumField(if (c < unknowns) varNames[c] else "= c", grid[idx], { grid[idx] = it }, Modifier.weight(1f))
            }
        }
    }
    val parsedGrid = grid.map { parseSignedDouble(it) }
    if (parsedGrid.any { it == null }) {
        ResultBox(strings.result, listOf(invalidFieldMsg(isAr)))
    } else {
        val matA = Array(unknowns) { r -> DoubleArray(unknowns) { c -> (parsedGrid[r * (unknowns + 1) + c] ?: 0.0) } }
        val vecB = DoubleArray(unknowns) { r -> (parsedGrid[r * (unknowns + 1) + unknowns] ?: 0.0) }
        val p = precision.coerceAtMost(6)
        val lines = when (val res = AdvancedModesEngine.solveLinearSystem(matA, vecB)) {
            is AdvancedModesEngine.LinearSystemResult.Unique -> res.solution.mapIndexed { idx, v -> "${varNames[idx]} = ${MathEngine.formatDecimal(v, p)}" }
            is AdvancedModesEngine.LinearSystemResult.Infinite -> listOf(if (isAr) "عدد لا نهائي من الحلول" else res.message)
            is AdvancedModesEngine.LinearSystemResult.NoSolution -> listOf(if (isAr) "لا يوجد حل" else res.message)
        }
        ResultBox(strings.result, lines)
    }
}

@Composable
private fun InequalitySolverContent(degree: Int, op: IneqOp, isAr: Boolean, precision: Int, strings: AppStrings) {
    val labels = listOf("a", "b", "c", "d", "e").take(degree + 1)
    val coeffs = remember(degree) { mutableStateListOf<String>().apply { add("1"); repeat(degree - 1) { add("0") }; add("-4") } }
    val preview = labels.mapIndexed { idx, lbl ->
        val pow = degree - idx
        when (pow) { 0 -> lbl; 1 -> "${lbl}x"; else -> "${lbl}x${MathEngine.toSuperscript(pow)}" }
    }.joinToString(" + ") + " ${op.symbol} 0"

    Text(preview, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    for (rowStart in 0 until coeffs.size step 2) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in rowStart until minOf(rowStart + 2, coeffs.size)) {
                val pow = degree - k
                val hint = when (pow) {
                    0 -> "${labels[k]} (${if (isAr) "حد مطلق" else "const"})"
                    1 -> "${labels[k]} (x)"
                    else -> "${labels[k]} (x${MathEngine.toSuperscript(pow)})"
                }
                NumField(hint, coeffs[k], { coeffs[k] = it }, Modifier.weight(1f))
            }
        }
    }
    val parsedCoeffs = coeffs.map { parseSignedDouble(it) }
    if (parsedCoeffs.any { it == null }) {
        ResultBox(strings.result, listOf(invalidFieldMsg(isAr)))
    } else {
        val solution = AdvancedModesEngine.solveInequality(parsedCoeffs.filterNotNull(), op, precision.coerceAtMost(5))
        ResultBox(strings.result, listOf(solution))
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val isInvalid = value.isBlank() || parseSignedDouble(value) == null
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        isError = isInvalid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = modifier
    )
}

@Composable
private fun ResultBox(title: String, lines: List<String>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            lines.forEach { line ->
                Text(line, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

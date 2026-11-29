@file:OptIn(ExperimentalMaterial3Api::class)

package almazcalc.moalmaz.com.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import almazcalc.moalmaz.com.data.AppLanguage
import almazcalc.moalmaz.com.data.AppStrings
import almazcalc.moalmaz.com.data.ConverterRepository
import almazcalc.moalmaz.com.data.UnitItem
import almazcalc.moalmaz.com.engine.MathEngine
import almazcalc.moalmaz.com.engine.NumberInputParser

@Composable
fun UnitConverterBottomSheet(
    language: AppLanguage,
    strings: AppStrings,
    precision: Int,
    onInsertResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categories = ConverterRepository.categories
    var selectedCatIdx by remember { mutableIntStateOf(0) }
    val category = categories[selectedCatIdx]
    var fromIdx by remember(selectedCatIdx) { mutableIntStateOf(0) }
    var toIdx by remember(selectedCatIdx) { mutableIntStateOf(if (category.units.size > 1) 1 else 0) }
    var inputText by remember { mutableStateOf("1") }

    val fromUnit = category.units[fromIdx]
    val toUnit = category.units[toIdx]
    val inputValue = NumberInputParser.parseSingle(inputText)
    val inputInvalid = inputText.isNotBlank() && inputValue == null
    val convertedValue = inputValue?.let { toUnit.fromBase(fromUnit.toBase(it)) }
    val formattedOutput = convertedValue?.let { MathEngine.formatDecimal(it, precision) } ?: "—"

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Text(strings.unitConverter, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(categories) { index, cat ->
                    FilterChip(selected = index == selectedCatIdx, onClick = { selectedCatIdx = index }, label = { Text(if (language == AppLanguage.ARABIC) cat.nameAr else cat.nameEn) })
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("${strings.valueInput} (${fromUnit.symbol})") },
                    isError = inputInvalid,
                    supportingText = if (inputInvalid) {
                        { Text(if (language == AppLanguage.ARABIC) "قيمة غير صالحة (مثال: -10 أو 1,5 أو 1/2)" else "Invalid number (e.g. -10, 1.5, or 1/2)") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    trailingIcon = {
                        TextButton(onClick = {
                            val t = inputText.trim()
                            inputText = if (t.startsWith("-") || t.startsWith("−")) t.drop(1) else "-$t"
                        }) {
                            Text("±", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                UnitPickerCard(strings.fromUnit, fromUnit, category.units, language) { fromIdx = it }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    IconButton(onClick = { val tmp = fromIdx; fromIdx = toIdx; toIdx = tmp }) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = strings.swapUnits)
                    }
                }
                UnitPickerCard(strings.toUnit, toUnit, category.units, language) { toIdx = it }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("$formattedOutput ${toUnit.symbol}", fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(if (language == AppLanguage.ARABIC) toUnit.nameAr else toUnit.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                }
                if (convertedValue != null) {
                    Button(
                        onClick = {
                            onInsertResult(MathEngine.formatForInput(convertedValue, precision))
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Calculate, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.useInCalculator)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitPickerCard(label: String, selected: UnitItem, units: List<UnitItem>, language: AppLanguage, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedCard(modifier = Modifier.fillMaxWidth().clickable { expanded = true }) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall)
                Text(if (language == AppLanguage.ARABIC) selected.nameAr else selected.nameEn, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
            Text(selected.symbol, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            units.forEachIndexed { idx, u ->
                DropdownMenuItem(text = { Text("${if (language == AppLanguage.ARABIC) u.nameAr else u.nameEn} (${u.symbol})") }, onClick = { onSelect(idx); expanded = false })
            }
        }
    }
}

@Composable
fun ConstantsBottomSheet(language: AppLanguage, strings: AppStrings, onInsertConstant: (Double) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            Text(strings.constants, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
            Text(strings.tapToInsert, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                items(ConverterRepository.scientificConstants) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onInsertConstant(item.value); onDismiss() }.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.symbol, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(42.dp))
                        Column {
                            Text(if (language == AppLanguage.ARABIC) item.nameAr else item.nameEn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("${item.displayValue} ${item.unit}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}

@file:OptIn(ExperimentalMaterial3Api::class)

package com.moalmaz.almazcalc.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moalmaz.almazcalc.data.AppLanguage
import com.moalmaz.almazcalc.data.AppStrings
import com.moalmaz.almazcalc.data.HistoryItem
import com.moalmaz.almazcalc.engine.MathEngine

@Composable
fun HistoryBottomSheet(
    history: List<HistoryItem>,
    language: AppLanguage,
    strings: AppStrings,
    onSelectItem: (HistoryItem) -> Unit,
    onClearHistory: () -> Unit,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    var showConfirmClear by remember { mutableStateOf(false) }
    val isAr = language == AppLanguage.ARABIC

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.history, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (history.isNotEmpty()) {
                    TextButton(onClick = { showConfirmClear = true }) {
                        Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(18.dp))
                        Text(strings.clearAll)
                    }
                }
            }
            if (history.isEmpty()) {
                Text(strings.noHistory, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp))
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                    items(history, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onSelectItem(item); onDismiss() }.padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(MathEngine.prettyFormatExpression(item.expression), fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("= ${item.result}", fontFamily = FontFamily.Monospace, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(item.result)); onCopied(item.result) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text(if (isAr) "مسح سجل العمليات؟" else "Clear Calculation History?") },
            text = { Text(if (isAr) "سيتم حذف جميع العمليات المحفوظة في السجل نهائياً." else "All saved calculations in history will be permanently deleted.") },
            confirmButton = {
                TextButton(onClick = { showConfirmClear = false; onClearHistory() }) {
                    Text(if (isAr) "مسح" else "Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun VariablesBottomSheet(
    variables: Map<String, Double>,
    precision: Int,
    language: AppLanguage,
    strings: AppStrings,
    onInsertVar: (String) -> Unit,
    onClearVariables: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allSlots = listOf("Ans", "PreAns", "M", "A", "B", "C", "D", "E", "F", "X", "Y")
    var showConfirmClear by remember { mutableStateOf(false) }
    val isAr = language == AppLanguage.ARABIC

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.variables, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showConfirmClear = true }) {
                    Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(18.dp))
                    Text(strings.clearAll)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(allSlots) { slot ->
                    val value = variables[slot] ?: 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onInsertVar(slot); onDismiss() }.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(slot, fontFamily = FontFamily.Monospace, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(MathEngine.formatDecimal(value, precision), fontFamily = FontFamily.Monospace, fontSize = 16.sp)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text(if (isAr) "مسح كل المتغيرات؟" else "Clear All Variables?") },
            text = { Text(if (isAr) "سيتم تصفير جميع متغيرات الذاكرة (M و A–F و X و Y و Ans)." else "All memory variables (M, A–F, X, Y, Ans) will be reset to 0.") },
            confirmButton = {
                TextButton(onClick = { showConfirmClear = false; onClearVariables() }) {
                    Text(if (isAr) "مسح" else "Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

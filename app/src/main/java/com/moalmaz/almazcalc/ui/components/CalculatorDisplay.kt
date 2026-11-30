@file:OptIn(ExperimentalMaterial3Api::class)

package com.moalmaz.almazcalc.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moalmaz.almazcalc.data.AppStrings
import com.moalmaz.almazcalc.data.EngineErrorText
import com.moalmaz.almazcalc.engine.MathEngine
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinPalette
import com.moalmaz.almazcalc.util.HapticHelper
import com.moalmaz.almazcalc.viewmodel.CalculatorUiState
import com.moalmaz.almazcalc.viewmodel.DisplayFormatMode
import com.moalmaz.almazcalc.viewmodel.SessionEntry
import kotlin.math.abs
import kotlin.math.floor

private data class MenuTarget(
    val expression: String,
    val result: String,
    val numericValue: Double?,
    val sessionEntry: SessionEntry? = null
)

@Composable
fun CalculatorDisplay(
    state: CalculatorUiState,
    strings: AppStrings,
    palette: CalculatorSkinPalette,
    onCursorMove: (Int) -> Unit,
    onPaste: (String) -> Unit,
    onInsertValue: (String) -> Unit,
    onLoadSessionEntry: (SessionEntry) -> Unit,
    onRemoveSessionEntry: (Long) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val exprScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()
    val context = LocalContext.current
    val view = LocalView.current

    var activeMenuTarget by remember { mutableStateOf<MenuTarget?>(null) }
    var detailsTarget by remember { mutableStateOf<MenuTarget?>(null) }

    val displayedResult = when {
        state.isError -> EngineErrorText.localize(state.finalResult, strings.isArabic)
        state.justEvaluated && state.finalResult.isNotEmpty() -> state.finalResult
        state.liveResult.isNotEmpty() -> state.liveResult
        else -> ""  // unfinished expression: no result until it is complete
    }

    fun currentMenuTarget(): MenuTarget = MenuTarget(
        expression = state.expression,
        result = state.finalResult.ifEmpty { state.liveResult },
        numericValue = state.lastNumericValue,
        sessionEntry = null
    )

    val triggerLongPressMenu by rememberUpdatedState {
        HapticHelper.triggerLongPress(context, view, state.settings.hapticEnabled, state.settings.vibrationStrength)
        activeMenuTarget = currentMenuTarget()
    }

    LaunchedEffect(state.expression, state.cursorIndex) {
        if (state.cursorIndex >= state.expression.length) {
            exprScroll.scrollTo(exprScroll.maxValue)
        }
    }

    LaunchedEffect(state.sessionEntries.size, state.expression, state.finalResult) {
        verticalScroll.animateScrollTo(verticalScroll.maxValue)
    }

    val hasMultipleRows = state.sessionEntries.isNotEmpty()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.displayBg)
                .border(1.5.dp, palette.displayBorder, RoundedCornerShape(14.dp))
                .pointerInput(state.expression.length) {
                    detectTapGestures(
                        onTap = { onCursorMove(state.expression.length) },
                        onLongPress = { triggerLongPressMenu() }
                    )
                }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // Top Status Indicators Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge("S", active = state.isShift, palette = palette)
                StatusBadge("A", active = state.isAlpha, palette = palette)
                StatusBadge("2nd", active = state.isSecond, palette = palette)
                StatusBadge("STO", active = state.isStoPending, palette = palette)
                StatusBadge("RCL", active = state.isRclPending, palette = palette)
                StatusBadge("HYP", active = state.isHyp, palette = palette)
                StatusBadge("M", active = (state.variables["M"] ?: 0.0) != 0.0, palette = palette)

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = state.settings.angleUnit.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = palette.displayStatusText
                )
                Text(
                    text = "MATH",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = palette.displayStatusText.copy(alpha = 0.85f)
                )
                val fmtLabel = when (state.formatMode) {
                    DisplayFormatMode.DECIMAL -> "DECI"
                    DisplayFormatMode.FRACTION -> "FRAC"
                    DisplayFormatMode.ENGINEERING -> "ENG"
                    DisplayFormatMode.DMS -> "DMS"
                    DisplayFormatMode.PRIME_FACTOR -> "FACT"
                }
                Text(
                    text = fmtLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = palette.displayStatusText.copy(alpha = 0.85f)
                )
            }

            // Scrollable Stacked Calculation Area (Previous completed entries + Active calculation)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(if (hasMultipleRows) Modifier.verticalScroll(verticalScroll) else Modifier),
                verticalArrangement = if (hasMultipleRows) Arrangement.Top else Arrangement.SpaceBetween
            ) {
                // Previous Calculations in Session (Separated by crisp horizontal lines)
                state.sessionEntries.forEach { entry ->
                    SessionEntryBlock(
                        entry = entry,
                        strings = strings,
                        digitGrouping = state.settings.digitGrouping,
                        palette = palette,
                        onTapExpression = { onLoadSessionEntry(entry) },
                        onTapResult = {
                            val v = entry.numericValue
                            if (v != null && !v.isNaN()) {
                                onInsertValue(MathEngine.formatForInput(v, state.settings.precision))
                            }
                        },
                        onOpenMenu = {
                            activeMenuTarget = MenuTarget(
                                expression = entry.expression,
                                result = entry.result,
                                numericValue = entry.numericValue,
                                sessionEntry = entry
                            )
                        }
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = palette.displayPrimaryText.copy(alpha = 0.28f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                // Active Calculation Block
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!hasMultipleRows) Modifier.weight(1f) else Modifier),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Active Expression Row + Right 3-Dot Menu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!hasMultipleRows) Modifier.weight(1f) else Modifier),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(exprScroll)
                                .padding(vertical = 3.dp, horizontal = 2.dp)
                                .padding(end = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val baseSize = when {
                                state.expression.length > 26 -> 19.sp
                                state.expression.length > 18 -> 21.sp
                                hasMultipleRows -> 23.sp
                                else -> 25.sp
                            }
                            NaturalMathExpression(
                                expression = state.expression,
                                cursorIndex = state.cursorIndex,
                                showCursor = !state.justEvaluated,
                                palette = palette,
                                baseFontSize = baseSize,
                                digitGrouping = state.settings.digitGrouping,
                                onCursorMove = onCursorMove,
                                onLongPress = { triggerLongPressMenu() }
                            )
                        }

                        IconButton(
                            onClick = { activeMenuTarget = currentMenuTarget() },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = strings.expressionMenu,
                                tint = palette.displayStatusText.copy(alpha = 0.65f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // Active Result Row (Left 3-Dot Menu + Right-Aligned Result)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .pointerInput(displayedResult) {
                                detectTapGestures(
                                    onTap = { onCursorMove(state.expression.length) },
                                    onLongPress = { triggerLongPressMenu() }
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { activeMenuTarget = currentMenuTarget() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = strings.resultMenu,
                                tint = palette.displayStatusText.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (state.formatMode == DisplayFormatMode.FRACTION && displayedResult.contains("/") && !state.isError) {
                            RenderFractionResult(displayedResult, palette, state, isCompact = hasMultipleRows)
                        } else {
                            ResultText(displayedResult, state, palette, isCompact = hasMultipleRows)
                        }
                    }
                }
            }
        }
    }

    val targetForActions = activeMenuTarget
    if (targetForActions != null) {
        ExpressionActionsBottomSheet(
            target = targetForActions,
            strings = strings,
            onOpenDetails = {
                activeMenuTarget = null
                detailsTarget = targetForActions
            },
            onLoadExpression = targetForActions.sessionEntry?.let { entry ->
                {
                    onLoadSessionEntry(entry)
                    activeMenuTarget = null
                }
            },
            onDeleteEntry = targetForActions.sessionEntry?.let { entry ->
                {
                    onRemoveSessionEntry(entry.id)
                    activeMenuTarget = null
                }
            },
            onPaste = {
                onPaste(it)
                activeMenuTarget = null
            },
            onToast = onToast,
            onDismiss = { activeMenuTarget = null }
        )
    }

    val targetForDetails = detailsTarget
    if (targetForDetails != null) {
        ExpressionDetailsBottomSheet(
            target = targetForDetails,
            strings = strings,
            onToast = onToast,
            onDismiss = { detailsTarget = null }
        )
    }
}

@Composable
private fun SessionEntryBlock(
    entry: SessionEntry,
    strings: AppStrings,
    digitGrouping: Boolean,
    palette: CalculatorSkinPalette,
    onTapExpression: () -> Unit,
    onTapResult: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val exprScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(exprScroll)
                    .clickable(onClick = onTapExpression)
                    .padding(vertical = 1.dp, horizontal = 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                NaturalMathExpression(
                    expression = entry.expression,
                    cursorIndex = -1,
                    showCursor = false,
                    palette = palette,
                    baseFontSize = 21.sp,
                    digitGrouping = digitGrouping
                )
            }
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = strings.entryMenu,
                    tint = palette.displayStatusText.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(1.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = strings.resultMenu,
                    tint = palette.displayStatusText.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .clickable(onClick = onTapResult)
                    .padding(horizontal = 2.dp)
            ) {
                if (entry.formatMode == DisplayFormatMode.FRACTION && entry.result.contains("/")) {
                    val isNeg = entry.result.startsWith("-") || entry.result.startsWith("−")
                    val cleanFrac = if (isNeg) entry.result.drop(1) else entry.result
                    val parts = cleanFrac.split("/")
                    if (parts.size == 2) {
                        val fracExpr = if (isNeg) "−frac(${parts[0]},${parts[1]})" else "frac(${parts[0]},${parts[1]})"
                        NaturalMathExpression(
                            expression = fracExpr,
                            cursorIndex = -1,
                            showCursor = false,
                            palette = palette,
                            baseFontSize = 18.sp
                        )
                    } else {
                        SessionResultText(entry.result, palette)
                    }
                } else {
                    SessionResultText(entry.result, palette)
                }
            }
        }
    }
}

@Composable
private fun SessionResultText(text: String, palette: CalculatorSkinPalette) {
    Text(
        text = text,
        style = TextStyle(
            fontSize = if (text.length > 16) 19.sp else 23.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            color = palette.displayPrimaryText.copy(alpha = 0.88f),
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun RenderFractionResult(
    displayedResult: String,
    palette: CalculatorSkinPalette,
    state: CalculatorUiState,
    isCompact: Boolean
) {
    val isNeg = displayedResult.startsWith("-") || displayedResult.startsWith("−")
    val cleanFrac = if (isNeg) displayedResult.drop(1) else displayedResult
    val parts = cleanFrac.split("/")
    if (parts.size == 2) {
        val fracExpr = if (isNeg) "−frac(${parts[0]},${parts[1]})" else "frac(${parts[0]},${parts[1]})"
        NaturalMathExpression(
            expression = fracExpr,
            cursorIndex = -1,
            showCursor = false,
            palette = palette,
            baseFontSize = if (isCompact) 19.sp else 21.sp
        )
    } else {
        ResultText(displayedResult, state, palette, isCompact)
    }
}

@Composable
private fun ExpressionActionsBottomSheet(
    target: MenuTarget,
    strings: AppStrings,
    onOpenDetails: () -> Unit,
    onLoadExpression: (() -> Unit)?,
    onDeleteEntry: (() -> Unit)?,
    onPaste: (String) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            if (onLoadExpression != null) {
                ActionMenuRow(Icons.Rounded.Edit, strings.useInCalculator) { onLoadExpression() }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }

            ActionMenuRow(Icons.Rounded.Info, strings.calcExprDetails) { onOpenDetails() }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            if (target.sessionEntry == null) {
                ActionMenuRow(Icons.Rounded.ContentPaste, strings.paste) {
                    val clip = clipboard.getText()?.text
                    if (!clip.isNullOrBlank()) {
                        onPaste(clip)
                        onToast(strings.pasted)
                    } else {
                        onDismiss()
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }

            ActionMenuRow(Icons.Rounded.ContentCopy, strings.copy) {
                val res = target.result.ifEmpty { target.expression }
                if (res.isNotEmpty()) {
                    val clean = res.replace(" ", "")
                    clipboard.setText(AnnotatedString(clean))
                    onToast("${strings.copied}: $clean")
                }
                onDismiss()
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            ActionMenuRow(Icons.Rounded.ContentCopy, strings.copyExpr) {
                if (target.expression.isNotEmpty()) {
                    clipboard.setText(AnnotatedString(target.expression))
                    onToast(strings.copied)
                }
                onDismiss()
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            ActionMenuRow(Icons.Rounded.Code, strings.copyLatex) {
                val latex = MathEngine.toLatex(target.expression)
                if (latex.isNotEmpty()) {
                    clipboard.setText(AnnotatedString(latex))
                    onToast("LaTeX: $latex")
                }
                onDismiss()
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            ActionMenuRow(Icons.Rounded.Share, strings.share) {
                val shareBody = if (target.result.isNotEmpty()) "${target.expression} = ${target.result}" else target.expression
                if (shareBody.isNotBlank()) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, strings.share))
                }
                onDismiss()
            }

            if (onDeleteEntry != null) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ActionMenuRow(Icons.Rounded.DeleteOutline, strings.clear) { onDeleteEntry() }
            }
        }
    }
}

@Composable
private fun ActionMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ExpressionDetailsBottomSheet(
    target: MenuTarget,
    strings: AppStrings,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val value = target.numericValue
    val latex = MathEngine.toLatex(target.expression)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.calcExprDetails, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            if (target.expression.isNotEmpty()) {
                DetailRow("Expression", target.expression) {
                    clipboard.setText(AnnotatedString(target.expression)); onToast(strings.copied)
                }
                DetailRow("LaTeX", latex) {
                    clipboard.setText(AnnotatedString(latex)); onToast(strings.copied)
                }
            }

            if (value != null && !value.isNaN() && !value.isInfinite()) {
                val dec = MathEngine.formatDecimal(value, MathEngine.MAX_PRECISION, grouped = true)
                DetailRow("Decimal (Max Precision)", dec) {
                    clipboard.setText(AnnotatedString(dec.replace(" ", ""))); onToast(strings.copied)
                }
                MathEngine.toExactFraction(value)?.let { frac ->
                    DetailRow("Exact Fraction", frac) {
                        clipboard.setText(AnnotatedString(frac)); onToast(strings.copied)
                    }
                }
                val sci = MathEngine.toScientific(value, MathEngine.MAX_PRECISION)
                DetailRow("Scientific", sci) {
                    clipboard.setText(AnnotatedString(sci)); onToast(strings.copied)
                }
                val eng = MathEngine.toEngineering(value, MathEngine.MAX_PRECISION)
                DetailRow("Engineering", eng) {
                    clipboard.setText(AnnotatedString(eng)); onToast(strings.copied)
                }
                val pct = "${MathEngine.formatDecimal(value * 100.0, 6)}%"
                DetailRow("Percentage", pct) {
                    clipboard.setText(AnnotatedString(pct)); onToast(strings.copied)
                }
                val dms = MathEngine.toDms(value)
                DetailRow("Degrees / DMS", dms) {
                    clipboard.setText(AnnotatedString(dms)); onToast(strings.copied)
                }
                if (abs(value - floor(value)) < 1e-9 && value >= 2.0 && value <= 1e12) {
                    val factors = MathEngine.primeFactorize(value)
                    DetailRow("Prime Factors", factors) {
                        clipboard.setText(AnnotatedString(factors)); onToast(strings.copied)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, onCopy: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onCopy)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(value, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ResultText(
    displayedResult: String,
    state: CalculatorUiState,
    palette: CalculatorSkinPalette,
    isCompact: Boolean = false
) {
    val sizeSp = when {
        state.isError -> 18.sp
        displayedResult.length > 18 -> 19.sp
        displayedResult.length > 14 -> 22.sp
        isCompact && state.justEvaluated -> 25.sp
        isCompact -> 23.sp
        state.justEvaluated -> 28.sp
        else -> 24.sp
    }
    Text(
        text = displayedResult,
        style = TextStyle(
            fontSize = sizeSp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (state.justEvaluated) FontWeight.Bold else FontWeight.Medium,
            color = when {
                state.isError -> palette.alphaKeyBg
                state.justEvaluated -> palette.displayPrimaryText
                else -> palette.displaySecondaryText
            },
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun StatusBadge(label: String, active: Boolean, palette: CalculatorSkinPalette) {
    if (active) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(palette.displayPrimaryText)
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = palette.displayBg
            )
        }
    } else {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = palette.displayStatusText.copy(alpha = 0.35f)
        )
    }
}

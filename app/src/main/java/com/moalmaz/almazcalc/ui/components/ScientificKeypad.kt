@file:OptIn(ExperimentalFoundationApi::class)

package com.moalmaz.almazcalc.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moalmaz.almazcalc.ui.screens.CalcMode
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinPalette
import com.moalmaz.almazcalc.util.HapticHelper
import com.moalmaz.almazcalc.viewmodel.CalculatorUiState
import com.moalmaz.almazcalc.viewmodel.CalculatorViewModel
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun QuickToolbar(
    state: CalculatorUiState,
    palette: CalculatorSkinPalette,
    onOpenMenu: () -> Unit,
    onOpenSkins: () -> Unit,
    onOpenConstants: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenHistory: () -> Unit,
    onCycleAngle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    fun buzz() = HapticHelper.triggerKeyPress(context, view, state.settings.hapticEnabled, state.settings.vibrationStrength)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarIconButton(Icons.Rounded.Menu, "Menu", palette) { buzz(); onOpenMenu() }
            ToolbarIconButton(Icons.Rounded.Palette, "Skins", palette) { buzz(); onOpenSkins() }
            ToolbarIconButton(Icons.Rounded.Functions, "Constants", palette) { buzz(); onOpenConstants() }
            ToolbarIconButton(Icons.Rounded.Settings, "Settings", palette) { buzz(); onOpenSettings() }
            ToolbarIconButton(Icons.Rounded.SwapHoriz, "Converter", palette) { buzz(); onOpenConverter() }
            ToolbarIconButton(Icons.Rounded.History, "History", palette) { buzz(); onOpenHistory() }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.toolbarIconBg)
                    .clickable { buzz(); onCycleAngle() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.settings.angleUnit.label,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.toolbarIconTint,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    palette: CalculatorSkinPalette,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(35.dp)
                .clip(CircleShape)
                .background(palette.toolbarIconBg)
                .indication(interactionSource, LocalIndication.current),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, tint = palette.toolbarIconTint, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun ScientificKeypad(
    state: CalculatorUiState,
    palette: CalculatorSkinPalette,
    viewModel: CalculatorViewModel,
    onOpenModeMenu: () -> Unit,
    onOpenModeDirect: (CalcMode) -> Unit,
    onOpenConverter: () -> Unit,
    onOpenConstants: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenVariables: () -> Unit,
    onRequestClearVariables: () -> Unit,
    onRequestClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current

    fun feedback() {
        HapticHelper.triggerKeyPress(context, view, state.settings.hapticEnabled, state.settings.vibrationStrength)
    }

    fun longFeedback() {
        HapticHelper.triggerLongPress(context, view, state.settings.hapticEnabled, state.settings.vibrationStrength)
    }

    fun copyResultToClipboard() {
        val toCopy = state.finalResult.ifEmpty { state.liveResult.ifEmpty { state.expression } }
        if (toCopy.isNotEmpty()) {
            val clean = toCopy.replace(" ", "")
            clipboard.setText(AnnotatedString(clean))
            viewModel.showToast(viewModel.copiedToast(clean))
        }
        viewModel.clearModifiers()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.fillMaxSize()) {
            // ================= TOP CONTROL BLOCK =================
            Row(
                modifier = Modifier.fillMaxWidth().weight(2.02f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(2f).fillMaxHeight()) {
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        CalcKey(
                            label = "SHIFT", bg = palette.shiftKeyBg, fg = palette.shiftKeyText,
                            palette = palette, modifier = Modifier.weight(1f), fontSize = 11.sp,
                            highlighted = state.isShift,
                            onClick = { feedback(); viewModel.toggleShift() }
                        )
                        CalcKey(
                            label = "ALPHA", bg = palette.alphaKeyBg, fg = palette.alphaKeyText,
                            palette = palette, modifier = Modifier.weight(1f), fontSize = 11.sp,
                            highlighted = state.isAlpha,
                            onClick = { feedback(); viewModel.toggleAlpha() }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        CalcKey(
                            label = "CALC", bg = palette.sciKeyBg, fg = palette.sciKeyText,
                            palette = palette, modifier = Modifier.weight(1f),
                            shiftHint = "SOLVE", hintFontSize = 10.5.sp, alphaHint = "=", fontSize = 11.sp,
                            onClick = {
                                feedback()
                                when {
                                    state.isShift -> viewModel.solveCurrentExpression()
                                    state.isAlpha -> viewModel.insertToken("=")
                                    else -> viewModel.evaluateExpression()
                                }
                            },
                            onLongClick = { longFeedback(); viewModel.solveCurrentExpression() }
                        )
                        CalcKey(
                            label = "∫dx", bg = palette.sciKeyBg, fg = palette.sciKeyText,
                            palette = palette, modifier = Modifier.weight(1f),
                            shiftHint = "d/dx", hintFontSize = 10.5.sp, alphaHint = ",", fontSize = 12.sp,
                            onClick = {
                                feedback()
                                when {
                                    state.isShift -> viewModel.insertToken("d/dx(,)", cursorOffsetFromEnd = 2)
                                    state.isAlpha -> viewModel.insertToken(",")
                                    else -> viewModel.insertToken("∫(,,)", cursorOffsetFromEnd = 3)
                                }
                            },
                            onLongClick = { longFeedback(); viewModel.insertToken("d/dx(,)", cursorOffsetFromEnd = 2) }
                        )
                    }
                }

                CalculatorDPad(
                    palette = palette,
                    onUp = { feedback(); viewModel.navigateUpOrNumerator() },
                    onDown = { feedback(); viewModel.navigateDownOrDenominator() },
                    onLeft = { feedback(); viewModel.moveCursorLeft() },
                    onRight = { feedback(); viewModel.moveCursorRight() },
                    onCenter = { feedback(); viewModel.evaluateExpression() },
                    modifier = Modifier.weight(1.9f).fillMaxHeight()
                )

                Column(modifier = Modifier.weight(2f).fillMaxHeight()) {
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        CalcKey(
                            label = "MODE", bg = palette.sciKeyBg, fg = palette.sciKeyText,
                            palette = palette, modifier = Modifier.weight(1f), fontSize = 11.sp,
                            onClick = { feedback(); onOpenModeMenu() }
                        )
                        CalcKey(
                            label = "2nd", bg = palette.sciKeyBg, fg = palette.sciKeyText,
                            palette = palette, modifier = Modifier.weight(1f), fontSize = 11.sp,
                            highlighted = state.isSecond,
                            onClick = { feedback(); viewModel.toggleSecond() }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        CalcKey(
                            label = "x⁻¹", bg = palette.sciKeyBg, fg = palette.sciKeyText,
                            palette = palette, modifier = Modifier.weight(1f),
                            shiftHint = "x!", hintFontSize = 10.5.sp, alphaHint = "BASE", fontSize = 12.sp,
                            onClick = {
                                feedback()
                                when {
                                    state.isShift -> viewModel.insertToken("!")
                                    state.isAlpha -> { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.BASE_N) }
                                    else -> viewModel.insertToken("⁻¹")
                                }
                            },
                            onLongClick = { longFeedback(); viewModel.insertToken("!") }
                        )
                        CalcKey(
                            label = "logₓy", bg = palette.sciKeyBg, fg = palette.sciKeyText,
                            palette = palette, modifier = Modifier.weight(1f),
                            shiftHint = "Σ", hintFontSize = 10.5.sp, alphaHint = "Π", fontSize = 11.sp,
                            onClick = {
                                feedback()
                                when {
                                    state.isShift -> viewModel.insertToken("Σ(,,)", cursorOffsetFromEnd = 3)
                                    state.isAlpha -> viewModel.insertToken("Π(,,)", cursorOffsetFromEnd = 3)
                                    else -> viewModel.insertToken("logb(,)", cursorOffsetFromEnd = 2)
                                }
                            },
                            onLongClick = { longFeedback(); viewModel.insertToken("Σ(,,)", cursorOffsetFromEnd = 3) }
                        )
                    }
                }
            }

            // ================= SCIENTIFIC ROW 1 (STACKED x/y & √x) =================
            Row(modifier = Modifier.fillMaxWidth().weight(1.10f)) {
                CalcCustomKey(
                    bg = palette.sciKeyBg, palette = palette,
                    shiftHint = "S⇔D", alphaHint = "÷R",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> { viewModel.clearModifiers(); viewModel.toggleFractionFormat() }
                            state.isAlpha -> viewModel.insertToken("mod(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.insertFraction()
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); viewModel.toggleFractionFormat() }
                ) {
                    StackedFractionGlyph(color = palette.sciKeyText)
                }

                CalcCustomKey(
                    bg = palette.sciKeyBg, palette = palette,
                    shiftHint = "∛x", alphaHint = "mod",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        feedback()
                        when {
                            state.isShift || state.isSecond -> viewModel.insertToken("∛()", cursorOffsetFromEnd = 1)
                            state.isAlpha -> viewModel.insertToken("mod(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.insertToken("√()", cursorOffsetFromEnd = 1)
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("∛()", cursorOffsetFromEnd = 1) }
                ) {
                    RadicalKeyGlyph(color = palette.sciKeyText, showCubeIndex = state.isSecond)
                }

                CalcKey(
                    label = if (state.isSecond) "x³" else "x²",
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "x³",
                    onClick = {
                        feedback()
                        if (state.isShift || state.isSecond) viewModel.insertToken("³") else viewModel.insertToken("²")
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("³") }
                )

                CalcKey(
                    label = if (state.isSecond) "ʸ√x" else "xʸ",
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "ʸ√x",
                    onClick = {
                        feedback()
                        if (state.isShift || state.isSecond) viewModel.insertToken("nthroot(,)", cursorOffsetFromEnd = 2)
                        else viewModel.insertToken("^()", cursorOffsetFromEnd = 1)
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("nthroot(,)", cursorOffsetFromEnd = 2) }
                )

                CalcKey(
                    label = if (state.isSecond) "log₂" else "log",
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "10ˣ",
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("10^()", cursorOffsetFromEnd = 1)
                            state.isSecond -> viewModel.insertToken("log₂()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("log()", cursorOffsetFromEnd = 1)
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("10^()", cursorOffsetFromEnd = 1) }
                )

                CalcKey(
                    label = if (state.isSecond) "exp" else "ln",
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "eˣ", alphaHint = "e",
                    onClick = {
                        feedback()
                        when {
                            state.isShift || state.isSecond -> viewModel.insertToken("e^()", cursorOffsetFromEnd = 1)
                            state.isAlpha -> viewModel.insertToken("e")
                            else -> viewModel.insertToken("ln()", cursorOffsetFromEnd = 1)
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("e^()", cursorOffsetFromEnd = 1) }
                )
            }

            // ================= SCIENTIFIC ROW 2 =================
            Row(modifier = Modifier.fillMaxWidth().weight(1.06f)) {
                CalcKey(
                    label = "(−)", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "min", alphaHint = "A",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("A")
                            state.isShift -> viewModel.insertToken("min(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.insertToken("−")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("min(,)", cursorOffsetFromEnd = 2) }
                )

                CalcKey(
                    label = "° ' \"", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "FACT", alphaHint = "B",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("B")
                            state.isShift -> viewModel.applyPrimeFactorization()
                            else -> viewModel.toggleDmsFormat()
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.applyPrimeFactorization() }
                )

                CalcKey(
                    label = "hyp", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "|x|", alphaHint = "C", highlighted = state.isHyp,
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("C")
                            state.isShift -> viewModel.insertToken("abs()", cursorOffsetFromEnd = 1)
                            else -> viewModel.toggleHyp()
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("abs()", cursorOffsetFromEnd = 1) }
                )

                CalcKey(
                    label = when { state.isHyp -> "sinh"; state.isSecond -> "csc"; else -> "sin" },
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette, modifier = Modifier.weight(1f),
                    shiftHint = if (state.isHyp) "sinh⁻¹" else "sin⁻¹", alphaHint = "D",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("D")
                            state.isShift && state.isHyp -> viewModel.insertToken("sinh⁻¹()", cursorOffsetFromEnd = 1)
                            state.isShift -> viewModel.insertToken("sin⁻¹()", cursorOffsetFromEnd = 1)
                            state.isHyp -> viewModel.insertToken("sinh()", cursorOffsetFromEnd = 1)
                            state.isSecond -> viewModel.insertToken("csc()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("sin()", cursorOffsetFromEnd = 1)
                        }
                    },
                    onLongClick = {
                        longFeedback()
                        if (state.isHyp) viewModel.insertToken("sinh⁻¹()", cursorOffsetFromEnd = 1)
                        else viewModel.insertToken("sin⁻¹()", cursorOffsetFromEnd = 1)
                    }
                )

                CalcKey(
                    label = when { state.isHyp -> "cosh"; state.isSecond -> "sec"; else -> "cos" },
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette, modifier = Modifier.weight(1f),
                    shiftHint = if (state.isHyp) "cosh⁻¹" else "cos⁻¹", alphaHint = "E",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("E")
                            state.isShift && state.isHyp -> viewModel.insertToken("cosh⁻¹()", cursorOffsetFromEnd = 1)
                            state.isShift -> viewModel.insertToken("cos⁻¹()", cursorOffsetFromEnd = 1)
                            state.isHyp -> viewModel.insertToken("cosh()", cursorOffsetFromEnd = 1)
                            state.isSecond -> viewModel.insertToken("sec()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("cos()", cursorOffsetFromEnd = 1)
                        }
                    },
                    onLongClick = {
                        longFeedback()
                        if (state.isHyp) viewModel.insertToken("cosh⁻¹()", cursorOffsetFromEnd = 1)
                        else viewModel.insertToken("cos⁻¹()", cursorOffsetFromEnd = 1)
                    }
                )

                CalcKey(
                    label = when { state.isHyp -> "tanh"; state.isSecond -> "cot"; else -> "tan" },
                    bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette, modifier = Modifier.weight(1f),
                    shiftHint = if (state.isHyp) "tanh⁻¹" else "tan⁻¹", alphaHint = "F",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("F")
                            state.isShift && state.isHyp -> viewModel.insertToken("tanh⁻¹()", cursorOffsetFromEnd = 1)
                            state.isShift -> viewModel.insertToken("tan⁻¹()", cursorOffsetFromEnd = 1)
                            state.isHyp -> viewModel.insertToken("tanh()", cursorOffsetFromEnd = 1)
                            state.isSecond -> viewModel.insertToken("cot()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("tan()", cursorOffsetFromEnd = 1)
                        }
                    },
                    onLongClick = {
                        longFeedback()
                        if (state.isHyp) viewModel.insertToken("tanh⁻¹()", cursorOffsetFromEnd = 1)
                        else viewModel.insertToken("tan⁻¹()", cursorOffsetFromEnd = 1)
                    }
                )
            }

            // ================= SCIENTIFIC ROW 3 =================
            Row(modifier = Modifier.fillMaxWidth().weight(1.06f)) {
                CalcKey(
                    label = "RCL", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "STO", alphaHint = "VARS",
                    highlighted = state.isRclPending || state.isStoPending,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.startSto()
                            state.isAlpha -> { viewModel.clearModifiers(); onOpenVariables() }
                            else -> viewModel.startRcl()
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.startSto() }
                )

                CalcKey(
                    label = "ENG", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "cot", alphaHint = "max",
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("cot()", cursorOffsetFromEnd = 1)
                            state.isAlpha -> viewModel.insertToken("max(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.toggleEngineeringFormat()
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("cot()", cursorOffsetFromEnd = 1) }
                )

                CalcKey(
                    label = "(", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "%", alphaHint = "cot⁻¹",
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("%")
                            state.isAlpha -> viewModel.insertToken("cot⁻¹()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("(")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("%") }
                )

                CalcKey(
                    label = ")", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = ",", alphaHint = "X",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("X")
                            state.isShift -> viewModel.insertToken(",")
                            else -> viewModel.insertToken(")")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken(",") }
                )

                CalcKey(
                    label = "S⇔D", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "EQN", alphaHint = "Y",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("Y")
                            state.isShift -> { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.POLY_2) }
                            else -> viewModel.toggleFractionFormat()
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.POLY_2) }
                )

                CalcKey(
                    label = "M+", bg = palette.sciKeyBg, fg = palette.sciKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "M−", alphaHint = "M",
                    onClick = {
                        feedback()
                        when {
                            state.isStoPending || state.isRclPending || state.isAlpha -> viewModel.handleVariableKey("M")
                            state.isShift -> viewModel.memoryAdd(subtract = true)
                            else -> viewModel.memoryAdd(subtract = false)
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.memoryAdd(subtract = true) }
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // ================= NUMERIC PAD (FULL EDGE-TO-EDGE TOUCH + LONG-PRESS = SHIFT) =================
            Row(modifier = Modifier.fillMaxWidth().weight(1.24f)) {
                CalcKey(
                    label = "7", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "CONST", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenConstants() } else viewModel.insertToken("7")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenConstants() }
                )
                CalcKey(
                    label = "8", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "CONV", alphaHint = "∞", fontSize = 20.sp, cornerRadius = 11.dp,
                    hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> { viewModel.clearModifiers(); onOpenConverter() }
                            state.isAlpha -> viewModel.insertToken("∞")
                            else -> viewModel.insertToken("8")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenConverter() }
                )
                CalcKey(
                    label = "9", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "CLRv", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onRequestClearVariables() } else viewModel.insertToken("9")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onRequestClearVariables() }
                )
                CalcIconKey(
                    icon = Icons.Rounded.Backspace, contentDescription = "Delete",
                    bg = palette.delAcKeyBg, fg = palette.delAcKeyText, palette = palette,
                    modifier = Modifier.weight(1f), cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = { feedback(); viewModel.backspace() },
                    onLongClick = { longFeedback(); viewModel.clearExpression() }
                )
                CalcKey(
                    label = "AC", bg = palette.delAcKeyBg, fg = palette.delAcKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "CLR ALL", fontSize = 18.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onRequestClearAll() } else viewModel.clearExpression()
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onRequestClearAll() }
                )
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1.24f)) {
                CalcKey(
                    label = "4", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "MATRIX", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.MATRIX) } else viewModel.insertToken("4")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.MATRIX) }
                )
                CalcKey(
                    label = "5", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "VECTOR", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.VECTOR) } else viewModel.insertToken("5")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.VECTOR) }
                )
                CalcKey(
                    label = "6", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "TABLE", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.TABLE) } else viewModel.insertToken("6")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.TABLE) }
                )
                CalcKey(
                    label = "×", bg = palette.opKeyBg, fg = palette.opKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "nPr", alphaHint = "GCD", fontSize = 21.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("nPr(,)", cursorOffsetFromEnd = 2)
                            state.isAlpha -> viewModel.insertToken("gcd(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.insertToken("×")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("nPr(,)", cursorOffsetFromEnd = 2) }
                )
                CalcKey(
                    label = "÷", bg = palette.opKeyBg, fg = palette.opKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "nCr", alphaHint = "LCM", fontSize = 21.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("nCr(,)", cursorOffsetFromEnd = 2)
                            state.isAlpha -> viewModel.insertToken("lcm(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.insertToken("÷")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("nCr(,)", cursorOffsetFromEnd = 2) }
                )
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1.24f)) {
                CalcKey(
                    label = "1", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "STAT", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.STAT_DISTR) } else viewModel.insertToken("1")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.STAT_DISTR) }
                )
                CalcKey(
                    label = "2", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "CMPLX", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.CMPLX) } else viewModel.insertToken("2")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.CMPLX) }
                )
                CalcKey(
                    label = "3", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "DISTR", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenModeDirect(CalcMode.STAT_DISTR) } else viewModel.insertToken("3")
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenModeDirect(CalcMode.STAT_DISTR) }
                )
                CalcKey(
                    label = "+", bg = palette.opKeyBg, fg = palette.opKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "Pol", alphaHint = "Ceil", fontSize = 21.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("pol(,)", cursorOffsetFromEnd = 2)
                            state.isAlpha -> viewModel.insertToken("ceil()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("+")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("pol(,)", cursorOffsetFromEnd = 2) }
                )
                CalcKey(
                    label = "−", bg = palette.opKeyBg, fg = palette.opKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "Rec", alphaHint = "Floor", fontSize = 21.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("rec(,)", cursorOffsetFromEnd = 2)
                            state.isAlpha -> viewModel.insertToken("floor()", cursorOffsetFromEnd = 1)
                            else -> viewModel.insertToken("−")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("rec(,)", cursorOffsetFromEnd = 2) }
                )
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1.24f)) {
                CalcKey(
                    label = "0", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "COPY", alphaHint = "PASTE", fontSize = 20.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> copyResultToClipboard()
                            state.isAlpha -> {
                                val pasted = clipboard.getText()?.text ?: ""
                                if (pasted.isNotEmpty()) viewModel.pasteText(pasted) else viewModel.clearModifiers()
                            }
                            else -> viewModel.insertToken("0")
                        }
                    },
                    onLongClick = { longFeedback(); copyResultToClipboard() }
                )
                CalcKey(
                    label = ".", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "Ran#", alphaHint = "RanInt", fontSize = 22.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("rand()")
                            state.isAlpha -> viewModel.insertToken("randint(,)", cursorOffsetFromEnd = 2)
                            else -> viewModel.insertToken(".")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("rand()") }
                )
                CalcKey(
                    label = "Exp", bg = palette.numKeyBg, fg = palette.numKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "π", alphaHint = "e", fontSize = 17.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        when {
                            state.isShift -> viewModel.insertToken("π")
                            state.isAlpha -> viewModel.insertToken("e")
                            else -> viewModel.insertToken("×10^")
                        }
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("π") }
                )
                CalcKey(
                    label = "Ans", bg = palette.opKeyBg, fg = palette.opKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "PreAns", fontSize = 16.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) viewModel.insertToken("PreAns") else viewModel.insertToken("Ans")
                    },
                    onLongClick = { longFeedback(); viewModel.insertToken("PreAns") }
                )
                CalcKey(
                    label = "=", bg = palette.equalsKeyBg, fg = palette.equalsKeyText, palette = palette,
                    modifier = Modifier.weight(1f), shiftHint = "History", fontSize = 22.sp, cornerRadius = 11.dp, hintFontSize = 11.sp,
                    onClick = {
                        feedback()
                        if (state.isShift) { viewModel.clearModifiers(); onOpenHistory() } else viewModel.evaluateExpression()
                    },
                    onLongClick = { longFeedback(); viewModel.clearModifiers(); onOpenHistory() }
                )
            }
        }
    }
}

@Composable
private fun StackedFractionGlyph(color: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "x",
            style = TextStyle(
                fontSize = 11.5.sp, lineHeight = 11.5.sp,
                fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold,
                color = color, platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
        Spacer(Modifier.height(1.5.dp))
        Box(modifier = Modifier.width(15.dp).height(1.4.dp).background(color))
        Spacer(Modifier.height(1.dp))
        Text(
            text = "y",
            style = TextStyle(
                fontSize = 11.sp, lineHeight = 11.sp,
                fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
                color = color, platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
    }
}

@Composable
private fun RadicalKeyGlyph(color: Color, showCubeIndex: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showCubeIndex) {
            Text(
                text = "3",
                style = TextStyle(
                    fontSize = 8.sp, fontWeight = FontWeight.Bold, color = color,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                modifier = Modifier.align(Alignment.Top).padding(end = 1.dp)
            )
        }
        Box(
            modifier = Modifier
                .drawBehind {
                    val strokeW = 1.4.dp.toPx()
                    val w = size.width
                    val h = size.height
                    val hookW = 9.5.dp.toPx()
                    val path = Path().apply {
                        moveTo(0f, h * 0.58f)
                        lineTo(hookW * 0.28f, h * 0.52f)
                        lineTo(hookW * 0.62f, h * 0.92f)
                        lineTo(hookW, strokeW)
                        lineTo(w, strokeW)
                        lineTo(w, strokeW + 2.2.dp.toPx())
                    }
                    drawPath(
                        path = path, color = color,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                .padding(start = 11.dp, top = 2.5.dp, end = 3.dp, bottom = 0.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "x",
                style = TextStyle(
                    fontSize = 13.5.sp, lineHeight = 13.5.sp,
                    fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold,
                    color = color, platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
        }
    }
}

// --- Full-Cell Edge-to-Edge Touch Container (Zero Dead Zones + Ripple + Long-Press) ---
@Composable
private fun CalcCustomKey(
    bg: Color,
    palette: CalculatorSkinPalette,
    modifier: Modifier = Modifier,
    shiftHint: String = "",
    alphaHint: String = "",
    hintFontSize: TextUnit = 10.sp,
    cornerRadius: Dp = 8.dp,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hintStyle = TextStyle(
        fontSize = hintFontSize,
        lineHeight = (hintFontSize.value + 1.5f).sp,
        fontWeight = FontWeight.Bold,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val hintRowHeight = if (hintFontSize.value >= 10.8f) 16.5.dp else 15.dp

    // Touch target spans 100% of the cell width & height (including edges, corners & hint row)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 2.dp, vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(hintRowHeight)
                .padding(horizontal = 1.dp, vertical = 0.5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = shiftHint,
                style = hintStyle.copy(color = palette.shiftHintColor),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
            if (alphaHint.isNotEmpty()) {
                Text(
                    text = alphaHint,
                    style = hintStyle.copy(color = palette.alphaHintColor),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(cornerRadius))
                .background(bg)
                .indication(interactionSource, LocalIndication.current)
                .then(if (highlighted) Modifier.border(1.8.dp, palette.accentColor, RoundedCornerShape(cornerRadius)) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    bg: Color,
    fg: Color,
    palette: CalculatorSkinPalette,
    modifier: Modifier = Modifier,
    shiftHint: String = "",
    alphaHint: String = "",
    fontSize: TextUnit = 13.sp,
    hintFontSize: TextUnit = 10.sp,
    cornerRadius: Dp = 8.dp,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    CalcCustomKey(
        bg = bg, palette = palette, modifier = modifier,
        shiftHint = shiftHint, alphaHint = alphaHint,
        hintFontSize = hintFontSize,
        cornerRadius = cornerRadius, highlighted = highlighted,
        onClick = onClick, onLongClick = onLongClick
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun CalcIconKey(
    icon: ImageVector,
    contentDescription: String,
    bg: Color,
    fg: Color,
    palette: CalculatorSkinPalette,
    modifier: Modifier = Modifier,
    shiftHint: String = "",
    hintFontSize: TextUnit = 11.sp,
    cornerRadius: Dp = 11.dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    CalcCustomKey(
        bg = bg, palette = palette, modifier = modifier,
        shiftHint = shiftHint, hintFontSize = hintFontSize, cornerRadius = cornerRadius,
        onClick = onClick, onLongClick = onLongClick
    ) {
        Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(21.dp))
    }
}

// --- Full-Surface Edge-to-Edge D-Pad (Every pixel responds cleanly!) ---
@Composable
private fun CalculatorDPad(
    palette: CalculatorSkinPalette,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestUp by rememberUpdatedState(onUp)
    val latestDown by rememberUpdatedState(onDown)
    val latestLeft by rememberUpdatedState(onLeft)
    val latestRight by rememberUpdatedState(onRight)
    val latestCenter by rememberUpdatedState(onCenter)

    Box(
        modifier = modifier
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(palette.dpadOuterBg)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val centerRadius = min(size.width, size.height) * 0.23f
                    when {
                        hypot(dx, dy) <= centerRadius -> latestCenter()
                        abs(dx) > abs(dy) -> if (dx < 0f) latestLeft() else latestRight()
                        else -> if (dy < 0f) latestUp() else latestDown()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.KeyboardArrowUp, "Up", tint = palette.dpadIconTint,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(18.dp)
        )
        Icon(
            Icons.Rounded.KeyboardArrowDown, "Down", tint = palette.dpadIconTint,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(18.dp)
        )
        Icon(
            Icons.Rounded.KeyboardArrowLeft, "Left", tint = palette.dpadIconTint,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 7.dp).size(18.dp)
        )
        Icon(
            Icons.Rounded.KeyboardArrowRight, "Right", tint = palette.dpadIconTint,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 7.dp).size(18.dp)
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(palette.dpadInnerBg)
        )
    }
}

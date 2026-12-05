@file:OptIn(ExperimentalMaterial3Api::class)

package com.moalmaz.almazcalc

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import com.moalmaz.almazcalc.data.CalculatorStorage
import com.moalmaz.almazcalc.ui.theme.skinPaletteFor
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moalmaz.almazcalc.data.AppLanguage
import com.moalmaz.almazcalc.data.stringsFor
import com.moalmaz.almazcalc.engine.MathEngine
import com.moalmaz.almazcalc.ui.components.CalculatorDisplay
import com.moalmaz.almazcalc.ui.components.QuickToolbar
import com.moalmaz.almazcalc.ui.components.ScientificKeypad
import com.moalmaz.almazcalc.ui.screens.CalcMode
import com.moalmaz.almazcalc.ui.screens.CalculationModeBottomSheet
import com.moalmaz.almazcalc.ui.screens.ConstantsBottomSheet
import com.moalmaz.almazcalc.ui.screens.HistoryBottomSheet
import com.moalmaz.almazcalc.ui.screens.ModeToolBottomSheet
import com.moalmaz.almazcalc.ui.screens.SettingsBottomSheet
import com.moalmaz.almazcalc.ui.screens.SkinsBottomSheet
import com.moalmaz.almazcalc.ui.screens.UnitConverterBottomSheet
import com.moalmaz.almazcalc.ui.screens.VariablesBottomSheet
import com.moalmaz.almazcalc.ui.theme.CalculatorSkinId
import com.moalmaz.almazcalc.ui.theme.resolveSkinPalette
import com.moalmaz.almazcalc.viewmodel.CalculatorViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Paint the window with the saved skin's background before the first Compose frame,
        // so the default black does not flash when the app opens.
        run {
            val saved = CalculatorStorage(this).loadSettings()
            val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val bg = skinPaletteFor(saved.skin, this, isDark).bodyBg.toArgb()
            window.setBackgroundDrawable(ColorDrawable(bg))
        }
        setContent { AlmazCalcRoot() }
    }
}

private enum class ActiveSheet {
    NONE, MODES, MODE_TOOL, SKINS, CONVERTER, CONSTANTS, HISTORY, VARIABLES, SETTINGS
}

@Composable
fun AlmazCalcRoot(vm: CalculatorViewModel = viewModel(factory = CalculatorViewModel.factory(LocalContext.current.applicationContext as Application))) {
    val state by vm.uiState.collectAsState()
    val palette = resolveSkinPalette(state.settings.skin)
    val strings = stringsFor(state.settings.language)
    val context = LocalContext.current
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()

    val m3ColorScheme = when {
        state.settings.skin == CalculatorSkinId.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        palette.isDarkBody -> darkColorScheme(primary = palette.accentColor)
        else -> lightColorScheme(primary = palette.accentColor)
    }

    DisposableEffect(palette.isDarkBody, state.settings.keepScreenOn) {
        val activity = view.context as? ComponentActivity
        if (activity != null) {
            val barStyle = if (palette.isDarkBody) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            }
            activity.enableEdgeToEdge(
                statusBarStyle = barStyle,
                navigationBarStyle = barStyle
            )
            val window = activity.window
            if (state.settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { }
    }

    val layoutDir = if (state.settings.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.statusToast) {
        val msg = state.statusToast
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var confirmClearAction by remember { mutableStateOf<String?>(null) }
    var selectedToolMode by remember { mutableStateOf(CalcMode.CMPLX) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    fun openMode(mode: CalcMode) {
        when (mode) {
            CalcMode.MATH -> activeSheet = ActiveSheet.NONE
            CalcMode.UNIT_CONVERTER -> activeSheet = ActiveSheet.CONVERTER
            else -> {
                selectedToolMode = mode
                activeSheet = ActiveSheet.MODE_TOOL
            }
        }
    }

    MaterialTheme(colorScheme = m3ColorScheme) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(strings.appTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(strings.offlineBadge, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))

                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.Calculate, null) }, label = { Text(strings.calculator) }, selected = activeSheet == ActiveSheet.NONE, onClick = { scope.launch { drawerState.close() } }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.Apps, null) }, label = { Text(strings.calculationMode) }, selected = activeSheet == ActiveSheet.MODES || activeSheet == ActiveSheet.MODE_TOOL, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.MODES }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.SwapHoriz, null) }, label = { Text(strings.unitConverter) }, selected = activeSheet == ActiveSheet.CONVERTER, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.CONVERTER }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.Science, null) }, label = { Text(strings.constants) }, selected = activeSheet == ActiveSheet.CONSTANTS, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.CONSTANTS }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.History, null) }, label = { Text(strings.history) }, selected = activeSheet == ActiveSheet.HISTORY, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.HISTORY }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.Functions, null) }, label = { Text(strings.variables) }, selected = activeSheet == ActiveSheet.VARIABLES, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.VARIABLES }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.Palette, null) }, label = { Text(strings.skins) }, selected = activeSheet == ActiveSheet.SKINS, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.SKINS }, modifier = Modifier.padding(horizontal = 12.dp))
                        NavigationDrawerItem(icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text(strings.settings) }, selected = activeSheet == ActiveSheet.SETTINGS, onClick = { scope.launch { drawerState.close() }; activeSheet = ActiveSheet.SETTINGS }, modifier = Modifier.padding(horizontal = 12.dp))

                        Spacer(modifier = Modifier.weight(1f))
                        HorizontalDivider()
                        Text("Made with love by Mostafa Almaz 🤍", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
                    }
                }
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = palette.bodyBg) {
                    Box(modifier = Modifier.fillMaxSize().background(palette.bodyBg).statusBarsPadding().navigationBarsPadding()) {
                        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 6.dp)) {
                            CalculatorDisplay(
                                state = state,
                                strings = strings,
                                palette = palette,
                                onCursorMove = { vm.setCursorIndex(it) },
                                onPaste = { vm.pasteText(it) },
                                onInsertValue = { vm.insertValue(it) },
                                onLoadSessionEntry = { vm.loadSessionEntry(it) },
                                onRemoveSessionEntry = { vm.removeSessionEntry(it) },
                                onToast = { vm.showToast(it) },
                                modifier = Modifier.fillMaxWidth().weight(0.30f)
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            QuickToolbar(
                                state = state,
                                palette = palette,
                                onOpenMenu = { scope.launch { drawerState.open() } },
                                onOpenSkins = { activeSheet = ActiveSheet.SKINS },
                                onOpenConstants = { activeSheet = ActiveSheet.CONSTANTS },
                                onOpenSettings = { activeSheet = ActiveSheet.SETTINGS },
                                onOpenConverter = { activeSheet = ActiveSheet.CONVERTER },
                                onOpenHistory = { activeSheet = ActiveSheet.HISTORY },
                                onCycleAngle = { vm.cycleAngleUnit() }
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            ScientificKeypad(
                                state = state,
                                palette = palette,
                                viewModel = vm,
                                onOpenModeMenu = { activeSheet = ActiveSheet.MODES },
                                onOpenModeDirect = { openMode(it) },
                                onOpenConverter = { activeSheet = ActiveSheet.CONVERTER },
                                onOpenConstants = { activeSheet = ActiveSheet.CONSTANTS },
                                onOpenHistory = { activeSheet = ActiveSheet.HISTORY },
                                onOpenVariables = { activeSheet = ActiveSheet.VARIABLES },
                                onRequestClearVariables = { confirmClearAction = "VARS" },
                                onRequestClearAll = { confirmClearAction = "ALL" },
                                modifier = Modifier.fillMaxWidth().weight(0.70f)
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp, start = 16.dp, end = 16.dp)
                        )
                    }
                }
            }

            when (activeSheet) {
                ActiveSheet.MODES -> CalculationModeBottomSheet(state.settings.language, strings, { openMode(it) }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.MODE_TOOL -> ModeToolBottomSheet(selectedToolMode, state.settings.language, strings, state.settings.angleUnit, state.variables, state.settings.precision, { vm.insertValue(it) }, { activeSheet = ActiveSheet.MODES }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.SKINS -> SkinsBottomSheet(state.settings.skin, state.settings.language, strings, { vm.setSkin(it) }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.CONVERTER -> UnitConverterBottomSheet(state.settings.language, strings, state.settings.precision, { vm.insertValue(it) }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.CONSTANTS -> ConstantsBottomSheet(state.settings.language, strings, { vm.insertValue(MathEngine.formatForInput(it)) }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.HISTORY -> HistoryBottomSheet(state.history, state.settings.language, strings, { vm.useHistoryExpression(it) }, { vm.clearHistory() }, { vm.showToast("${strings.copied}: $it") }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.VARIABLES -> VariablesBottomSheet(state.variables, state.settings.precision, state.settings.language, strings, { vm.insertToken(it) }, { vm.clearVariables() }) { activeSheet = ActiveSheet.NONE }
                ActiveSheet.SETTINGS -> SettingsBottomSheet(
                    settings = state.settings, strings = strings,
                    onLanguageChange = { vm.setLanguage(it) }, onAngleUnitChange = { vm.setAngleUnit(it) },
                    onDigitGroupingChange = { vm.setDigitGrouping(it) }, onHapticChange = { vm.setHapticEnabled(it) },
                    onVibrationStrengthChange = { vm.setVibrationStrength(it) },
                    onKeepScreenOnChange = { vm.setKeepScreenOn(it) }, onOpenSkins = { activeSheet = ActiveSheet.SKINS },
                    onDismiss = { activeSheet = ActiveSheet.NONE }
                )
                ActiveSheet.NONE -> Unit
            }

            val pendingClear = confirmClearAction
            if (pendingClear != null) {
                val isAr = state.settings.language == AppLanguage.ARABIC
                val isAll = pendingClear == "ALL"
                AlertDialog(
                    onDismissRequest = { confirmClearAction = null },
                    title = {
                        Text(
                            if (isAll) (if (isAr) "مسح المعادلة وكل المتغيرات؟" else "Clear Expression & All Variables?")
                            else (if (isAr) "مسح جميع متغيرات الذاكرة؟" else "Clear All Memory Variables?")
                        )
                    },
                    text = {
                        Text(
                            if (isAll) (if (isAr) "سيتم مسح الشاشة وتصفير جميع متغيرات الذاكرة المحفوظة (M و A–F و X و Y و Ans)." else "This will clear the screen and reset all saved memory variables (M, A–F, X, Y, Ans).")
                            else (if (isAr) "سيتم تصفير جميع متغيرات الذاكرة (M و A–F و X و Y و Ans)." else "This will reset all memory variables (M, A–F, X, Y, Ans) to 0.")
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmClearAction = null
                            if (isAll) vm.clearAll() else vm.clearVariables()
                        }) {
                            Text(if (isAr) "تأكيد المسح" else "Clear", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmClearAction = null }) {
                            Text(if (isAr) "إلغاء" else "Cancel")
                        }
                    }
                )
            }

        }
    }
}

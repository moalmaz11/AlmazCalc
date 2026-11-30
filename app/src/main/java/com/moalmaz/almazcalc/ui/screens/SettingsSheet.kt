@file:OptIn(ExperimentalMaterial3Api::class)

package com.moalmaz.almazcalc.ui.screens

import com.moalmaz.almazcalc.BuildConfig
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moalmaz.almazcalc.data.AppLanguage
import com.moalmaz.almazcalc.data.AppStrings
import com.moalmaz.almazcalc.data.UserSettings
import com.moalmaz.almazcalc.engine.AngleUnit
import com.moalmaz.almazcalc.util.HapticHelper
import com.moalmaz.almazcalc.util.VibrationStrength

@Composable
fun SettingsBottomSheet(
    settings: UserSettings,
    strings: AppStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onAngleUnitChange: (AngleUnit) -> Unit,
    onDigitGroupingChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onVibrationStrengthChange: (VibrationStrength) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onOpenSkins: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val view = LocalView.current

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.settings, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings.language, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(selected = settings.language == lang, onClick = { onLanguageChange(lang) }, label = { Text(lang.displayName) })
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(strings.skins, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { onDismiss(); onOpenSkins() }) { Text(strings.selectSkin) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(strings.angleUnit, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AngleUnit.entries.forEach { unit ->
                        FilterChip(selected = settings.angleUnit == unit, onClick = { onAngleUnitChange(unit) }, label = { Text(unit.label) })
                    }
                }
            }

            HorizontalDivider()

            ToggleRow(strings.digitGrouping, settings.digitGrouping, onDigitGroupingChange)
            ToggleRow(strings.hapticFeedback, settings.hapticEnabled) { enabled ->
                onHapticChange(enabled)
                if (enabled) {
                    HapticHelper.triggerKeyPress(context, view, enabled = true, strength = settings.vibrationStrength)
                }
            }

            if (settings.hapticEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VibrationStrength.entries.forEach { level ->
                        FilterChip(
                            selected = settings.vibrationStrength == level,
                            onClick = {
                                onVibrationStrengthChange(level)
                                HapticHelper.triggerKeyPress(context, view, enabled = true, strength = level)
                            },
                            label = {
                                Text(if (settings.language == AppLanguage.ARABIC) level.labelAr else level.labelEn)
                            }
                        )
                    }
                }
            }

            ToggleRow(strings.keepScreenOn, settings.keepScreenOn, onKeepScreenOnChange)

            HorizontalDivider()

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.appTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${strings.versionLabel} ${BuildConfig.VERSION_NAME} • ${strings.openSourceLicense}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Text(strings.offlineBadge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Made with love by Mostafa Almaz 🤍", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

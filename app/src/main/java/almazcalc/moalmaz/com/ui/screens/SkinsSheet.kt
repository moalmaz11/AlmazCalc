@file:OptIn(ExperimentalMaterial3Api::class)

package almazcalc.moalmaz.com.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import almazcalc.moalmaz.com.data.AppLanguage
import almazcalc.moalmaz.com.data.AppStrings
import almazcalc.moalmaz.com.ui.theme.CalculatorSkinId
import almazcalc.moalmaz.com.ui.theme.CalculatorSkinPalette
import almazcalc.moalmaz.com.ui.theme.resolveSkinPalette

@Composable
fun SkinsBottomSheet(
    currentSkin: CalculatorSkinId,
    language: AppLanguage,
    strings: AppStrings,
    onSelectSkin: (CalculatorSkinId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allSkins = CalculatorSkinId.entries
    var previewIndex by remember { mutableIntStateOf(allSkins.indexOf(currentSkin).coerceAtLeast(0)) }
    val tabListState = rememberLazyListState()

    val focusedSkin = allSkins[previewIndex]
    val focusedPalette = resolveSkinPalette(focusedSkin)

    LaunchedEffect(previewIndex) {
        tabListState.animateScrollToItem((previewIndex - 1).coerceAtLeast(0))
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header with counter (e.g., "Calculator skin  1 / 16")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(strings.selectSkin, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${previewIndex + 1} / ${allSkins.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Horizontal Scrollable Skin Tabs (Matches Screenshot 1 & 2!)
            LazyRow(
                state = tabListState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(allSkins) { index, skinId ->
                    val isFocused = index == previewIndex
                    val label = if (language == AppLanguage.ARABIC) skinId.nameAr else skinId.nameEn
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                previewIndex = index
                                onSelectSkin(skinId)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                            color = if (isFocused) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Large Realistic Calculator Preview Card
            MiniCalculatorPreviewCard(
                palette = focusedPalette,
                skinLabel = if (language == AppLanguage.ARABIC) focusedSkin.nameAr else focusedSkin.nameEn,
                isApplied = focusedSkin == currentSkin
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Bottom Navigation Bar: <  [Select]  [Random]  >
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        previewIndex = if (previewIndex == 0) allSkins.lastIndex else previewIndex - 1
                        onSelectSkin(allSkins[previewIndex])
                    }
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous")
                }

                Button(
                    onClick = {
                        onSelectSkin(focusedSkin)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.select)
                }

                OutlinedButton(
                    onClick = {
                        val choices = allSkins.indices.filter { it != previewIndex }
                        previewIndex = choices.random()
                        onSelectSkin(allSkins[previewIndex])
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.random)
                }

                IconButton(
                    onClick = {
                        previewIndex = (previewIndex + 1) % allSkins.size
                        onSelectSkin(allSkins[previewIndex])
                    }
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next")
                }
            }
        }
    }
}

@Composable
private fun MiniCalculatorPreviewCard(
    palette: CalculatorSkinPalette,
    skinLabel: String,
    isApplied: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(230.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = if (isApplied) 2.2.dp else 1.dp,
                color = if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp)
            )
            .background(palette.bodyBg)
            .padding(12.dp)
    ) {
        // Mini LCD Screen
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.displayBg)
                .border(1.dp, palette.displayBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "S A RCL NORM MATH FRAC",
                fontSize = 7.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.displayStatusText.copy(alpha = 0.7f)
            )
            Text(
                text = "√2/2 + √(2 + √2)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.SansSerif,
                color = palette.displayPrimaryText
            )
            Text(
                text = "2.554 881 7",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                color = palette.displayPrimaryText,
                modifier = Modifier.align(Alignment.End)
            )
        }

        Spacer(Modifier.height(10.dp))

        // Mini SHIFT / ALPHA / D-Pad / MODE / 2nd
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(5.dp)).background(palette.shiftKeyBg), contentAlignment = Alignment.Center) {
                Text("SHIFT", fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = palette.shiftKeyText)
            }
            Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(5.dp)).background(palette.alphaKeyBg), contentAlignment = Alignment.Center) {
                Text("ALPHA", fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = palette.alphaKeyText)
            }
            Box(Modifier.size(28.dp).clip(CircleShape).background(palette.dpadOuterBg), contentAlignment = Alignment.Center) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(palette.dpadInnerBg))
            }
            Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(5.dp)).background(palette.sciKeyBg), contentAlignment = Alignment.Center) {
                Text("MODE", fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = palette.sciKeyText)
            }
            Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(5.dp)).background(palette.sciKeyBg), contentAlignment = Alignment.Center) {
                Text("2nd", fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = palette.sciKeyText)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Mini Scientific 6-key row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("x/y", "√x", "x²", "sin", "cos", "tan").forEach { lbl ->
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(4.dp)).background(palette.sciKeyBg), contentAlignment = Alignment.Center) {
                    Text(lbl, fontSize = 7.sp, fontWeight = FontWeight.Medium, color = palette.sciKeyText)
                }
            }
        }

        Spacer(Modifier.height(7.dp))

        // Mini Numeric 5x3 grid
        val rows = listOf(
            listOf("7", "8", "9", "⌫", "AC"),
            listOf("4", "5", "6", "×", "÷"),
            listOf("1", "2", "3", "+", "=")
        )
        rows.forEachIndexed { rIdx, rowLabels ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowLabels.forEachIndexed { cIdx, lbl ->
                    val bg = when {
                        rIdx == 0 && cIdx >= 3 -> palette.delAcKeyBg
                        rIdx == 2 && cIdx == 4 -> palette.equalsKeyBg
                        cIdx >= 3 -> palette.opKeyBg
                        else -> palette.numKeyBg
                    }
                    val fg = when {
                        rIdx == 0 && cIdx >= 3 -> palette.delAcKeyText
                        rIdx == 2 && cIdx == 4 -> palette.equalsKeyText
                        cIdx >= 3 -> palette.opKeyText
                        else -> palette.numKeyText
                    }
                    Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(5.dp)).background(bg), contentAlignment = Alignment.Center) {
                        Text(lbl, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = fg)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = skinLabel,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (palette.isDarkBody) Color.White else Color(0xFF1A2026)
        )
    }
}

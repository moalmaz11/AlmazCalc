package com.moalmaz.almazcalc.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class CalculatorSkinId(val nameEn: String, val nameAr: String) {
    AMOLED_PRO("AMOLED Pro", "AMOLED برو"),
    PURE_AMOLED("Pure AMOLED", "AMOLED أسود"),
    MATERIAL_YOU("Material You", "Material You"),
    MATERIAL_DARK("Material Dark", "ماتيريال داكن"),
    MATERIAL_LIGHT("Material Light", "ماتيريال فاتح"),
    SLATE("Slate", "سليت كلاسيك"),
    MODERN("Modern", "مودرن فاتح"),
    SOLARIZE("Solarized Dark", "سولارايز داكن"),
    SOLARIZE_LIGHT("Solarized Light", "سولارايز فاتح"),
    ANALOG("Analog", "أنالوج كلاسيكي"),
    TAVERN("Tavern", "تافيرن دافئ"),
    TURQUOISE_WHITE("Turquoise White", "فيروزي أبيض"),
    MIDNIGHT_OCEAN("Midnight Ocean", "أزرق ليلي"),
    EMERALD_FOREST("Emerald Forest", "أخضر زمردي"),
    CYBER_NEON("Cyber Neon", "نيون سايبر"),
    NORD_FROST("Nord Frost", "نورد جليدي")
}

data class CalculatorSkinPalette(
    val id: CalculatorSkinId,
    val isDarkBody: Boolean,
    val bodyBg: Color,
    val displayBg: Color,
    val displayBorder: Color,
    val displayPrimaryText: Color,
    val displaySecondaryText: Color,
    val displayStatusText: Color,
    val cursorColor: Color,
    val parenHighlightBg: Color,
    val toolbarIconBg: Color,
    val toolbarIconTint: Color,
    val shiftKeyBg: Color,
    val shiftKeyText: Color,
    val alphaKeyBg: Color,
    val alphaKeyText: Color,
    val shiftHintColor: Color,
    val alphaHintColor: Color,
    val sciKeyBg: Color,
    val sciKeyText: Color,
    val numKeyBg: Color,
    val numKeyText: Color,
    val opKeyBg: Color,
    val opKeyText: Color,
    val delAcKeyBg: Color,
    val delAcKeyText: Color,
    val equalsKeyBg: Color,
    val equalsKeyText: Color,
    val dpadOuterBg: Color,
    val dpadInnerBg: Color,
    val dpadIconTint: Color,
    val accentColor: Color
)

@Composable
fun resolveSkinPalette(skinId: CalculatorSkinId): CalculatorSkinPalette =
    skinPaletteFor(skinId, LocalContext.current, isSystemInDarkTheme())

/** Plain palette lookup, usable outside Compose (e.g. MainActivity.onCreate). */
fun skinPaletteFor(skinId: CalculatorSkinId, context: Context, systemDark: Boolean): CalculatorSkinPalette {

    return when (skinId) {
        CalculatorSkinId.AMOLED_PRO -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF000000), displayBg = Color(0xFFD6E6E2), displayBorder = Color(0xFF1F2625),
            displayPrimaryText = Color(0xFF111816), displaySecondaryText = Color(0xFF2B3D38), displayStatusText = Color(0xFF1F2D29),
            cursorColor = Color(0xFF6A48D7), parenHighlightBg = Color(0x2E7C5CE8),
            toolbarIconBg = Color(0xFF222328), toolbarIconTint = Color(0xFFE6E8EC),
            shiftKeyBg = Color(0xFFFFCA28), shiftKeyText = Color(0xFF1A1400),
            alphaKeyBg = Color(0xFF8E7CC3), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFFFFD54F), alphaHintColor = Color(0xFFB39DDB),
            sciKeyBg = Color(0xFF3E3F44), sciKeyText = Color(0xFFF3F4F6),
            numKeyBg = Color(0xFF232428), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF2E3036), opKeyText = Color(0xFFFFFFFF),
            delAcKeyBg = Color(0xFFF39C53), delAcKeyText = Color(0xFF1C1005),
            equalsKeyBg = Color(0xFF3A3D46), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF47484E), dpadInnerBg = Color(0xFF121316), dpadIconTint = Color(0xFFDDE0E6),
            accentColor = Color(0xFF9D8BF0)
        )

        CalculatorSkinId.PURE_AMOLED -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF000000), displayBg = Color(0xFF06080A), displayBorder = Color(0xFF1D222B),
            displayPrimaryText = Color(0xFFF5F8FA), displaySecondaryText = Color(0xFF64DFDF), displayStatusText = Color(0xFF9AA6B5),
            cursorColor = Color(0xFF64DFDF), parenHighlightBg = Color(0x3364DFDF),
            toolbarIconBg = Color(0xFF12151B), toolbarIconTint = Color(0xFFD8E1EA),
            shiftKeyBg = Color(0xFFFFB300), shiftKeyText = Color(0xFF120D00),
            alphaKeyBg = Color(0xFF9C6ADE), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFFFFCA28), alphaHintColor = Color(0xFFC4A1FF),
            sciKeyBg = Color(0xFF15171C), sciKeyText = Color(0xFFE6ECF2),
            numKeyBg = Color(0xFF0C0E12), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF171B22), opKeyText = Color(0xFF80DEEA),
            delAcKeyBg = Color(0xFFE65100), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF00897B), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF1A1D23), dpadInnerBg = Color(0xFF040507), dpadIconTint = Color(0xFFCFD8DC),
            accentColor = Color(0xFF64DFDF)
        )

        CalculatorSkinId.MATERIAL_YOU -> {
            val scheme: ColorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) darkColorScheme(primary = Color(0xFFB6C4FF), tertiary = Color(0xFFEFB8C8))
                else lightColorScheme(primary = Color(0xFF3F5AA9), tertiary = Color(0xFF7D5260))
            }
            CalculatorSkinPalette(
                id = skinId, isDarkBody = systemDark,
                bodyBg = scheme.background, displayBg = scheme.surfaceVariant, displayBorder = scheme.outlineVariant,
                displayPrimaryText = scheme.onSurfaceVariant, displaySecondaryText = scheme.primary, displayStatusText = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                cursorColor = scheme.primary, parenHighlightBg = scheme.primary.copy(alpha = 0.2f),
                toolbarIconBg = scheme.surface, toolbarIconTint = scheme.onSurface,
                shiftKeyBg = scheme.primary, shiftKeyText = scheme.onPrimary,
                alphaKeyBg = scheme.tertiary, alphaKeyText = scheme.onTertiary,
                shiftHintColor = scheme.primary, alphaHintColor = scheme.tertiary,
                sciKeyBg = scheme.surfaceVariant, sciKeyText = scheme.onSurfaceVariant,
                numKeyBg = scheme.surface, numKeyText = scheme.onSurface,
                opKeyBg = scheme.secondaryContainer, opKeyText = scheme.onSecondaryContainer,
                delAcKeyBg = scheme.errorContainer, delAcKeyText = scheme.onErrorContainer,
                equalsKeyBg = scheme.primaryContainer, equalsKeyText = scheme.onPrimaryContainer,
                dpadOuterBg = scheme.surfaceVariant, dpadInnerBg = scheme.primaryContainer, dpadIconTint = scheme.onSurfaceVariant,
                accentColor = scheme.primary
            )
        }

        CalculatorSkinId.MATERIAL_DARK -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF14161B), displayBg = Color(0xFF1E222B), displayBorder = Color(0xFF303644),
            displayPrimaryText = Color(0xFFEDF2F7), displaySecondaryText = Color(0xFF90CDF4), displayStatusText = Color(0xFFA0AEC0),
            cursorColor = Color(0xFF90CDF4), parenHighlightBg = Color(0x3090CDF4),
            toolbarIconBg = Color(0xFF252A34), toolbarIconTint = Color(0xFFE2E8F0),
            shiftKeyBg = Color(0xFF63B3ED), shiftKeyText = Color(0xFF0A1929),
            alphaKeyBg = Color(0xFFB794F4), alphaKeyText = Color(0xFF1A0E2E),
            shiftHintColor = Color(0xFF90CDF4), alphaHintColor = Color(0xFFD6BCFA),
            sciKeyBg = Color(0xFF282E3A), sciKeyText = Color(0xFFE2E8F0),
            numKeyBg = Color(0xFF1E232C), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF323949), opKeyText = Color(0xFF90CDF4),
            delAcKeyBg = Color(0xFFE53E3E), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF3182CE), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF2A303D), dpadInnerBg = Color(0xFF14171E), dpadIconTint = Color(0xFFCBD5E0),
            accentColor = Color(0xFF63B3ED)
        )

        CalculatorSkinId.MATERIAL_LIGHT -> CalculatorSkinPalette(
            id = skinId, isDarkBody = false,
            bodyBg = Color(0xFFF6F7FB), displayBg = Color(0xFFFFFFFF), displayBorder = Color(0xFFD5DCE6),
            displayPrimaryText = Color(0xFF1A202C), displaySecondaryText = Color(0xFF2B6CB0), displayStatusText = Color(0xFF4A5568),
            cursorColor = Color(0xFF2962FF), parenHighlightBg = Color(0x262962FF),
            toolbarIconBg = Color(0xFFE6EBF2), toolbarIconTint = Color(0xFF2D3748),
            shiftKeyBg = Color(0xFF2962FF), shiftKeyText = Color(0xFFFFFFFF),
            alphaKeyBg = Color(0xFFD81B60), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFF1E54D6), alphaHintColor = Color(0xFFC2185B),
            sciKeyBg = Color(0xFFE2E8F0), sciKeyText = Color(0xFF1A202C),
            numKeyBg = Color(0xFFFFFFFF), numKeyText = Color(0xFF1A202C),
            opKeyBg = Color(0xFFD6E4FF), opKeyText = Color(0xFF1E3A8A),
            delAcKeyBg = Color(0xFF2962FF), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF1E40AF), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFFE2E8F0), dpadInnerBg = Color(0xFFFFFFFF), dpadIconTint = Color(0xFF2D3748),
            accentColor = Color(0xFF2962FF)
        )

        CalculatorSkinId.SLATE -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF56595E), displayBg = Color(0xFFC2CBB6), displayBorder = Color(0xFF3E4145),
            displayPrimaryText = Color(0xFF181C16), displaySecondaryText = Color(0xFF333A30), displayStatusText = Color(0xFF2B3128),
            cursorColor = Color(0xFF181C16), parenHighlightBg = Color(0x283E4A36),
            toolbarIconBg = Color(0xFF6E7278), toolbarIconTint = Color(0xFFF5F6F8),
            shiftKeyBg = Color(0xFFD6B23A), shiftKeyText = Color(0xFF1E1A08),
            alphaKeyBg = Color(0xFFB7453F), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFFF0D578), alphaHintColor = Color(0xFFF29B96),
            sciKeyBg = Color(0xFFB9BCC1), sciKeyText = Color(0xFF1E2024),
            numKeyBg = Color(0xFF34373D), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF81858B), opKeyText = Color(0xFFFFFFFF),
            delAcKeyBg = Color(0xFF81858B), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF81858B), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFFB9BCC1), dpadInnerBg = Color(0xFF56595E), dpadIconTint = Color(0xFF282B30),
            accentColor = Color(0xFFD6B23A)
        )

        CalculatorSkinId.MODERN -> CalculatorSkinPalette(
            id = skinId, isDarkBody = false,
            bodyBg = Color(0xFFE8EBEE), displayBg = Color(0xFF2D3940), displayBorder = Color(0xFF202A30),
            displayPrimaryText = Color(0xFFF4F8FA), displaySecondaryText = Color(0xFF90CAF9), displayStatusText = Color(0xFFB8C6CE),
            cursorColor = Color(0xFF42A5F5), parenHighlightBg = Color(0x3342A5F5),
            toolbarIconBg = Color(0xFFD3D8DE), toolbarIconTint = Color(0xFF263238),
            shiftKeyBg = Color(0xFF1E78E8), shiftKeyText = Color(0xFFFFFFFF),
            alphaKeyBg = Color(0xFFD81B60), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFF1565C0), alphaHintColor = Color(0xFFC2185B),
            sciKeyBg = Color(0xFF4F606B), sciKeyText = Color(0xFFFFFFFF),
            numKeyBg = Color(0xFF4F606B), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF5D707D), opKeyText = Color(0xFFFFFFFF),
            delAcKeyBg = Color(0xFF1E78E8), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF4F606B), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF45545E), dpadInnerBg = Color(0xFF566875), dpadIconTint = Color(0xFFECEFF1),
            accentColor = Color(0xFF1E78E8)
        )

        CalculatorSkinId.SOLARIZE -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF002B36), displayBg = Color(0xFF073642), displayBorder = Color(0xFF0D4655),
            displayPrimaryText = Color(0xFFEEE8D5), displaySecondaryText = Color(0xFF2AA198), displayStatusText = Color(0xFF93A1A1),
            cursorColor = Color(0xFF268BD2), parenHighlightBg = Color(0x332AA198),
            toolbarIconBg = Color(0xFF073642), toolbarIconTint = Color(0xFF93A1A1),
            shiftKeyBg = Color(0xFFB58900), shiftKeyText = Color(0xFF002B36),
            alphaKeyBg = Color(0xFFD33682), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFFE0B431), alphaHintColor = Color(0xFFEC72AE),
            sciKeyBg = Color(0xFF093E4C), sciKeyText = Color(0xFFEEE8D5),
            numKeyBg = Color(0xFF073642), numKeyText = Color(0xFFFDF6E3),
            opKeyBg = Color(0xFF0E4B5B), opKeyText = Color(0xFF2AA198),
            delAcKeyBg = Color(0xFFCB4B16), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF2AA198), equalsKeyText = Color(0xFF002B36),
            dpadOuterBg = Color(0xFF0B4453), dpadInnerBg = Color(0xFF002B36), dpadIconTint = Color(0xFF93A1A1),
            accentColor = Color(0xFF2AA198)
        )

        CalculatorSkinId.SOLARIZE_LIGHT -> CalculatorSkinPalette(
            id = skinId, isDarkBody = false,
            bodyBg = Color(0xFFFDF6E3), displayBg = Color(0xFFEEE8D5), displayBorder = Color(0xFFD8D0B8),
            displayPrimaryText = Color(0xFF073642), displaySecondaryText = Color(0xFF2AA198), displayStatusText = Color(0xFF586E75),
            cursorColor = Color(0xFF268BD2), parenHighlightBg = Color(0x2A268BD2),
            toolbarIconBg = Color(0xFFEEE8D5), toolbarIconTint = Color(0xFF586E75),
            shiftKeyBg = Color(0xFFB58900), shiftKeyText = Color(0xFFFFFFFF),
            alphaKeyBg = Color(0xFFD33682), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFF9A7300), alphaHintColor = Color(0xFFB5266C),
            sciKeyBg = Color(0xFFE3DCC6), sciKeyText = Color(0xFF073642),
            numKeyBg = Color(0xFFEEE8D5), numKeyText = Color(0xFF073642),
            opKeyBg = Color(0xFFD9E4DF), opKeyText = Color(0xFF073642),
            delAcKeyBg = Color(0xFFCB4B16), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF268BD2), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFFE3DCC6), dpadInnerBg = Color(0xFFFDF6E3), dpadIconTint = Color(0xFF586E75),
            accentColor = Color(0xFF268BD2)
        )

        CalculatorSkinId.ANALOG -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF2C2F33), displayBg = Color(0xFFB8C9A6), displayBorder = Color(0xFF1A1C1E),
            displayPrimaryText = Color(0xFF141B10), displaySecondaryText = Color(0xFF2A3623), displayStatusText = Color(0xFF202B1A),
            cursorColor = Color(0xFF141B10), parenHighlightBg = Color(0x2A2A3623),
            toolbarIconBg = Color(0xFF3E4248), toolbarIconTint = Color(0xFFE0E2E6),
            shiftKeyBg = Color(0xFFE6B800), shiftKeyText = Color(0xFF1C1600),
            alphaKeyBg = Color(0xFFC62828), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFFFFD740), alphaHintColor = Color(0xFFFF8A80),
            sciKeyBg = Color(0xFF42464D), sciKeyText = Color(0xFFF5F6F8),
            numKeyBg = Color(0xFFECEFF1), numKeyText = Color(0xFF1A1D20),
            opKeyBg = Color(0xFFCFD8DC), opKeyText = Color(0xFF1A1D20),
            delAcKeyBg = Color(0xFF1565C0), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFFCFD8DC), equalsKeyText = Color(0xFF1A1D20),
            dpadOuterBg = Color(0xFF5C616B), dpadInnerBg = Color(0xFF2C2F33), dpadIconTint = Color(0xFFF5F6F8),
            accentColor = Color(0xFFE6B800)
        )

        CalculatorSkinId.TAVERN -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF241A15), displayBg = Color(0xFFE8DCC8), displayBorder = Color(0xFF3B2B22),
            displayPrimaryText = Color(0xFF261810), displaySecondaryText = Color(0xFF5A3C2A), displayStatusText = Color(0xFF3E291D),
            cursorColor = Color(0xFF8D3B24), parenHighlightBg = Color(0x2E8D3B24),
            toolbarIconBg = Color(0xFF382921), toolbarIconTint = Color(0xFFEDE0CE),
            shiftKeyBg = Color(0xFFD99126), shiftKeyText = Color(0xFF1F1304),
            alphaKeyBg = Color(0xFFA63A3A), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFFF0B454), alphaHintColor = Color(0xFFE57373),
            sciKeyBg = Color(0xFF46352C), sciKeyText = Color(0xFFF4EAE0),
            numKeyBg = Color(0xFF33261F), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF533E32), opKeyText = Color(0xFFFFD180),
            delAcKeyBg = Color(0xFFC75B39), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF6B8E23), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF4D3A30), dpadInnerBg = Color(0xFF241A15), dpadIconTint = Color(0xFFEDE0CE),
            accentColor = Color(0xFFD99126)
        )

        CalculatorSkinId.TURQUOISE_WHITE -> CalculatorSkinPalette(
            id = skinId, isDarkBody = false,
            bodyBg = Color(0xFFF2FAF9), displayBg = Color(0xFF004D4D), displayBorder = Color(0xFF003636),
            displayPrimaryText = Color(0xFFF0FDFB), displaySecondaryText = Color(0xFF80CBC4), displayStatusText = Color(0xFFB2DFDB),
            cursorColor = Color(0xFF26A69A), parenHighlightBg = Color(0x3380CBC4),
            toolbarIconBg = Color(0xFFD8F0ED), toolbarIconTint = Color(0xFF004D4D),
            shiftKeyBg = Color(0xFF00897B), shiftKeyText = Color(0xFFFFFFFF),
            alphaKeyBg = Color(0xFFE91E63), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFF00695C), alphaHintColor = Color(0xFFC2185B),
            sciKeyBg = Color(0xFFB2DFDB), sciKeyText = Color(0xFF00332E),
            numKeyBg = Color(0xFFFFFFFF), numKeyText = Color(0xFF00332E),
            opKeyBg = Color(0xFF80CBC4), opKeyText = Color(0xFF00332E),
            delAcKeyBg = Color(0xFF00796B), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF004D4D), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFFB2DFDB), dpadInnerBg = Color(0xFFF2FAF9), dpadIconTint = Color(0xFF004D4D),
            accentColor = Color(0xFF00897B)
        )

        CalculatorSkinId.MIDNIGHT_OCEAN -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF081121), displayBg = Color(0xFF0F1E36), displayBorder = Color(0xFF1D3557),
            displayPrimaryText = Color(0xFFF1F5F9), displaySecondaryText = Color(0xFF38BDF8), displayStatusText = Color(0xFF94A3B8),
            cursorColor = Color(0xFF38BDF8), parenHighlightBg = Color(0x3338BDF8),
            toolbarIconBg = Color(0xFF132440), toolbarIconTint = Color(0xFFE2E8F0),
            shiftKeyBg = Color(0xFF38BDF8), shiftKeyText = Color(0xFF041426),
            alphaKeyBg = Color(0xFF818CF8), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFF7DD3FC), alphaHintColor = Color(0xFFA5B4FC),
            sciKeyBg = Color(0xFF162A4A), sciKeyText = Color(0xFFE2E8F0),
            numKeyBg = Color(0xFF0E1C33), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF1E3A5F), opKeyText = Color(0xFF7DD3FC),
            delAcKeyBg = Color(0xFFEA580C), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF0284C7), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF183052), dpadInnerBg = Color(0xFF081121), dpadIconTint = Color(0xFFBAE6FD),
            accentColor = Color(0xFF38BDF8)
        )

        CalculatorSkinId.EMERALD_FOREST -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF0A1712), displayBg = Color(0xFFD5E8DC), displayBorder = Color(0xFF1E3A2C),
            displayPrimaryText = Color(0xFF0C2017), displaySecondaryText = Color(0xFF24543D), displayStatusText = Color(0xFF1C3F2E),
            cursorColor = Color(0xFF059669), parenHighlightBg = Color(0x2E10B981),
            toolbarIconBg = Color(0xFF142A20), toolbarIconTint = Color(0xFFD1FAE5),
            shiftKeyBg = Color(0xFFF59E0B), shiftKeyText = Color(0xFF1A1000),
            alphaKeyBg = Color(0xFF10B981), alphaKeyText = Color(0xFF021F14),
            shiftHintColor = Color(0xFFFCD34D), alphaHintColor = Color(0xFF6EE7B7),
            sciKeyBg = Color(0xFF1A3629), sciKeyText = Color(0xFFECFDF5),
            numKeyBg = Color(0xFF11241B), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF1F4232), opKeyText = Color(0xFF6EE7B7),
            delAcKeyBg = Color(0xFFD97706), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF059669), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF1E3F30), dpadInnerBg = Color(0xFF0A1712), dpadIconTint = Color(0xFFA7F3D0),
            accentColor = Color(0xFF10B981)
        )

        CalculatorSkinId.CYBER_NEON -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF08060E), displayBg = Color(0xFF110C1D), displayBorder = Color(0xFF3A1C6E),
            displayPrimaryText = Color(0xFF00F5FF), displaySecondaryText = Color(0xFFFF2E97), displayStatusText = Color(0xFFB794F4),
            cursorColor = Color(0xFFFF2E97), parenHighlightBg = Color(0x36FF2E97),
            toolbarIconBg = Color(0xFF181129), toolbarIconTint = Color(0xFF00F5FF),
            shiftKeyBg = Color(0xFF00F5FF), shiftKeyText = Color(0xFF08060E),
            alphaKeyBg = Color(0xFFFF2E97), alphaKeyText = Color(0xFFFFFFFF),
            shiftHintColor = Color(0xFF5CF9FF), alphaHintColor = Color(0xFFFF6BB5),
            sciKeyBg = Color(0xFF1D1533), sciKeyText = Color(0xFFF3E8FF),
            numKeyBg = Color(0xFF130E22), numKeyText = Color(0xFFFFFFFF),
            opKeyBg = Color(0xFF281A47), opKeyText = Color(0xFF00F5FF),
            delAcKeyBg = Color(0xFFFF2E97), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF7C3AED), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF23183E), dpadInnerBg = Color(0xFF08060E), dpadIconTint = Color(0xFF00F5FF),
            accentColor = Color(0xFFFF2E97)
        )

        CalculatorSkinId.NORD_FROST -> CalculatorSkinPalette(
            id = skinId, isDarkBody = true,
            bodyBg = Color(0xFF2E3440), displayBg = Color(0xFF3B4252), displayBorder = Color(0xFF4C566A),
            displayPrimaryText = Color(0xFFECEFF4), displaySecondaryText = Color(0xFF88C0D0), displayStatusText = Color(0xFFD8DEE9),
            cursorColor = Color(0xFF88C0D0), parenHighlightBg = Color(0x3388C0D0),
            toolbarIconBg = Color(0xFF3B4252), toolbarIconTint = Color(0xFFECEFF4),
            shiftKeyBg = Color(0xFFEBCB8B), shiftKeyText = Color(0xFF2E3440),
            alphaKeyBg = Color(0xFFB48EAD), alphaKeyText = Color(0xFF2E3440),
            shiftHintColor = Color(0xFFEBCB8B), alphaHintColor = Color(0xFFCFA7C8),
            sciKeyBg = Color(0xFF434C5E), sciKeyText = Color(0xFFECEFF4),
            numKeyBg = Color(0xFF3B4252), numKeyText = Color(0xFFECEFF4),
            opKeyBg = Color(0xFF4C566A), opKeyText = Color(0xFF88C0D0),
            delAcKeyBg = Color(0xFFBF616A), delAcKeyText = Color(0xFFFFFFFF),
            equalsKeyBg = Color(0xFF5E81AC), equalsKeyText = Color(0xFFFFFFFF),
            dpadOuterBg = Color(0xFF434C5E), dpadInnerBg = Color(0xFF2E3440), dpadIconTint = Color(0xFFECEFF4),
            accentColor = Color(0xFF88C0D0)
        )
    }
}

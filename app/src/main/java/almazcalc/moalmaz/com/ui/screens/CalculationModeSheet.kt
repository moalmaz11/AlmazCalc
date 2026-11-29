@file:OptIn(ExperimentalMaterial3Api::class)

package almazcalc.moalmaz.com.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import almazcalc.moalmaz.com.data.AppLanguage
import almazcalc.moalmaz.com.data.AppStrings
import almazcalc.moalmaz.com.engine.IneqOp

enum class CalcMode(
    val glyph: String,
    val titleEn: String,
    val titleAr: String,
    val descEn: String,
    val descAr: String,
    val polyDegree: Int = 0,
    val linearUnknowns: Int = 0,
    val ineqOp: IneqOp? = null
) {
    MATH("√x", "MATH", "MATH — حسابات عامة", "General scientific calculations", "العمليات العلمية والرياضية العامة"),
    CMPLX("a+bi", "CMPLX", "CMPLX — الأعداد المركبة", "Complex number calculations", "حسابات الأعداد المركبة والقطبية"),
    STAT_DISTR("║│", "STAT / DISTR", "STAT / DISTR — الإحصاء والتوزيعات", "Statistical and probability distributions", "الإحصاء والانحراف المعياري والتوزيعات"),
    BASE_N("01", "BASE-N", "BASE-N — أنظمة العد", "Binary, octal, decimal, hexadecimal", "التحويل والحسابات الثنائية والثمانية والست عشرية"),
    TABLE("⊞", "TABLE", "TABLE — جدول الدوال", "Generates a value table f(x)", "إنشاء جدول قيم للدالة f(x)"),
    MATRIX("[∷]", "MATRIX", "MATRIX — المصفوفات", "2×2 and 3×3 matrix calculations", "عمليات المصفوفات (جمع، ضرب، محدد، معكوس)"),
    VECTOR("↗", "VECTOR", "VECTOR — المتجهات", "2D and 3D vector calculations", "عمليات المتجهات (ضرب قياسي واتجاهي والزاوية)"),

    POLY_2("x²", "ax²+bx+c = 0", "ax²+bx+c = 0", "Solve polynomial equation of degree 2", "حل معادلة من الدرجة الثانية", polyDegree = 2),
    POLY_3("x³", "ax³+bx²+cx+d = 0", "ax³+bx²+cx+d = 0", "Solve polynomial equation of degree 3", "حل معادلة من الدرجة الثالثة", polyDegree = 3),
    POLY_4("x⁴", "ax⁴+bx³+... = 0", "ax⁴+bx³+... = 0", "Solve polynomial equation of degree 4", "حل معادلة من الدرجة الرابعة", polyDegree = 4),
    POLY_5("x⁵", "ax⁵+bx⁴+... = 0", "ax⁵+bx⁴+... = 0", "Solve polynomial equation of degree 5", "حل معادلة من الدرجة الخامسة", polyDegree = 5),

    SYS_2("{2", "aₙx + bₙy = cₙ", "aₙx + bₙy = cₙ", "Solve system of equations with 2 unknowns", "حل نظام معادلتين في مجهولين (x, y)", linearUnknowns = 2),
    SYS_3("{3", "aₙx + bₙy + cₙz = dₙ", "aₙx + bₙy + cₙz = dₙ", "Solve system of equations with 3 unknowns", "حل نظام 3 معادلات في 3 مجاهيل (x, y, z)", linearUnknowns = 3),
    SYS_4("{4", "aₙx + bₙy + cₙz + dₙt = eₙ", "aₙx + bₙy + cₙz + dₙt = eₙ", "Solve system of equations with 4 unknowns", "حل نظام 4 معادلات في 4 مجاهيل", linearUnknowns = 4),

    INEQ_2_GT(">²", "ax²+bx+c > 0", "ax²+bx+c > 0", "Solve inequality of degree 2", "حل متباينة من الدرجة الثانية (>)", polyDegree = 2, ineqOp = IneqOp.GT),
    INEQ_2_LT("<²", "ax²+bx+c < 0", "ax²+bx+c < 0", "Solve inequality of degree 2", "حل متباينة من الدرجة الثانية (<)", polyDegree = 2, ineqOp = IneqOp.LT),
    INEQ_2_GE("≥²", "ax²+bx+c ≥ 0", "ax²+bx+c ≥ 0", "Solve inequality of degree 2", "حل متباينة من الدرجة الثانية (≥)", polyDegree = 2, ineqOp = IneqOp.GE),
    INEQ_2_LE("≤²", "ax²+bx+c ≤ 0", "ax²+bx+c ≤ 0", "Solve inequality of degree 2", "حل متباينة من الدرجة الثانية (≤)", polyDegree = 2, ineqOp = IneqOp.LE),

    INEQ_3_GT(">³", "ax³+bx²+cx+d > 0", "ax³+bx²+cx+d > 0", "Solve inequality of degree 3", "حل متباينة من الدرجة الثالثة (>)", polyDegree = 3, ineqOp = IneqOp.GT),
    INEQ_3_LT("<³", "ax³+bx²+cx+d < 0", "ax³+bx²+cx+d < 0", "Solve inequality of degree 3", "حل متباينة من الدرجة الثالثة (<)", polyDegree = 3, ineqOp = IneqOp.LT),
    INEQ_3_GE("≥³", "ax³+bx²+cx+d ≥ 0", "ax³+bx²+cx+d ≥ 0", "Solve inequality of degree 3", "حل متباينة من الدرجة الثالثة (≥)", polyDegree = 3, ineqOp = IneqOp.GE),
    INEQ_3_LE("≤³", "ax³+bx²+cx+d ≤ 0", "ax³+bx²+cx+d ≤ 0", "Solve inequality of degree 3", "حل متباينة من الدرجة الثالثة (≤)", polyDegree = 3, ineqOp = IneqOp.LE),

    INEQ_4_GT(">⁴", "ax⁴+bx³+... > 0", "ax⁴+bx³+... > 0", "Solve inequality of degree 4", "حل متباينة من الدرجة الرابعة (>)", polyDegree = 4, ineqOp = IneqOp.GT),
    INEQ_4_LT("<⁴", "ax⁴+bx³+... < 0", "ax⁴+bx³+... < 0", "Solve inequality of degree 4", "حل متباينة من الدرجة الرابعة (<)", polyDegree = 4, ineqOp = IneqOp.LT),
    INEQ_4_GE("≥⁴", "ax⁴+bx³+... ≥ 0", "ax⁴+bx³+... ≥ 0", "Solve inequality of degree 4", "حل متباينة من الدرجة الرابعة (≥)", polyDegree = 4, ineqOp = IneqOp.GE),
    INEQ_4_LE("≤⁴", "ax⁴+bx³+... ≤ 0", "ax⁴+bx³+... ≤ 0", "Solve inequality of degree 4", "حل متباينة من الدرجة الرابعة (≤)", polyDegree = 4, ineqOp = IneqOp.LE),

    UNIT_CONVERTER("⇄", "Unit Converter", "محول الوحدات", "Convert across 12 physical categories", "تحويل الوحدات في 12 فئة علمية")
}

@Composable
fun CalculationModeBottomSheet(
    language: AppLanguage,
    strings: AppStrings,
    onSelectMode: (CalcMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.calculationMode, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = strings.close) }
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)) {
                items(CalcMode.entries) { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(46.dp), contentAlignment = Alignment.Center) {
                            Text(mode.glyph, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (language == AppLanguage.ARABIC) mode.titleAr else mode.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(if (language == AppLanguage.ARABIC) mode.descAr else mode.descEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp))
                }
            }
        }
    }
}

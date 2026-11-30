# AlmazCalc ProGuard / R8 Rules
-keepattributes *Annotation*

# Preserve AndroidViewModel constructor used by Compose viewModel()
-keep public class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Preserve enum names persisted in SharedPreferences (CalculatorSkinId, AngleUnit, AppLanguage, VibrationStrength)
-keep enum com.moalmaz.almazcalc.** { *; }
-keepclassmembers,allowoptimization enum com.moalmaz.almazcalc.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

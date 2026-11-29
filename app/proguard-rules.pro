# AlmazCalc ProGuard / R8 Rules
-keepattributes *Annotation*

# Preserve AndroidViewModel constructor used by Compose viewModel()
-keep public class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Preserve enum names persisted in SharedPreferences (CalculatorSkinId, AngleUnit, AppLanguage, VibrationStrength)
-keep enum almazcalc.moalmaz.com.** { *; }
-keepclassmembers,allowoptimization enum almazcalc.moalmaz.com.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

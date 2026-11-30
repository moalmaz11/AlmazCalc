package almazcalc.moalmaz.com.util

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

enum class VibrationStrength(val durationMs: Long, val amplitude: Int, val labelEn: String, val labelAr: String) {
    LIGHT(28L, 140, "Light", "خفيف"),
    MEDIUM(42L, 220, "Medium", "متوسط"),
    STRONG(65L, 255, "Strong", "قوي")
}

object HapticHelper {

    private fun getVibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (e: Exception) {
            null
        }
    }

    fun triggerKeyPress(
        context: Context,
        view: View,
        enabled: Boolean,
        strength: VibrationStrength = VibrationStrength.MEDIUM
    ) {
        if (!enabled) return
        vibrateDirect(context, view, strength.durationMs, strength.amplitude, isLongPress = false)
    }

    fun triggerLongPress(
        context: Context,
        view: View,
        enabled: Boolean,
        strength: VibrationStrength = VibrationStrength.MEDIUM
    ) {
        if (!enabled) return
        val dur = (strength.durationMs + 25L).coerceAtMost(95L)
        vibrateDirect(context, view, dur, 255, isLongPress = true)
    }

    private fun vibrateDirect(
        context: Context,
        view: View,
        durationMs: Long,
        requestedAmplitude: Int,
        isLongPress: Boolean
    ) {
        val vibrator = getVibrator(context)
        if (vibrator != null && vibrator.hasVibrator()) {
            try {
                vibrator.cancel()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val amp = if (vibrator.hasAmplitudeControl()) {
                        requestedAmplitude.coerceIn(1, 255)
                    } else {
                        VibrationEffect.DEFAULT_AMPLITUDE
                    }
                    val effect = VibrationEffect.createOneShot(durationMs, amp)
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    vibrator.vibrate(effect, attrs)
                    return
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val amp = if (vibrator.hasAmplitudeControl()) {
                        requestedAmplitude.coerceIn(1, 255)
                    } else {
                        VibrationEffect.DEFAULT_AMPLITUDE
                    }
                    val effect = VibrationEffect.createOneShot(durationMs, amp)
                    val audioAttrs = AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build()
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(effect, audioAttrs)
                    return
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                    return
                }
            } catch (e: Exception) {
                // Fall back to View haptic below
            }
        }

        val constant = if (isLongPress) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
        @Suppress("DEPRECATION")
        view.performHapticFeedback(
            constant,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
        )
    }
}

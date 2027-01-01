package com.smartcal.app

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Single haptic path for the whole app.
 *
 * The old code used View.performHapticFeedback(CLOCK_TICK), which is a no-op
 * on many Samsung devices and whenever the system touch-feedback setting is
 * off — the settings toggle therefore felt dead. This drives the vibrator
 * directly (the VIBRATE permission is declared in the manifest) and honours
 * the in-app toggle stored in the "smartcal_native" prefs.
 */
object Haptics {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var lastTickMs: Long = 0L

    fun tick(context: Context, view: View? = null, heavy: Boolean = false) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - lastTickMs < 35L) return
        lastTickMs = now
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                        vibrator.vibrate(
                            VibrationEffect.createPredefined(
                                if (heavy) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK
                            )
                        )
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                        vibrator.vibrate(
                            VibrationEffect.createOneShot(
                                if (heavy) 45L else 18L,
                                VibrationEffect.DEFAULT_AMPLITUDE
                            )
                        )
                    else -> {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(if (heavy) 45L else 18L)
                    }
                }
            } else if (view != null) {
                val code = if (heavy) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
                view.performHapticFeedback(code, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
            }
        } catch (e: Exception) {
            Log.w("SmartCal", "haptic failed", e)
        }
    }
}

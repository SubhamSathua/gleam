package com.prism.gleam.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.prism.gleam.data.GleamPreferences

/**
 * Tactile haptic utility tuned for both LRA and ERM vibration motors.
 *
 * Uses direct Vibrator hardware invocation with USAGE_MEDIA on Android 13+
 * so vibrations are not silently dropped when system Touch Feedback is muted,
 * while strictly respecting Gleam's own Vibration preference toggle.
 */
object GleamHaptics {

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun vibrateHardware(context: Context, durationMs: Long, amplitude: Int) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val safeAmplitude = if (vibrator.hasAmplitudeControl()) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                val effect = VibrationEffect.createOneShot(durationMs, safeAmplitude)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_MEDIA)
                        .build()
                    vibrator.vibrate(effect, attrs)
                } else {
                    vibrator.vibrate(effect)
                }
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Exception) {
            // Silently ignore if device has no vibrator hardware
        }
    }

    fun playPowerToggle(view: View, context: Context, isTurningOn: Boolean) {
        if (!GleamPreferences.isHapticFeedback(context)) return

        val constant = if (isTurningOn) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_ON
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_OFF
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        }

        view.performHapticFeedback(
            constant,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        )

        // 55ms / 40ms ensures ERM motors (e.g., Galaxy M-series) spin up reliably
        val duration = if (isTurningOn) 55L else 40L
        val amplitude = if (isTurningOn) 255 else 190
        vibrateHardware(context, duration, amplitude)
    }

    /**
     * Subtle tactile tick for secondary UI interactions (cards, shortcuts, options)
     */
    fun playSubtleClick(view: View, context: Context? = null) {
        val ctx = context ?: view.context
        if (!GleamPreferences.isHapticFeedback(ctx)) return

        view.performHapticFeedback(
            HapticFeedbackConstants.KEYBOARD_TAP,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        )
        vibrateHardware(ctx, durationMs = 24L, amplitude = 160)
    }
}

package com.prism.gleam.controller

import android.app.Activity
import android.content.Context
import android.provider.Settings
import android.util.Log
import com.prism.gleam.data.GleamPreferences
import com.prism.gleam.ui.components.RestoreMode
import com.prism.gleam.ui.components.canWriteSystemSettings
import kotlin.math.roundToInt

object BrightnessController {
    private const val TAG = "GleamBrightness"

    /**
     * Toggles Android's native system auto-brightness mode (AUTOMATIC / MANUAL).
     */
    fun setSystemAutoBrightness(context: Context, activity: Activity?, enabled: Boolean) {
        if (!canWriteSystemSettings(context)) {
            Log.w(TAG, "Cannot change brightness mode: WRITE_SETTINGS permission not granted")
            return
        }
        try {
            val resolver = context.contentResolver
            val mode = if (enabled) {
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            } else {
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            }
            val success = Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode)

            if (!enabled) {
                try {
                    val currentVal = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, currentVal)
                } catch (_: Exception) {}
            }

            activity?.let { act ->
                act.runOnUiThread {
                    val lp = act.window.attributes
                    lp.screenBrightness = -1.0f
                    act.window.attributes = lp
                }
            }
            Log.d(TAG, "Set system brightness mode to: ${if (enabled) "AUTOMATIC" else "MANUAL"} (success=$success)")
        } catch (e: Exception) {
            Log.e(TAG, "Error setting system brightness mode", e)
        }
    }

    /**
     * Checks if Android system auto-brightness is currently enabled.
     */
    fun isSystemAutoBrightness(context: Context): Boolean {
        return try {
            val mode = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Reads the current system screen brightness (0..255), converts it to a percentage (0..100),
     * and persists it as the previous brightness level before enabling system auto-brightness.
     */
    fun capturePreviousBrightness(context: Context): Int {
        return try {
            val currentVal = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128
            )
            val percent = ((currentVal / 255f) * 100f).roundToInt().coerceIn(0, 100)
            GleamPreferences.setPreviousValue(context, percent)
            percent
        } catch (_: Exception) {
            GleamPreferences.getPreviousValue(context)
        }
    }

    /**
     * Turns OFF Android system auto-brightness and restores manual slider brightness
     * according to the user's selected RestoreMode:
     * - PREVIOUS: Restores the brightness level saved before Gleam was turned ON
     * - CUSTOM: Sets the user's fixed custom brightness percentage
     * - AUTO: Reads the current system brightness slider value at turn-off and locks it in manual mode
     */
    fun restoreBrightness(
        context: Context,
        activity: Activity?,
        mode: RestoreMode,
        previousValue: Int,
        customFloorValue: Int
    ) {
        if (!canWriteSystemSettings(context)) return

        try {
            val resolver = context.contentResolver

            when (mode) {
                RestoreMode.PREVIOUS -> {
                    Settings.System.putInt(
                        resolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                    val restoreVal = (previousValue * 2.55f).roundToInt().coerceIn(1, 255)
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, restoreVal)
                }
                RestoreMode.CUSTOM -> {
                    Settings.System.putInt(
                        resolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                    val floorVal = (customFloorValue * 2.55f).roundToInt().coerceIn(1, 255)
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, floorVal)
                }
                RestoreMode.AUTO -> {
                    val currentSliderVal = Settings.System.getInt(
                        resolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        128
                    ).coerceIn(1, 255)
                    Settings.System.putInt(
                        resolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, currentSliderVal)
                }
            }

            activity?.let { act ->
                act.runOnUiThread {
                    val lp = act.window.attributes
                    lp.screenBrightness = -1.0f
                    act.window.attributes = lp
                }
            }

            Log.d(TAG, "Restored brightness for mode: $mode")
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring brightness", e)
        }
    }
}

package com.prism.gleam.controller

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.prism.gleam.data.GleamPreferences
import com.prism.gleam.luxToScaleFraction
import com.prism.gleam.ui.components.RestoreMode
import com.prism.gleam.ui.components.canWriteSystemSettings
import kotlin.math.roundToInt

object BrightnessController {
    private const val TAG = "GleamBrightness"

    private var originalBrightnessMode: Int? = null
    private var originalBrightnessVal: Int? = null

    /**
     * Toggles Android's native adaptive auto-brightness mode (AUTOMATIC / MANUAL).
     * When Auto mode is turned ON, turns ON system auto brightness.
     * When Auto mode is turned OFF, turns OFF system auto brightness.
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
                // When turning off auto brightness, explicitly set the screen brightness to current value in manual mode
                try {
                    val currentVal = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, currentVal)
                } catch (_: Exception) {}
            }

            // Reset WindowManager local brightness override so the system controls display brightness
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
     * and persists it as the previous brightness level before Gleam takes over.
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
     * Maps ambient light in lux (0..40,000+ lx) directly to Android system brightness (1..255)
     * using the same logarithmic perception curve as the dial scale.
     * Uses a safe minimum floor of 1/255 so pitch-black environments never turn off the backlight.
     */
    fun luxToBrightness(lux: Float): Int {
        if (lux <= 0f) return 1
        if (lux >= 40000f) return 255

        val fraction = luxToScaleFraction(lux)
        return (1f + fraction * 254f).roundToInt().coerceIn(1, 255)
    }

    /**
     * Executes real hardware sunlight brightness override.
     */
    fun applySunlightBrightness(
        context: Context,
        activity: Activity?,
        lux: Float,
        isPoweredOn: Boolean
    ) {
        if (!isPoweredOn) return

        if (!canWriteSystemSettings(context)) {
            Log.w(TAG, "Cannot write brightness: WRITE_SETTINGS permission not granted")
            return
        }

        try {
            val resolver = context.contentResolver

            // Cache original system settings on first override
            if (originalBrightnessMode == null) {
                originalBrightnessMode = Settings.System.getInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                )
            }
            if (originalBrightnessVal == null) {
                originalBrightnessVal = Settings.System.getInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    128
                )
            }

            // If system auto-brightness is fighting us, switch to manual mode so our sunlight override rules
            val currentMode = Settings.System.getInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            if (currentMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                Settings.System.putInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
            }

            // Compute target brightness across full hardware range (1..255) from lux
            val targetBrightness = luxToBrightness(lux)
            Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS,
                targetBrightness
            )

            // Also update the current WindowManager layout attributes for instant zero-latency response
            activity?.let { act ->
                act.runOnUiThread {
                    val lp = act.window.attributes
                    lp.screenBrightness = targetBrightness / 255f
                    act.window.attributes = lp
                }
            }

            Log.d(TAG, "Applied sunlight brightness: $targetBrightness/255 at $lux lx")
        } catch (e: Exception) {
            Log.e(TAG, "Error writing system brightness", e)
        }
    }

    /**
     * Restores display brightness when Gleam is turned OFF.
     * Always switches to manual mode and sets the system brightness slider value
     * according to the selected RestoreMode:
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
                    // Read current system brightness slider value before switching to manual, then lock it in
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

            // Reset WindowManager local attribute to system default
            activity?.let { act ->
                act.runOnUiThread {
                    val lp = act.window.attributes
                    lp.screenBrightness = -1.0f // resets to system brightness
                    act.window.attributes = lp
                }
            }

            Log.d(TAG, "Restored brightness for mode: $mode")
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring brightness", e)
        }
    }

    /**
     * Triggers a one-shot sensor sample to immediately boost brightness when activated
     * from external entry points such as Quick Settings Tile or 1-tap Home Screen Shortcut.
     */
    fun triggerOneShotSunlightBoost(context: Context) {
        if (!canWriteSystemSettings(context)) return

        if (GleamPreferences.isAutoBrightness(context)) {
            setSystemAutoBrightness(context, null, true)
            return
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        if (sensorManager != null && lightSensor != null) {
            val handler = Handler(Looper.getMainLooper())
            var completed = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    if (completed) return
                    completed = true
                    sensorManager.unregisterListener(this)
                    val lux = event?.values?.firstOrNull() ?: 40000f
                    applySunlightBrightness(context, null, lux, true)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_FASTEST)

            // Safety timeout: apply boost after 200ms if sensor is slow to report
            handler.postDelayed({
                if (!completed) {
                    completed = true
                    sensorManager.unregisterListener(listener)
                    applySunlightBrightness(context, null, 40000f, true)
                }
            }, 200)
        } else {
            // Fallback for devices without hardware light sensor
            applySunlightBrightness(context, null, 40000f, true)
        }
    }
}

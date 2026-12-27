package com.qstile.coloros.core

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Shared, zero-dependency haptic signatures for Caffeine, Extra Dim, and Sound EQ tiles.
 * Uses VibrationAttributes.USAGE_TOUCH on API 33+ so haptics always fire in Silent / DND mode.
 * Leaves AlertSliderHaptics and AlertSliderTileService untouched.
 */
object TileHaptics {

    fun playToggleOn(context: Context) {
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = when {
            vibrator.hasAmplitudeControl() -> VibrationEffect.createWaveform(
                longArrayOf(0L, 16L, 40L, 20L),
                intArrayOf(0, 170, 0, 240),
                -1
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
            else -> VibrationEffect.createWaveform(
                longArrayOf(0L, 16L, 40L, 20L),
                -1
            )
        }
        dispatch(vibrator, effect)
    }

    fun playToggleOff(context: Context) {
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        } else {
            VibrationEffect.createOneShot(14L, 140)
        }
        dispatch(vibrator, effect)
    }

    fun playActionTap(context: Context) {
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
        } else {
            VibrationEffect.createOneShot(20L, 200)
        }
        dispatch(vibrator, effect)
    }

    private fun dispatch(vibrator: Vibrator, effect: VibrationEffect) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attributes = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_TOUCH)
                    .build()
                vibrator.vibrate(effect, attributes)
            } else {
                vibrator.vibrate(effect)
            }
        } catch (_: SecurityException) {
            // Safe guard if VIBRATE permission is blocked by OEM policy
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        }
}

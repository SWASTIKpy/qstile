package com.qstile.coloros.core

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Zero-dependency haptic signatures tuned to echo the OnePlus 13R physical Alert Slider.
 * Uses VibrationAttributes.USAGE_TOUCH on API 33+ so haptics still fire in Silent / DND mode.
 */
object AlertSliderHaptics {

    fun play(context: Context, modeIndex: Int) {
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = when (modeIndex) {
            RingerStateManager.MODE_RING -> createDoubleSnapEffect(vibrator)
            RingerStateManager.MODE_VIBRATE -> createVibrateEffect()
            else -> createTickEffect()
        }
        dispatch(vibrator, effect)
    }

    fun playCaffeine(context: Context, turningOn: Boolean) {
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = if (turningOn) {
            createDoubleSnapEffect(vibrator)
        } else {
            createTickEffect(fallbackMs = 14L, fallbackAmplitude = 150)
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

    private fun createDoubleSnapEffect(vibrator: Vibrator): VibrationEffect = when {
        vibrator.hasAmplitudeControl() -> VibrationEffect.createWaveform(
            longArrayOf(0L, 18L, 45L, 22L),
            intArrayOf(0, 180, 0, 255),
            -1
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
        else -> VibrationEffect.createWaveform(
            longArrayOf(0L, 18L, 45L, 22L),
            -1
        )
    }

    private fun createVibrateEffect(): VibrationEffect =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
        } else {
            VibrationEffect.createOneShot(32L, 230)
        }

    private fun createTickEffect(
        fallbackMs: Long = 12L,
        fallbackAmplitude: Int = 120
    ): VibrationEffect =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        } else {
            VibrationEffect.createOneShot(fallbackMs, fallbackAmplitude)
        }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        }
}

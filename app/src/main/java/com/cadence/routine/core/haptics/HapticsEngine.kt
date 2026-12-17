package com.cadence.routine.core.haptics

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Lightweight hardware vibration wrapper respecting global haptics preferences,
 * providing predefined Q+ effects and safe < API 29 waveform/one-shot fallbacks.
 */
class HapticsEngine(context: Context) {

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var respectRingerMode: Boolean = true

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private fun canVibrateNow(): Boolean {
        if (!hapticsEnabled) return false
        if (!respectRingerMode) return true
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode != AudioManager.RINGER_MODE_SILENT
    }

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(VibrationEffect.EFFECT_TICK, fallbackDurationMs = 10L, fallbackAmp = 55)
        } else {
            vibrateOneShot(10L, 55)
        }
    }

    fun click() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(VibrationEffect.EFFECT_CLICK, fallbackDurationMs = 14L, fallbackAmp = 90)
        } else {
            vibrateOneShot(14L, 90)
        }
    }

    fun droplet() {
        click()
    }

    fun confirm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(VibrationEffect.EFFECT_DOUBLE_CLICK, fallbackDurationMs = 28L, fallbackAmp = 120)
        } else {
            vibrateDoublePulse()
        }
    }

    fun heavyDetent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibratePredefined(VibrationEffect.EFFECT_HEAVY_CLICK, fallbackDurationMs = 22L, fallbackAmp = 140)
        } else {
            vibrateOneShot(22L, 140)
        }
    }

    private fun vibratePredefined(effectId: Int, fallbackDurationMs: Long, fallbackAmp: Int) {
        if (!canVibrateNow()) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(effectId))
            } else {
                vibrateOneShot(fallbackDurationMs, fallbackAmp)
            }
        }
    }

    private fun vibrateDoublePulse() {
        if (!canVibrateNow()) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            val timings = longArrayOf(0L, 14L, 44L, 18L)
            if (vib.hasAmplitudeControl()) {
                vib.vibrate(
                    VibrationEffect.createWaveform(
                        timings,
                        intArrayOf(0, 95, 0, 145),
                        -1,
                    ),
                )
            } else {
                vib.vibrate(VibrationEffect.createWaveform(timings, -1))
            }
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        if (!canVibrateNow()) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            val resolvedAmp = if (vib.hasAmplitudeControl()) {
                amplitude.coerceIn(1, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            vib.vibrate(VibrationEffect.createOneShot(durationMs, resolvedAmp))
        }
    }
}

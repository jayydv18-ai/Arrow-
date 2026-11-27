package com.yourname.arrowblast.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticsHelper(context: Context) {

    @Suppress("DEPRECATION")
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    } else {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun lightTick(enabled: Boolean) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(18L, 110))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(18L)
            }
        }
    }

    fun errorBuzz(enabled: Boolean) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 35, 30, 45), intArrayOf(0, 180, 0, 210), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(75L)
            }
        }
    }

    fun victoryPulse(enabled: Boolean) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 30, 45, 55), intArrayOf(0, 140, 0, 220), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(90L)
            }
        }
    }
}

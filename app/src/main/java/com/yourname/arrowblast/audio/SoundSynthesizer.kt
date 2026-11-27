package com.yourname.arrowblast.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object SoundSynthesizer {

    const val SAMPLE_RATE = 22050

    /** Soft organic serpentine whoosh synchronized with snake exit motion. */
    fun synthesizeSlideWhoosh(): ShortArray {
        val durationSec = 0.28
        val count = (SAMPLE_RATE * durationSec).toInt()
        return ShortArray(count) { i ->
            val u = i.toDouble() / count
            val t = i.toDouble() / SAMPLE_RATE
            val env = sin(PI * u).coerceIn(0.0, 1.0) * exp(-t * 5.2)
            val wobble = 1.0 + 0.06 * sin(2.0 * PI * 6.5 * t)
            val freq = (360.0 + 520.0 * u * u) * wobble
            val wave = sin(2.0 * PI * freq * t) * 0.68 + sin(2.0 * PI * freq * 1.5 * t) * 0.24
            (wave * env * 13500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Gentle muffled wood thud when a tapped arrow is blocked. */
    fun synthesizeBlockedThud(): ShortArray {
        val durationSec = 0.14
        val count = (SAMPLE_RATE * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 24.0)
            val freq = 165.0 - 60.0 * (i.toDouble() / count)
            val wave = sin(2.0 * PI * freq * t) * 0.85 + sin(2.0 * PI * freq * 2.0 * t) * 0.15
            (wave * env * 18000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Crisp subtle UI click. */
    fun synthesizeClick(): ShortArray {
        val durationSec = 0.045
        val count = (SAMPLE_RATE * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 65.0)
            val wave = sin(2.0 * PI * 920.0 * t)
            (wave * env * 11000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Warm golden chime for hint & daily reward. */
    fun synthesizeHintChime(): ShortArray {
        val durationSec = 0.34
        val count = (SAMPLE_RATE * durationSec).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 8.0) * (1.0 - exp(-t * 90.0))
            val wave = sin(2.0 * PI * 659.25 * t) * 0.55 +
                sin(2.0 * PI * 987.77 * t) * 0.35 +
                sin(2.0 * PI * 1318.5 * t) * 0.15
            (wave * env * 13500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /** Uplifting major pentatonic arpeggio for level clear celebration. */
    fun synthesizeWinFanfare(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 E5 G5 C6
        val noteDur = 0.12
        val tailDur = 0.35
        val totalSec = notes.size * noteDur + tailDur
        val count = (SAMPLE_RATE * totalSec).toInt()
        val out = DoubleArray(count)

        notes.forEachIndexed { idx, freq ->
            val startIdx = (idx * noteDur * SAMPLE_RATE).toInt()
            val len = ((noteDur + tailDur) * SAMPLE_RATE).toInt()
            for (j in 0 until len) {
                val pos = startIdx + j
                if (pos >= count) break
                val t = j.toDouble() / SAMPLE_RATE
                val env = exp(-t * 5.2) * (1.0 - exp(-t * 110.0))
                val s = sin(2.0 * PI * freq * t) * 0.7 + sin(2.0 * PI * freq * 2.0 * t) * 0.2
                out[pos] += s * env
            }
        }

        return ShortArray(count) { i ->
            (out[i] * 9500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /**
     * Generates a seamless looping ~13.7s calm 70 BPM ambient C-major pentatonic music loop.
     */
    fun synthesizeAmbientLoop(): ShortArray {
        val beatSec = 60.0 / 70.0 // ~0.8571s per beat
        val beats = 16
        val totalSec = beatSec * beats
        val count = (SAMPLE_RATE * totalSec).toInt()
        val buf = DoubleArray(count)

        // Warm chord roots & melody notes (Hz)
        val melody = doubleArrayOf(
            261.63, 329.63, 392.00, 523.25,
            440.00, 392.00, 329.63, 293.66,
            261.63, 392.00, 440.00, 523.25,
            587.33, 523.25, 392.00, 329.63
        )
        val bass = doubleArrayOf(
            130.81, 130.81, 130.81, 130.81,
            110.00, 110.00, 110.00, 110.00,
            87.31,  87.31,  87.31,  87.31,
            98.00,  98.00,  98.00,  98.00
        )

        val stepSamples = count / beats
        for (b in 0 until beats) {
            val start = b * stepSamples
            val freqM = melody[b]
            val freqB = bass[b]
            val noteSamples = (stepSamples * 1.45).toInt()
            for (j in 0 until noteSamples) {
                val idx = (start + j) % count
                val t = j.toDouble() / SAMPLE_RATE
                val env = (1.0 - exp(-t * 16.0)) * exp(-t * 2.4)
                val tone = sin(2.0 * PI * freqM * t) * 0.48 +
                    sin(2.0 * PI * (freqM * 0.5) * t) * 0.22 +
                    sin(2.0 * PI * freqB * t) * 0.30
                buf[idx] += tone * env
            }
        }

        // Gentle cosine crossfade at boundary for click-free loop
        val fadeSamples = (SAMPLE_RATE * 0.08).toInt().coerceAtMost(count / 8)
        for (i in 0 until fadeSamples) {
            val w = i.toDouble() / fadeSamples
            buf[i] *= w
            buf[count - 1 - i] *= w
        }

        return ShortArray(count) { i ->
            (buf[i] * 3600.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}

package com.example.audio

import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates clean 16kHz PCM audio tones for authentic handheld radio feedback
 * (Roger Beep, PTT key-up click, and Call Alert chime).
 */
object ToneSynthesizer {

  const val SAMPLE_RATE = 16000

  fun rogerBeepSamples(): ShortArray {
    // Classic dual-tone HT roger chirp: 1397Hz (65ms) -> 1760Hz (75ms)
    val seg1 = generateTone(freqHz = 1397.0, durationMs = 65, amplitude = 0.24f)
    val seg2 = generateTone(freqHz = 1760.0, durationMs = 75, amplitude = 0.24f)
    return seg1 + seg2
  }

  fun pttClickSamples(): ShortArray {
    return generateTone(freqHz = 960.0, durationMs = 18, amplitude = 0.18f)
  }

  fun callAlertSamples(): ShortArray {
    val beepA = generateTone(freqHz = 1244.5, durationMs = 95, amplitude = 0.30f)
    val gap = ShortArray((SAMPLE_RATE * 0.045f).toInt())
    val beepB = generateTone(freqHz = 1567.98, durationMs = 95, amplitude = 0.30f)
    val beepC = generateTone(freqHz = 1975.5, durationMs = 140, amplitude = 0.32f)
    return beepA + gap + beepB + gap + beepC
  }

  private fun generateTone(freqHz: Double, durationMs: Int, amplitude: Float): ShortArray {
    val sampleCount = (SAMPLE_RATE * durationMs) / 1000
    val out = ShortArray(sampleCount)
    val fadeSamples = (sampleCount / 6).coerceAtLeast(1)
    for (i in 0 until sampleCount) {
      val env =
        when {
          i < fadeSamples -> i.toFloat() / fadeSamples
          i > sampleCount - fadeSamples -> (sampleCount - i).toFloat() / fadeSamples
          else -> 1f
        }
      val theta = 2.0 * PI * freqHz * i / SAMPLE_RATE
      val value = sin(theta) * amplitude * env * 32767.0
      out[i] = value.toInt().coerceIn(-32768, 32767).toShort()
    }
    return out
  }
}

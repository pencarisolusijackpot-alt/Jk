package com.example.audio

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-Kotlin IMA ADPCM 4:1 audio codec for 16kHz 16-bit mono PCM voice frames.
 * Each encoded packet starts with a 4-byte state header (little-endian predictor, stepIndex, 0)
 * followed by packed 4-bit nibbles (low nibble first).
 */
object ImaAdpcmCodec {

  private val INDEX_TABLE =
    intArrayOf(-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8)

  private val STEP_TABLE =
    intArrayOf(
      7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
      50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230,
      253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963,
      1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327,
      3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487,
      12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767,
    )

  fun encode(pcm: ShortArray, sampleCount: Int = pcm.size): ByteArray {
    if (sampleCount <= 0) return ByteArray(0)

    var predictor = pcm[0].toInt()
    var stepIndex = 0
    val dataSamples = sampleCount - 1
    val nibbleBytes = (dataSamples + 1) / 2
    val out = ByteArray(4 + nibbleBytes)

    // 4-byte state header
    out[0] = (predictor and 0xFF).toByte()
    out[1] = ((predictor ushr 8) and 0xFF).toByte()
    out[2] = stepIndex.toByte()
    out[3] = 0

    var outIdx = 4
    var lowNibble = true
    var currentByte = 0

    for (i in 1 until sampleCount) {
      val sample = pcm[i].toInt()
      var diff = sample - predictor
      val sign = if (diff < 0) 8 else 0
      if (diff < 0) diff = -diff

      val step = STEP_TABLE[stepIndex]
      var delta = 0
      var vpDiff = step shr 3

      if (diff >= step) {
        delta = delta or 4
        diff -= step
        vpDiff += step
      }
      val stepHalf = step shr 1
      if (diff >= stepHalf) {
        delta = delta or 2
        diff -= stepHalf
        vpDiff += stepHalf
      }
      val stepQuarter = step shr 2
      if (diff >= stepQuarter) {
        delta = delta or 1
        vpDiff += stepQuarter
      }

      predictor = if (sign != 0) predictor - vpDiff else predictor + vpDiff
      predictor = predictor.coerceIn(-32768, 32767)

      val nibble = delta or sign
      stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, 88)

      if (lowNibble) {
        currentByte = nibble and 0x0F
        lowNibble = false
      } else {
        currentByte = currentByte or ((nibble and 0x0F) shl 4)
        out[outIdx++] = currentByte.toByte()
        lowNibble = true
      }
    }

    if (!lowNibble && outIdx < out.size) {
      out[outIdx] = currentByte.toByte()
    }

    return out
  }

  fun decode(encoded: ByteArray, expectedSamples: Int = 320): ShortArray {
    if (encoded.size < 4) return ShortArray(0)

    val lowByte = encoded[0].toInt() and 0xFF
    val highByte = encoded[1].toInt()
    var predictor = (highByte shl 8) or lowByte
    var stepIndex = (encoded[2].toInt() and 0xFF).coerceIn(0, 88)

    val maxPossibleSamples = 1 + (encoded.size - 4) * 2
    val totalSamples = expectedSamples.coerceAtMost(maxPossibleSamples)
    val out = ShortArray(totalSamples)
    if (totalSamples == 0) return out

    out[0] = predictor.toShort()
    var sampleIdx = 1
    var byteIdx = 4
    var lowNibble = true

    while (sampleIdx < totalSamples && byteIdx < encoded.size) {
      val b = encoded[byteIdx].toInt() and 0xFF
      val nibble =
        if (lowNibble) {
          lowNibble = false
          b and 0x0F
        } else {
          lowNibble = true
          byteIdx++
          (b ushr 4) and 0x0F
        }

      val step = STEP_TABLE[stepIndex]
      var vpDiff = step shr 3
      if ((nibble and 4) != 0) vpDiff += step
      if ((nibble and 2) != 0) vpDiff += step shr 1
      if ((nibble and 1) != 0) vpDiff += step shr 2

      predictor = if ((nibble and 8) != 0) predictor - vpDiff else predictor + vpDiff
      predictor = predictor.coerceIn(-32768, 32767)

      stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, 88)
      out[sampleIdx++] = predictor.toShort()
    }

    return out
  }

  fun calculateRmsNormalized(samples: ShortArray, count: Int = samples.size): Float {
    if (count <= 0) return 0f
    var sumSquares = 0.0
    for (i in 0 until count) {
      val s = samples[i].toDouble() / 32768.0
      sumSquares += s * s
    }
    val rms = sqrt(sumSquares / count)
    // Boost perception slightly for voice meters (0..1)
    return (rms.toFloat() * 3.2f).coerceIn(0f, 1f)
  }

  fun extractWaveformBars(
    samples: ShortArray,
    count: Int = samples.size,
    barCount: Int = 24,
  ): List<Float> {
    if (count <= 0 || barCount <= 0) return List(barCount) { 0f }
    val step = (count / barCount).coerceAtLeast(1)
    return List(barCount) { bar ->
      val start = (bar * step).coerceAtMost(count - 1)
      val end = (start + step).coerceAtMost(count)
      var peak = 0
      for (i in start until end) {
        val amp = abs(samples[i].toInt())
        if (amp > peak) peak = amp
      }
      ((peak / 32768f) * 2.2f).coerceIn(0.04f, 1f)
    }
  }
}

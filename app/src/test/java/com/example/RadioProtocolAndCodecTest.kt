package com.example

import com.example.audio.ImaAdpcmCodec
import com.example.network.PacketType
import com.example.network.RadioPacket
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioProtocolAndCodecTest {

  @Test
  fun adpcmEncodeDecodePreservesVoiceSignalShape() {
    val sampleCount = 320
    val input =
      ShortArray(sampleCount) { i ->
        (sin(2.0 * PI * 440.0 * i / 16000.0) * 12000.0).toInt().toShort()
      }

    val encoded = ImaAdpcmCodec.encode(input)
    // 4 byte header + ceil(319 / 2) = 164 bytes
    assertEquals(164, encoded.size)

    val decoded = ImaAdpcmCodec.decode(encoded, sampleCount)
    assertEquals(sampleCount, decoded.size)

    var totalDiff = 0L
    for (i in 0 until sampleCount) {
      totalDiff += abs(input[i].toInt() - decoded[i].toInt())
    }
    val meanAbsError = totalDiff.toDouble() / sampleCount
    assertTrue("Expected low ADPCM distortion, got MAE=$meanAbsError", meanAbsError < 800.0)
  }

  @Test
  fun radioPacketRoundTripSerializesAndDeserializesAccurately() {
    val payload = byteArrayOf(10, 20, 30, 40, -1, 127)
    val packet =
      RadioPacket(
        type = PacketType.AUDIO,
        senderId = "A1B2C3D4E5F60708",
        callsign = "GARUDA-01",
        channel = 7,
        ctcssCode = 4,
        sequence = 42,
        timestampMs = 1732950000123L,
        payload = payload,
      )

    val raw = packet.encode()
    val decoded = RadioPacket.decode(raw)
    assertNotNull(decoded)
    assertEquals(packet, decoded)
  }

  @Test
  fun radioPacketRejectsMalformedOrTruncatedData() {
    assertNull(RadioPacket.decode(byteArrayOf(1, 2, 3)))
    val valid =
      RadioPacket(
          type = PacketType.PRESENCE,
          senderId = "1234567890ABCDEF",
          callsign = "UNIT-02",
          channel = 1,
          ctcssCode = 0,
          sequence = 1,
          timestampMs = 1000L,
        )
        .encode()
    valid[0] = 'X'.code.toByte()
    assertNull(RadioPacket.decode(valid))
  }
}

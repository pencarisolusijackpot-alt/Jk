package com.example.network

import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class PacketType(val code: Byte) {
  PRESENCE(1),
  AUDIO(2),
  CALL_ALERT(3),
  END_TX(4),
  PING(5),
  PONG(6);

  companion object {
    fun fromCode(code: Byte): PacketType? = entries.firstOrNull { it.code == code }
  }
}

data class RadioPacket(
  val type: PacketType,
  val senderId: String,
  val callsign: String,
  val channel: Int,
  val ctcssCode: Int,
  val sequence: Int,
  val timestampMs: Long,
  val payload: ByteArray = ByteArray(0),
) {

  fun encode(): ByteArray {
    val senderBytes = senderId.toByteArray(Charsets.UTF_8)
    val callsignBytes = callsign.toByteArray(Charsets.UTF_8)
    val totalSize = HEADER_SIZE + payload.size
    val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.BIG_ENDIAN)

    // 4 bytes magic
    buf.put(MAGIC)
    // 1 byte version
    buf.put(PROTOCOL_VERSION)
    // 1 byte type
    buf.put(type.code)
    // 1 byte channel
    buf.put(channel.toByte())
    // 1 byte ctcssCode
    buf.put(ctcssCode.toByte())
    // 4 bytes sequence
    buf.putInt(sequence)
    // 8 bytes timestampMs
    buf.putLong(timestampMs)
    // 16 bytes senderId (padded with 0)
    putFixedBytes(buf, senderBytes, 16)
    // 16 bytes callsign (padded with 0)
    putFixedBytes(buf, callsignBytes, 16)
    // 2 bytes payload length
    buf.putShort(payload.size.toShort())
    // payload
    if (payload.isNotEmpty()) {
      buf.put(payload)
    }

    return buf.array()
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is RadioPacket) return false
    return type == other.type &&
      senderId == other.senderId &&
      callsign == other.callsign &&
      channel == other.channel &&
      ctcssCode == other.ctcssCode &&
      sequence == other.sequence &&
      timestampMs == other.timestampMs &&
      payload.contentEquals(other.payload)
  }

  override fun hashCode(): Int {
    var result = type.hashCode()
    result = 31 * result + senderId.hashCode()
    result = 31 * result + callsign.hashCode()
    result = 31 * result + channel
    result = 31 * result + ctcssCode
    result = 31 * result + sequence
    result = 31 * result + timestampMs.hashCode()
    result = 31 * result + payload.contentHashCode()
    return result
  }

  companion object {
    private val MAGIC = byteArrayOf('H'.code.toByte(), 'T'.code.toByte(), 'L'.code.toByte(), 'K'.code.toByte())
    private const val PROTOCOL_VERSION: Byte = 1
    const val HEADER_SIZE = 4 + 1 + 1 + 1 + 1 + 4 + 8 + 16 + 16 + 2 // 54 bytes

    private fun putFixedBytes(buf: ByteBuffer, src: ByteArray, length: Int) {
      val copyLen = src.size.coerceAtMost(length)
      buf.put(src, 0, copyLen)
      for (i in copyLen until length) {
        buf.put(0.toByte())
      }
    }

    private fun readFixedString(buf: ByteBuffer, length: Int): String {
      val raw = ByteArray(length)
      buf.get(raw)
      val zeroIdx = raw.indexOf(0.toByte())
      val actualLen = if (zeroIdx >= 0) zeroIdx else length
      return String(raw, 0, actualLen, Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray, length: Int = bytes.size): RadioPacket? {
      if (length < HEADER_SIZE || length > bytes.size) return null
      val buf = ByteBuffer.wrap(bytes, 0, length).order(ByteOrder.BIG_ENDIAN)

      val magic = ByteArray(4)
      buf.get(magic)
      if (!magic.contentEquals(MAGIC)) return null

      val version = buf.get()
      if (version != PROTOCOL_VERSION) return null

      val type = PacketType.fromCode(buf.get()) ?: return null
      val channel = buf.get().toInt() and 0xFF
      val ctcssCode = buf.get().toInt() and 0xFF
      val sequence = buf.int
      val timestampMs = buf.long
      val senderId = readFixedString(buf, 16)
      val callsign = readFixedString(buf, 16)
      val payloadLen = buf.short.toInt() and 0xFFFF

      if (HEADER_SIZE + payloadLen > length) return null
      val payload = ByteArray(payloadLen)
      if (payloadLen > 0) {
        buf.get(payload)
      }

      return RadioPacket(
        type = type,
        senderId = senderId,
        callsign = callsign,
        channel = channel,
        ctcssCode = ctcssCode,
        sequence = sequence,
        timestampMs = timestampMs,
        payload = payload,
      )
    }
  }
}

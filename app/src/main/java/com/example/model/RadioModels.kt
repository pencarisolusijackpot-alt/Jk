package com.example.model

data class RadioChannel(
  val number: Int,
  val frequencyMhz: String,
  val label: String,
)

data class CtcssCode(
  val code: Int,
  val frequencyHz: String,
)

enum class RadioMode {
  STANDBY,
  TRANSMITTING,
  RECEIVING,
  LOOPBACK_TEST,
}

enum class TrafficEventType {
  TX_VOICE,
  RX_VOICE,
  CALL_ALERT_SENT,
  CALL_ALERT_RECEIVED,
  PEER_JOINED,
}

data class PeerDevice(
  val id: String,
  val callsign: String,
  val ipAddress: String,
  val channel: Int,
  val ctcssCode: Int,
  val isTalking: Boolean,
  val lastSeenMs: Long,
  val rttMs: Int? = null,
  val isManual: Boolean = false,
)

data class RadioTrafficEvent(
  val id: String,
  val callsign: String,
  val channel: Int,
  val type: TrafficEventType,
  val durationMs: Long = 0L,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class NetworkStatus(
  val localIp: String? = null,
  val broadcastIp: String? = null,
  val isWifiConnected: Boolean = false,
  val multicastLockHeld: Boolean = false,
  val nsdRegistered: Boolean = false,
)

data class RadioSettings(
  val callsign: String = "UNIT-01",
  val channel: Int = 1,
  val ctcssCode: Int = 0,
  val rogerBeepEnabled: Boolean = true,
  val squelchLevel: Float = 0.08f,
  val micGain: Float = 1.25f,
  val speakerphone: Boolean = true,
  val monitorAllChannels: Boolean = false,
  val voxEnabled: Boolean = false,
  val keepScreenOn: Boolean = true,
  val manualPeerIps: Set<String> = emptySet(),
)

object RadioPresets {
  val channels: List<RadioChannel> =
    listOf(
      RadioChannel(1, "446.00625", "Utama"),
      RadioChannel(2, "446.01875", "Tim A"),
      RadioChannel(3, "446.03125", "Tim B"),
      RadioChannel(4, "446.04375", "Lapangan"),
      RadioChannel(5, "446.05625", "Logistik"),
      RadioChannel(6, "446.06875", "Keamanan"),
      RadioChannel(7, "446.08125", "Konvoi"),
      RadioChannel(8, "446.09375", "Darurat"),
      RadioChannel(9, "446.10625", "Posko 1"),
      RadioChannel(10, "446.11875", "Posko 2"),
      RadioChannel(11, "446.13125", "Teknisi"),
      RadioChannel(12, "446.14375", "Gudang"),
      RadioChannel(13, "446.15625", "Keluarga"),
      RadioChannel(14, "446.16875", "Cadangan 1"),
      RadioChannel(15, "446.18125", "Cadangan 2"),
      RadioChannel(16, "446.19375", "Bebas"),
    )

  val ctcssCodes: List<CtcssCode> =
    listOf(
      CtcssCode(0, "OFF"),
      CtcssCode(1, "67.0 Hz"),
      CtcssCode(2, "71.9 Hz"),
      CtcssCode(3, "74.4 Hz"),
      CtcssCode(4, "77.0 Hz"),
      CtcssCode(5, "79.7 Hz"),
      CtcssCode(6, "82.5 Hz"),
      CtcssCode(7, "85.4 Hz"),
      CtcssCode(8, "88.5 Hz"),
      CtcssCode(9, "91.5 Hz"),
      CtcssCode(10, "94.8 Hz"),
    )

  fun getChannel(number: Int): RadioChannel =
    channels.firstOrNull { it.number == number } ?: channels.first()

  fun getCtcss(code: Int): CtcssCode =
    ctcssCodes.firstOrNull { it.code == code } ?: ctcssCodes.first()
}

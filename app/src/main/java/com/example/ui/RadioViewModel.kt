package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ImaAdpcmCodec
import com.example.audio.RadioAudioEngine
import com.example.data.SettingsRepository
import com.example.model.NetworkStatus
import com.example.model.PeerDevice
import com.example.model.RadioMode
import com.example.model.RadioSettings
import com.example.model.RadioTrafficEvent
import com.example.model.TrafficEventType
import com.example.network.LanRadioTransport
import com.example.network.RadioPacket
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveSpeakerInfo(
  val callsign: String,
  val ipAddress: String,
  val channel: Int,
)

data class RadioUiState(
  val settings: RadioSettings = RadioSettings(),
  val networkStatus: NetworkStatus = NetworkStatus(),
  val peers: List<PeerDevice> = emptyList(),
  val mode: RadioMode = RadioMode.STANDBY,
  val isPttLatched: Boolean = false,
  val hasMicPermission: Boolean = false,
  val audioLevel: Float = 0f,
  val waveformBars: List<Float> = List(RadioAudioEngine.BAR_COUNT) { 0.05f },
  val activeSpeaker: ActiveSpeakerInfo? = null,
  val txDurationSec: Int = 0,
  val callAlertBanner: String? = null,
  val trafficLogs: List<RadioTrafficEvent> = emptyList(),
  val deviceId: String = "",
)

class RadioViewModel(application: Application) : AndroidViewModel(application) {

  private val settingsRepo = SettingsRepository(application)
  private val audioEngine = RadioAudioEngine(application)
  private var transport: LanRadioTransport? = null

  private val _uiState = MutableStateFlow(RadioUiState())
  val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

  private var rxTimeoutJob: Job? = null
  private var txTimerJob: Job? = null
  private var alertBannerJob: Job? = null
  private var txStartedAtMs: Long = 0L
  private var rxStartedAtMs: Long = 0L
  private var lastRxCallsign: String? = null
  private var lastRxChannel: Int = 1

  init {
    checkMicPermission()
    audioEngine.startPlaybackLoop()

    viewModelScope.launch {
      val id = settingsRepo.getOrCreateDeviceId()
      _uiState.update { it.copy(deviceId = id) }

      val lanTransport = LanRadioTransport(application, id)
      transport = lanTransport
      lanTransport.setListener(transportListener)
      lanTransport.start()

      launch {
        lanTransport.networkStatus.collect { net ->
          _uiState.update { it.copy(networkStatus = net) }
        }
      }
      launch {
        lanTransport.peers.collect { peerList ->
          _uiState.update { it.copy(peers = peerList) }
        }
      }
      launch {
        settingsRepo.settingsFlow.collect { newSettings ->
          val prevSettings = _uiState.value.settings
          _uiState.update { it.copy(settings = newSettings) }
          lanTransport.updateStationState(
            callsign = newSettings.callsign,
            channel = newSettings.channel,
            ctcssCode = newSettings.ctcssCode,
            manualPeerIps = newSettings.manualPeerIps,
          )
          audioEngine.updateAudioParams(
            micGain = newSettings.micGain,
            squelchLevel = newSettings.squelchLevel,
            speakerphone = newSettings.speakerphone,
          )
          if (prevSettings.voxEnabled != newSettings.voxEnabled &&
            _uiState.value.mode == RadioMode.STANDBY
          ) {
            syncVoxMode(newSettings.voxEnabled)
          }
        }
      }
    }
  }

  private val transportListener =
    object : LanRadioTransport.Listener {
      override fun onAudioFrameReceived(packet: RadioPacket, remoteIp: String) {
        val current = _uiState.value
        val s = current.settings
        val channelMatch = s.monitorAllChannels || packet.channel == s.channel
        val ctcssMatch =
          s.monitorAllChannels || s.ctcssCode == 0 || packet.ctcssCode == s.ctcssCode

        if (!channelMatch || !ctcssMatch) return
        if (current.mode == RadioMode.TRANSMITTING || current.mode == RadioMode.LOOPBACK_TEST) {
          return
        }

        val decoded = ImaAdpcmCodec.decode(packet.payload, RadioAudioEngine.FRAME_SAMPLES)
        if (decoded.isEmpty()) return

        val rms = ImaAdpcmCodec.calculateRmsNormalized(decoded)
        if (rms < s.squelchLevel * 0.45f) return

        val bars = ImaAdpcmCodec.extractWaveformBars(decoded, decoded.size, RadioAudioEngine.BAR_COUNT)
        audioEngine.enqueueIncomingAudio(decoded)

        if (_uiState.value.mode != RadioMode.RECEIVING) {
          rxStartedAtMs = System.currentTimeMillis()
        }
        lastRxCallsign = packet.callsign.ifEmpty { remoteIp }
        lastRxChannel = packet.channel

        _uiState.update {
          it.copy(
            mode = RadioMode.RECEIVING,
            activeSpeaker =
              ActiveSpeakerInfo(
                callsign = packet.callsign.ifEmpty { remoteIp },
                ipAddress = remoteIp,
                channel = packet.channel,
              ),
            audioLevel = rms,
            waveformBars = bars,
          )
        }

        scheduleRxTimeout()
      }

      override fun onTransmissionEnded(packet: RadioPacket, remoteIp: String) {
        if (_uiState.value.mode == RadioMode.RECEIVING) {
          finishReceiving(playBeep = _uiState.value.settings.rogerBeepEnabled)
        }
      }

      override fun onCallAlertReceived(packet: RadioPacket, remoteIp: String) {
        val s = _uiState.value.settings
        if (!s.monitorAllChannels && packet.channel != s.channel) return

        audioEngine.playCallAlert()
        val caller = packet.callsign.ifEmpty { remoteIp }
        appendTrafficLog(
          RadioTrafficEvent(
            id = UUID.randomUUID().toString(),
            callsign = caller,
            channel = packet.channel,
            type = TrafficEventType.CALL_ALERT_RECEIVED,
          )
        )
        showAlertBanner("Panggilan masuk dari $caller (CH %02d)".format(packet.channel))
      }

      override fun onPeerJoined(peer: PeerDevice) {
        appendTrafficLog(
          RadioTrafficEvent(
            id = UUID.randomUUID().toString(),
            callsign = peer.callsign,
            channel = peer.channel,
            type = TrafficEventType.PEER_JOINED,
          )
        )
      }
    }

  private fun scheduleRxTimeout() {
    rxTimeoutJob?.cancel()
    rxTimeoutJob =
      viewModelScope.launch {
        delay(500L)
        if (_uiState.value.mode == RadioMode.RECEIVING) {
          finishReceiving(playBeep = _uiState.value.settings.rogerBeepEnabled)
        }
      }
  }

  private fun finishReceiving(playBeep: Boolean) {
    rxTimeoutJob?.cancel()
    if (playBeep) {
      audioEngine.playRogerBeep()
    }
    val duration = (System.currentTimeMillis() - rxStartedAtMs).coerceAtLeast(100L)
    val caller = lastRxCallsign
    if (caller != null) {
      appendTrafficLog(
        RadioTrafficEvent(
          id = UUID.randomUUID().toString(),
          callsign = caller,
          channel = lastRxChannel,
          type = TrafficEventType.RX_VOICE,
          durationMs = duration,
        )
      )
    }
    lastRxCallsign = null
    _uiState.update {
      it.copy(
        mode = RadioMode.STANDBY,
        activeSpeaker = null,
        audioLevel = 0f,
        waveformBars = List(RadioAudioEngine.BAR_COUNT) { 0.05f },
      )
    }
  }

  fun checkMicPermission() {
    val granted =
      ContextCompat.checkSelfPermission(
        getApplication(),
        Manifest.permission.RECORD_AUDIO,
      ) == PackageManager.PERMISSION_GRANTED
    _uiState.update { it.copy(hasMicPermission = granted) }
    if (granted && _uiState.value.settings.voxEnabled) {
      syncVoxMode(true)
    }
  }

  fun onMicPermissionResult(granted: Boolean) {
    _uiState.update { it.copy(hasMicPermission = granted) }
    if (granted && _uiState.value.settings.voxEnabled) {
      syncVoxMode(true)
    }
  }

  fun onPttPress() {
    val state = _uiState.value
    if (!state.hasMicPermission) return
    if (state.mode == RadioMode.TRANSMITTING) return
    if (state.mode == RadioMode.LOOPBACK_TEST) stopLoopbackTest()

    rxTimeoutJob?.cancel()
    txStartedAtMs = System.currentTimeMillis()
    audioEngine.playPttClick()

    _uiState.update {
      it.copy(
        mode = RadioMode.TRANSMITTING,
        activeSpeaker = null,
        txDurationSec = 0,
      )
    }

    startTxTimer()
    audioEngine.startCapture(
      voxMode = false,
      onLevelAndBars = { rms, bars ->
        _uiState.update { it.copy(audioLevel = rms, waveformBars = bars) }
      },
      onVoxStateChanged = {},
      onEncodedFrame = { encoded -> transport?.sendAudioFrame(encoded) },
    )
  }

  fun onPttRelease() {
    val state = _uiState.value
    if (state.mode != RadioMode.TRANSMITTING) return
    if (state.isPttLatched) return

    finishTransmitting()
  }

  fun togglePttLatch() {
    val state = _uiState.value
    if (!state.hasMicPermission) return
    if (state.isPttLatched) {
      _uiState.update { it.copy(isPttLatched = false) }
      finishTransmitting()
    } else {
      _uiState.update { it.copy(isPttLatched = true) }
      if (state.mode != RadioMode.TRANSMITTING) {
        onPttPress()
      }
    }
  }

  private fun finishTransmitting() {
    txTimerJob?.cancel()
    audioEngine.stopCapture()
    transport?.sendEndTransmission()

    if (_uiState.value.settings.rogerBeepEnabled) {
      audioEngine.playRogerBeep()
    }

    val duration = (System.currentTimeMillis() - txStartedAtMs).coerceAtLeast(100L)
    appendTrafficLog(
      RadioTrafficEvent(
        id = UUID.randomUUID().toString(),
        callsign = _uiState.value.settings.callsign,
        channel = _uiState.value.settings.channel,
        type = TrafficEventType.TX_VOICE,
        durationMs = duration,
      )
    )

    _uiState.update {
      it.copy(
        mode = RadioMode.STANDBY,
        isPttLatched = false,
        txDurationSec = 0,
        audioLevel = 0f,
        waveformBars = List(RadioAudioEngine.BAR_COUNT) { 0.05f },
      )
    }

    if (_uiState.value.settings.voxEnabled) {
      syncVoxMode(true)
    }
  }

  private fun startTxTimer() {
    txTimerJob?.cancel()
    txTimerJob =
      viewModelScope.launch {
        while (true) {
          delay(1000L)
          val elapsed = ((System.currentTimeMillis() - txStartedAtMs) / 1000L).toInt()
          _uiState.update { it.copy(txDurationSec = elapsed) }
        }
      }
  }

  private fun syncVoxMode(enabled: Boolean) {
    if (!enabled || !_uiState.value.hasMicPermission) {
      if (_uiState.value.mode != RadioMode.TRANSMITTING) {
        audioEngine.stopCapture()
      }
      return
    }
    if (_uiState.value.mode == RadioMode.TRANSMITTING ||
      _uiState.value.mode == RadioMode.LOOPBACK_TEST
    ) {
      return
    }
    audioEngine.startCapture(
      voxMode = true,
      onLevelAndBars = { rms, bars ->
        _uiState.update { it.copy(audioLevel = rms, waveformBars = bars) }
      },
      onVoxStateChanged = { active ->
        if (active) {
          txStartedAtMs = System.currentTimeMillis()
          _uiState.update { it.copy(mode = RadioMode.TRANSMITTING, txDurationSec = 0) }
          startTxTimer()
        } else {
          txTimerJob?.cancel()
          transport?.sendEndTransmission()
          if (_uiState.value.settings.rogerBeepEnabled) {
            audioEngine.playRogerBeep()
          }
          _uiState.update { it.copy(mode = RadioMode.STANDBY, txDurationSec = 0) }
        }
      },
      onEncodedFrame = { encoded -> transport?.sendAudioFrame(encoded) },
    )
  }

  fun sendCallAlert() {
    transport?.sendCallAlert()
    audioEngine.playCallAlert()
    val s = _uiState.value.settings
    appendTrafficLog(
      RadioTrafficEvent(
        id = UUID.randomUUID().toString(),
        callsign = s.callsign,
        channel = s.channel,
        type = TrafficEventType.CALL_ALERT_SENT,
      )
    )
    showAlertBanner("Nada panggil dikirim ke Kanal %02d".format(s.channel))
  }

  fun toggleLoopbackTest() {
    val state = _uiState.value
    if (!state.hasMicPermission) return
    if (state.mode == RadioMode.LOOPBACK_TEST) {
      stopLoopbackTest()
      return
    }
    if (state.mode == RadioMode.TRANSMITTING) {
      _uiState.update { it.copy(isPttLatched = false) }
      finishTransmitting()
    }

    _uiState.update { it.copy(mode = RadioMode.LOOPBACK_TEST) }
    audioEngine.startLoopbackTest(
      onLevelAndBars = { rms, bars ->
        _uiState.update { it.copy(audioLevel = rms, waveformBars = bars) }
      },
      onCompleted = {
        _uiState.update {
          it.copy(
            mode = RadioMode.STANDBY,
            audioLevel = 0f,
            waveformBars = List(RadioAudioEngine.BAR_COUNT) { 0.05f },
          )
        }
        if (_uiState.value.settings.voxEnabled) {
          syncVoxMode(true)
        }
      },
    )
  }

  fun stopLoopbackTest() {
    audioEngine.stopLoopbackTest()
    _uiState.update {
      it.copy(
        mode = RadioMode.STANDBY,
        audioLevel = 0f,
        waveformBars = List(RadioAudioEngine.BAR_COUNT) { 0.05f },
      )
    }
  }

  private fun showAlertBanner(message: String) {
    alertBannerJob?.cancel()
    _uiState.update { it.copy(callAlertBanner = message) }
    alertBannerJob =
      viewModelScope.launch {
        delay(3500L)
        _uiState.update { it.copy(callAlertBanner = null) }
      }
  }

  private fun appendTrafficLog(event: RadioTrafficEvent) {
    _uiState.update { current ->
      val updated = (listOf(event) + current.trafficLogs).take(40)
      current.copy(trafficLogs = updated)
    }
  }

  fun selectChannel(channel: Int) {
    viewModelScope.launch { settingsRepo.updateChannel(channel) }
  }

  fun stepChannel(delta: Int) {
    val next = ((_uiState.value.settings.channel - 1 + delta + 16) % 16) + 1
    selectChannel(next)
  }

  fun updateCallsign(callsign: String) {
    viewModelScope.launch { settingsRepo.updateCallsign(callsign) }
  }

  fun updateCtcssCode(code: Int) {
    viewModelScope.launch { settingsRepo.updateCtcssCode(code) }
  }

  fun toggleSpeakerphone() {
    val next = !_uiState.value.settings.speakerphone
    viewModelScope.launch { settingsRepo.updateSpeakerphone(next) }
  }

  fun toggleMonitorAll() {
    val next = !_uiState.value.settings.monitorAllChannels
    viewModelScope.launch { settingsRepo.updateMonitorAll(next) }
  }

  fun toggleVox() {
    val next = !_uiState.value.settings.voxEnabled
    viewModelScope.launch { settingsRepo.updateVoxEnabled(next) }
  }

  fun updateRogerBeep(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.updateRogerBeep(enabled) }
  }

  fun updateSquelch(level: Float) {
    viewModelScope.launch { settingsRepo.updateSquelch(level) }
  }

  fun updateMicGain(gain: Float) {
    viewModelScope.launch { settingsRepo.updateMicGain(gain) }
  }

  fun updateKeepScreenOn(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.updateKeepScreenOn(enabled) }
  }

  fun addManualPeerIp(ip: String) {
    viewModelScope.launch { settingsRepo.addManualPeerIp(ip) }
  }

  fun removeManualPeerIp(ip: String) {
    viewModelScope.launch { settingsRepo.removeManualPeerIp(ip) }
  }

  fun refreshNetwork() {
    transport?.refreshLocalAddresses()
  }

  override fun onCleared() {
    super.onCleared()
    rxTimeoutJob?.cancel()
    txTimerJob?.cancel()
    audioEngine.release()
    transport?.stop()
  }
}

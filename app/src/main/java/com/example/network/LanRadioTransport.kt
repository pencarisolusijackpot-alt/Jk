package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.model.NetworkStatus
import com.example.model.PeerDevice
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LanRadioTransport(
  private val context: Context,
  private val localSenderId: String,
) {

  companion object {
    const val CONTROL_PORT = 47788
    const val VOICE_PORT = 47789
    const val MULTICAST_GROUP = "239.255.77.88"
    const val NSD_SERVICE_TYPE = "_htlokal._udp."
    private const val PEER_TIMEOUT_MS = 8500L
  }

  interface Listener {
    fun onAudioFrameReceived(packet: RadioPacket, remoteIp: String)

    fun onTransmissionEnded(packet: RadioPacket, remoteIp: String)

    fun onCallAlertReceived(packet: RadioPacket, remoteIp: String)

    fun onPeerJoined(peer: PeerDevice)
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val wifiManager =
    context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
  private val connectivityManager =
    context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  private val nsdManager =
    context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager

  private val _networkStatus = MutableStateFlow(NetworkStatus())
  val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

  private val _peers = MutableStateFlow<List<PeerDevice>>(emptyList())
  val peers: StateFlow<List<PeerDevice>> = _peers.asStateFlow()

  private val peerMap = ConcurrentHashMap<String, PeerDevice>()
  private val manualIps = ConcurrentHashMap.newKeySet<String>()
  private val dedupCache = ConcurrentHashMap<String, Int>()
  private val sequenceCounter = AtomicInteger(1)

  private var multicastLock: WifiManager.MulticastLock? = null
  private var controlSocket: MulticastSocket? = null
  private var voiceSocket: MulticastSocket? = null
  private var sendSocket: DatagramSocket? = null

  private var controlRxJob: Job? = null
  private var voiceRxJob: Job? = null
  private var beaconJob: Job? = null

  private var registrationListener: NsdManager.RegistrationListener? = null
  private var discoveryListener: NsdManager.DiscoveryListener? = null
  private var networkCallback: ConnectivityManager.NetworkCallback? = null

  @Volatile private var currentCallsign: String = "UNIT-01"

  @Volatile private var currentChannel: Int = 1

  @Volatile private var currentCtcss: Int = 0

  @Volatile private var listener: Listener? = null

  fun setListener(listener: Listener?) {
    this.listener = listener
  }

  fun updateStationState(
    callsign: String,
    channel: Int,
    ctcssCode: Int,
    manualPeerIps: Set<String>,
  ) {
    currentCallsign = callsign
    currentChannel = channel
    currentCtcss = ctcssCode
    manualIps.clear()
    manualIps.addAll(manualPeerIps)
  }

  fun start() {
    if (controlRxJob?.isActive == true) return
    acquireMulticastLock()
    refreshLocalAddresses()
    registerNetworkCallback()
    openSockets()
    startNsd()
    startReceiverLoops()
    startBeaconLoop()
  }

  fun stop() {
    controlRxJob?.cancel()
    voiceRxJob?.cancel()
    beaconJob?.cancel()
    controlRxJob = null
    voiceRxJob = null
    beaconJob = null

    stopNsd()
    unregisterNetworkCallback()
    closeSockets()
    releaseMulticastLock()
  }

  private fun acquireMulticastLock() {
    runCatching {
      val lock =
        wifiManager.createMulticastLock("HTLokalMulticastLock").apply {
          setReferenceCounted(false)
          acquire()
        }
      multicastLock = lock
      _networkStatus.value = _networkStatus.value.copy(multicastLockHeld = lock.isHeld)
    }
  }

  private fun releaseMulticastLock() {
    runCatching {
      multicastLock?.let {
        if (it.isHeld) it.release()
      }
      multicastLock = null
      _networkStatus.value = _networkStatus.value.copy(multicastLockHeld = false)
    }
  }

  private fun registerNetworkCallback() {
    val request =
      NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
    val callback =
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          refreshLocalAddresses()
        }

        override fun onLost(network: Network) {
          refreshLocalAddresses()
        }
      }
    networkCallback = callback
    runCatching { connectivityManager.registerNetworkCallback(request, callback) }
  }

  private fun unregisterNetworkCallback() {
    networkCallback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
    networkCallback = null
  }

  fun refreshLocalAddresses() {
    var localIp: String? = null
    var broadcastIp: String? = null
    runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces()
      while (interfaces.hasMoreElements()) {
        val ni = interfaces.nextElement()
        if (!ni.isUp || ni.isLoopback) continue
        // Prefer wlan/ap/eth interfaces
        for (ia in ni.interfaceAddresses) {
          val addr = ia.address
          if (addr is Inet4Address && !addr.isLoopbackAddress) {
            localIp = addr.hostAddress
            broadcastIp = ia.broadcast?.hostAddress
            if (ni.name.startsWith("wlan") || ni.name.startsWith("ap")) {
              break
            }
          }
        }
        if (localIp != null && ni.name.startsWith("wlan")) break
      }
    }
    _networkStatus.value =
      _networkStatus.value.copy(
        localIp = localIp,
        broadcastIp = broadcastIp,
        isWifiConnected = localIp != null,
      )
  }

  private fun openSockets() {
    runCatching {
      val group = InetAddress.getByName(MULTICAST_GROUP)
      controlSocket =
        MulticastSocket(null).apply {
          reuseAddress = true
          broadcast = true
          bind(InetSocketAddress(CONTROL_PORT))
          runCatching { joinGroup(group) }
        }
      voiceSocket =
        MulticastSocket(null).apply {
          reuseAddress = true
          broadcast = true
          receiveBufferSize = 65536
          bind(InetSocketAddress(VOICE_PORT))
          runCatching { joinGroup(group) }
        }
      sendSocket = DatagramSocket().apply { broadcast = true }
    }
  }

  private fun closeSockets() {
    val group = runCatching { InetAddress.getByName(MULTICAST_GROUP) }.getOrNull()
    runCatching {
      if (group != null) controlSocket?.leaveGroup(group)
      controlSocket?.close()
    }
    runCatching {
      if (group != null) voiceSocket?.leaveGroup(group)
      voiceSocket?.close()
    }
    runCatching { sendSocket?.close() }
    controlSocket = null
    voiceSocket = null
    sendSocket = null
  }

  private fun startReceiverLoops() {
    controlRxJob =
      scope.launch {
        val buf = ByteArray(2048)
        while (isActive) {
          val socket = controlSocket ?: break
          val datagram = DatagramPacket(buf, buf.size)
          try {
            socket.receive(datagram)
            val remoteIp = datagram.address?.hostAddress ?: continue
            val packet = RadioPacket.decode(datagram.data, datagram.length) ?: continue
            if (packet.senderId == localSenderId) continue
            handleControlPacket(packet, remoteIp)
          } catch (_: Throwable) {
            if (!isActive) break
          }
        }
      }

    voiceRxJob =
      scope.launch {
        val buf = ByteArray(2048)
        while (isActive) {
          val socket = voiceSocket ?: break
          val datagram = DatagramPacket(buf, buf.size)
          try {
            socket.receive(datagram)
            val remoteIp = datagram.address?.hostAddress ?: continue
            val packet = RadioPacket.decode(datagram.data, datagram.length) ?: continue
            if (packet.senderId == localSenderId) continue
            if (isDuplicate(packet.senderId, packet.sequence)) continue

            if (packet.type == PacketType.AUDIO) {
              markPeerTalking(packet, remoteIp, talking = true)
              listener?.onAudioFrameReceived(packet, remoteIp)
            }
          } catch (_: Throwable) {
            if (!isActive) break
          }
        }
      }
  }

  private fun isDuplicate(senderId: String, sequence: Int): Boolean {
    val prev = dedupCache[senderId]
    if (prev == sequence) return true
    dedupCache[senderId] = sequence
    return false
  }

  private fun handleControlPacket(packet: RadioPacket, remoteIp: String) {
    val now = System.currentTimeMillis()
    when (packet.type) {
      PacketType.PRESENCE -> {
        val existing = peerMap[packet.senderId]
        val isNew = existing == null
        val updated =
          PeerDevice(
            id = packet.senderId,
            callsign = packet.callsign.ifEmpty { remoteIp },
            ipAddress = remoteIp,
            channel = packet.channel,
            ctcssCode = packet.ctcssCode,
            isTalking = existing?.isTalking ?: false,
            lastSeenMs = now,
            rttMs = existing?.rttMs,
            isManual = manualIps.contains(remoteIp),
          )
        peerMap[packet.senderId] = updated
        publishPeers()
        if (isNew) {
          listener?.onPeerJoined(updated)
          sendPingTo(remoteIp)
        }
      }

      PacketType.END_TX -> {
        markPeerTalking(packet, remoteIp, talking = false)
        listener?.onTransmissionEnded(packet, remoteIp)
      }

      PacketType.CALL_ALERT -> {
        listener?.onCallAlertReceived(packet, remoteIp)
      }

      PacketType.PING -> {
        val pong =
          RadioPacket(
            type = PacketType.PONG,
            senderId = localSenderId,
            callsign = currentCallsign,
            channel = currentChannel,
            ctcssCode = currentCtcss,
            sequence = packet.sequence,
            timestampMs = packet.timestampMs,
          )
        sendUnicast(pong, remoteIp, CONTROL_PORT)
      }

      PacketType.PONG -> {
        val rtt = (now - packet.timestampMs).toInt().coerceIn(1, 999)
        val existing = peerMap[packet.senderId]
        if (existing != null) {
          peerMap[packet.senderId] = existing.copy(rttMs = rtt, lastSeenMs = now)
          publishPeers()
        }
      }

      PacketType.AUDIO -> Unit
    }
  }

  private fun markPeerTalking(packet: RadioPacket, remoteIp: String, talking: Boolean) {
    val existing = peerMap[packet.senderId]
    val now = System.currentTimeMillis()
    peerMap[packet.senderId] =
      if (existing != null) {
        existing.copy(
          callsign = packet.callsign.ifEmpty { existing.callsign },
          ipAddress = remoteIp,
          channel = packet.channel,
          ctcssCode = packet.ctcssCode,
          isTalking = talking,
          lastSeenMs = now,
        )
      } else {
        PeerDevice(
          id = packet.senderId,
          callsign = packet.callsign.ifEmpty { remoteIp },
          ipAddress = remoteIp,
          channel = packet.channel,
          ctcssCode = packet.ctcssCode,
          isTalking = talking,
          lastSeenMs = now,
          isManual = manualIps.contains(remoteIp),
        )
      }
    publishPeers()
  }

  private fun startBeaconLoop() {
    beaconJob =
      scope.launch {
        var tick = 0
        while (isActive) {
          refreshLocalAddresses()
          val presence =
            RadioPacket(
              type = PacketType.PRESENCE,
              senderId = localSenderId,
              callsign = currentCallsign,
              channel = currentChannel,
              ctcssCode = currentCtcss,
              sequence = sequenceCounter.getAndIncrement(),
              timestampMs = System.currentTimeMillis(),
            )
          broadcastPacket(presence, CONTROL_PORT)

          // Periodically ping peers every 4.5s for RTT latency telemetry
          if (tick % 3 == 0) {
            peerMap.values.forEach { peer -> sendPingTo(peer.ipAddress) }
          }
          tick++

          // Prune stale peers
          val now = System.currentTimeMillis()
          var changed = false
          val iter = peerMap.entries.iterator()
          while (iter.hasNext()) {
            val entry = iter.next()
            if (now - entry.value.lastSeenMs > PEER_TIMEOUT_MS) {
              iter.remove()
              changed = true
            }
          }
          if (changed) publishPeers()

          delay(1500L)
        }
      }
  }

  private fun publishPeers() {
    _peers.value = peerMap.values.sortedWith(compareByDescending<PeerDevice> { it.isTalking }.thenBy { it.callsign })
  }

  private fun sendPingTo(ip: String) {
    val ping =
      RadioPacket(
        type = PacketType.PING,
        senderId = localSenderId,
        callsign = currentCallsign,
        channel = currentChannel,
        ctcssCode = currentCtcss,
        sequence = sequenceCounter.getAndIncrement(),
        timestampMs = System.currentTimeMillis(),
      )
    sendUnicast(ping, ip, CONTROL_PORT)
  }

  fun sendAudioFrame(encodedAdpcm: ByteArray) {
    val packet =
      RadioPacket(
        type = PacketType.AUDIO,
        senderId = localSenderId,
        callsign = currentCallsign,
        channel = currentChannel,
        ctcssCode = currentCtcss,
        sequence = sequenceCounter.getAndIncrement(),
        timestampMs = System.currentTimeMillis(),
        payload = encodedAdpcm,
      )
    broadcastPacket(packet, VOICE_PORT)
  }

  fun sendEndTransmission() {
    val packet =
      RadioPacket(
        type = PacketType.END_TX,
        senderId = localSenderId,
        callsign = currentCallsign,
        channel = currentChannel,
        ctcssCode = currentCtcss,
        sequence = sequenceCounter.getAndIncrement(),
        timestampMs = System.currentTimeMillis(),
      )
    broadcastPacket(packet, CONTROL_PORT)
  }

  fun sendCallAlert() {
    val packet =
      RadioPacket(
        type = PacketType.CALL_ALERT,
        senderId = localSenderId,
        callsign = currentCallsign,
        channel = currentChannel,
        ctcssCode = currentCtcss,
        sequence = sequenceCounter.getAndIncrement(),
        timestampMs = System.currentTimeMillis(),
      )
    broadcastPacket(packet, CONTROL_PORT)
  }

  private fun sendUnicast(packet: RadioPacket, ip: String, port: Int) {
    val socket = sendSocket ?: return
    val bytes = packet.encode()
    runCatching {
      val addr = InetAddress.getByName(ip)
      socket.send(DatagramPacket(bytes, bytes.size, addr, port))
    }
  }

  private fun broadcastPacket(packet: RadioPacket, port: Int) {
    val socket = sendSocket ?: return
    val bytes = packet.encode()

    // 1. Multicast group
    runCatching {
      val group = InetAddress.getByName(MULTICAST_GROUP)
      socket.send(DatagramPacket(bytes, bytes.size, group, port))
    }

    // 2. Subnet directed broadcast (fallback for routers blocking multicast)
    _networkStatus.value.broadcastIp?.let { bcast ->
      runCatching {
        val addr = InetAddress.getByName(bcast)
        socket.send(DatagramPacket(bytes, bytes.size, addr, port))
      }
    }

    // 3. Global LAN broadcast
    runCatching {
      val globalBcast = InetAddress.getByName("255.255.255.255")
      socket.send(DatagramPacket(bytes, bytes.size, globalBcast, port))
    }

    // 4. Direct unicast to known peers & manual peer IPs (guarantees delivery on hotspots)
    val targets = HashSet<String>()
    peerMap.values.forEach { targets.add(it.ipAddress) }
    targets.addAll(manualIps)
    val myIp = _networkStatus.value.localIp
    for (ip in targets) {
      if (ip == myIp) continue
      runCatching {
        val addr = InetAddress.getByName(ip)
        socket.send(DatagramPacket(bytes, bytes.size, addr, port))
      }
    }
  }

  private fun startNsd() {
    val nsd = nsdManager ?: return
    val serviceName = "HTLokal-${localSenderId.take(6)}"
    val serviceInfo =
      NsdServiceInfo().apply {
        this.serviceName = serviceName
        this.serviceType = NSD_SERVICE_TYPE
        this.port = CONTROL_PORT
      }

    val regListener =
      object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(info: NsdServiceInfo) {
          _networkStatus.value = _networkStatus.value.copy(nsdRegistered = true)
        }

        override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
          _networkStatus.value = _networkStatus.value.copy(nsdRegistered = false)
        }

        override fun onServiceUnregistered(info: NsdServiceInfo) {
          _networkStatus.value = _networkStatus.value.copy(nsdRegistered = false)
        }

        override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
      }
    registrationListener = regListener
    runCatching { nsd.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, regListener) }

    val discListener =
      object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) = Unit

        override fun onServiceFound(service: NsdServiceInfo) {
          if (service.serviceName == serviceName) return
          runCatching {
            @Suppress("DEPRECATION")
            nsd.resolveService(
              service,
              object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                  @Suppress("DEPRECATION")
                  val host = serviceInfo.host?.hostAddress ?: return
                  if (host != _networkStatus.value.localIp) {
                    scope.launch {
                      // Send direct presence packet to NSD-resolved host
                      val presence =
                        RadioPacket(
                          type = PacketType.PRESENCE,
                          senderId = localSenderId,
                          callsign = currentCallsign,
                          channel = currentChannel,
                          ctcssCode = currentCtcss,
                          sequence = sequenceCounter.getAndIncrement(),
                          timestampMs = System.currentTimeMillis(),
                        )
                      sendUnicast(presence, host, CONTROL_PORT)
                    }
                  }
                }
              },
            )
          }
        }

        override fun onServiceLost(service: NsdServiceInfo) = Unit

        override fun onDiscoveryStopped(serviceType: String) = Unit

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
      }
    discoveryListener = discListener
    runCatching { nsd.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discListener) }
  }

  private fun stopNsd() {
    val nsd = nsdManager ?: return
    registrationListener?.let { runCatching { nsd.unregisterService(it) } }
    discoveryListener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
    registrationListener = null
    discoveryListener = null
  }
}

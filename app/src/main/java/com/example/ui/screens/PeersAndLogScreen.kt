package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PeerDevice
import com.example.model.RadioTrafficEvent
import com.example.model.TrafficEventType
import com.example.ui.RadioUiState
import com.example.ui.components.ManualPeerDialog
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.TacticalEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PeersAndLogScreen(
  uiState: RadioUiState,
  onAddManualIp: (String) -> Unit,
  onRemoveManualIp: (String) -> Unit,
  onSelectChannel: (Int) -> Unit,
  onBackToRadio: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBackToRadio)

  var showAddIpDialog by remember { mutableStateOf(false) }

  if (showAddIpDialog) {
    ManualPeerDialog(
      onConfirm = onAddManualIp,
      onDismiss = { showAddIpDialog = false },
    )
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        NetworkOverviewCard(
          uiState = uiState,
          onOpenAddIp = { showAddIpDialog = true },
        )
      }

      if (uiState.settings.manualPeerIps.isNotEmpty()) {
        item {
          Text(
            text = "IP Manual Terdaftar",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        items(uiState.settings.manualPeerIps.toList(), key = { "manual_$it" }) { ip ->
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Devices,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = ip,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Target unicast langsung",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              IconButton(onClick = { onRemoveManualIp(ip) }) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Hapus IP $ip",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Perangkat di Jaringan (${uiState.peers.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      if (uiState.peers.isEmpty()) {
        item {
          EmptyPeersCard(onAddManualIp = { showAddIpDialog = true })
        }
      } else {
        items(uiState.peers, key = { it.id }) { peer ->
          PeerDeviceCard(
            peer = peer,
            myChannel = uiState.settings.channel,
            onSyncChannel = { onSelectChannel(peer.channel) },
          )
        }
      }

      item {
        Text(
          text = "Riwayat Lalu Lintas Radio",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(top = 8.dp),
        )
      }

      if (uiState.trafficLogs.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Belum ada aktivitas transmisi suara atau panggilan pada sesi ini.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(uiState.trafficLogs, key = { it.id }) { event ->
          TrafficLogRow(event = event)
        }
      }
    }
  }
}

@Composable
private fun NetworkOverviewCard(
  uiState: RadioUiState,
  onOpenAddIp: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(
                if (uiState.networkStatus.isWifiConnected)
                  TacticalEmerald.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
              ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Wifi,
            contentDescription = null,
            tint =
              if (uiState.networkStatus.isWifiConnected) TacticalEmerald
              else MaterialTheme.colorScheme.error,
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text =
              if (uiState.networkStatus.isWifiConnected) "Terhubung ke LAN Lokal"
              else "Wi-Fi Tidak Terdeteksi",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "IP Anda: ${uiState.networkStatus.localIp ?: "—"} • CH %02d".format(uiState.settings.channel),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      OutlinedButton(
        onClick = onOpenAddIp,
        modifier = Modifier.testTag("add_manual_ip_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("IP")
      }
    }
  }
}

@Composable
private fun EmptyPeersCard(onAddManualIp: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(24.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Sensors,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp),
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.no_peers_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.no_peers_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(14.dp))
      Button(onClick = onAddManualIp) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Tambah IP Perangkat")
      }
    }
  }
}

@Composable
private fun PeerDeviceCard(
  peer: PeerDevice,
  myChannel: Int,
  onSyncChannel: () -> Unit,
) {
  val sameChannel = peer.channel == myChannel
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (peer.isTalking) 1.5.dp else 1.dp,
        color = if (peer.isTalking) TacticalEmerald else MaterialTheme.colorScheme.outline,
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(42.dp)
              .clip(CircleShape)
              .background(
                if (peer.isTalking) TacticalEmerald.copy(alpha = 0.2f)
                else MaterialTheme.colorScheme.surfaceVariant
              ),
        ) {
          Icon(
            imageVector =
              if (peer.isTalking) Icons.Rounded.GraphicEq else Icons.Rounded.Devices,
            contentDescription = null,
            tint =
              if (peer.isTalking) TacticalEmerald
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = peer.callsign,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (peer.isTalking) {
              Spacer(modifier = Modifier.width(8.dp))
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(6.dp))
                    .background(TacticalEmerald.copy(alpha = 0.2f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "BICARA",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = TacticalEmerald,
                )
              }
            }
          }
          Text(
            text =
              "${peer.ipAddress}" +
                (peer.rttMs?.let { " • ${it} ms" } ?: "") +
                if (peer.isManual) " • Manual" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (!sameChannel) {
        OutlinedButton(onClick = onSyncChannel) {
          Text("CH %02d".format(peer.channel))
        }
      } else {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text = "CH %02d".format(peer.channel),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun TrafficLogRow(event: RadioTrafficEvent) {
  val timeStr = remember(event.timestampMs) {
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestampMs))
  }
  val (icon, tint, description) =
    when (event.type) {
      TrafficEventType.TX_VOICE ->
        Triple(
          Icons.Rounded.CallMade,
          SignalOrange,
          "Kirim suara (${"%.1f".format(event.durationMs / 1000f)} dtk)",
        )
      TrafficEventType.RX_VOICE ->
        Triple(
          Icons.Rounded.CallReceived,
          TacticalEmerald,
          "Terima suara (${"%.1f".format(event.durationMs / 1000f)} dtk)",
        )
      TrafficEventType.CALL_ALERT_SENT ->
        Triple(Icons.Rounded.NotificationsActive, PhosphorAmber, "Nada panggil dikirim")
      TrafficEventType.CALL_ALERT_RECEIVED ->
        Triple(Icons.Rounded.NotificationsActive, PhosphorAmber, "Nada panggil masuk")
      TrafficEventType.PEER_JOINED ->
        Triple(Icons.Rounded.PersonAdd, MaterialTheme.colorScheme.secondary, "Perangkat bergabung")
    }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "${event.callsign} • CH %02d".format(event.channel),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Text(
        text = timeStr,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

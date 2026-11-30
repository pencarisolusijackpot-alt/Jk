package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.RadioMode
import com.example.model.RadioPresets
import com.example.network.LanRadioTransport
import com.example.ui.RadioUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  uiState: RadioUiState,
  onEditCallsign: () -> Unit,
  onSelectCtcss: (Int) -> Unit,
  onToggleRogerBeep: (Boolean) -> Unit,
  onToggleSpeakerphone: () -> Unit,
  onUpdateSquelch: (Float) -> Unit,
  onUpdateMicGain: (Float) -> Unit,
  onToggleKeepScreenOn: (Boolean) -> Unit,
  onToggleLoopbackTest: () -> Unit,
  onRequestMicPermission: () -> Unit,
  onRefreshNetwork: () -> Unit,
  onBackToRadio: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBackToRadio)

  val settings = uiState.settings
  val isLoopback = uiState.mode == RadioMode.LOOPBACK_TEST

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier.widthIn(max = 720.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Station Identity
      SettingsSectionCard(title = "Identitas Stasiun") {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onEditCallsign)
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Callsign Perangkat",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = settings.callsign,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Ubah Callsign",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "ID Stasiun: ${uiState.deviceId}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Loopback Self Test Card
      SettingsSectionCard(title = "Uji Audio Lokal (Loopback)") {
        Text(
          text =
            "Rekam suara Anda melalui mikrofon, kompresi IMA ADPCM, dan putar kembali dengan jeda singkat untuk memastikan mikrofon & speaker berfungsi optimal.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
          onClick = {
            if (!uiState.hasMicPermission) onRequestMicPermission() else onToggleLoopbackTest()
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (isLoopback) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            ),
          modifier = Modifier.fillMaxWidth().testTag("loopback_test_button"),
        ) {
          Icon(
            imageVector = if (isLoopback) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (isLoopback) "Hentikan Uji Audio" else "Mulai Uji Audio (8 Detik)")
        }
      }

      // Audio & Radio Controls
      SettingsSectionCard(title = "Audio & Tuning Radio") {
        SettingsSwitchRow(
          title = "Roger Beep",
          subtitle = "Putar nada bip khas HT saat transmisi selesai",
          checked = settings.rogerBeepEnabled,
          onCheckedChange = onToggleRogerBeep,
          testTag = "roger_beep_switch",
        )

        SettingsSwitchRow(
          title = "Loudspeaker Default",
          subtitle = "Putar suara melalui pengeras suara utama (matikan untuk Earpiece)",
          checked = settings.speakerphone,
          onCheckedChange = { onToggleSpeakerphone() },
          testTag = "speaker_default_switch",
        )

        SettingsSwitchRow(
          title = "Layar Tetap Menyala",
          subtitle = "Mencegah layar meredup saat aplikasi radio terbuka",
          checked = settings.keepScreenOn,
          onCheckedChange = onToggleKeepScreenOn,
          testTag = "keep_screen_switch",
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Ambang Squelch", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "${(settings.squelchLevel * 200).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Slider(
          value = settings.squelchLevel,
          onValueChange = onUpdateSquelch,
          valueRange = 0f..0.45f,
          modifier = Modifier.testTag("squelch_slider"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Penguatan Mikrofon (Mic Gain)", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "${"%.2f".format(settings.micGain)}x",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Slider(
          value = settings.micGain,
          onValueChange = onUpdateMicGain,
          valueRange = 0.6f..2.4f,
          modifier = Modifier.testTag("mic_gain_slider"),
        )
      }

      // CTCSS Privacy Code
      SettingsSectionCard(title = "Kode Privasi CTCSS") {
        Text(
          text = "Filter suara masuk hanya dari perangkat dengan kode sub-kanal yang sama.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          RadioPresets.ctcssCodes.forEach { ctcss ->
            FilterChip(
              selected = settings.ctcssCode == ctcss.code,
              onClick = { onSelectCtcss(ctcss.code) },
              label = {
                Text(
                  text = if (ctcss.code == 0) "OFF" else "%02d (${ctcss.frequencyHz})".format(ctcss.code),
                  style = MaterialTheme.typography.labelMedium,
                )
              },
            )
          }
        }
      }

      // Network Diagnostics
      SettingsSectionCard(
        title = "Diagnostik Jaringan Lokal",
        trailingAction = {
          IconButton(onClick = onRefreshNetwork) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan jaringan")
          }
        },
      ) {
        DiagRow("IP Perangkat", uiState.networkStatus.localIp ?: "Tidak tersedia")
        DiagRow("IP Broadcast", uiState.networkStatus.broadcastIp ?: "—")
        DiagRow(
          "Multicast Group",
          "${LanRadioTransport.MULTICAST_GROUP} (${if (uiState.networkStatus.multicastLockHeld) "Lock Aktif" else "Nonaktif"})",
        )
        DiagRow(
          "Penemuan NSD",
          if (uiState.networkStatus.nsdRegistered) "Aktif (_htlokal._udp)" else "Menunggu Wi-Fi",
        )
        DiagRow(
          "Port UDP",
          "Kontrol ${LanRadioTransport.CONTROL_PORT} / Suara ${LanRadioTransport.VOICE_PORT}",
        )
        DiagRow("Codec Suara", "IMA ADPCM 16 kHz Mono (20ms/frame)")
      }
    }
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  trailingAction: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        trailingAction?.invoke()
      }
      Spacer(modifier = Modifier.height(10.dp))
      content()
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun DiagRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

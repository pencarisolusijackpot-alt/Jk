package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.RadioMode
import com.example.model.RadioPresets
import com.example.ui.RadioUiState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.LcdInkDark
import com.example.ui.theme.LcdInkLight
import com.example.ui.theme.LcdScreenBgDark
import com.example.ui.theme.LcdScreenBgLight
import com.example.ui.theme.LcdSubtleDark
import com.example.ui.theme.LcdSubtleLight
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.TacticalEmerald

@Composable
fun RadioConsoleScreen(
  uiState: RadioUiState,
  onStepChannel: (Int) -> Unit,
  onOpenChannelPicker: () -> Unit,
  onEditCallsign: () -> Unit,
  onRequestMicPermission: () -> Unit,
  onPttPress: () -> Unit,
  onPttRelease: () -> Unit,
  onTogglePttLatch: () -> Unit,
  onSendCallAlert: () -> Unit,
  onToggleMonitor: () -> Unit,
  onToggleSpeakerphone: () -> Unit,
  onToggleVox: () -> Unit,
  onNavigateToPeers: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val channel = RadioPresets.getChannel(uiState.settings.channel)
  val ctcss = RadioPresets.getCtcss(uiState.settings.ctcssCode)

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isExpanded = maxWidth >= 720.dp

    if (isExpanded) {
      Row(
        modifier = Modifier.fillMaxSize().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          StationHeaderBar(
            uiState = uiState,
            onEditCallsign = onEditCallsign,
            onNavigateToPeers = onNavigateToPeers,
          )
          CallAlertToast(banner = uiState.callAlertBanner)
          HardwareLcdCard(
            uiState = uiState,
            channelLabel = channel.label,
            frequencyMhz = channel.frequencyMhz,
            ctcssLabel = ctcss.frequencyHz,
            onStepChannel = onStepChannel,
            onOpenChannelPicker = onOpenChannelPicker,
          )
          QuickControlStrip(
            uiState = uiState,
            onSendCallAlert = onSendCallAlert,
            onToggleMonitor = onToggleMonitor,
            onToggleSpeakerphone = onToggleSpeakerphone,
            onToggleVox = onToggleVox,
          )
        }

        Column(
          modifier = Modifier.weight(0.9f).fillMaxHeight(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          if (!uiState.hasMicPermission) {
            MicPermissionCard(onRequestMicPermission = onRequestMicPermission)
            Spacer(modifier = Modifier.height(16.dp))
          }
          PttControlDeck(
            mode = uiState.mode,
            isLatched = uiState.isPttLatched,
            hasMicPermission = uiState.hasMicPermission,
            txDurationSec = uiState.txDurationSec,
            onPttPress = onPttPress,
            onPttRelease = onPttRelease,
            onToggleLatch = onTogglePttLatch,
            onRequestMicPermission = onRequestMicPermission,
          )
        }
      }
    } else {
      Column(
        modifier =
          Modifier.widthIn(max = 560.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        StationHeaderBar(
          uiState = uiState,
          onEditCallsign = onEditCallsign,
          onNavigateToPeers = onNavigateToPeers,
        )

        CallAlertToast(banner = uiState.callAlertBanner)

        HardwareLcdCard(
          uiState = uiState,
          channelLabel = channel.label,
          frequencyMhz = channel.frequencyMhz,
          ctcssLabel = ctcss.frequencyHz,
          onStepChannel = onStepChannel,
          onOpenChannelPicker = onOpenChannelPicker,
        )

        QuickControlStrip(
          uiState = uiState,
          onSendCallAlert = onSendCallAlert,
          onToggleMonitor = onToggleMonitor,
          onToggleSpeakerphone = onToggleSpeakerphone,
          onToggleVox = onToggleVox,
        )

        if (!uiState.hasMicPermission) {
          MicPermissionCard(onRequestMicPermission = onRequestMicPermission)
        }

        Spacer(modifier = Modifier.weight(1f, fill = false))

        PttControlDeck(
          mode = uiState.mode,
          isLatched = uiState.isPttLatched,
          hasMicPermission = uiState.hasMicPermission,
          txDurationSec = uiState.txDurationSec,
          onPttPress = onPttPress,
          onPttRelease = onPttRelease,
          onToggleLatch = onTogglePttLatch,
          onRequestMicPermission = onRequestMicPermission,
        )
      }
    }
  }
}

@Composable
private fun StationHeaderBar(
  uiState: RadioUiState,
  onEditCallsign: () -> Unit,
  onNavigateToPeers: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Callsign Chip
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(12.dp))
          .clickable(onClick = onEditCallsign)
          .testTag("callsign_chip"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        Box(
          modifier =
            Modifier.size(8.dp)
              .clip(CircleShape)
              .background(
                if (uiState.networkStatus.isWifiConnected) TacticalEmerald else AlertRed
              )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = uiState.settings.callsign,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
          imageVector = Icons.Rounded.Edit,
          contentDescription = "Ubah Callsign",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(14.dp),
        )
      }
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // LAN IP Pill
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector =
              if (uiState.networkStatus.isWifiConnected) Icons.Rounded.Wifi
              else Icons.Rounded.WifiOff,
            contentDescription = "Status Wi-Fi",
            tint =
              if (uiState.networkStatus.isWifiConnected) TacticalEmerald
              else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = uiState.networkStatus.localIp ?: "Offline",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Active Peers Count Pill
      Surface(
        shape = RoundedCornerShape(12.dp),
        color =
          if (uiState.peers.isNotEmpty()) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.surfaceVariant,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onNavigateToPeers)
            .testTag("peers_count_pill"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Group,
            contentDescription = "Anggota aktif",
            tint =
              if (uiState.peers.isNotEmpty()) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "${uiState.peers.size}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color =
              if (uiState.peers.isNotEmpty()) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun CallAlertToast(banner: String?) {
  AnimatedVisibility(
    visible = banner != null,
    enter = fadeIn() + slideInVertically { -it / 2 },
    exit = fadeOut() + slideOutVertically { -it / 2 },
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.NotificationsActive,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = banner.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun HardwareLcdCard(
  uiState: RadioUiState,
  channelLabel: String,
  frequencyMhz: String,
  ctcssLabel: String,
  onStepChannel: (Int) -> Unit,
  onOpenChannelPicker: () -> Unit,
) {
  val isDark = isSystemInDarkTheme()
  val lcdBg = if (isDark) LcdScreenBgDark else LcdScreenBgLight
  val lcdInk = if (isDark) LcdInkDark else LcdInkLight
  val lcdSubtle = if (isDark) LcdSubtleDark else LcdSubtleLight

  val statusColor by
    animateColorAsState(
      targetValue =
        when (uiState.mode) {
          RadioMode.TRANSMITTING -> SignalOrange
          RadioMode.RECEIVING -> TacticalEmerald
          RadioMode.LOOPBACK_TEST -> PhosphorAmber
          RadioMode.STANDBY -> lcdSubtle
        },
      label = "status_led_color",
    )

  val statusLabel =
    when (uiState.mode) {
      RadioMode.TRANSMITTING -> {
        val mm = uiState.txDurationSec / 60
        val ss = uiState.txDurationSec % 60
        "TX • MENGIRIM %02d:%02d".format(mm, ss)
      }
      RadioMode.RECEIVING -> {
        val speaker = uiState.activeSpeaker?.callsign ?: "STASIUN"
        "RX • $speaker"
      }
      RadioMode.LOOPBACK_TEST -> "UJI AUDIO LOKAL"
      RadioMode.STANDBY ->
        if (uiState.settings.voxEnabled) "VOX SIAGA" else "SIAGA • LAN READY"
    }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
    tonalElevation = 4.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      // Inner Recessed LCD Glass
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(lcdBg)
            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(16.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          // Top LCD Status Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier.size(10.dp).clip(CircleShape).background(statusColor)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color =
                  if (uiState.mode == RadioMode.STANDBY) lcdInk.copy(alpha = 0.8f)
                  else statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              if (uiState.settings.monitorAllChannels) {
                LcdBadge(text = "MON", accent = PhosphorAmber, textColor = lcdInk)
              }
              LcdBadge(
                text = if (uiState.settings.ctcssCode == 0) "CTCSS OFF" else "CT ${uiState.settings.ctcssCode}",
                accent = lcdSubtle,
                textColor = lcdInk,
              )
            }
          }

          // Center Channel & Frequency Selector
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            FilledTonalIconButton(
              onClick = { onStepChannel(-1) },
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = lcdInk.copy(alpha = 0.1f),
                  contentColor = lcdInk,
                ),
              modifier = Modifier.size(48.dp).testTag("channel_prev_button"),
            ) {
              Icon(Icons.Rounded.ChevronLeft, contentDescription = "Kanal sebelumnya")
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(onClick = onOpenChannelPicker)
                  .padding(vertical = 4.dp, horizontal = 8.dp)
                  .testTag("channel_picker_trigger"),
            ) {
              Text(
                text = "CH %02d • $channelLabel".format(uiState.settings.channel),
                style = MaterialTheme.typography.labelLarge,
                color = lcdInk.copy(alpha = 0.78f),
              )
              Text(
                text = frequencyMhz,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp),
                color = lcdInk,
              )
              Text(
                text = "MHz  •  $ctcssLabel  •  Ketuk pilih kanal",
                style = MaterialTheme.typography.labelSmall,
                color = lcdSubtle,
              )
            }

            FilledTonalIconButton(
              onClick = { onStepChannel(1) },
              colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = lcdInk.copy(alpha = 0.1f),
                  contentColor = lcdInk,
                ),
              modifier = Modifier.size(48.dp).testTag("channel_next_button"),
            ) {
              Icon(Icons.Rounded.ChevronRight, contentDescription = "Kanal berikutnya")
            }
          }

          // Live Waveform & Segmented VU Meter Canvas
          RadioWaveformMeter(
            bars = uiState.waveformBars,
            audioLevel = uiState.audioLevel,
            activeColor =
              when (uiState.mode) {
                RadioMode.TRANSMITTING -> SignalOrange
                RadioMode.RECEIVING -> TacticalEmerald
                RadioMode.LOOPBACK_TEST -> PhosphorAmber
                RadioMode.STANDBY -> lcdSubtle
              },
            inactiveColor = lcdInk.copy(alpha = 0.14f),
          )
        }
      }
    }
  }
}

@Composable
private fun LcdBadge(text: String, accent: Color, textColor: Color) {
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .background(accent.copy(alpha = 0.22f))
        .border(0.75.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
        .padding(horizontal = 6.dp, vertical = 2.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = textColor,
    )
  }
}

@Composable
private fun RadioWaveformMeter(
  bars: List<Float>,
  audioLevel: Float,
  activeColor: Color,
  inactiveColor: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    // Spectrum bars
    Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
      val count = bars.size.coerceAtLeast(1)
      val gap = 4.dp.toPx()
      val totalGap = gap * (count - 1)
      val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2f)

      bars.forEachIndexed { idx, value ->
        val normalized = value.coerceIn(0.06f, 1f)
        val barHeight = size.height * normalized
        val x = idx * (barWidth + gap)
        val y = (size.height - barHeight) / 2f
        val color = if (normalized > 0.12f) activeColor else inactiveColor
        drawRoundRect(
          color = color,
          topLeft = Offset(x, y),
          size = Size(barWidth, barHeight),
          cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
        )
      }
    }

    // Segmented VU Bar
    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
      val segments = 18
      val gap = 3.dp.toPx()
      val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
      val litCount = (audioLevel * segments).toInt()
      for (i in 0 until segments) {
        val lit = i < litCount
        val segColor =
          when {
            !lit -> inactiveColor
            i >= segments - 3 -> AlertRed
            i >= segments - 6 -> PhosphorAmber
            else -> activeColor
          }
        drawRoundRect(
          color = segColor,
          topLeft = Offset(i * (segWidth + gap), 0f),
          size = Size(segWidth, size.height),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }
    }
  }
}

@Composable
private fun QuickControlStrip(
  uiState: RadioUiState,
  onSendCallAlert: () -> Unit,
  onToggleMonitor: () -> Unit,
  onToggleSpeakerphone: () -> Unit,
  onToggleVox: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    TacticalActionTile(
      icon = Icons.Rounded.Campaign,
      label = stringResource(R.string.action_call),
      isActive = false,
      activeColor = MaterialTheme.colorScheme.tertiary,
      onClick = onSendCallAlert,
      modifier = Modifier.weight(1f).testTag("call_alert_button"),
    )
    TacticalActionTile(
      icon = Icons.Rounded.Hearing,
      label = stringResource(R.string.action_monitor),
      isActive = uiState.settings.monitorAllChannels,
      activeColor = MaterialTheme.colorScheme.tertiary,
      onClick = onToggleMonitor,
      modifier = Modifier.weight(1f).testTag("monitor_button"),
    )
    TacticalActionTile(
      icon =
        if (uiState.settings.speakerphone) Icons.AutoMirrored.Rounded.VolumeUp
        else Icons.Rounded.PhoneInTalk,
      label =
        if (uiState.settings.speakerphone) stringResource(R.string.action_speaker)
        else stringResource(R.string.action_earpiece),
      isActive = uiState.settings.speakerphone,
      activeColor = MaterialTheme.colorScheme.secondary,
      onClick = onToggleSpeakerphone,
      modifier = Modifier.weight(1f).testTag("speaker_button"),
    )
    TacticalActionTile(
      icon = Icons.Rounded.GraphicEq,
      label = stringResource(R.string.action_vox),
      isActive = uiState.settings.voxEnabled,
      activeColor = MaterialTheme.colorScheme.primary,
      onClick = onToggleVox,
      modifier = Modifier.weight(1f).testTag("vox_button"),
    )
  }
}

@Composable
private fun TacticalActionTile(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (isActive) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (isActive) 1.5.dp else 1.dp,
        color = if (isActive) activeColor else MaterialTheme.colorScheme.outline,
      ),
    modifier =
      modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        color = if (isActive) activeColor else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MicPermissionCard(onRequestMicPermission: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.padding(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          imageVector = Icons.Rounded.MicOff,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = stringResource(R.string.mic_permission_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Text(
            text = stringResource(R.string.mic_permission_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Button(
        onClick = onRequestMicPermission,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.testTag("grant_mic_button"),
      ) {
        Text("Izinkan")
      }
    }
  }
}

@Composable
private fun PttControlDeck(
  mode: RadioMode,
  isLatched: Boolean,
  hasMicPermission: Boolean,
  txDurationSec: Int,
  onPttPress: () -> Unit,
  onPttRelease: () -> Unit,
  onToggleLatch: () -> Unit,
  onRequestMicPermission: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val isTx = mode == RadioMode.TRANSMITTING
  val isRx = mode == RadioMode.RECEIVING
  val isLoopback = mode == RadioMode.LOOPBACK_TEST

  val scale by
    animateFloatAsState(
      targetValue = if (isTx) 0.94f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "ptt_scale",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "rf_pulse")
  val pulseProgress by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "rf_ring",
    )

  val ringColor =
    when {
      isTx -> SignalOrange
      isRx -> TacticalEmerald
      isLoopback -> PhosphorAmber
      else -> MaterialTheme.colorScheme.outline
    }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(216.dp),
    ) {
      // Animated RF pulse rings when TX or RX
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.38f
        val maxExpand = size.minDimension * 0.12f

        if (isTx || isRx || isLoopback) {
          for (ring in 0..1) {
            val phase = (pulseProgress + ring * 0.5f) % 1f
            val r = baseRadius + maxExpand * phase
            val alpha = (1f - phase) * 0.45f
            drawCircle(
              color = ringColor.copy(alpha = alpha),
              radius = r,
              center = center,
              style = Stroke(width = 3.dp.toPx()),
            )
          }
        } else {
          drawCircle(
            color = ringColor.copy(alpha = 0.28f),
            radius = baseRadius + 6.dp.toPx(),
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
          )
        }
      }

      // Main Ergonomic PTT Pad
      val buttonBrush =
        when {
          isTx ->
            Brush.radialGradient(
              colors = listOf(SignalOrange, Color(0xFFB83E00))
            )
          isRx ->
            Brush.radialGradient(
              colors = listOf(TacticalEmerald.copy(alpha = 0.25f), MaterialTheme.colorScheme.surface)
            )
          else ->
            Brush.radialGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.surfaceVariant,
                  MaterialTheme.colorScheme.surface,
                )
            )
        }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(168.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(buttonBrush)
            .border(
              width = if (isTx) 3.dp else 2.dp,
              color =
                when {
                  isTx -> SignalOrange
                  isRx -> TacticalEmerald
                  else -> MaterialTheme.colorScheme.outline
                },
              shape = CircleShape,
            )
            .pointerInput(hasMicPermission, isLatched) {
              detectTapGestures(
                onPress = {
                  if (!hasMicPermission) {
                    onRequestMicPermission()
                    return@detectTapGestures
                  }
                  if (isLatched) {
                    onToggleLatch()
                    return@detectTapGestures
                  }
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onPttPress()
                  try {
                    tryAwaitRelease()
                  } finally {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPttRelease()
                  }
                }
              )
            }
            .testTag("ptt_button"),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = if (hasMicPermission) Icons.Rounded.Mic else Icons.Rounded.MicOff,
            contentDescription = stringResource(R.string.ptt_hold_hint),
            tint =
              when {
                isTx -> Color.White
                isRx -> TacticalEmerald
                else -> MaterialTheme.colorScheme.primary
              },
            modifier = Modifier.size(44.dp),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              when {
                isTx -> "ON AIR"
                isRx -> "MENERIMA"
                isLoopback -> "UJI AUDIO"
                else -> "PTT"
              },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color =
              when {
                isTx -> Color.White
                isRx -> TacticalEmerald
                else -> MaterialTheme.colorScheme.onSurface
              },
          )
          Text(
            text =
              when {
                isTx && isLatched -> "Ketuk untuk berhenti (%ds)".format(txDurationSec)
                isTx -> "Lepas untuk selesai"
                isRx -> "Kanal sibuk"
                else -> stringResource(R.string.ptt_hold_hint)
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isTx) Color.White.copy(alpha = 0.88f)
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Hands-free Latch Toggle Pill
    Surface(
      shape = RoundedCornerShape(999.dp),
      color =
        if (isLatched) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
      border =
        BorderStroke(
          1.dp,
          if (isLatched) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline,
        ),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(999.dp))
          .clickable {
            if (!hasMicPermission) {
              onRequestMicPermission()
            } else {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onToggleLatch()
            }
          }
          .testTag("ptt_latch_button"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      ) {
        Icon(
          imageVector = if (isLatched) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
          contentDescription = stringResource(R.string.ptt_latch_label),
          tint =
            if (isLatched) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            if (isLatched) "PTT Terkunci (Aktif)" else stringResource(R.string.ptt_latch_label),
          style = MaterialTheme.typography.labelLarge,
          color =
            if (isLatched) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

package com.example

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.RadioViewModel
import com.example.ui.components.CallsignEditDialog
import com.example.ui.components.ChannelPickerSheet
import com.example.ui.screens.PeersAndLogScreen
import com.example.ui.screens.RadioConsoleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HTLokalTheme

enum class MainTab {
  RADIO,
  PEERS,
  SETTINGS,
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { HTLokalTheme { HTLokalApp() } }
  }
}

@Composable
fun HTLokalApp(viewModel: RadioViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var currentTab by remember { mutableStateOf(MainTab.RADIO) }
  var showChannelPicker by remember { mutableStateOf(false) }
  var showCallsignDialog by remember { mutableStateOf(false) }

  val context = LocalContext.current
  DisposableEffect(uiState.settings.keepScreenOn) {
    val window = (context as? Activity)?.window
    if (uiState.settings.keepScreenOn) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.onMicPermissionResult(granted)
    }

  val requestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }

  if (showChannelPicker) {
    ChannelPickerSheet(
      selectedChannel = uiState.settings.channel,
      peers = uiState.peers,
      onSelectChannel = { viewModel.selectChannel(it) },
      onDismiss = { showChannelPicker = false },
    )
  }

  if (showCallsignDialog) {
    CallsignEditDialog(
      currentCallsign = uiState.settings.callsign,
      onConfirm = { viewModel.updateCallsign(it) },
      onDismiss = { showCallsignDialog = false },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 720.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            MainTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  TabIcon(
                    tab = tab,
                    selected = selected,
                    peersCount = uiState.peers.size,
                  )
                },
                label = { Text(tabLabel(tab)) },
                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .let {
              if (useNavigationRail) {
                it.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
              } else it
            }
      ) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            MainTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  TabIcon(
                    tab = tab,
                    selected = selected,
                    peersCount = uiState.peers.size,
                  )
                },
                label = { Text(tabLabel(tab)) },
                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          when (currentTab) {
            MainTab.RADIO ->
              RadioConsoleScreen(
                uiState = uiState,
                onStepChannel = { viewModel.stepChannel(it) },
                onOpenChannelPicker = { showChannelPicker = true },
                onEditCallsign = { showCallsignDialog = true },
                onRequestMicPermission = requestMic,
                onPttPress = { viewModel.onPttPress() },
                onPttRelease = { viewModel.onPttRelease() },
                onTogglePttLatch = { viewModel.togglePttLatch() },
                onSendCallAlert = { viewModel.sendCallAlert() },
                onToggleMonitor = { viewModel.toggleMonitorAll() },
                onToggleSpeakerphone = { viewModel.toggleSpeakerphone() },
                onToggleVox = {
                  if (!uiState.hasMicPermission && !uiState.settings.voxEnabled) {
                    requestMic()
                  } else {
                    viewModel.toggleVox()
                  }
                },
                onNavigateToPeers = { currentTab = MainTab.PEERS },
              )

            MainTab.PEERS ->
              PeersAndLogScreen(
                uiState = uiState,
                onAddManualIp = { viewModel.addManualPeerIp(it) },
                onRemoveManualIp = { viewModel.removeManualPeerIp(it) },
                onSelectChannel = {
                  viewModel.selectChannel(it)
                  currentTab = MainTab.RADIO
                },
                onBackToRadio = { currentTab = MainTab.RADIO },
              )

            MainTab.SETTINGS ->
              SettingsScreen(
                uiState = uiState,
                onEditCallsign = { showCallsignDialog = true },
                onSelectCtcss = { viewModel.updateCtcssCode(it) },
                onToggleRogerBeep = { viewModel.updateRogerBeep(it) },
                onToggleSpeakerphone = { viewModel.toggleSpeakerphone() },
                onUpdateSquelch = { viewModel.updateSquelch(it) },
                onUpdateMicGain = { viewModel.updateMicGain(it) },
                onToggleKeepScreenOn = { viewModel.updateKeepScreenOn(it) },
                onToggleLoopbackTest = { viewModel.toggleLoopbackTest() },
                onRequestMicPermission = requestMic,
                onRefreshNetwork = { viewModel.refreshNetwork() },
                onBackToRadio = { currentTab = MainTab.RADIO },
              )
          }
        }
      }
    }
  }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean, peersCount: Int) {
  when (tab) {
    MainTab.RADIO ->
      Icon(
        imageVector = if (selected) Icons.Rounded.Radio else Icons.Outlined.Radio,
        contentDescription = stringResource(R.string.nav_radio),
      )

    MainTab.PEERS ->
      BadgedBox(
        badge = {
          if (peersCount > 0) {
            Badge { Text("$peersCount") }
          }
        }
      ) {
        Icon(
          imageVector = if (selected) Icons.Rounded.Group else Icons.Outlined.Group,
          contentDescription = stringResource(R.string.nav_peers),
        )
      }

    MainTab.SETTINGS ->
      Icon(
        imageVector = if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings,
        contentDescription = stringResource(R.string.nav_settings),
      )
  }
}

@Composable
private fun tabLabel(tab: MainTab): String =
  when (tab) {
    MainTab.RADIO -> stringResource(R.string.nav_radio)
    MainTab.PEERS -> stringResource(R.string.nav_peers)
    MainTab.SETTINGS -> stringResource(R.string.nav_settings)
  }

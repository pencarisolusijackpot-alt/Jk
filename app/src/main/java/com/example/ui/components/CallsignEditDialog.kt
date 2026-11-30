package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun CallsignEditDialog(
  currentCallsign: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember(currentCallsign) { mutableStateOf(currentCallsign) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Ubah Callsign Stasiun", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column {
        Text(
          text = "Nama panggilan ini akan tampil di layar pengguna lain saat Anda berbicara.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = text,
          onValueChange = { if (it.length <= 15) text = it.uppercase() },
          singleLine = true,
          label = { Text("Callsign (maks. 15 karakter)") },
          placeholder = { Text("Contoh: TIM-01") },
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
          modifier = Modifier.fillMaxWidth().testTag("callsign_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (text.isNotBlank()) {
            onConfirm(text.trim())
            onDismiss()
          }
        },
        modifier = Modifier.testTag("save_callsign_button"),
      ) {
        Text("Simpan")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}

@Composable
fun ManualPeerDialog(
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var ipText by remember { mutableStateOf("") }
  val isValidIp = remember(ipText) {
    val parts = ipText.trim().split(".")
    parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Tambah IP Perangkat Manual", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column {
        Text(
          text =
            "Gunakan jika router Wi-Fi memblokir multicast/broadcast. Masukkan alamat IP lokal perangkat lawan bicara.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = ipText,
          onValueChange = { ipText = it },
          singleLine = true,
          label = { Text("Alamat IPv4 Lokal") },
          placeholder = { Text("192.168.1.42") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          isError = ipText.isNotBlank() && !isValidIp,
          modifier = Modifier.fillMaxWidth().testTag("manual_ip_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = isValidIp,
        onClick = {
          onConfirm(ipText.trim())
          onDismiss()
        },
        modifier = Modifier.testTag("save_manual_ip_button"),
      ) {
        Text("Tambah")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
  )
}

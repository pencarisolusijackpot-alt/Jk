package com.example.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.RadioSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.radioDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "ht_lokal_settings")

class SettingsRepository(private val context: Context) {

  private object Keys {
    val CALLSIGN = stringPreferencesKey("callsign")
    val CHANNEL = intPreferencesKey("channel")
    val CTCSS_CODE = intPreferencesKey("ctcss_code")
    val ROGER_BEEP = booleanPreferencesKey("roger_beep")
    val SQUELCH_LEVEL = floatPreferencesKey("squelch_level")
    val MIC_GAIN = floatPreferencesKey("mic_gain")
    val SPEAKERPHONE = booleanPreferencesKey("speakerphone")
    val MONITOR_ALL = booleanPreferencesKey("monitor_all")
    val VOX_ENABLED = booleanPreferencesKey("vox_enabled")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val MANUAL_PEER_IPS = stringSetPreferencesKey("manual_peer_ips")
    val DEVICE_ID = stringPreferencesKey("device_id")
  }

  private fun defaultCallsign(): String {
    val suffix = (Build.MODEL ?: "HT").replace("[^A-Za-z0-9]".toRegex(), "").take(6).uppercase()
    return if (suffix.isNotEmpty()) "HT-$suffix" else "UNIT-01"
  }

  val settingsFlow: Flow<RadioSettings> =
    context.radioDataStore.data.map { prefs ->
      RadioSettings(
        callsign = prefs[Keys.CALLSIGN] ?: defaultCallsign(),
        channel = (prefs[Keys.CHANNEL] ?: 1).coerceIn(1, 16),
        ctcssCode = (prefs[Keys.CTCSS_CODE] ?: 0).coerceIn(0, 10),
        rogerBeepEnabled = prefs[Keys.ROGER_BEEP] ?: true,
        squelchLevel = (prefs[Keys.SQUELCH_LEVEL] ?: 0.08f).coerceIn(0f, 0.5f),
        micGain = (prefs[Keys.MIC_GAIN] ?: 1.25f).coerceIn(0.5f, 2.5f),
        speakerphone = prefs[Keys.SPEAKERPHONE] ?: true,
        monitorAllChannels = prefs[Keys.MONITOR_ALL] ?: false,
        voxEnabled = prefs[Keys.VOX_ENABLED] ?: false,
        keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
        manualPeerIps = prefs[Keys.MANUAL_PEER_IPS] ?: emptySet(),
      )
    }

  suspend fun getOrCreateDeviceId(): String {
    var existing: String? = null
    context.radioDataStore.edit { prefs ->
      val current = prefs[Keys.DEVICE_ID]
      if (current != null && current.length == 16) {
        existing = current
      } else {
        val generated =
          java.util.UUID.randomUUID().toString().replace("-", "").take(16).uppercase()
        prefs[Keys.DEVICE_ID] = generated
        existing = generated
      }
    }
    return existing ?: "HTLOKAL000000001"
  }

  suspend fun updateCallsign(callsign: String) {
    val clean = callsign.trim().take(15).ifEmpty { defaultCallsign() }
    context.radioDataStore.edit { it[Keys.CALLSIGN] = clean }
  }

  suspend fun updateChannel(channel: Int) {
    context.radioDataStore.edit { it[Keys.CHANNEL] = channel.coerceIn(1, 16) }
  }

  suspend fun updateCtcssCode(code: Int) {
    context.radioDataStore.edit { it[Keys.CTCSS_CODE] = code.coerceIn(0, 10) }
  }

  suspend fun updateRogerBeep(enabled: Boolean) {
    context.radioDataStore.edit { it[Keys.ROGER_BEEP] = enabled }
  }

  suspend fun updateSquelch(level: Float) {
    context.radioDataStore.edit { it[Keys.SQUELCH_LEVEL] = level.coerceIn(0f, 0.5f) }
  }

  suspend fun updateMicGain(gain: Float) {
    context.radioDataStore.edit { it[Keys.MIC_GAIN] = gain.coerceIn(0.5f, 2.5f) }
  }

  suspend fun updateSpeakerphone(enabled: Boolean) {
    context.radioDataStore.edit { it[Keys.SPEAKERPHONE] = enabled }
  }

  suspend fun updateMonitorAll(enabled: Boolean) {
    context.radioDataStore.edit { it[Keys.MONITOR_ALL] = enabled }
  }

  suspend fun updateVoxEnabled(enabled: Boolean) {
    context.radioDataStore.edit { it[Keys.VOX_ENABLED] = enabled }
  }

  suspend fun updateKeepScreenOn(enabled: Boolean) {
    context.radioDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
  }

  suspend fun addManualPeerIp(ip: String) {
    val trimmed = ip.trim()
    if (trimmed.isEmpty()) return
    context.radioDataStore.edit { prefs ->
      val current = prefs[Keys.MANUAL_PEER_IPS] ?: emptySet()
      prefs[Keys.MANUAL_PEER_IPS] = current + trimmed
    }
  }

  suspend fun removeManualPeerIp(ip: String) {
    context.radioDataStore.edit { prefs ->
      val current = prefs[Keys.MANUAL_PEER_IPS] ?: emptySet()
      prefs[Keys.MANUAL_PEER_IPS] = current - ip
    }
  }
}

package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.speakerDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "dual_speaker_prefs")

class SpeakerPreferencesRepository(private val context: Context) {

  private object Keys {
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val AUTO_MONITOR = booleanPreferencesKey("auto_monitor_enabled")
    val ROUTING_MODE = stringPreferencesKey("routing_mode")
    val LEGACY_TARGET_VOLUME = intPreferencesKey("target_call_volume_percent")
    val EARPIECE_VOLUME = intPreferencesKey("earpiece_volume_percent")
    val EARPIECE_MAX_LIMIT = intPreferencesKey("earpiece_max_limit_percent")
    val SPEAKER_VOLUME = intPreferencesKey("speaker_volume_percent")
    val PROXIMITY_DELAY_MS = intPreferencesKey("proximity_switch_delay_ms")
    val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
    val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
    val FLIP_TO_SPEAKER = booleanPreferencesKey("flip_to_speaker_enabled")
    val HAPTIC_ON_SWITCH = booleanPreferencesKey("haptic_on_switch_enabled")
    val KEEP_SCREEN_ON_SPEAKER = booleanPreferencesKey("keep_screen_on_speaker_enabled")
    val AUTO_RESTORE = booleanPreferencesKey("auto_restore_after_call")
    val RESPECT_HEADSET = booleanPreferencesKey("respect_headset_or_bluetooth")
    val ADJUST_VOLUME_ON_ANSWER = booleanPreferencesKey("adjust_volume_on_answer")
    val CLEANER_VIBRATION = booleanPreferencesKey("cleaner_vibration_enabled")
    val ALLOW_BG_AUDIO_SHARE = booleanPreferencesKey("allow_background_audio_share")
    val ROUTING_LOGS = stringPreferencesKey("routing_logs_serialized")
    val STATS_CALLS_COUNT = intPreferencesKey("stats_calls_count")
    val STATS_EARPIECE_SEC = longPreferencesKey("stats_earpiece_sec")
    val STATS_SPEAKER_SEC = longPreferencesKey("stats_speaker_sec")
    val STATS_EXTERNAL_SEC = longPreferencesKey("stats_external_sec")
  }

  val preferences: Flow<SpeakerPreferences> =
    context.speakerDataStore.data.map { prefs ->
      val legacyVol = prefs[Keys.LEGACY_TARGET_VOLUME] ?: 85
      SpeakerPreferences(
        appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
        themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
        autoMonitorEnabled = prefs[Keys.AUTO_MONITOR] ?: true,
        routingMode = RoutingMode.fromId(prefs[Keys.ROUTING_MODE]),
        earpieceVolumePercent = (prefs[Keys.EARPIECE_VOLUME] ?: legacyVol.coerceAtMost(90)).coerceIn(20, 100),
        earpieceMaxLimitPercent = (prefs[Keys.EARPIECE_MAX_LIMIT] ?: 85).coerceIn(50, 100),
        speakerVolumePercent = (prefs[Keys.SPEAKER_VOLUME] ?: maxOf(legacyVol, 90)).coerceIn(20, 100),
        proximitySwitchDelayMs = (prefs[Keys.PROXIMITY_DELAY_MS] ?: 500).coerceIn(0, 2000),
        quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
        quietStartHour = (prefs[Keys.QUIET_START_HOUR] ?: 22).coerceIn(0, 23),
        quietEndHour = (prefs[Keys.QUIET_END_HOUR] ?: 7).coerceIn(0, 23),
        flipToSpeakerEnabled = prefs[Keys.FLIP_TO_SPEAKER] ?: true,
        hapticOnSwitchEnabled = prefs[Keys.HAPTIC_ON_SWITCH] ?: true,
        keepScreenOnSpeakerEnabled = prefs[Keys.KEEP_SCREEN_ON_SPEAKER] ?: true,
        autoRestoreAfterCall = prefs[Keys.AUTO_RESTORE] ?: true,
        respectHeadsetOrBluetooth = prefs[Keys.RESPECT_HEADSET] ?: true,
        adjustVolumeOnAnswer = prefs[Keys.ADJUST_VOLUME_ON_ANSWER] ?: true,
        cleanerVibrationEnabled = prefs[Keys.CLEANER_VIBRATION] ?: true,
        allowBackgroundAudioShare = prefs[Keys.ALLOW_BG_AUDIO_SHARE] ?: true,
        routingLogs = decodeLogs(prefs[Keys.ROUTING_LOGS].orEmpty()),
        usageStats =
          CallUsageStats(
            totalCallsHandled = prefs[Keys.STATS_CALLS_COUNT] ?: 0,
            totalEarpieceSeconds = prefs[Keys.STATS_EARPIECE_SEC] ?: 0L,
            totalSpeakerSeconds = prefs[Keys.STATS_SPEAKER_SEC] ?: 0L,
            totalExternalSeconds = prefs[Keys.STATS_EXTERNAL_SEC] ?: 0L
          )
      )
    }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.speakerDataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.speakerDataStore.edit { it[Keys.THEME_MODE] = mode.id }
  }

  suspend fun setAutoMonitorEnabled(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.AUTO_MONITOR] = enabled }
  }

  suspend fun setRoutingMode(mode: RoutingMode) {
    context.speakerDataStore.edit { it[Keys.ROUTING_MODE] = mode.id }
  }

  suspend fun setEarpieceVolumePercent(percent: Int) {
    context.speakerDataStore.edit { it[Keys.EARPIECE_VOLUME] = percent.coerceIn(20, 100) }
  }

  suspend fun setEarpieceMaxLimitPercent(percent: Int) {
    context.speakerDataStore.edit { it[Keys.EARPIECE_MAX_LIMIT] = percent.coerceIn(50, 100) }
  }

  suspend fun setSpeakerVolumePercent(percent: Int) {
    context.speakerDataStore.edit { it[Keys.SPEAKER_VOLUME] = percent.coerceIn(20, 100) }
  }

  suspend fun setProximitySwitchDelayMs(delayMs: Int) {
    context.speakerDataStore.edit { it[Keys.PROXIMITY_DELAY_MS] = delayMs.coerceIn(0, 2000) }
  }

  suspend fun setQuietHoursEnabled(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
  }

  suspend fun setQuietStartHour(hour: Int) {
    context.speakerDataStore.edit { it[Keys.QUIET_START_HOUR] = hour.coerceIn(0, 23) }
  }

  suspend fun setQuietEndHour(hour: Int) {
    context.speakerDataStore.edit { it[Keys.QUIET_END_HOUR] = hour.coerceIn(0, 23) }
  }

  suspend fun setFlipToSpeakerEnabled(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.FLIP_TO_SPEAKER] = enabled }
  }

  suspend fun setHapticOnSwitchEnabled(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.HAPTIC_ON_SWITCH] = enabled }
  }

  suspend fun setKeepScreenOnSpeakerEnabled(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.KEEP_SCREEN_ON_SPEAKER] = enabled }
  }

  suspend fun setAutoRestoreAfterCall(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.AUTO_RESTORE] = enabled }
  }

  suspend fun setRespectHeadset(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.RESPECT_HEADSET] = enabled }
  }

  suspend fun setAdjustVolumeOnAnswer(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.ADJUST_VOLUME_ON_ANSWER] = enabled }
  }

  suspend fun setCleanerVibrationEnabled(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.CLEANER_VIBRATION] = enabled }
  }

  suspend fun setAllowBackgroundAudioShare(enabled: Boolean) {
    context.speakerDataStore.edit { it[Keys.ALLOW_BG_AUDIO_SHARE] = enabled }
  }

  suspend fun recordCallSummary(
    earpieceSeconds: Long,
    speakerSeconds: Long,
    externalSeconds: Long
  ) {
    context.speakerDataStore.edit { prefs ->
      prefs[Keys.STATS_CALLS_COUNT] = (prefs[Keys.STATS_CALLS_COUNT] ?: 0) + 1
      prefs[Keys.STATS_EARPIECE_SEC] = (prefs[Keys.STATS_EARPIECE_SEC] ?: 0L) + earpieceSeconds.coerceAtLeast(0L)
      prefs[Keys.STATS_SPEAKER_SEC] = (prefs[Keys.STATS_SPEAKER_SEC] ?: 0L) + speakerSeconds.coerceAtLeast(0L)
      prefs[Keys.STATS_EXTERNAL_SEC] = (prefs[Keys.STATS_EXTERNAL_SEC] ?: 0L) + externalSeconds.coerceAtLeast(0L)
    }
  }

  suspend fun resetUsageStats() {
    context.speakerDataStore.edit { prefs ->
      prefs[Keys.STATS_CALLS_COUNT] = 0
      prefs[Keys.STATS_EARPIECE_SEC] = 0L
      prefs[Keys.STATS_SPEAKER_SEC] = 0L
      prefs[Keys.STATS_EXTERNAL_SEC] = 0L
    }
  }

  suspend fun appendRoutingLog(
    mode: RoutingMode,
    output: ActiveOutput,
    eventLabel: String,
    durationSeconds: Long = 0L
  ) {
    val sanitizedLabel = eventLabel.replace("|", "/").replace("\n", " ").take(80)
    val entry =
      CallRoutingLogEntry(
        id = UUID.randomUUID().toString(),
        timestampMillis = System.currentTimeMillis(),
        mode = mode,
        output = output,
        eventLabel = sanitizedLabel,
        durationSeconds = durationSeconds.coerceAtLeast(0L)
      )
    context.speakerDataStore.edit { prefs ->
      val current = decodeLogs(prefs[Keys.ROUTING_LOGS].orEmpty())
      val updated = (listOf(entry) + current).take(MAX_LOGS)
      prefs[Keys.ROUTING_LOGS] = encodeLogs(updated)
    }
  }

  suspend fun clearRoutingLogs() {
    context.speakerDataStore.edit { it[Keys.ROUTING_LOGS] = "" }
  }

  private fun encodeLogs(entries: List<CallRoutingLogEntry>): String =
    entries.joinToString("\n") { e ->
      listOf(
        e.id,
        e.timestampMillis.toString(),
        e.mode.id,
        e.output.name,
        e.durationSeconds.toString(),
        e.eventLabel
      ).joinToString("|")
    }

  private fun decodeLogs(raw: String): List<CallRoutingLogEntry> {
    if (raw.isBlank()) return emptyList()
    return raw.lineSequence()
      .mapNotNull { line ->
        val parts = line.split("|")
        if (parts.size < 5) return@mapNotNull null
        val timestamp = parts[1].toLongOrNull() ?: return@mapNotNull null
        val output =
          runCatching { ActiveOutput.valueOf(parts[3]) }.getOrDefault(ActiveOutput.EARPIECE)
        val hasDurationField = parts.size >= 6 && parts[4].toLongOrNull() != null
        val duration = if (hasDurationField) parts[4].toLong() else 0L
        val label =
          if (hasDurationField) parts.drop(5).joinToString("|")
          else parts.drop(4).joinToString("|")
        CallRoutingLogEntry(
          id = parts[0],
          timestampMillis = timestamp,
          mode = RoutingMode.fromId(parts[2]),
          output = output,
          eventLabel = label,
          durationSeconds = duration
        )
      }
      .toList()
  }

  private companion object {
    const val MAX_LOGS = 20
  }
}

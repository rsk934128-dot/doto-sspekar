package com.example.data

enum class AppLanguage(val code: String) {
  BENGALI("bn"),
  ENGLISH("en");

  companion object {
    fun fromCode(code: String?): AppLanguage =
      entries.firstOrNull { it.code == code } ?: BENGALI
  }
}

enum class ThemeMode(val id: String) {
  SYSTEM("system"),
  DARK("dark"),
  LIGHT("light");

  companion object {
    fun fromId(id: String?): ThemeMode =
      entries.firstOrNull { it.id == id } ?: SYSTEM
  }
}

enum class RoutingMode(val id: String) {
  SMART_PROXIMITY("smart_proximity"),
  AUTO_SPEAKER("auto_speaker"),
  EARPIECE_NORMAL("earpiece_normal"),
  MANUAL_STANDBY("manual_standby");

  companion object {
    fun fromId(id: String?): RoutingMode =
      entries.firstOrNull { it.id == id } ?: SMART_PROXIMITY
  }
}

enum class CallPhase {
  IDLE,
  RINGING,
  ACTIVE
}

enum class ActiveOutput {
  EARPIECE,
  SPEAKER,
  BOTH_READY,
  BLUETOOTH,
  WIRED_HEADSET
}

enum class ProximityState {
  UNKNOWN,
  NEAR,
  FAR,
  UNAVAILABLE
}

enum class TestChannel {
  NONE,
  TOP_LEFT,
  BOTTOM_RIGHT,
  BOTH_STEREO
}

enum class TonePreset {
  CHIME,
  VOICE,
  SWEEP
}

data class AudioHardwareInfo(
  val hasEarpiece: Boolean = false,
  val hasSpeaker: Boolean = false,
  val hasBluetooth: Boolean = false,
  val hasWiredHeadset: Boolean = false,
  val currentOutput: ActiveOutput = ActiveOutput.BOTH_READY,
  val currentCallVolume: Int = 5,
  val maxCallVolume: Int = 7,
  val audioModeLabel: String = "Normal"
)

data class CallRoutingLogEntry(
  val id: String,
  val timestampMillis: Long,
  val mode: RoutingMode,
  val output: ActiveOutput,
  val eventLabel: String,
  val durationSeconds: Long = 0L
)

data class CallUsageStats(
  val totalCallsHandled: Int = 0,
  val totalEarpieceSeconds: Long = 0L,
  val totalSpeakerSeconds: Long = 0L,
  val totalExternalSeconds: Long = 0L
) {
  val totalTrackedSeconds: Long
    get() = totalEarpieceSeconds + totalSpeakerSeconds + totalExternalSeconds
}

data class SpeakerPreferences(
  val appLanguage: AppLanguage = AppLanguage.BENGALI,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val autoMonitorEnabled: Boolean = true,
  val routingMode: RoutingMode = RoutingMode.SMART_PROXIMITY,
  val earpieceVolumePercent: Int = 80,
  val earpieceMaxLimitPercent: Int = 85,
  val speakerVolumePercent: Int = 95,
  val proximitySwitchDelayMs: Int = 500,
  val quietHoursEnabled: Boolean = false,
  val quietStartHour: Int = 22,
  val quietEndHour: Int = 7,
  val flipToSpeakerEnabled: Boolean = true,
  val hapticOnSwitchEnabled: Boolean = true,
  val keepScreenOnSpeakerEnabled: Boolean = true,
  val autoRestoreAfterCall: Boolean = true,
  val respectHeadsetOrBluetooth: Boolean = true,
  val adjustVolumeOnAnswer: Boolean = true,
  val cleanerVibrationEnabled: Boolean = true,
  val allowBackgroundAudioShare: Boolean = true,
  val routingLogs: List<CallRoutingLogEntry> = emptyList(),
  val usageStats: CallUsageStats = CallUsageStats()
)

fun isHourWithinQuietHours(currentHour: Int, startHour: Int, endHour: Int): Boolean {
  val h = currentHour.coerceIn(0, 23)
  val s = startHour.coerceIn(0, 23)
  val e = endHour.coerceIn(0, 23)
  return if (s == e) {
    false
  } else if (s < e) {
    h in s until e
  } else {
    h >= s || h < e
  }
}

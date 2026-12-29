package com.example.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AppAudioRuntime
import com.example.audio.CallAudioController
import com.example.audio.CallAudioMonitorService
import com.example.audio.DualSpeakerTileService
import com.example.audio.ProximityMonitor
import com.example.audio.SpeakerCleanerEngine
import com.example.audio.StereoAudioExporter
import com.example.audio.StereoSpeakerTester
import com.example.audio.StereoWaveformState
import com.example.data.ActiveOutput
import com.example.data.AppLanguage
import com.example.data.AudioHardwareInfo
import com.example.data.CallPhase
import com.example.data.ProximityState
import com.example.data.RoutingMode
import com.example.data.SpeakerPreferences
import com.example.data.SpeakerPreferencesRepository
import com.example.data.TestChannel
import com.example.data.ThemeMode
import com.example.data.TonePreset
import com.example.data.isHourWithinQuietHours
import com.example.widget.DualSpeakerWidgetProvider
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DualSpeakerUiState(
  val preferences: SpeakerPreferences = SpeakerPreferences(),
  val isServiceRunning: Boolean = false,
  val callPhase: CallPhase = CallPhase.IDLE,
  val activeOutput: ActiveOutput = ActiveOutput.BOTH_READY,
  val proximityState: ProximityState = ProximityState.UNKNOWN,
  val hardwareInfo: AudioHardwareInfo = AudioHardwareInfo(),
  val hasPhonePermission: Boolean = false,
  val hasNotificationPermission: Boolean = true,
  val activeTestChannel: TestChannel = TestChannel.NONE,
  val testAmplitude: Float = 0f,
  val stereoWaveform: StereoWaveformState = StereoWaveformState(),
  val selectedTonePreset: TonePreset = TonePreset.CHIME,
  val stereoBalance: Float = 0f,
  val clarityBoostDb: Int = 0,
  val isCleaning: Boolean = false,
  val cleanerProgress: Float = 0f,
  val cleanerRemainingSeconds: Int = SpeakerCleanerEngine.CLEAN_DURATION_SECONDS,
  val cleanerCompleted: Boolean = false,
  val isExportingAudio: Boolean = false
)

class DualSpeakerViewModel(application: Application) : AndroidViewModel(application) {
  private val context = application.applicationContext
  private val repository = SpeakerPreferencesRepository(context)
  private val audioController = CallAudioController(context)
  private val proximityMonitor = ProximityMonitor(context)
  private val speakerTester = StereoSpeakerTester(context, viewModelScope)
  private val cleanerEngine = SpeakerCleanerEngine(context, viewModelScope)

  private val hardwareInfoFlow = MutableStateFlow(audioController.inspectHardware())
  private val hasPhonePermissionFlow = MutableStateFlow(checkPhonePermission())
  private val hasNotifPermissionFlow = MutableStateFlow(checkNotificationPermission())
  private val tonePresetFlow = MutableStateFlow(TonePreset.CHIME)
  private val isExportingAudioFlow = MutableStateFlow(false)

  val uiState: StateFlow<DualSpeakerUiState> =
    combine(
        repository.preferences,
        AppAudioRuntime.isServiceRunning,
        AppAudioRuntime.callPhase,
        AppAudioRuntime.activeOutput,
        proximityMonitor.state,
        hardwareInfoFlow,
        hasPhonePermissionFlow,
        hasNotifPermissionFlow,
        speakerTester.activeChannel,
        speakerTester.amplitude,
        tonePresetFlow,
        speakerTester.stereoBalance,
        speakerTester.clarityBoostDb,
        cleanerEngine.isRunning,
        cleanerEngine.progress,
        cleanerEngine.remainingSeconds,
        cleanerEngine.completedOnce,
        speakerTester.waveformState,
        isExportingAudioFlow
      ) { values ->
        DualSpeakerUiState(
          preferences = values[0] as SpeakerPreferences,
          isServiceRunning = values[1] as Boolean,
          callPhase = values[2] as CallPhase,
          activeOutput = values[3] as ActiveOutput,
          proximityState = values[4] as ProximityState,
          hardwareInfo = values[5] as AudioHardwareInfo,
          hasPhonePermission = values[6] as Boolean,
          hasNotificationPermission = values[7] as Boolean,
          activeTestChannel = values[8] as TestChannel,
          testAmplitude = values[9] as Float,
          selectedTonePreset = values[10] as TonePreset,
          stereoBalance = values[11] as Float,
          clarityBoostDb = values[12] as Int,
          isCleaning = values[13] as Boolean,
          cleanerProgress = values[14] as Float,
          cleanerRemainingSeconds = values[15] as Int,
          cleanerCompleted = values[16] as Boolean,
          stereoWaveform = values[17] as StereoWaveformState,
          isExportingAudio = values[18] as Boolean
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue =
          DualSpeakerUiState(
            hardwareInfo = audioController.inspectHardware(),
            hasPhonePermission = checkPhonePermission(),
            hasNotificationPermission = checkNotificationPermission()
          )
      )

  init {
    viewModelScope.launch {
      repository.preferences.collect { prefs ->
        speakerTester.setCoexistWithRecorders(prefs.allowBackgroundAudioShare)
        if (prefs.autoMonitorEnabled && checkPhonePermission() && !AppAudioRuntime.isServiceRunning.value) {
          CallAudioMonitorService.start(context)
        }
      }
    }
    viewModelScope.launch {
      AppAudioRuntime.callPhase.collect { phase ->
        if (phase != CallPhase.IDLE) {
          speakerTester.stopTest()
          cleanerEngine.stop()
        }
      }
    }
  }

  fun onForegroundStart() {
    refreshPermissions()
    refreshHardware()
    proximityMonitor.start()
    audioController.registerDeviceCallback { refreshHardware() }
  }

  fun onForegroundStop() {
    proximityMonitor.stop()
    audioController.unregisterDeviceCallback()
    // Keep dual-speaker test stream playing when switching to a recorder/screen-capture app if enabled.
    if (!uiState.value.preferences.allowBackgroundAudioShare) {
      speakerTester.stopTest()
      cleanerEngine.stop()
    }
  }

  fun refreshPermissions() {
    val phoneGranted = checkPhonePermission()
    hasPhonePermissionFlow.value = phoneGranted
    hasNotifPermissionFlow.value = checkNotificationPermission()
    if (phoneGranted && uiState.value.preferences.autoMonitorEnabled && !AppAudioRuntime.isServiceRunning.value) {
      CallAudioMonitorService.start(context)
    }
  }

  fun refreshHardware() {
    hardwareInfoFlow.value = audioController.inspectHardware()
  }

  fun releaseAudioRoute() {
    speakerTester.stopTest()
    cleanerEngine.stop()
    audioController.releaseAudioRoute()
    refreshHardware()
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch {
      repository.setAppLanguage(language)
      refreshExternalSurfaces()
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { repository.setThemeMode(mode) }
  }

  fun toggleMasterMonitor() {
    val current = uiState.value.preferences.autoMonitorEnabled
    val next = !current
    viewModelScope.launch {
      repository.setAutoMonitorEnabled(next)
      if (next && checkPhonePermission()) {
        CallAudioMonitorService.start(context)
      } else if (!next) {
        CallAudioMonitorService.stop(context)
      }
      refreshExternalSurfaces()
    }
  }

  fun selectRoutingMode(mode: RoutingMode) {
    viewModelScope.launch {
      repository.setRoutingMode(mode)
      if (AppAudioRuntime.callPhase.value == CallPhase.ACTIVE) {
        val prefs = uiState.value.preferences
        val quietNow =
          prefs.quietHoursEnabled &&
            isHourWithinQuietHours(
              Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
              prefs.quietStartHour,
              prefs.quietEndHour
            )
        audioController.applyRoutingForActiveCall(
          mode = mode,
          proximity = proximityMonitor.state.value,
          respectHeadset = prefs.respectHeadsetOrBluetooth,
          adjustVolume = prefs.adjustVolumeOnAnswer,
          earpieceVolumePercent = prefs.earpieceVolumePercent,
          earpieceMaxLimitPercent = prefs.earpieceMaxLimitPercent,
          speakerVolumePercent = prefs.speakerVolumePercent,
          quietHoursActive = quietNow
        )
        refreshHardware()
      }
      refreshExternalSurfaces()
    }
  }

  fun updateEarpieceVolume(percent: Int) {
    val clamped = percent.coerceIn(20, 100)
    viewModelScope.launch {
      repository.setEarpieceVolumePercent(clamped)
      if (AppAudioRuntime.activeOutput.value == ActiveOutput.EARPIECE) {
        val safeCap = uiState.value.preferences.earpieceMaxLimitPercent
        audioController.setVoiceCallVolumePercent(clamped.coerceAtMost(safeCap))
      }
      refreshHardware()
    }
  }

  fun updateEarpieceMaxLimit(percent: Int) {
    val clamped = percent.coerceIn(50, 100)
    viewModelScope.launch {
      repository.setEarpieceMaxLimitPercent(clamped)
      if (AppAudioRuntime.activeOutput.value == ActiveOutput.EARPIECE) {
        val safeVol = uiState.value.preferences.earpieceVolumePercent.coerceAtMost(clamped)
        audioController.setVoiceCallVolumePercent(safeVol)
      }
      refreshHardware()
    }
  }

  fun updateSpeakerVolume(percent: Int) {
    val clamped = percent.coerceIn(20, 100)
    viewModelScope.launch {
      repository.setSpeakerVolumePercent(clamped)
      if (AppAudioRuntime.activeOutput.value == ActiveOutput.SPEAKER) {
        audioController.setVoiceCallVolumePercent(clamped)
      }
      refreshHardware()
    }
  }

  fun updateProximityDelayMs(delayMs: Int) {
    val stepped = ((delayMs / 250) * 250).coerceIn(0, 2000)
    viewModelScope.launch { repository.setProximitySwitchDelayMs(stepped) }
  }

  fun setQuietHoursEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setQuietHoursEnabled(enabled) }
  }

  fun shiftQuietStartHour(delta: Int) {
    val cur = uiState.value.preferences.quietStartHour
    val next = (cur + delta + 24) % 24
    viewModelScope.launch { repository.setQuietStartHour(next) }
  }

  fun shiftQuietEndHour(delta: Int) {
    val cur = uiState.value.preferences.quietEndHour
    val next = (cur + delta + 24) % 24
    viewModelScope.launch { repository.setQuietEndHour(next) }
  }

  fun setFlipToSpeaker(enabled: Boolean) {
    viewModelScope.launch { repository.setFlipToSpeakerEnabled(enabled) }
  }

  fun setHapticOnSwitch(enabled: Boolean) {
    viewModelScope.launch { repository.setHapticOnSwitchEnabled(enabled) }
  }

  fun setKeepScreenOnSpeaker(enabled: Boolean) {
    viewModelScope.launch { repository.setKeepScreenOnSpeakerEnabled(enabled) }
  }

  fun setAutoRestore(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoRestoreAfterCall(enabled) }
  }

  fun setRespectHeadset(enabled: Boolean) {
    viewModelScope.launch { repository.setRespectHeadset(enabled) }
  }

  fun setAdjustVolumeOnAnswer(enabled: Boolean) {
    viewModelScope.launch { repository.setAdjustVolumeOnAnswer(enabled) }
  }

  fun setCleanerVibration(enabled: Boolean) {
    viewModelScope.launch { repository.setCleanerVibrationEnabled(enabled) }
  }

  fun setAllowBackgroundAudioShare(enabled: Boolean) {
    speakerTester.setCoexistWithRecorders(enabled)
    viewModelScope.launch { repository.setAllowBackgroundAudioShare(enabled) }
  }

  fun exportAndShareStereoAudio(chooserTitle: String) {
    if (isExportingAudioFlow.value) return
    viewModelScope.launch {
      isExportingAudioFlow.value = true
      try {
        val result =
          StereoAudioExporter.exportStereoWav(
            context = context,
            preset = tonePresetFlow.value,
            stereoBalance = speakerTester.stereoBalance.value,
            clarityBoostDb = speakerTester.clarityBoostDb.value
          )
        result.onSuccess { wavFile ->
          StereoAudioExporter.launchShareIntent(context, wavFile, chooserTitle)
        }
      } finally {
        isExportingAudioFlow.value = false
      }
    }
  }

  fun selectTonePreset(preset: TonePreset) {
    tonePresetFlow.value = preset
    val active = speakerTester.activeChannel.value
    if (active != TestChannel.NONE) {
      cleanerEngine.stop()
      speakerTester.startTest(active, preset)
    }
  }

  fun setStereoBalance(balance: Float) {
    speakerTester.setStereoBalance(balance)
  }

  fun setClarityBoostDb(db: Int) {
    speakerTester.setClarityBoostDb(db)
  }

  fun toggleTestChannel(channel: TestChannel) {
    cleanerEngine.stop()
    cleanerEngine.clearCompletedFlag()
    if (speakerTester.activeChannel.value == channel) {
      speakerTester.stopTest()
    } else {
      speakerTester.startTest(channel, tonePresetFlow.value)
    }
  }

  fun stopTest() {
    speakerTester.stopTest()
  }

  fun toggleCleaner() {
    if (cleanerEngine.isRunning.value) {
      cleanerEngine.stop()
    } else {
      speakerTester.stopTest()
      cleanerEngine.start(withVibration = uiState.value.preferences.cleanerVibrationEnabled)
    }
  }

  fun clearLogs() {
    viewModelScope.launch { repository.clearRoutingLogs() }
  }

  fun resetUsageStats() {
    viewModelScope.launch { repository.resetUsageStats() }
  }

  private fun refreshExternalSurfaces() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      runCatching {
        TileService.requestListeningState(
          context,
          ComponentName(context, DualSpeakerTileService::class.java)
        )
      }
    }
    runCatching { DualSpeakerWidgetProvider.refreshAll(context) }
  }

  private fun checkPhonePermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
      PackageManager.PERMISSION_GRANTED

  private fun checkNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  override fun onCleared() {
    proximityMonitor.stop()
    audioController.unregisterDeviceCallback()
    speakerTester.stopTest()
    cleanerEngine.stop()
    super.onCleared()
  }
}

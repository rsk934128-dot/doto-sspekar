package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.ActiveOutput
import com.example.data.AudioHardwareInfo
import com.example.data.ProximityState
import com.example.data.RoutingMode
import kotlin.math.roundToInt

class CallAudioController(context: Context) {
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private var savedSpeakerphone: Boolean? = null
  private var savedCallVolume: Int? = null
  private var deviceCallback: AudioDeviceCallback? = null

  fun registerDeviceCallback(onDevicesChanged: () -> Unit) {
    if (deviceCallback != null) return
    val callback =
      object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
          onDevicesChanged()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
          onDevicesChanged()
        }
      }
    deviceCallback = callback
    runCatching {
      audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }
  }

  fun unregisterDeviceCallback() {
    val cb = deviceCallback ?: return
    deviceCallback = null
    runCatching { audioManager.unregisterAudioDeviceCallback(cb) }
  }

  fun inspectHardware(): AudioHardwareInfo {
    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val hasEarpiece = outputs.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
    val hasSpeaker = outputs.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
    val hasBluetooth =
      outputs.any {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
          it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
              it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
      }
    val hasWiredHeadset =
      outputs.any {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          it.type == AudioDeviceInfo.TYPE_USB_HEADSET
      }

    val currentOutput = resolveCurrentOutput(hasBluetooth, hasWiredHeadset)
    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
    val curVolume = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
    val modeLabel =
      when (audioManager.mode) {
        AudioManager.MODE_IN_CALL -> "In-Call"
        AudioManager.MODE_IN_COMMUNICATION -> "VoIP / Comm"
        AudioManager.MODE_RINGTONE -> "Ringtone"
        else -> "Normal"
      }

    return AudioHardwareInfo(
      hasEarpiece = hasEarpiece,
      hasSpeaker = hasSpeaker,
      hasBluetooth = hasBluetooth,
      hasWiredHeadset = hasWiredHeadset,
      currentOutput = currentOutput,
      currentCallVolume = curVolume,
      maxCallVolume = maxVolume,
      audioModeLabel = modeLabel
    )
  }

  private fun resolveCurrentOutput(hasBluetooth: Boolean, hasWiredHeadset: Boolean): ActiveOutput {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val commDevice = audioManager.communicationDevice
      when (commDevice?.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> return ActiveOutput.BLUETOOTH
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET -> return ActiveOutput.WIRED_HEADSET
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> return ActiveOutput.SPEAKER
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> return ActiveOutput.EARPIECE
      }
    }
    @Suppress("DEPRECATION")
    if (audioManager.isSpeakerphoneOn) return ActiveOutput.SPEAKER

    return when {
      hasBluetooth -> ActiveOutput.BLUETOOTH
      hasWiredHeadset -> ActiveOutput.WIRED_HEADSET
      else -> ActiveOutput.EARPIECE
    }
  }

  fun captureStateBeforeCall() {
    if (savedCallVolume == null) {
      savedCallVolume = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
    }
    if (savedSpeakerphone == null) {
      savedSpeakerphone = isSpeakerActive()
    }
  }

  fun setVoiceCallVolumePercent(percent: Int) {
    val clamped = percent.coerceIn(0, 100)
    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
    val target = ((clamped / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
    runCatching {
      audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target, 0)
    }
  }

  fun applyRoutingForActiveCall(
    mode: RoutingMode,
    proximity: ProximityState,
    respectHeadset: Boolean,
    adjustVolume: Boolean,
    earpieceVolumePercent: Int,
    earpieceMaxLimitPercent: Int = 100,
    speakerVolumePercent: Int,
    quietHoursActive: Boolean = false,
    forcedOutput: ActiveOutput? = null
  ): ActiveOutput {
    captureStateBeforeCall()

    val hw = inspectHardware()
    val hasCallBluetooth = hasCallCapableBluetooth()
    if (forcedOutput == null && respectHeadset && (hasCallBluetooth || hw.hasWiredHeadset)) {
      // Release any built-in speaker/earpiece lock so Bluetooth/headset and recording apps work smoothly.
      if (isCommunicationOverrideActive()) {
        clearCommunicationOverride()
      }
      val external = if (hasCallBluetooth) ActiveOutput.BLUETOOTH else ActiveOutput.WIRED_HEADSET
      AppAudioRuntime.setLastSpeakerCommandBlocked(false)
      AppAudioRuntime.setActiveOutput(external)
      return external
    }

    val desired =
      forcedOutput
        ?: if (quietHoursActive && mode == RoutingMode.SMART_PROXIMITY) {
          ActiveOutput.EARPIECE
        } else {
          when (mode) {
            RoutingMode.AUTO_SPEAKER -> ActiveOutput.SPEAKER
            RoutingMode.EARPIECE_NORMAL -> ActiveOutput.EARPIECE
            RoutingMode.SMART_PROXIMITY -> {
              if (proximity == ProximityState.NEAR) ActiveOutput.EARPIECE else ActiveOutput.SPEAKER
            }
            RoutingMode.MANUAL_STANDBY -> hw.currentOutput
          }
        }

    var actualOutput = desired
    when (desired) {
      ActiveOutput.SPEAKER -> {
        val alreadySpeaker = isSpeakerActive()
        val switched = if (alreadySpeaker && forcedOutput == null) true else setSpeakerphone(true)
        if (adjustVolume) setVoiceCallVolumePercent(speakerVolumePercent)
        AppAudioRuntime.setLastSpeakerCommandBlocked(!switched)
        actualOutput = if (switched) ActiveOutput.SPEAKER else hw.currentOutput
      }
      ActiveOutput.EARPIECE -> {
        val alreadyEarpiece = !isSpeakerActive() && !hasCallBluetooth && !hw.hasWiredHeadset
        val switched = if (alreadyEarpiece && forcedOutput == null) true else setSpeakerphone(false)
        if (adjustVolume) {
          val safeVol = earpieceVolumePercent.coerceAtMost(earpieceMaxLimitPercent.coerceIn(50, 100))
          setVoiceCallVolumePercent(safeVol)
        }
        AppAudioRuntime.setLastSpeakerCommandBlocked(!switched)
        actualOutput = if (switched) ActiveOutput.EARPIECE else hw.currentOutput
      }
      else -> {
        AppAudioRuntime.setLastSpeakerCommandBlocked(false)
      }
    }

    AppAudioRuntime.setActiveOutput(actualOutput)
    return actualOutput
  }

  private fun hasCallCapableBluetooth(): Boolean {
    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    return outputs.any {
      it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
    }
  }

  fun restoreAfterCall(autoRestore: Boolean) {
    if (autoRestore) {
      // Never lock communicationDevice to earpiece after a call — always release override cleanly
      // so other apps (recorders, camera, VoIP, media) get unrestricted speakers and microphone.
      if (savedSpeakerphone == true) {
        setSpeakerphone(true)
      } else {
        clearCommunicationOverride()
      }
      savedCallVolume?.let { prevVol ->
        runCatching {
          audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, prevVol, 0)
        }
      }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      // Always clear stale API 31+ communication device override so external apps can record normally.
      clearCommunicationOverride()
    }
    savedSpeakerphone = null
    savedCallVolume = null
    AppAudioRuntime.setLastSpeakerCommandBlocked(false)
    AppAudioRuntime.setActiveOutput(ActiveOutput.BOTH_READY)
  }

  fun releaseAudioRoute() {
    clearCommunicationOverride()
    savedSpeakerphone = null
    savedCallVolume = null
    AppAudioRuntime.setLastSpeakerCommandBlocked(false)
    if (AppAudioRuntime.callPhase.value != com.example.data.CallPhase.ACTIVE) {
      AppAudioRuntime.setActiveOutput(ActiveOutput.BOTH_READY)
    }
  }

  fun setSpeakerphone(enable: Boolean): Boolean {
    return runCatching {
      var applied = false
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (enable) {
          val speakerDevice =
            audioManager.availableCommunicationDevices.firstOrNull {
              it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }
          if (speakerDevice != null) {
            // Do not immediately stack legacy isSpeakerphoneOn on top of a successful async
            // setCommunicationDevice call — doing so can cause HAL conflicts on Android 12-16.
            applied = audioManager.setCommunicationDevice(speakerDevice)
          }
          if (!applied) {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true
            applied = isSpeakerActive()
          }
        } else {
          val earpieceDevice =
            audioManager.availableCommunicationDevices.firstOrNull {
              it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            }
          if (earpieceDevice != null) {
            applied = audioManager.setCommunicationDevice(earpieceDevice)
          } else {
            audioManager.clearCommunicationDevice()
            applied = true
          }
          if (!applied) {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            applied = !isSpeakerActive()
          }
        }
      } else {
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = enable
        @Suppress("DEPRECATION")
        applied = audioManager.isSpeakerphoneOn == enable
      }
      applied
    }.getOrDefault(false)
  }

  private fun isCommunicationOverrideActive(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (audioManager.communicationDevice != null) return true
    }
    @Suppress("DEPRECATION")
    return audioManager.isSpeakerphoneOn
  }

  private fun clearCommunicationOverride() {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        audioManager.clearCommunicationDevice()
      }
      @Suppress("DEPRECATION")
      audioManager.isSpeakerphoneOn = false
    }
  }

  private fun isSpeakerActive(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val commIsSpeaker =
        audioManager.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
      @Suppress("DEPRECATION")
      commIsSpeaker || audioManager.isSpeakerphoneOn
    } else {
      @Suppress("DEPRECATION")
      audioManager.isSpeakerphoneOn
    }
  }
}

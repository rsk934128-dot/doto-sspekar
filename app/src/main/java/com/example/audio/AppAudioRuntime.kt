package com.example.audio

import com.example.data.ActiveOutput
import com.example.data.CallPhase
import com.example.data.ProximityState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppAudioRuntime {
  private val _isServiceRunning = MutableStateFlow(false)
  val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

  private val _callPhase = MutableStateFlow(CallPhase.IDLE)
  val callPhase: StateFlow<CallPhase> = _callPhase.asStateFlow()

  private val _activeOutput = MutableStateFlow(ActiveOutput.BOTH_READY)
  val activeOutput: StateFlow<ActiveOutput> = _activeOutput.asStateFlow()

  private val _proximityState = MutableStateFlow(ProximityState.UNKNOWN)
  val proximityState: StateFlow<ProximityState> = _proximityState.asStateFlow()

  private val _lastSpeakerCommandBlocked = MutableStateFlow(false)
  val lastSpeakerCommandBlocked: StateFlow<Boolean> = _lastSpeakerCommandBlocked.asStateFlow()

  fun setServiceRunning(running: Boolean) {
    _isServiceRunning.value = running
  }

  fun setCallPhase(phase: CallPhase) {
    _callPhase.value = phase
    if (phase == CallPhase.IDLE) {
      _lastSpeakerCommandBlocked.value = false
    }
  }

  fun setActiveOutput(output: ActiveOutput) {
    _activeOutput.value = output
  }

  fun setProximityState(state: ProximityState) {
    _proximityState.value = state
  }

  fun setLastSpeakerCommandBlocked(blocked: Boolean) {
    _lastSpeakerCommandBlocked.value = blocked
  }
}

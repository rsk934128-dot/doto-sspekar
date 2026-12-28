package com.example.audio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.ProximityState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ProximityMonitor(context: Context) {
  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val proximitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)

  private val _state =
    MutableStateFlow(
      if (proximitySensor != null) ProximityState.FAR else ProximityState.UNAVAILABLE
    )
  val state: StateFlow<ProximityState> = _state.asStateFlow()

  private var isRegistered = false
  private var onChangedCallback: ((ProximityState) -> Unit)? = null

  private val listener =
    object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent?) {
        val sensor = proximitySensor ?: return
        val distance = event?.values?.firstOrNull() ?: return
        val next =
          if (distance < sensor.maximumRange && distance < 5f) {
            ProximityState.NEAR
          } else {
            ProximityState.FAR
          }
        if (_state.value != next) {
          _state.value = next
          AppAudioRuntime.setProximityState(next)
          onChangedCallback?.invoke(next)
        }
      }

      override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

  fun start(onChanged: ((ProximityState) -> Unit)? = null) {
    onChangedCallback = onChanged
    val sensor = proximitySensor
    if (sensor == null) {
      _state.value = ProximityState.UNAVAILABLE
      AppAudioRuntime.setProximityState(ProximityState.UNAVAILABLE)
      return
    }
    if (!isRegistered) {
      isRegistered =
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }
  }

  fun stop() {
    if (isRegistered) {
      sensorManager.unregisterListener(listener)
      isRegistered = false
    }
    onChangedCallback = null
  }

  fun isAvailable(): Boolean = proximitySensor != null
}

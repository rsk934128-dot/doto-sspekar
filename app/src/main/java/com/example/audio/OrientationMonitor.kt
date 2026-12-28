package com.example.audio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock

class OrientationMonitor(context: Context) {
  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

  private var isRegistered = false
  private var faceDownSinceMs = 0L
  private var triggeredFaceDown = false
  private var onFaceDownCallback: (() -> Unit)? = null

  private val listener =
    object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val z = values[2]
        val now = SystemClock.elapsedRealtime()

        if (z < FACE_DOWN_THRESHOLD_Z) {
          if (faceDownSinceMs == 0L) {
            faceDownSinceMs = now
          } else if (!triggeredFaceDown && (now - faceDownSinceMs) >= HOLD_DURATION_MS) {
            triggeredFaceDown = true
            onFaceDownCallback?.invoke()
          }
        } else if (z > FACE_UP_RESET_Z) {
          faceDownSinceMs = 0L
          triggeredFaceDown = false
        }
      }

      override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

  fun start(onFaceDown: () -> Unit) {
    val sensor = accelerometer ?: return
    onFaceDownCallback = onFaceDown
    faceDownSinceMs = 0L
    triggeredFaceDown = false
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
    faceDownSinceMs = 0L
    triggeredFaceDown = false
    onFaceDownCallback = null
  }

  private companion object {
    const val FACE_DOWN_THRESHOLD_Z = -7.5f
    const val FACE_UP_RESET_Z = -4.0f
    const val HOLD_DURATION_MS = 700L
  }
}

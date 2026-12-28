package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SpeakerCleanerEngine(
  context: Context,
  private val scope: CoroutineScope
) {
  private val vibrator: Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

  private val _isRunning = MutableStateFlow(false)
  val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

  private val _progress = MutableStateFlow(0f)
  val progress: StateFlow<Float> = _progress.asStateFlow()

  private val _remainingSeconds = MutableStateFlow(CLEAN_DURATION_SECONDS)
  val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

  private val _completedOnce = MutableStateFlow(false)
  val completedOnce: StateFlow<Boolean> = _completedOnce.asStateFlow()

  private var cleanJob: Job? = null

  fun start(withVibration: Boolean) {
    stop()
    _completedOnce.value = false
    _isRunning.value = true
    _progress.value = 0f
    _remainingSeconds.value = CLEAN_DURATION_SECONDS

    cleanJob =
      scope.launch(Dispatchers.Default) {
        var audioTrack: AudioTrack? = null
        try {
          val sampleRate = 44100
          val frameCount = 2205 // 50ms chunks
          val minBuffer =
            AudioTrack.getMinBufferSize(
              sampleRate,
              AudioFormat.CHANNEL_OUT_STEREO,
              AudioFormat.ENCODING_PCM_16BIT
            )
          val bufferBytes = maxOf(minBuffer, frameCount * 4)

          audioTrack =
            AudioTrack.Builder()
              .setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_MEDIA)
                  .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                  .build()
              )
              .setAudioFormat(
                AudioFormat.Builder()
                  .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                  .setSampleRate(sampleRate)
                  .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                  .build()
              )
              .setTransferMode(AudioTrack.MODE_STREAM)
              .setBufferSizeInBytes(bufferBytes)
              .build()

          val pcm = ShortArray(frameCount * 2)
          val totalSamples = sampleRate.toLong() * CLEAN_DURATION_SECONDS
          var sampleIndex = 0L
          var lastPulseBucket = -1L

          audioTrack.play()

          while (isActive && sampleIndex < totalSamples) {
            val elapsedSec = sampleIndex.toDouble() / sampleRate.toDouble()
            val bucket = (elapsedSec / 1.2).toLong()
            if (withVibration && bucket != lastPulseBucket) {
              lastPulseBucket = bucket
              triggerGentlePulse()
            }

            for (i in 0 until frameCount) {
              val t = (sampleIndex + i).toDouble() / sampleRate.toDouble()
              // Modulated 165-220Hz water-ejection pulse envelope
              val cycle = (t % 1.2) / 1.2
              val freq = 165.0 + 55.0 * sin(PI * cycle)
              val pulseEnv = if (cycle < 0.85) sin(PI * (cycle / 0.85)) else 0.08
              // Slight harmonic warmth gives stronger diaphragm displacement
              val raw =
                0.78 * sin(2.0 * PI * freq * t) +
                  0.22 * sin(2.0 * PI * (freq * 2.0) * t)
              val sample = (raw * pulseEnv * 0.88 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
              pcm[i * 2] = sample
              pcm[i * 2 + 1] = sample
            }

            val written = audioTrack.write(pcm, 0, pcm.size)
            if (written < 0) break
            sampleIndex += frameCount

            val frac = (sampleIndex.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f)
            _progress.value = frac
            _remainingSeconds.value =
              (CLEAN_DURATION_SECONDS * (1f - frac)).toInt().coerceIn(0, CLEAN_DURATION_SECONDS)
          }

          if (isActive && sampleIndex >= totalSamples) {
            _completedOnce.value = true
          }
        } catch (_: Throwable) {
          // AudioTrack unavailable or interrupted cleanly
        } finally {
          runCatching {
            vibrator?.cancel()
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
          }
          _isRunning.value = false
          _progress.value = if (_completedOnce.value) 1f else 0f
          _remainingSeconds.value = if (_completedOnce.value) 0 else CLEAN_DURATION_SECONDS
        }
      }
  }

  fun stop() {
    cleanJob?.cancel()
    cleanJob = null
    runCatching { vibrator?.cancel() }
    _isRunning.value = false
    _progress.value = 0f
    _remainingSeconds.value = CLEAN_DURATION_SECONDS
  }

  fun clearCompletedFlag() {
    _completedOnce.value = false
  }

  private fun triggerGentlePulse() {
    runCatching {
      if (vibrator?.hasVibrator() != true) return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(180L, 120))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(180L)
      }
    }
  }

  companion object {
    const val CLEAN_DURATION_SECONDS = 15
  }
}

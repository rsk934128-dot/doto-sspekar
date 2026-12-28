package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.LoudnessEnhancer
import com.example.data.TestChannel
import com.example.data.TonePreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StereoSpeakerTester(private val scope: CoroutineScope) {
  private val _activeChannel = MutableStateFlow(TestChannel.NONE)
  val activeChannel: StateFlow<TestChannel> = _activeChannel.asStateFlow()

  private val _amplitude = MutableStateFlow(0f)
  val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

  private val _stereoBalance = MutableStateFlow(0f)
  val stereoBalance: StateFlow<Float> = _stereoBalance.asStateFlow()

  private val _clarityBoostDb = MutableStateFlow(0)
  val clarityBoostDb: StateFlow<Int> = _clarityBoostDb.asStateFlow()

  private var playbackJob: Job? = null
  private var activeEnhancer: LoudnessEnhancer? = null

  fun setStereoBalance(balance: Float) {
    _stereoBalance.value = balance.coerceIn(-1f, 1f)
  }

  fun setClarityBoostDb(db: Int) {
    val clamped = db.coerceIn(0, 12)
    _clarityBoostDb.value = clamped
    runCatching {
      activeEnhancer?.setTargetGain(clamped * 100)
      activeEnhancer?.enabled = clamped > 0
    }
  }

  fun startTest(channel: TestChannel, preset: TonePreset) {
    if (channel == TestChannel.NONE) {
      stopTest()
      return
    }
    stopTest()
    _activeChannel.value = channel

    playbackJob =
      scope.launch(Dispatchers.Default) {
        var audioTrack: AudioTrack? = null
        var enhancer: LoudnessEnhancer? = null
        try {
          val sampleRate = 44100
          val frameCount = 2205
          val minBufferBytes =
            AudioTrack.getMinBufferSize(
              sampleRate,
              AudioFormat.CHANNEL_OUT_STEREO,
              AudioFormat.ENCODING_PCM_16BIT
            )
          val bufferBytes = maxOf(minBufferBytes, frameCount * 2 * 2)

          val attrs =
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()

          val format =
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
              .build()

          audioTrack =
            AudioTrack.Builder()
              .setAudioAttributes(attrs)
              .setAudioFormat(format)
              .setTransferMode(AudioTrack.MODE_STREAM)
              .setBufferSizeInBytes(bufferBytes)
              .build()

          enhancer =
            runCatching {
              LoudnessEnhancer(audioTrack.audioSessionId).apply {
                val db = _clarityBoostDb.value
                setTargetGain(db * 100)
                enabled = db > 0
              }
            }.getOrNull()
          activeEnhancer = enhancer

          val pcm = ShortArray(frameCount * 2)
          var sampleIndex = 0L
          val maxDurationSamples = sampleRate * 14L

          audioTrack.play()

          while (isActive && sampleIndex < maxDurationSamples) {
            var peak = 0f
            val balance = _stereoBalance.value.coerceIn(-1f, 1f)
            val balLeft = if (balance > 0f) 1f - balance else 1f
            val balRight = if (balance < 0f) 1f + balance else 1f

            for (i in 0 until frameCount) {
              val t = (sampleIndex + i).toDouble() / sampleRate.toDouble()
              val fadeIn = (t / 0.06).coerceIn(0.0, 1.0)
              val fadeOut = ((14.0 - t) / 0.15).coerceIn(0.0, 1.0)

              val (baseSample, pulseEnv) =
                when (preset) {
                  TonePreset.CHIME -> {
                    val pulse = 0.55 + 0.45 * sin(2.0 * PI * 1.4 * t)
                    val tone =
                      0.6 * sin(2.0 * PI * 440.0 * t) +
                        0.3 * sin(2.0 * PI * 659.25 * t) +
                        0.1 * sin(2.0 * PI * 880.0 * t)
                    tone to pulse
                  }
                  TonePreset.VOICE -> {
                    val cadence = (0.35 + 0.65 * abs(sin(2.0 * PI * 2.2 * t)))
                    val f1 = 290.0 + 180.0 * sin(2.0 * PI * 0.7 * t)
                    val tone =
                      0.55 * sin(2.0 * PI * f1 * t) +
                        0.3 * sin(2.0 * PI * (f1 * 2.1) * t) +
                        0.15 * sin(2.0 * PI * 1240.0 * t)
                    tone to cadence
                  }
                  TonePreset.SWEEP -> {
                    val cycle = t % 2.5
                    val freq = 260.0 + (1100.0 - 260.0) * (cycle / 2.5)
                    val env = sin(PI * (cycle / 2.5)).coerceIn(0.0, 1.0)
                    sin(2.0 * PI * freq * t) to (0.3 + 0.7 * env)
                  }
                }

              val scaled = baseSample * pulseEnv * fadeIn * fadeOut * 0.62
              val leftGain: Double
              val rightGain: Double
              when (channel) {
                TestChannel.TOP_LEFT -> {
                  leftGain = 1.0
                  rightGain = 0.0
                }
                TestChannel.BOTTOM_RIGHT -> {
                  leftGain = 0.0
                  rightGain = 1.0
                }
                TestChannel.BOTH_STEREO -> {
                  if (preset == TonePreset.SWEEP) {
                    val pan = 0.5 + 0.5 * sin(2.0 * PI * 0.8 * t)
                    leftGain = (0.35 + 0.65 * pan) * balLeft
                    rightGain = (0.35 + 0.65 * (1.0 - pan)) * balRight
                  } else {
                    leftGain = balLeft.toDouble()
                    rightGain = balRight.toDouble()
                  }
                }
                TestChannel.NONE -> {
                  leftGain = 0.0
                  rightGain = 0.0
                }
              }

              val lVal = (scaled * leftGain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767)
              val rVal = (scaled * rightGain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767)
              pcm[i * 2] = lVal.toShort()
              pcm[i * 2 + 1] = rVal.toShort()
              val mag = abs(scaled).toFloat()
              if (mag > peak) peak = mag
            }

            _amplitude.value = peak.coerceIn(0f, 1f)
            val written = audioTrack.write(pcm, 0, pcm.size)
            if (written < 0) break
            sampleIndex += frameCount
          }
        } catch (_: Throwable) {
          // Device audio track unavailable or interrupted cleanly
        } finally {
          activeEnhancer = null
          runCatching { enhancer?.release() }
          runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
          }
          _amplitude.value = 0f
          _activeChannel.value = TestChannel.NONE
        }
      }
  }

  fun stopTest() {
    playbackJob?.cancel()
    playbackJob = null
    activeEnhancer = null
    _amplitude.value = 0f
    _activeChannel.value = TestChannel.NONE
  }
}

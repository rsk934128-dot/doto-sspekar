package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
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

data class StereoWaveformState(
  val leftLevel: Float = 0f,
  val rightLevel: Float = 0f,
  val leftSamples: List<Float> = EMPTY_WAVEFORM,
  val rightSamples: List<Float> = EMPTY_WAVEFORM,
  val sequence: Long = 0L
) {
  companion object {
    const val SAMPLE_COUNT = 48
    val EMPTY_WAVEFORM: List<Float> = List(SAMPLE_COUNT) { 0f }
  }
}

class StereoSpeakerTester(
  private val context: Context,
  private val scope: CoroutineScope
) {
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private val _activeChannel = MutableStateFlow(TestChannel.NONE)
  val activeChannel: StateFlow<TestChannel> = _activeChannel.asStateFlow()

  private val _amplitude = MutableStateFlow(0f)
  val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

  private val _waveformState = MutableStateFlow(StereoWaveformState())
  val waveformState: StateFlow<StereoWaveformState> = _waveformState.asStateFlow()

  private val _stereoBalance = MutableStateFlow(0f)
  val stereoBalance: StateFlow<Float> = _stereoBalance.asStateFlow()

  private val _clarityBoostDb = MutableStateFlow(0)
  val clarityBoostDb: StateFlow<Int> = _clarityBoostDb.asStateFlow()

  private var playbackJob: Job? = null
  private var activeEnhancer: LoudnessEnhancer? = null
  private var focusRequest: AudioFocusRequest? = null
  @Volatile
  private var coexistWithRecorders: Boolean = true

  private val focusChangeListener =
    AudioManager.OnAudioFocusChangeListener { change ->
      if (change == AudioManager.AUDIOFOCUS_LOSS && !coexistWithRecorders) {
        stopTest()
      } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT && !coexistWithRecorders) {
        stopTest()
      }
    }

  fun setCoexistWithRecorders(enabled: Boolean) {
    coexistWithRecorders = enabled
  }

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
        val attrs =
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .apply {
              // Explicitly allow screen recorders & other authorized capture apps to record playback.
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_ALL)
              }
            }
            .build()

        val shouldRequestFocus = !coexistWithRecorders
        if (shouldRequestFocus && !requestTransientFocus(attrs)) {
          _activeChannel.value = TestChannel.NONE
          return@launch
        }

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

          if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
            return@launch
          }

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
          var sequence = 0L
          val maxDurationSamples = sampleRate * 14L
          val sampleCount = StereoWaveformState.SAMPLE_COUNT
          // Capture a ~8.7 ms coherent window so musical wave cycles render cleanly without aliasing.
          val windowFrames = minOf(frameCount, 384)
          val windowStart = frameCount - windowFrames
          val leftFloat = FloatArray(frameCount)
          val rightFloat = FloatArray(frameCount)

          audioTrack.play()

          while (isActive && sampleIndex < maxDurationSamples) {
            var peak = 0f
            var leftPeak = 0f
            var rightPeak = 0f
            val balance = _stereoBalance.value.coerceIn(-1f, 1f)
            val balLeft = if (balance > 0f) 1f - balance else 1f
            val balRight = if (balance < 0f) 1f + balance else 1f
            val boostVisualGain = 1f + (_clarityBoostDb.value / 12f) * 0.42f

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

              val lNorm = (scaled * leftGain).toFloat()
              val rNorm = (scaled * rightGain).toFloat()
              leftFloat[i] = lNorm
              rightFloat[i] = rNorm

              val lVal = (lNorm * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767)
              val rVal = (rNorm * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767)
              pcm[i * 2] = lVal.toShort()
              pcm[i * 2 + 1] = rVal.toShort()

              val mag = abs(scaled).toFloat()
              if (mag > peak) peak = mag
              val lMag = abs(lNorm)
              val rMag = abs(rNorm)
              if (lMag > leftPeak) leftPeak = lMag
              if (rMag > rightPeak) rightPeak = rMag
            }

            val leftSnapshot =
              List(sampleCount) { idx ->
                val src = windowStart + (idx * (windowFrames - 1)) / (sampleCount - 1)
                (leftFloat[src] * 1.45f * boostVisualGain).coerceIn(-1f, 1f)
              }
            val rightSnapshot =
              List(sampleCount) { idx ->
                val src = windowStart + (idx * (windowFrames - 1)) / (sampleCount - 1)
                (rightFloat[src] * 1.45f * boostVisualGain).coerceIn(-1f, 1f)
              }

            sequence += 1L
            val scaledLeftLevel = (leftPeak * 1.4f * boostVisualGain).coerceIn(0f, 1f)
            val scaledRightLevel = (rightPeak * 1.4f * boostVisualGain).coerceIn(0f, 1f)

            _amplitude.value = peak.coerceIn(0f, 1f)
            _waveformState.value =
              StereoWaveformState(
                leftLevel = scaledLeftLevel,
                rightLevel = scaledRightLevel,
                leftSamples = leftSnapshot,
                rightSamples = rightSnapshot,
                sequence = sequence
              )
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
          abandonFocus()
          _amplitude.value = 0f
          _waveformState.value = StereoWaveformState()
          _activeChannel.value = TestChannel.NONE
        }
      }
  }

  fun stopTest() {
    playbackJob?.cancel()
    playbackJob = null
    activeEnhancer = null
    abandonFocus()
    _amplitude.value = 0f
    _waveformState.value = StereoWaveformState()
    _activeChannel.value = TestChannel.NONE
  }

  private fun requestTransientFocus(attrs: AudioAttributes): Boolean {
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val req =
          AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
      } else {
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(
          focusChangeListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
      }
    }.getOrDefault(true)
  }

  private fun abandonFocus() {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
      } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(focusChangeListener)
      }
    }
  }
}

package com.example.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.TonePreset
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates a standard 44.1 kHz, 16-bit Stereo PCM WAV file representing the
 * top/left and bottom/right speaker test audio so external recording, editing,
 * or messaging apps can receive and import both channels cleanly without any
 * storage permission.
 */
object StereoAudioExporter {
  private const val SAMPLE_RATE = 44100
  private const val CHANNELS = 2
  private const val BITS_PER_SAMPLE = 16
  private const val DURATION_SECONDS = 6
  private const val EXPORT_DIR = "shared_audio"

  suspend fun exportStereoWav(
    context: Context,
    preset: TonePreset,
    stereoBalance: Float,
    clarityBoostDb: Int
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
        // Keep cache tidy by replacing previous stereo export files.
        dir.listFiles()?.forEach { old -> if (old.isFile) old.delete() }

        val fileName = "dual_speaker_${preset.name.lowercase()}_stereo.wav"
        val outFile = File(dir, fileName)

        val totalFrames = SAMPLE_RATE * DURATION_SECONDS
        val pcmByteSize = totalFrames * CHANNELS * (BITS_PER_SAMPLE / 8)
        val buffer = ByteArrayOutputStream(44 + pcmByteSize)

        buffer.write(buildWavHeader(pcmByteSize))

        val bal = stereoBalance.coerceIn(-1f, 1f)
        val balLeft = if (bal > 0f) 1f - bal else 1f
        val balRight = if (bal < 0f) 1f + bal else 1f
        // Apply genuine loudness boost gain in dB (capped softly so samples never clip hard).
        val boostLinear = 10.0.pow((clarityBoostDb.coerceIn(0, 12)) / 24.0)

        val frameBytes = ByteBuffer.allocate(CHANNELS * 2).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until totalFrames) {
          val t = i.toDouble() / SAMPLE_RATE.toDouble()
          val fadeIn = (t / 0.08).coerceIn(0.0, 1.0)
          val fadeOut = ((DURATION_SECONDS - t) / 0.12).coerceIn(0.0, 1.0)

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
                val cadence = 0.35 + 0.65 * abs(sin(2.0 * PI * 2.2 * t))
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

          // Segment the 6s clip: 0-2s Left (Top), 2-4s Right (Bottom), 4-6s Both Stereo
          val (segLeft, segRight) =
            when {
              t < 2.0 -> 1.0 to 0.0
              t < 4.0 -> 0.0 to 1.0
              else -> {
                if (preset == TonePreset.SWEEP) {
                  val pan = 0.5 + 0.5 * sin(2.0 * PI * 1.0 * t)
                  (0.35 + 0.65 * pan) * balLeft to (0.35 + 0.65 * (1.0 - pan)) * balRight
                } else {
                  balLeft.toDouble() to balRight.toDouble()
                }
              }
            }

          val scaled = baseSample * pulseEnv * fadeIn * fadeOut * 0.56 * boostLinear
          val lSample = (scaled * segLeft * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
          val rSample = (scaled * segRight * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()

          frameBytes.clear()
          frameBytes.putShort(lSample)
          frameBytes.putShort(rSample)
          buffer.write(frameBytes.array())
        }

        FileOutputStream(outFile).use { fos ->
          fos.write(buffer.toByteArray())
          fos.flush()
        }
        outFile
      }
    }

  fun launchShareIntent(context: Context, wavFile: File, chooserTitle: String) {
    val authority = "${context.packageName}.fileprovider"
    val uri = FileProvider.getUriForFile(context, authority, wavFile)
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "audio/wav"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, wavFile.name)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val chooser =
      Intent.createChooser(shareIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  private fun buildWavHeader(pcmByteSize: Int): ByteArray {
    val totalDataLen = pcmByteSize + 36
    val byteRate = SAMPLE_RATE * CHANNELS * (BITS_PER_SAMPLE / 8)
    val blockAlign = (CHANNELS * (BITS_PER_SAMPLE / 8)).toShort()

    return ByteBuffer.allocate(44)
      .order(ByteOrder.LITTLE_ENDIAN)
      .apply {
        put("RIFF".toByteArray(Charsets.US_ASCII))
        putInt(totalDataLen)
        put("WAVE".toByteArray(Charsets.US_ASCII))
        put("fmt ".toByteArray(Charsets.US_ASCII))
        putInt(16) // PCM chunk size
        putShort(1) // Audio format: PCM
        putShort(CHANNELS.toShort())
        putInt(SAMPLE_RATE)
        putInt(byteRate)
        putShort(blockAlign)
        putShort(BITS_PER_SAMPLE.toShort())
        put("data".toByteArray(Charsets.US_ASCII))
        putInt(pcmByteSize)
      }
      .array()
  }
}

package com.example.engine

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.model.SfxCatalogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VoiceRecorderController(private val context: Context) {
  private var recorder: MediaRecorder? = null
  private var outputFile: File? = null

  fun startRecording(): Result<File> {
    return try {
      stopRecording()
      val dir = File(context.cacheDir, "voiceovers").apply { mkdirs() }
      val file = File(dir, "vexora_voice_${System.currentTimeMillis()}.m4a")
      val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }
      rec.setAudioSource(MediaRecorder.AudioSource.MIC)
      rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      rec.setAudioSamplingRate(44100)
      rec.setAudioEncodingBitRate(128000)
      rec.setOutputFile(file.absolutePath)
      rec.prepare()
      rec.start()
      recorder = rec
      outputFile = file
      Result.success(file)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun stopRecording(): File? {
    return try {
      recorder?.apply {
        stop()
        reset()
        release()
      }
      recorder = null
      outputFile
    } catch (_: Exception) {
      recorder?.release()
      recorder = null
      outputFile?.takeIf { it.exists() && it.length() > 0L }
    }
  }
}

object AudioStudioEngine {

  suspend fun generateSfxWavFile(context: Context, sfx: SfxCatalogItem): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "sfx_cache").apply { mkdirs() }
    val outFile = File(dir, "${sfx.id}.wav")
    if (outFile.exists() && outFile.length() > 44) return@withContext outFile

    val sampleRate = 22050
    val numSamples = ((sfx.durationMs / 1000f) * sampleRate).toInt().coerceIn(2205, 88200)
    val pcmBytes = ByteArray(numSamples * 2)
    var phase = 0.0

    for (i in 0 until numSamples) {
      val t = i.toFloat() / numSamples
      val freq = sfx.baseFreqHz + (sfx.endFreqHz - sfx.baseFreqHz) * t
      val env = when {
        t < 0.08f -> t / 0.08f
        else -> (1f - t) * (1f - t)
      }
      val noise = if (sfx.id.contains("whoosh") || sfx.id.contains("thunder")) {
        ((Math.random().toFloat() * 2f - 1f) * 0.35f)
      } else 0f
      phase += 2.0 * PI * freq / sampleRate
      val sample = ((sin(phase).toFloat() * 0.7f + noise) * env * 26000f).toInt().coerceIn(-32767, 32767)
      pcmBytes[i * 2] = (sample and 0xFF).toByte()
      pcmBytes[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
    }

    FileOutputStream(outFile).use { fos ->
      val header = buildWavHeader(pcmBytes.size, sampleRate, 1, 16)
      fos.write(header)
      fos.write(pcmBytes)
    }
    outFile
  }

  private fun buildWavHeader(dataLen: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
    val totalDataLen = dataLen + 36
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val buffer = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    buffer.put("RIFF".toByteArray())
    buffer.putInt(totalDataLen)
    buffer.put("WAVE".toByteArray())
    buffer.put("fmt ".toByteArray())
    buffer.putInt(16)
    buffer.putShort(1)
    buffer.putShort(channels.toShort())
    buffer.putInt(sampleRate)
    buffer.putInt(byteRate)
    buffer.putShort((channels * bitsPerSample / 8).toShort())
    buffer.putShort(bitsPerSample.toShort())
    buffer.put("data".toByteArray())
    buffer.putInt(dataLen)
    return buffer.array()
  }

  suspend fun extractWaveformSamples(
    context: Context,
    uri: Uri,
    barCount: Int = 48
  ): List<Float> = withContext(Dispatchers.IO) {
    try {
      val path = uri.path
      if (uri.scheme == "file" && path != null && path.endsWith(".wav")) {
        val bytes = File(path).readBytes()
        if (bytes.size > 44) {
          val sampleCount = (bytes.size - 44) / 2
          val step = (sampleCount / barCount).coerceAtLeast(1)
          return@withContext (0 until barCount).map { idx ->
            val byteIdx = 44 + (idx * step * 2).coerceAtMost(bytes.size - 2)
            val low = bytes[byteIdx].toInt() and 0xFF
            val high = bytes[byteIdx + 1].toInt()
            val amp = abs((high shl 8) or low) / 32768f
            amp.coerceIn(0.12f, 1f)
          }
        }
      }

      val extractor = MediaExtractor()
      extractor.setDataSource(context, uri, null)
      var audioTrack = -1
      for (i in 0 until extractor.trackCount) {
        val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
        if (mime.startsWith("audio/")) {
          audioTrack = i
          break
        }
      }
      if (audioTrack >= 0) {
        extractor.selectTrack(audioTrack)
        val buf = ByteBuffer.allocate(8192)
        val rawPeaks = mutableListOf<Float>()
        var samplesRead = 0
        while (samplesRead < barCount * 3) {
          val size = extractor.readSampleData(buf, 0)
          if (size <= 0) break
          var peak = 0f
          for (b in 0 until size step 8) {
            val v = abs(buf.get(b).toInt()) / 128f
            if (v > peak) peak = v
          }
          rawPeaks.add(peak.coerceIn(0.15f, 1f))
          buf.clear()
          extractor.advance()
          samplesRead++
        }
        extractor.release()
        if (rawPeaks.isNotEmpty()) {
          return@withContext (0 until barCount).map { idx ->
            rawPeaks[(idx * rawPeaks.size) / barCount]
          }
        }
      } else {
        extractor.release()
      }
    } catch (_: Exception) {
    }
    List(barCount) { idx ->
      (0.25f + 0.65f * abs(sin(idx * 0.42f))).coerceIn(0.18f, 0.95f)
    }
  }
}

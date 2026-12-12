package com.example.engine

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.roundToInt

data class ParsedCubeLut(
  val title: String,
  val size: Int,
  val redScale: Float,
  val greenScale: Float,
  val blueScale: Float,
  val contrastEstimate: Float,
  val sampleCount: Int
)

object CubeLutParser {

  fun parseFromUri(context: Context, uri: Uri, fallbackName: String): Result<ParsedCubeLut> {
    return try {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        val reader = BufferedReader(InputStreamReader(stream))
        var title = fallbackName.removeSuffix(".cube").ifBlank { "Custom LUT" }
        var lutSize = 0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var count = 0
        var lowLuma = 0.0
        var highLuma = 0.0
        var lowCount = 0
        var highCount = 0

        reader.forEachLine { rawLine ->
          val line = rawLine.trim()
          if (line.isEmpty() || line.startsWith("#")) return@forEachLine
          when {
            line.startsWith("TITLE", ignoreCase = true) -> {
              title = line.substringAfter(" ").replace("\"", "").trim().ifBlank { title }
            }
            line.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
              lutSize = line.substringAfter(" ").trim().toIntOrNull() ?: 33
            }
            line.startsWith("LUT_1D_SIZE", ignoreCase = true) -> {
              lutSize = line.substringAfter(" ").trim().toIntOrNull() ?: 256
            }
            line.startsWith("DOMAIN_", ignoreCase = true) -> Unit
            else -> {
              val parts = line.split(Regex("\\s+"))
              if (parts.size >= 3) {
                val r = parts[0].toFloatOrNull()
                val g = parts[1].toFloatOrNull()
                val b = parts[2].toFloatOrNull()
                if (r != null && g != null && b != null) {
                  sumR += r.coerceIn(0f, 1.5f)
                  sumG += g.coerceIn(0f, 1.5f)
                  sumB += b.coerceIn(0f, 1.5f)
                  val luma = 0.299f * r + 0.587f * g + 0.114f * b
                  if (luma < 0.25f) {
                    lowLuma += luma
                    lowCount++
                  } else if (luma > 0.75f) {
                    highLuma += luma
                    highCount++
                  }
                  count++
                }
              }
            }
          }
        }

        if (count == 0) {
          return Result.failure(IllegalArgumentException("No valid LUT color entries found in .cube file."))
        }

        val avgR = (sumR / count).toFloat()
        val avgG = (sumG / count).toFloat()
        val avgB = (sumB / count).toFloat()
        val mean = ((avgR + avgG + avgB) / 3f).coerceAtLeast(0.15f)
        val rScale = (avgR / mean).coerceIn(0.65f, 1.45f)
        val gScale = (avgG / mean).coerceIn(0.65f, 1.45f)
        val bScale = (avgB / mean).coerceIn(0.65f, 1.45f)

        val avgLow = if (lowCount > 0) (lowLuma / lowCount).toFloat() else 0.12f
        val avgHigh = if (highCount > 0) (highLuma / highCount).toFloat() else 0.88f
        val contrastEst = ((avgHigh - avgLow) - 0.75f).coerceIn(-0.3f, 0.35f)

        Result.success(
          ParsedCubeLut(
            title = title.take(40),
            size = if (lutSize > 0) lutSize else (Math.cbrt(count.toDouble()).roundToInt()),
            redScale = rScale,
            greenScale = gScale,
            blueScale = bScale,
            contrastEstimate = contrastEst,
            sampleCount = count
          )
        )
      } ?: Result.failure(IllegalStateException("Could not open .cube file stream."))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}

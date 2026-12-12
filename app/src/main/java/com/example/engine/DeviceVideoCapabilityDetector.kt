package com.example.engine

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

data class ResolutionSpec(
  val id: String,
  val label: String,
  val shortSide: Int,
  val longSide: Int,
  val maxTierFps: Int
)

data class ResolutionCapability(
  val id: String,
  val label: String,
  val shortSide: Int,
  val longSide: Int,
  val maxSupportedFps: Int,
  val fpsPresets: List<Int>,
  val recommendedBitrateMbps: Int
)

data class DeviceEncoderProfile(
  val codec: String,
  val hevcSupported: Boolean,
  val supportedResolutions: List<ResolutionCapability>,
  val unsupportedTiersNote: String?,
  val maxEncoderBitrateMbps: Int
)

object DeviceVideoCapabilityDetector {

  private val targetSpecs = listOf(
    ResolutionSpec("480p", "480p SD", 480, 854, 60),
    ResolutionSpec("720p", "720p HD", 720, 1280, 60),
    ResolutionSpec("1080p", "1080p FHD", 1080, 1920, 90),
    ResolutionSpec("2K", "2K QHD", 1440, 2560, 60),
    ResolutionSpec("4K", "4K UHD", 2160, 3840, 40),
    ResolutionSpec("8K", "8K UHD", 4320, 7680, 30)
  )

  private val standardFpsMarks = listOf(24, 30, 40, 48, 50, 60, 75, 90)

  fun isHevcEncodingSupported(): Boolean {
    return MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
      info.isEncoder && info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) }
    }
  }

  fun detectForCodec(codec: String): DeviceEncoderProfile {
    val mime = if (codec == "H265") "video/hevc" else "video/avc"
    val hevcSupported = isHevcEncodingSupported()
    val allEncoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
      .filter { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
      }

    // Prefer hardware encoders when present; fallback to all regular encoders (e.g., on emulators)
    val hardwareEncoders = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      allEncoders.filter { !it.isSoftwareOnly }.ifEmpty { allEncoders }
    } else {
      allEncoders
    }

    val videoCapsList = hardwareEncoders.mapNotNull { info ->
      try {
        info.getCapabilitiesForType(mime)?.videoCapabilities
      } catch (_: Exception) {
        null
      }
    }

    val maxBitrateMbps = (videoCapsList.maxOfOrNull { it.bitrateRange.upper } ?: 50_000_000)
      .div(1_000_000)
      .coerceIn(25, 160)

    val supported = mutableListOf<ResolutionCapability>()
    val unsupportedNames = mutableListOf<String>()

    for (spec in targetSpecs) {
      var bestFpsForSpec = 0
      for (caps in videoCapsList) {
        val supportsSize = isSizeSupportedEitherOrientation(caps, spec.longSide, spec.shortSide)
        if (supportsSize) {
          val maxAtSize = resolveMaxFpsForSize(caps, spec.longSide, spec.shortSide, spec.maxTierFps)
          if (maxAtSize > bestFpsForSpec) {
            bestFpsForSpec = maxAtSize
          }
        }
      }

      if (bestFpsForSpec >= 24) {
        val presets = buildPresets(bestFpsForSpec)
        val defaultFps = when (spec.id) {
          "1080p" -> if (bestFpsForSpec >= 60) 60 else bestFpsForSpec
          "2K" -> if (bestFpsForSpec >= 60) 60 else bestFpsForSpec
          "4K" -> if (bestFpsForSpec >= 40) 40 else bestFpsForSpec
          "8K" -> if (bestFpsForSpec >= 30) 30 else bestFpsForSpec
          else -> 30.coerceAtMost(bestFpsForSpec)
        }
        supported.add(
          ResolutionCapability(
            id = spec.id,
            label = spec.label,
            shortSide = spec.shortSide,
            longSide = spec.longSide,
            maxSupportedFps = bestFpsForSpec,
            fpsPresets = presets,
            recommendedBitrateMbps = recommendedBitrateMbps(spec.id, defaultFps, maxBitrateMbps)
          )
        )
      } else {
        unsupportedNames.add(spec.id)
      }
    }

    // Safety fallback if a virtual test device reports empty capabilities
    if (supported.isEmpty()) {
      supported.add(
        ResolutionCapability("720p", "720p HD", 720, 1280, 60, listOf(24, 30, 60), 12)
      )
      supported.add(
        ResolutionCapability("1080p", "1080p FHD", 1080, 1920, 60, listOf(24, 30, 40, 60), 20)
      )
    }

    val note = if (unsupportedNames.isNotEmpty()) {
      "Hidden (unsupported by this device's $codec encoder): ${unsupportedNames.joinToString(", ")}"
    } else {
      null
    }

    return DeviceEncoderProfile(
      codec = codec,
      hevcSupported = hevcSupported,
      supportedResolutions = supported,
      unsupportedTiersNote = note,
      maxEncoderBitrateMbps = maxBitrateMbps
    )
  }

  fun recommendedBitrateMbps(resolution: String, fps: Int, maxEncoderBitrateMbps: Int = 120): Int {
    val baseMbps = when (resolution) {
      "480p" -> 6
      "720p" -> 10
      "1080p" -> 18
      "2K" -> 30
      "4K" -> 52
      "8K" -> 95
      else -> 18
    }
    val fpsFactor = (fps / 30f).coerceIn(0.8f, 2.4f)
    val scaled = (baseMbps * (0.65f + 0.35f * fpsFactor)).toInt()
    return scaled.coerceIn(4, maxEncoderBitrateMbps.coerceAtLeast(16))
  }

  private fun isSizeSupportedEitherOrientation(
    caps: MediaCodecInfo.VideoCapabilities,
    longSide: Int,
    shortSide: Int
  ): Boolean {
    val landscape = try {
      caps.isSizeSupported(longSide, shortSide)
    } catch (_: Exception) {
      false
    }
    val portrait = try {
      caps.isSizeSupported(shortSide, longSide)
    } catch (_: Exception) {
      false
    }
    return landscape || portrait
  }

  private fun resolveMaxFpsForSize(
    caps: MediaCodecInfo.VideoCapabilities,
    longSide: Int,
    shortSide: Int,
    tierCeilingFps: Int
  ): Int {
    var highest = 0
    for (candidate in 24..tierCeilingFps) {
      val supportedLandscape = try {
        caps.areSizeAndRateSupported(longSide, shortSide, candidate.toDouble())
      } catch (_: Exception) {
        false
      }
      val supportedPortrait = try {
        caps.areSizeAndRateSupported(shortSide, longSide, candidate.toDouble())
      } catch (_: Exception) {
        false
      }
      if (supportedLandscape || supportedPortrait) {
        highest = candidate
      }
    }
    if (highest > 0) return highest

    // Fallback: inspect supportedFrameRates range if areSizeAndRateSupported isn't granular
    val fallbackUpper = try {
      if (caps.isSizeSupported(longSide, shortSide)) {
        caps.getSupportedFrameRatesFor(longSide, shortSide).upper.toInt()
      } else {
        caps.getSupportedFrameRatesFor(shortSide, longSide).upper.toInt()
      }
    } catch (_: Exception) {
      caps.supportedFrameRates.upper.toInt()
    }
    return fallbackUpper.coerceIn(24, tierCeilingFps)
  }

  private fun buildPresets(maxFps: Int): List<Int> {
    val list = standardFpsMarks.filter { it <= maxFps }.toMutableList()
    if (maxFps >= 24 && maxFps !in list) {
      list.add(maxFps)
    }
    return list.distinct().sorted()
  }
}

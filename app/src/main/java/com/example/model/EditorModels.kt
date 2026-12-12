package com.example.model

import kotlinx.serialization.Serializable

enum class MembershipTier(val label: String, val badge: String) {
  FREE("Free Member", "FREE"),
  PRO("Vexora Pro", "PRO"),
  PRO_MAX("Vexora Pro Max", "PRO MAX")
}

enum class AspectRatioOption(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
  RATIO_9_16("9:16", 9f, 16f),
  RATIO_16_9("16:9", 16f, 9f),
  RATIO_1_1("1:1", 1f, 1f),
  RATIO_4_5("4:5", 4f, 5f)
}

enum class BlendModeOption(val label: String) {
  NORMAL("Normal"),
  SCREEN("Screen"),
  ADD("Add / Linear Dodge"),
  MULTIPLY("Multiply"),
  OVERLAY("Overlay"),
  SOFT_LIGHT("Soft Light")
}

@Serializable
data class SpeedRampPoint(
  val normalizedTime: Float, // 0f..1f within clip
  val speedMultiplier: Float // 0.25f..8f
)

@Serializable
data class KeyframePoint(
  val id: String,
  val timeOffsetMs: Long,
  val posX: Float = 0.5f,
  val posY: Float = 0.5f,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val opacity: Float = 1f,
  val easing: String = "EASE_IN_OUT" // LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, SPRING
)

@Serializable
data class CropRect(
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 1f,
  val bottom: Float = 1f
)

@Serializable
data class TransitionConfig(
  val id: String = "none",
  val name: String = "None",
  val durationMs: Long = 500L,
  val direction: String = "LEFT" // LEFT, RIGHT, UP, DOWN, IN, OUT
)

@Serializable
data class VideoClip(
  val id: String,
  val uriString: String,
  val displayName: String,
  val isImage: Boolean = false,
  val originalDurationMs: Long = 5000L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 5000L,
  val speed: Float = 1f,
  val speedRampPoints: List<SpeedRampPoint> = emptyList(),
  val rotationDegrees: Float = 0f,
  val cropRect: CropRect = CropRect(),
  val isReversed: Boolean = false,
  val isFrozen: Boolean = false,
  val freezePositionMs: Long = 0L,
  val audioVolume: Float = 1f,
  val audioMuted: Boolean = false,
  val keyframes: List<KeyframePoint> = emptyList(),
  val transitionIn: TransitionConfig = TransitionConfig()
) {
  val effectiveDurationMs: Long
    get() {
      if (isFrozen) return 3000L
      val raw = (trimEndMs - trimStartMs).coerceAtLeast(300L)
      return (raw / speed.coerceIn(0.1f, 8f)).toLong().coerceAtLeast(300L)
    }
}

@Serializable
data class VfxLayerItem(
  val id: String,
  val effectId: String,
  val name: String,
  val category: String,
  val startMs: Long = 0L,
  val durationMs: Long = 4000L,
  val intensity: Float = 0.75f,
  val opacity: Float = 0.9f,
  val posX: Float = 0.5f,
  val posY: Float = 0.5f,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val blendMode: String = "SCREEN"
)

@Serializable
data class TextLayerItem(
  val id: String,
  val text: String,
  val styleId: String = "neon_glow",
  val animationId: String = "fade",
  val fontId: String = "space_grotesk",
  val customFontUri: String? = null,
  val fontSizeSp: Float = 28f,
  val textColorHex: Long = 0xFFFFFFFF,
  val strokeColorHex: Long = 0xFF00D4FF,
  val strokeWidth: Float = 2f,
  val shadowRadius: Float = 8f,
  val letterSpacing: Float = 0.5f,
  val lineHeightMultiplier: Float = 1.2f,
  val backgroundColorHex: Long = 0x00000000,
  val alignment: String = "CENTER", // LEFT, CENTER, RIGHT
  val posX: Float = 0.5f,
  val posY: Float = 0.5f,
  val startMs: Long = 0L,
  val endMs: Long = 4000L,
  val isSubtitleMode: Boolean = false,
  val isKaraokeMode: Boolean = false
)

@Serializable
data class AudioTrackItem(
  val id: String,
  val title: String,
  val uriString: String,
  val trackType: String = "MUSIC", // MUSIC, SFX, VOICEOVER
  val startOffsetMs: Long = 0L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 10000L,
  val volume: Float = 0.85f,
  val fadeInMs: Long = 300L,
  val fadeOutMs: Long = 500L,
  val eqLowDb: Float = 0f,
  val eqMidDb: Float = 0f,
  val eqHighDb: Float = 0f,
  val noiseReduction: Boolean = false,
  val beatMarkersMs: List<Long> = emptyList(),
  val waveformSamples: List<Float> = emptyList()
)

@Serializable
data class OverlayAdvancedConfig(
  val pipUriString: String? = null,
  val pipScale: Float = 0.35f,
  val pipPosX: Float = 0.72f,
  val pipPosY: Float = 0.25f,
  val pipBlendMode: String = "NORMAL",
  val chromaKeyEnabled: Boolean = false,
  val chromaKeyColorHex: Long = 0xFF00FF00,
  val chromaSensitivity: Float = 0.35f,
  val chromaSpillSuppression: Float = 0.25f,
  val maskShape: String = "NONE", // NONE, CIRCLE, RECTANGLE, LINEAR, STAR
  val maskFeather: Float = 0.2f,
  val stabilizationEnabled: Boolean = false,
  val motionTrackingEnabled: Boolean = false,
  val motionAnchorX: Float = 0.5f,
  val motionAnchorY: Float = 0.5f,
  val bgReplacementMode: String = "NONE" // NONE, BLUR, DARK_STUDIO, CYBER_GRID
)

@Serializable
data class ColorGradeConfig(
  val lutId: String = "none",
  val lutName: String = "Original",
  val customCubeLutName: String? = null,
  val customLutRedScale: Float = 1f,
  val customLutGreenScale: Float = 1f,
  val customLutBlueScale: Float = 1f,
  val lutIntensity: Float = 0.85f,
  val filterId: String = "none",
  val filterIntensity: Float = 0.8f,
  val exposure: Float = 0f,       // -1..1
  val brightness: Float = 0f,     // -1..1
  val contrast: Float = 0f,       // -1..1
  val saturation: Float = 0f,     // -1..1
  val temperature: Float = 0f,    // -1..1
  val tint: Float = 0f,           // -1..1
  val highlights: Float = 0f,     // -1..1
  val shadows: Float = 0f,        // -1..1
  val whites: Float = 0f,         // -1..1
  val blacks: Float = 0f,         // -1..1
  val hslHueShift: Float = 0f,    // -180..180
  val hslSaturation: Float = 0f,  // -1..1
  val hslLuminance: Float = 0f,   // -1..1
  val curveLift: Float = 0f,      // -0.5..0.5
  val curveGamma: Float = 0f,     // -0.5..0.5
  val curveGain: Float = 0f,      // -0.5..0.5
  val wheelShadowTint: Float = 0f,
  val wheelMidtoneTint: Float = 0f,
  val wheelHighlightTint: Float = 0f,
  val vignette: Float = 0f,       // 0..1
  val sharpen: Float = 0f,        // 0..1
  val grain: Float = 0f           // 0..1
)

@Serializable
data class VideoProject(
  val id: String,
  val title: String,
  val aspectRatio: String = "9:16",
  val clips: List<VideoClip> = emptyList(),
  val vfxLayers: List<VfxLayerItem> = emptyList(),
  val textLayers: List<TextLayerItem> = emptyList(),
  val audioTracks: List<AudioTrackItem> = emptyList(),
  val colorGrade: ColorGradeConfig = ColorGradeConfig(),
  val advancedOverlay: OverlayAdvancedConfig = OverlayAdvancedConfig(),
  val thumbnailUri: String? = null,
  val updatedAtMillis: Long = System.currentTimeMillis()
) {
  val totalDurationMs: Long
    get() = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1000L)
}

@Serializable
data class ExportSettings(
  val resolution: String = "1080p", // 480p, 720p, 1080p, 2K, 4K
  val fps: Int = 30, // 24, 30, 60
  val format: String = "MP4", // MP4, MOV
  val codec: String = "H264", // H264, H265
  val bitrateMbps: Int = 16,
  val backgroundExport: Boolean = false
)

enum class ExportJobState {
  IDLE,
  EXPORTING,
  SUCCEEDED,
  FAILED,
  CANCELLED
}

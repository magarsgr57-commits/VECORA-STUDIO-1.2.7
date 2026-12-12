package com.example.engine

import android.graphics.Color
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import com.example.model.ColorGradeConfig
import com.example.model.EffectCatalogs
import com.example.model.MembershipTier
import com.example.model.TextLayerItem
import com.example.model.VideoClip
import com.example.model.VideoProject

@OptIn(UnstableApi::class)
object Media3EffectsBuilder {

  fun buildClipVideoEffects(
    clip: VideoClip,
    project: VideoProject,
    includeOverlays: Boolean,
    membershipTier: MembershipTier,
    targetWidth: Int? = null,
    targetHeight: Int? = null,
    clipStartTimelineMs: Long = 0L
  ): List<Effect> {
    val effects = mutableListOf<Effect>()

    // 1. Crop (normalized -1..1 NDC where clip.cropRect is 0..1)
    val c = clip.cropRect
    if (c.left > 0.01f || c.top > 0.01f || c.right < 0.99f || c.bottom < 0.99f) {
      val leftNdc = (c.left * 2f - 1f).coerceIn(-0.95f, 0.85f)
      val rightNdc = (c.right * 2f - 1f).coerceIn(leftNdc + 0.1f, 1f)
      val topNdc = (1f - c.top * 2f).coerceIn(-0.85f, 1f)
      val bottomNdc = (1f - c.bottom * 2f).coerceIn(-1f, topNdc - 0.1f)
      effects.add(Crop(leftNdc, rightNdc, bottomNdc, topNdc))
    }

    // 2. Rotation
    if (clip.rotationDegrees != 0f) {
      effects.add(
        ScaleAndRotateTransformation.Builder()
          .setRotationDegrees(clip.rotationDegrees)
          .build()
      )
    }

    // 3. Speed Control
    if (kotlin.math.abs(clip.speed - 1f) > 0.03f) {
      effects.add(SpeedChangeEffect(clip.speed.coerceIn(0.25f, 8f)))
    }

    // 4. LUT + Filter + Color Grading
    effects.addAll(buildColorEffects(project.colorGrade))

    // 5. Presentation resolution (applied before OverlayEffect so VFX & Text align cleanly at target resolution)
    if (targetWidth != null && targetHeight != null) {
      effects.add(Presentation.createForWidthAndHeight(targetWidth, targetHeight, Presentation.LAYOUT_SCALE_TO_FIT))
    } else if (targetHeight != null) {
      effects.add(Presentation.createForHeight(targetHeight))
    }

    // 6. VFX BitmapOverlay + Text Overlays + Watermark (burned into exported frame via Media3 OverlayEffect)
    if (includeOverlays) {
      val overlays = mutableListOf<TextureOverlay>()
      val clipEndMs = clipStartTimelineMs + clip.effectiveDurationMs
      val activeVfx = project.vfxLayers.filter { vfx ->
        val vfxStart = vfx.startMs.coerceAtLeast(0L)
        val vfxEnd = vfxStart + vfx.durationMs.coerceAtLeast(300L)
        vfxEnd >= clipStartTimelineMs && vfxStart <= clipEndMs
      }

      if (activeVfx.isNotEmpty()) {
        val vfxBitmap = VfxRendererEngine.renderVfxOverlayBitmap(
          vfxLayers = activeVfx,
          aspectRatio = project.aspectRatio,
          shortSidePx = 540
        )
        if (vfxBitmap != null) {
          val scaleX = if (targetWidth != null && vfxBitmap.width > 0) {
            targetWidth.toFloat() / vfxBitmap.width.toFloat()
          } else 1f
          val scaleY = if (targetHeight != null && vfxBitmap.height > 0) {
            targetHeight.toFloat() / vfxBitmap.height.toFloat()
          } else 1f
          val vfxSettings = StaticOverlaySettings.Builder()
            .setOverlayFrameAnchor(0f, 0f)
            .setBackgroundFrameAnchor(0f, 0f)
            .setScale(scaleX, scaleY)
            .setAlphaScale(1f)
            .build()
          overlays.add(BitmapOverlay.createStaticBitmapOverlay(vfxBitmap, vfxSettings))
        }
      }

      for (layer in project.textLayers) {
        val txtStart = layer.startMs.coerceAtLeast(0L)
        val txtEnd = layer.endMs.coerceAtLeast(txtStart + 300L)
        val overlapsClip = txtEnd >= clipStartTimelineMs && txtStart <= clipEndMs
        if (layer.text.isNotBlank() && overlapsClip) {
          val span = SpannableString(layer.text).apply {
            val rgbColor = (layer.textColorHex and 0x00FFFFFF).toInt() or 0xFF000000.toInt()
            setSpan(ForegroundColorSpan(rgbColor), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
          }
          val anchorX = ((layer.posX * 2f) - 1f).coerceIn(-0.85f, 0.85f)
          val anchorY = (1f - (layer.posY * 2f)).coerceIn(-0.85f, 0.85f)
          val settings = StaticOverlaySettings.Builder()
            .setOverlayFrameAnchor(anchorX, anchorY)
            .setAlphaScale(1f)
            .build()
          overlays.add(TextOverlay.createStaticTextOverlay(span, settings))
        }
      }

      if (membershipTier == MembershipTier.FREE) {
        val wm = SpannableString("VEXORA STUDIO").apply {
          setSpan(ForegroundColorSpan(Color.argb(185, 224, 210, 255)), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val wmSettings = StaticOverlaySettings.Builder()
          .setOverlayFrameAnchor(0.68f, -0.82f)
          .setAlphaScale(0.75f)
          .build()
        overlays.add(TextOverlay.createStaticTextOverlay(wm, wmSettings))
      }

      if (overlays.isNotEmpty()) {
        effects.add(OverlayEffect(overlays))
      }
    }

    return effects
  }

  fun buildColorEffects(grade: ColorGradeConfig): List<Effect> {
    val list = mutableListOf<Effect>()
    val lut = EffectCatalogs.luts.find { it.id == grade.lutId }
    val filter = EffectCatalogs.filters.find { it.id == grade.filterId }

    val lutWeight = if (lut != null && lut.id != "none") grade.lutIntensity else 0f
    val filterWeight = if (filter != null) grade.filterIntensity else 0f

    val totalBrightness = (
      grade.brightness +
        grade.exposure * 0.45f +
        (grade.whites - grade.blacks) * 0.15f +
        (filter?.brightness ?: 0f) * filterWeight
      ).coerceIn(-0.8f, 0.8f)

    if (kotlin.math.abs(totalBrightness) > 0.01f) {
      list.add(Brightness(totalBrightness))
    }

    val totalContrast = (
      grade.contrast +
        grade.curveGamma * 0.4f +
        (lut?.contrastBoost ?: 0f) * lutWeight +
        (filter?.contrast ?: 0f) * filterWeight
      ).coerceIn(-0.8f, 0.8f)

    if (kotlin.math.abs(totalContrast) > 0.01f) {
      list.add(Contrast(totalContrast))
    }

    val satScale = (
      grade.saturation * 100f +
        grade.hslSaturation * 100f +
        (lut?.saturationBoost ?: 0f) * 100f * lutWeight +
        (filter?.saturation ?: 0f) * 100f * filterWeight
      ).coerceIn(-100f, 100f)

    val lightShift = ((grade.highlights - grade.shadows) * 20f + grade.hslLuminance * 40f).coerceIn(-50f, 50f)
    val hueShift = grade.hslHueShift.coerceIn(-180f, 180f)
    if (kotlin.math.abs(satScale) > 1f || kotlin.math.abs(hueShift) > 1f || kotlin.math.abs(lightShift) > 1f) {
      list.add(
        HslAdjustment.Builder()
          .adjustHue(hueShift)
          .adjustSaturation(satScale)
          .adjustLightness(lightShift)
          .build()
      )
    }

    val warmth = grade.temperature + (lut?.warmth ?: 0f) * lutWeight + (filter?.warmth ?: 0f) * filterWeight
    val baseR = if (grade.customCubeLutName != null) {
      1f + (grade.customLutRedScale - 1f) * lutWeight
    } else {
      1f + ((lut?.redGain ?: 1f) - 1f) * lutWeight
    }
    val baseG = if (grade.customCubeLutName != null) {
      1f + (grade.customLutGreenScale - 1f) * lutWeight
    } else {
      1f + ((lut?.greenGain ?: 1f) - 1f) * lutWeight
    }
    val baseB = if (grade.customCubeLutName != null) {
      1f + (grade.customLutBlueScale - 1f) * lutWeight
    } else {
      1f + ((lut?.blueGain ?: 1f) - 1f) * lutWeight
    }

    val redScale = (baseR + warmth * 0.18f + grade.wheelHighlightTint * 0.1f).coerceIn(0.4f, 1.8f)
    val greenScale = (baseG - grade.tint * 0.14f + grade.wheelMidtoneTint * 0.08f).coerceIn(0.4f, 1.8f)
    val blueScale = (baseB - warmth * 0.18f + grade.wheelShadowTint * 0.1f).coerceIn(0.4f, 1.8f)

    if (
      kotlin.math.abs(redScale - 1f) > 0.015f ||
      kotlin.math.abs(greenScale - 1f) > 0.015f ||
      kotlin.math.abs(blueScale - 1f) > 0.015f
    ) {
      list.add(
        RgbAdjustment.Builder()
          .setRedScale(redScale)
          .setGreenScale(greenScale)
          .setBlueScale(blueScale)
          .build()
      )
    }

    return list
  }

  fun buildAudioProcessors(clip: VideoClip): List<AudioProcessor> {
    if (clip.audioMuted || clip.audioVolume <= 0.01f) {
      val muteProc = ChannelMixingAudioProcessor()
      muteProc.putChannelMixingMatrix(ChannelMixingMatrix.create(2, 2).scaleBy(0f))
      return listOf(muteProc)
    }
    if (kotlin.math.abs(clip.audioVolume - 1f) > 0.04f) {
      val volProc = ChannelMixingAudioProcessor()
      volProc.putChannelMixingMatrix(
        ChannelMixingMatrix.create(2, 2).scaleBy(clip.audioVolume.coerceIn(0f, 1.5f))
      )
      return listOf(volProc)
    }
    return emptyList()
  }
}

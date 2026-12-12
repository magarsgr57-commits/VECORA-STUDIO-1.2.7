package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.AspectRatioOption
import com.example.model.EffectCatalogs
import com.example.model.VfxLayerItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class CameraVfxTransform(
  val translationX: Float = 0f,
  val translationY: Float = 0f,
  val scale: Float = 1f,
  val rotationZ: Float = 0f
)

object VfxRendererEngine {

  fun isLayerActiveAt(layer: VfxLayerItem, playheadMs: Long, hasClips: Boolean): Boolean {
    if (!hasClips) return true
    val start = layer.startMs.coerceAtLeast(0L)
    val end = start + layer.durationMs.coerceAtLeast(300L)
    return playheadMs in start..end
  }

  fun computeCameraTransform(
    vfxLayers: List<VfxLayerItem>,
    playheadMs: Long,
    isPlaying: Boolean,
    phase: Float,
    beforeAfterSplit: Boolean,
    hasClips: Boolean
  ): CameraVfxTransform {
    if (beforeAfterSplit || vfxLayers.isEmpty()) return CameraVfxTransform()
    val t = if (isPlaying) phase else ((playheadMs % 1800L) / 1800f)
    var tx = 0f
    var ty = 0f
    var scale = 1f
    var rot = 0f

    vfxLayers.forEach { layer ->
      if (!isLayerActiveAt(layer, playheadMs, hasClips)) return@forEach
      val strength = (layer.intensity * layer.opacity).coerceIn(0f, 1f)
      when (layer.effectId) {
        "cin_shake" -> {
          val amp = 14f * strength * layer.scale.coerceIn(0.4f, 2f)
          tx += sin(t * 2f * PI * 7.0).toFloat() * amp
          ty += cos(t * 2f * PI * 5.0).toFloat() * amp * 0.7f
          rot += sin(t * 2f * PI * 6.0).toFloat() * (1.8f * strength)
        }
        "cin_3dzoom" -> {
          val pulse = 0.5f - 0.5f * cos(t * 2f * PI).toFloat()
          scale *= 1f + (0.14f * strength * pulse * layer.scale.coerceIn(0.5f, 2f))
        }
      }
    }
    return CameraVfxTransform(tx, ty, scale.coerceIn(0.85f, 1.35f), rot.coerceIn(-6f, 6f))
  }

  private fun adjustBlendColors(
    primaryArgb: Long,
    secondaryArgb: Long,
    vfx: VfxLayerItem
  ): Triple<Color, Color, Float> {
    val baseAlpha = (vfx.opacity * (0.4f + 0.6f * vfx.intensity)).coerceIn(0.08f, 0.96f)
    val mulAlpha = when (vfx.blendMode) {
      "ADD" -> (baseAlpha * 1.15f).coerceAtMost(0.98f)
      "SCREEN" -> baseAlpha
      "OVERLAY" -> (baseAlpha * 0.85f).coerceAtLeast(0.1f)
      "SOFT_LIGHT" -> (baseAlpha * 0.62f).coerceAtLeast(0.08f)
      "MULTIPLY" -> (baseAlpha * 0.72f).coerceAtLeast(0.1f)
      else -> baseAlpha
    }
    var p = Color(primaryArgb)
    var s = Color(secondaryArgb)
    if (vfx.blendMode == "MULTIPLY") {
      p = Color(p.red * 0.65f, p.green * 0.65f, p.blue * 0.65f, 1f)
      s = Color(s.red * 0.55f, s.green * 0.55f, s.blue * 0.55f, 1f)
    } else if (vfx.blendMode == "ADD") {
      p = Color(
        min(1f, p.red * 1.15f + 0.08f),
        min(1f, p.green * 1.15f + 0.08f),
        min(1f, p.blue * 1.15f + 0.08f),
        1f
      )
    }
    return Triple(p.copy(alpha = mulAlpha), s.copy(alpha = (mulAlpha * 0.78f).coerceIn(0.05f, 0.9f)), mulAlpha)
  }

  fun drawComposeVfxLayer(
    scope: DrawScope,
    vfx: VfxLayerItem,
    phase: Float
  ) {
    with(scope) {
      val item = EffectCatalogs.vfxItems.find { it.id == vfx.effectId }
      val (primary, secondary, alpha) = adjustBlendColors(
        primaryArgb = item?.primaryColorHex ?: 0xFF00D4FF,
        secondaryArgb = item?.secondaryColorHex ?: 0xFF9D4EDD,
        vfx = vfx
      )
      val cx = size.width * vfx.posX.coerceIn(0.05f, 0.95f)
      val cy = size.height * vfx.posY.coerceIn(0.05f, 0.95f)
      val sc = vfx.scale.coerceIn(0.3f, 2.5f)
      val inten = vfx.intensity.coerceIn(0.05f, 1f)
      val unit = min(size.width, size.height) * 0.25f * sc
      val tau = (2f * PI).toFloat()

      rotate(degrees = vfx.rotationDeg, pivot = Offset(cx, cy)) {
        when (vfx.effectId) {
          // --- ELECTRIC ---
          "elec_lightning", "elec_thunder" -> {
            val count = if (vfx.effectId == "elec_thunder") 3 else 1
            for (b in 0 until count) {
              val ox = (b - count / 2) * unit * 0.45f
              val jitter = sin(phase * tau * (3f + b)) * unit * 0.14f
              val bolt = Path().apply {
                moveTo(cx + ox - unit * 0.28f, cy - unit * 1.2f)
                lineTo(cx + ox + unit * 0.16f + jitter, cy - unit * 0.35f)
                lineTo(cx + ox - unit * 0.20f - jitter * 0.6f, cy + unit * 0.10f)
                lineTo(cx + ox + unit * 0.28f + jitter, cy + unit * 0.62f)
                lineTo(cx + ox - unit * 0.08f, cy + unit * 1.25f)
              }
              drawPath(bolt, color = secondary.copy(alpha = alpha * 0.42f), style = Stroke(width = 14f * inten + 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
              drawPath(bolt, color = primary, style = Stroke(width = 4.5f * inten + 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
              drawPath(bolt, color = Color.White.copy(alpha = alpha * 0.85f), style = Stroke(width = 1.8f, cap = StrokeCap.Round))
            }
            if (vfx.effectId == "elec_thunder") {
              val flashAlpha = (0.18f + 0.18f * sin(phase * tau * 4f)) * alpha
              drawCircle(
                brush = Brush.radialGradient(listOf(primary.copy(alpha = flashAlpha), Color.Transparent), center = Offset(cx, cy), radius = unit * 2.1f),
                radius = unit * 2.1f,
                center = Offset(cx, cy)
              )
            }
          }

          "elec_aura" -> {
            for (ring in 0..2) {
              val r = unit * (0.72f + ring * 0.32f + 0.10f * sin(phase * tau + ring))
              drawCircle(
                brush = Brush.radialGradient(
                  listOf(Color.Transparent, primary.copy(alpha = alpha * (0.45f - ring * 0.1f)), secondary.copy(alpha = alpha * 0.2f), Color.Transparent),
                  center = Offset(cx, cy),
                  radius = r * 1.3f
                ),
                radius = r * 1.3f,
                center = Offset(cx, cy)
              )
              drawCircle(
                color = if (ring % 2 == 0) primary else secondary,
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = (3.5f - ring * 0.8f) * inten + 1.5f)
              )
            }
          }

          "elec_ring" -> {
            val baseR = unit * 0.95f
            drawCircle(
              color = secondary.copy(alpha = alpha * 0.35f),
              radius = baseR * 1.15f,
              center = Offset(cx, cy),
              style = Stroke(width = 10f * inten)
            )
            drawCircle(color = primary, radius = baseR, center = Offset(cx, cy), style = Stroke(width = 4f * inten + 1.5f))
            for (i in 0 until 12) {
              val ang = (i / 12f) * tau + phase * tau
              val p1 = Offset(cx + cos(ang) * baseR * 0.86f, cy + sin(ang) * baseR * 0.86f)
              val p2 = Offset(cx + cos(ang) * baseR * 1.14f, cy + sin(ang) * baseR * 1.14f)
              drawLine(primary, p1, p2, strokeWidth = 2.5f * inten + 1f, cap = StrokeCap.Round)
            }
          }

          "elec_sparks" -> {
            for (i in 0 until 18) {
              val ang = (i / 18f) * tau + sin(phase * tau + i) * 0.25f
              val dist = unit * (0.25f + ((phase + i * 0.13f) % 1f) * 1.25f)
              val len = unit * (0.18f + 0.18f * inten)
              val start = Offset(cx + cos(ang) * dist, cy + sin(ang) * dist)
              val end = Offset(cx + cos(ang) * (dist + len), cy + sin(ang) * (dist + len))
              drawLine(if (i % 3 == 0) secondary else primary, start, end, strokeWidth = 3f * inten + 1.2f, cap = StrokeCap.Round)
            }
          }

          "elec_neon" -> {
            val r = unit * (0.95f + 0.08f * sin(phase * tau))
            val diamond = Path().apply {
              moveTo(cx, cy - r * 1.15f)
              lineTo(cx + r * 0.95f, cy)
              lineTo(cx, cy + r * 1.15f)
              lineTo(cx - r * 0.95f, cy)
              close()
            }
            drawPath(diamond, color = secondary.copy(alpha = alpha * 0.45f), style = Stroke(width = 12f * inten, join = StrokeJoin.Round))
            drawPath(diamond, color = primary, style = Stroke(width = 4f * inten + 1.5f, join = StrokeJoin.Round))
          }

          // --- FIRE ---
          "fire_overlay" -> {
            drawCircle(
              brush = Brush.radialGradient(
                listOf(secondary.copy(alpha = alpha * 0.65f), primary.copy(alpha = alpha * 0.55f), Color.Transparent),
                center = Offset(cx, cy),
                radius = unit * (1.35f + 0.2f * sin(phase * tau))
              ),
              radius = unit * 1.55f,
              center = Offset(cx, cy)
            )
          }

          "fire_smoke" -> {
            for (i in 0..5) {
              val drift = ((phase + i * 0.18f) % 1f)
              val px = cx + sin(drift * tau + i) * unit * 0.45f
              val py = cy + unit * 0.7f - drift * unit * 1.6f
              val r = unit * (0.55f + drift * 0.55f)
              drawCircle(
                brush = Brush.radialGradient(listOf(primary.copy(alpha = alpha * (0.45f * (1f - drift * 0.5f))), Color.Transparent), center = Offset(px, py), radius = r),
                radius = r,
                center = Offset(px, py)
              )
            }
          }

          "fire_flame" -> {
            for (i in -2..2) {
              val fx = cx + i * unit * 0.28f
              val sway = sin(phase * tau * 2f + i) * unit * 0.12f
              val h = unit * (1.0f + 0.35f * cos(phase * tau + i))
              val tongue = Path().apply {
                moveTo(fx - unit * 0.22f, cy + unit * 0.6f)
                quadraticTo(fx - unit * 0.3f, cy - h * 0.1f, fx + sway, cy - h * 0.8f)
                quadraticTo(fx + unit * 0.3f, cy - h * 0.1f, fx + unit * 0.22f, cy + unit * 0.6f)
                close()
              }
              drawPath(tongue, color = primary.copy(alpha = alpha * 0.62f))
              drawCircle(
                color = secondary.copy(alpha = alpha * 0.55f),
                radius = unit * 0.24f,
                center = Offset(fx + sway * 0.4f, cy + unit * 0.2f)
              )
            }
          }

          "fire_sparks" -> {
            for (i in 0 until 22) {
              val progress = (phase + i * 0.11f) % 1f
              val px = cx + ((i % 7) - 3) * unit * 0.38f + sin(progress * tau + i) * unit * 0.22f
              val py = cy + unit * 1.1f - progress * unit * 2.4f
              val rad = (2.5f + (i % 4) * 1.5f) * sc * inten
              drawCircle(
                color = if (i % 2 == 0) secondary.copy(alpha = alpha * (1f - progress * 0.6f)) else primary.copy(alpha = alpha * (1f - progress * 0.6f)),
                radius = rad,
                center = Offset(px, py)
              )
            }
          }

          "fire_edges" -> {
            val edge = min(size.width, size.height) * (0.14f + 0.08f * inten) * sc.coerceIn(0.6f, 1.5f)
            drawRect(brush = Brush.verticalGradient(listOf(primary.copy(alpha = alpha * 0.72f), Color.Transparent), 0f, edge), size = Size(size.width, edge))
            drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, primary.copy(alpha = alpha * 0.72f)), size.height - edge, size.height), topLeft = Offset(0f, size.height - edge), size = Size(size.width, edge))
            drawRect(brush = Brush.horizontalGradient(listOf(secondary.copy(alpha = alpha * 0.6f), Color.Transparent), 0f, edge), size = Size(edge, size.height))
            drawRect(brush = Brush.horizontalGradient(listOf(Color.Transparent, secondary.copy(alpha = alpha * 0.6f)), size.width - edge, size.width), topLeft = Offset(size.width - edge, 0f), size = Size(edge, size.height))
          }

          // --- DIGITAL ---
          "dig_rgb" -> {
            val shift = (10f + 22f * inten) * sc * (0.7f + 0.3f * sin(phase * tau * 2f))
            drawRect(color = primary.copy(alpha = alpha * 0.24f), topLeft = Offset(-shift, 0f), size = Size(size.width * 0.16f, size.height))
            drawRect(color = secondary.copy(alpha = alpha * 0.24f), topLeft = Offset(size.width * 0.84f + shift * 0.4f, 0f), size = Size(size.width * 0.16f, size.height))
            for (i in 0..4) {
              val y = ((i * 0.21f + phase * 0.6f) % 1f) * size.height
              drawRect(color = primary.copy(alpha = alpha * 0.35f), topLeft = Offset(0f, y), size = Size(size.width, 5f * inten + 2f))
              drawRect(color = secondary.copy(alpha = alpha * 0.35f), topLeft = Offset(shift, y + 4f), size = Size(size.width, 4f * inten + 2f))
            }
          }

          "dig_glitch" -> {
            for (i in 0..7) {
              val y = ((i * 0.13f + phase * 0.8f) % 1f) * size.height
              val barW = size.width * (0.28f + ((i * 19) % 5) * 0.14f)
              val x = ((i * 73f + phase * 180f) % (size.width * 0.7f))
              drawRect(
                color = if (i % 2 == 0) primary.copy(alpha = alpha * 0.5f) else secondary.copy(alpha = alpha * 0.5f),
                topLeft = Offset(x, y),
                size = Size(barW, (6f + 12f * inten) * sc.coerceIn(0.6f, 1.8f))
              )
            }
          }

          "dig_vhs" -> {
            val step = 14f
            var y = 0f
            while (y < size.height) {
              drawLine(Color.Black.copy(alpha = alpha * 0.24f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
              y += step
            }
            val bandY = ((phase * 1.1f) % 1f) * size.height
            drawRect(color = primary.copy(alpha = alpha * 0.32f), topLeft = Offset(0f, bandY), size = Size(size.width, 16f * inten + 6f))
            drawRect(color = secondary.copy(alpha = alpha * 0.25f), topLeft = Offset(0f, (bandY + 24f) % size.height), size = Size(size.width, 8f * inten + 3f))
          }

          "dig_hologram" -> {
            val cols = 6
            for (c in 1 until cols) {
              val x = (size.width / cols) * c
              drawLine(primary.copy(alpha = alpha * 0.22f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
            }
            val rows = 8
            for (r in 1 until rows) {
              val y = (size.height / rows) * r
              drawLine(secondary.copy(alpha = alpha * 0.22f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
            }
            val scanY = ((phase) % 1f) * size.height
            drawRect(
              brush = Brush.verticalGradient(listOf(Color.Transparent, primary.copy(alpha = alpha * 0.55f), Color.Transparent), scanY - 28f, scanY + 28f),
              topLeft = Offset(0f, scanY - 28f),
              size = Size(size.width, 56f)
            )
          }

          "dig_pixel" -> {
            val block = (18f + 18f * inten) * sc.coerceIn(0.6f, 1.8f)
            for (i in 0..17) {
              val bx = cx + ((i % 5) - 2) * block * 1.6f + sin(phase * tau + i) * 8f
              val by = cy + ((i / 5) - 1.5f) * block * 1.6f
              drawRect(
                color = if (i % 2 == 0) primary.copy(alpha = alpha * 0.45f) else secondary.copy(alpha = alpha * 0.45f),
                topLeft = Offset(bx, by),
                size = Size(block, block)
              )
            }
          }

          "dig_noise" -> {
            for (i in 0 until 75) {
              val nx = ((i * 97f + phase * 310f) % size.width)
              val ny = ((i * 59f + phase * 470f) % size.height)
              drawRect(
                color = if (i % 2 == 0) primary.copy(alpha = alpha * 0.48f) else secondary.copy(alpha = alpha * 0.42f),
                topLeft = Offset(nx, ny),
                size = Size(4f * sc.coerceIn(0.6f, 1.6f), 4f * sc.coerceIn(0.6f, 1.6f))
              )
            }
          }

          // --- CINEMATIC ---
          "cin_flare" -> {
            drawRect(
              brush = Brush.horizontalGradient(
                listOf(Color.Transparent, primary.copy(alpha = alpha * 0.55f), Color.White.copy(alpha = alpha * 0.65f), secondary.copy(alpha = alpha * 0.45f), Color.Transparent)
              ),
              topLeft = Offset(0f, cy - 12f * inten * sc),
              size = Size(size.width, 24f * inten * sc)
            )
            drawCircle(
              brush = Brush.radialGradient(listOf(Color.White.copy(alpha = alpha * 0.7f), primary.copy(alpha = alpha * 0.4f), Color.Transparent), center = Offset(cx, cy), radius = unit * 1.1f),
              radius = unit * 1.1f,
              center = Offset(cx, cy)
            )
            drawCircle(color = secondary.copy(alpha = alpha * 0.35f), radius = unit * 0.32f, center = Offset(cx + unit * 0.65f, cy + unit * 0.3f))
          }

          "cin_leak" -> {
            drawCircle(
              brush = Brush.radialGradient(
                listOf(primary.copy(alpha = alpha * 0.62f), secondary.copy(alpha = alpha * 0.35f), Color.Transparent),
                center = Offset(cx * 0.35f, cy * 0.35f),
                radius = size.maxDimension * 0.72f * sc
              ),
              radius = size.maxDimension * 0.72f * sc,
              center = Offset(cx * 0.35f, cy * 0.35f)
            )
          }

          "cin_burn" -> {
            drawCircle(
              brush = Brush.radialGradient(
                listOf(secondary.copy(alpha = alpha * 0.72f), primary.copy(alpha = alpha * 0.58f), Color.Transparent),
                center = Offset(size.width * 0.85f, cy),
                radius = size.maxDimension * 0.58f * sc
              ),
              radius = size.maxDimension * 0.58f * sc,
              center = Offset(size.width * 0.85f, cy)
            )
          }

          "cin_bokeh" -> {
            for (i in 0..9) {
              val bx = ((i * 89f + sin(phase * tau + i) * 28f) % size.width)
              val by = ((i * 127f + cos(phase * tau + i) * 24f) % size.height)
              val r = unit * (0.28f + (i % 4) * 0.14f)
              val col = if (i % 2 == 0) primary else secondary
              drawCircle(color = col.copy(alpha = alpha * 0.25f), radius = r, center = Offset(bx, by))
              drawCircle(color = col.copy(alpha = alpha * 0.48f), radius = r, center = Offset(bx, by), style = Stroke(width = 2f))
            }
          }

          "cin_grain" -> {
            for (i in 0 until 90) {
              val gx = ((i * 67f + phase * 190f) % size.width)
              val gy = ((i * 113f + phase * 230f) % size.height)
              drawCircle(color = primary.copy(alpha = alpha * 0.26f), radius = 1.6f, center = Offset(gx, gy))
            }
          }

          "cin_dust" -> {
            for (i in 0 until 24) {
              val dx = ((i * 83f + phase * 60f) % size.width)
              val dy = ((i * 109f - phase * 40f + size.height) % size.height)
              drawCircle(color = primary.copy(alpha = alpha * 0.52f), radius = (1.5f + (i % 3)) * sc.coerceIn(0.6f, 1.5f), center = Offset(dx, dy))
            }
          }

          "cin_mblur" -> {
            for (i in -3..3) {
              val y = cy + i * unit * 0.24f
              drawLine(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, primary.copy(alpha = alpha * 0.35f), Color.Transparent)),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 6f * inten
              )
            }
          }

          "cin_shake" -> {
            val pad = 4f + 6f * inten
            drawRect(
              color = primary.copy(alpha = alpha * 0.26f),
              topLeft = Offset(pad, pad),
              size = Size(size.width - pad * 2f, size.height - pad * 2f),
              style = Stroke(width = 4f * inten)
            )
          }

          "cin_3dzoom" -> {
            for (i in 1..3) {
              val r = unit * (0.45f + ((phase + i * 0.33f) % 1f) * 1.6f)
              drawCircle(
                color = primary.copy(alpha = alpha * (0.45f - i * 0.08f)),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 3f * inten + 1f)
              )
            }
          }

          // --- WEATHER ---
          "wea_rain", "wea_storm" -> {
            val count = if (vfx.effectId == "wea_storm") 34 else 22
            if (vfx.effectId == "wea_storm") {
              drawRect(
                brush = Brush.verticalGradient(listOf(secondary.copy(alpha = alpha * 0.45f), Color.Transparent), 0f, size.height * 0.45f),
                size = Size(size.width, size.height * 0.45f)
              )
            }
            for (i in 0 until count) {
              val x = ((i * 53f + phase * 110f) % size.width)
              val y = ((i * 97f + phase * size.height) % size.height)
              drawLine(
                color = primary.copy(alpha = alpha * 0.72f),
                start = Offset(x, y),
                end = Offset(x - 12f * sc, y + (24f + 16f * inten) * sc),
                strokeWidth = 2.2f * inten + 1f,
                cap = StrokeCap.Round
              )
            }
          }

          "wea_snow" -> {
            for (i in 0 until 28) {
              val x = ((i * 61f + sin(phase * tau + i) * 24f) % size.width + size.width) % size.width
              val y = ((i * 89f + phase * size.height * 0.7f) % size.height)
              drawCircle(
                color = primary.copy(alpha = alpha * 0.85f),
                radius = (2.5f + (i % 4) * 1.4f) * sc,
                center = Offset(x, y)
              )
            }
          }

          "wea_fog" -> {
            drawRect(
              brush = Brush.verticalGradient(
                listOf(Color.Transparent, primary.copy(alpha = alpha * 0.35f), secondary.copy(alpha = alpha * 0.45f), primary.copy(alpha = alpha * 0.25f))
              ),
              size = size
            )
          }

          "wea_wind" -> {
            for (i in 0..4) {
              val y = size.height * (0.2f + i * 0.15f)
              val ox = ((phase * size.width) % size.width) - size.width * 0.3f
              val p = Path().apply {
                moveTo(ox, y)
                cubicTo(ox + size.width * 0.25f, y - 24f * sc, ox + size.width * 0.5f, y + 24f * sc, ox + size.width * 0.8f, y)
              }
              drawPath(p, color = primary.copy(alpha = alpha * 0.55f), style = Stroke(width = 3f * inten + 1.5f, cap = StrokeCap.Round))
            }
          }

          "wea_cloud" -> {
            for (i in 0..4) {
              val x = ((i * size.width * 0.28f + phase * 60f) % (size.width * 1.1f))
              val y = size.height * (0.14f + (i % 2) * 0.08f)
              drawCircle(
                brush = Brush.radialGradient(listOf(primary.copy(alpha = alpha * 0.5f), Color.Transparent), center = Offset(x, y), radius = unit * 1.15f),
                radius = unit * 1.15f,
                center = Offset(x, y)
              )
            }
          }

          // --- ANIME ---
          "ani_impact" -> {
            for (i in 0 until 20) {
              val ang = (i / 20f) * tau
              val rIn = unit * (0.35f + 0.1f * sin(phase * tau))
              val rOut = size.maxDimension * 0.72f
              drawLine(
                color = if (i % 2 == 0) primary.copy(alpha = alpha * 0.75f) else secondary.copy(alpha = alpha * 0.75f),
                start = Offset(cx + cos(ang) * rIn, cy + sin(ang) * rIn),
                end = Offset(cx + cos(ang) * rOut, cy + sin(ang) * rOut),
                strokeWidth = (2.5f + (i % 3) * 2f) * inten,
                cap = StrokeCap.Round
              )
            }
            drawCircle(
              brush = Brush.radialGradient(listOf(Color.White.copy(alpha = alpha * 0.65f), Color.Transparent), center = Offset(cx, cy), radius = unit * 0.55f),
              radius = unit * 0.55f,
              center = Offset(cx, cy)
            )
          }

          "ani_speed" -> {
            for (i in 0 until 24) {
              val ang = (i / 24f) * tau + phase * 0.3f
              val rIn = unit * 0.75f
              val rOut = size.maxDimension * 0.75f
              drawLine(
                color = primary.copy(alpha = alpha * 0.6f),
                start = Offset(cx + cos(ang) * rIn, cy + sin(ang) * rIn),
                end = Offset(cx + cos(ang) * rOut, cy + sin(ang) * rOut),
                strokeWidth = 3.2f * inten + 1f
              )
            }
          }

          "ani_aura" -> {
            for (i in 0..4) {
              val w = unit * (0.75f + i * 0.14f)
              val h = unit * (1.2f + i * 0.18f)
              val flameAura = Path().apply {
                moveTo(cx - w * 0.5f, cy + h * 0.5f)
                quadraticTo(cx - w * 0.75f, cy, cx, cy - h * (0.65f + 0.1f * sin(phase * tau + i)))
                quadraticTo(cx + w * 0.75f, cy, cx + w * 0.5f, cy + h * 0.5f)
              }
              drawPath(flameAura, color = if (i % 2 == 0) primary.copy(alpha = alpha * 0.55f) else secondary.copy(alpha = alpha * 0.55f), style = Stroke(width = 4.5f * inten + 1.5f, cap = StrokeCap.Round))
            }
          }

          "ani_flash" -> {
            val flashAlpha = alpha * (0.28f + 0.25f * sin(phase * tau * 3f))
            drawRect(color = primary.copy(alpha = flashAlpha * 0.35f), size = size)
            for (i in 0 until 12) {
              val ang = (i / 12f) * tau
              drawLine(primary.copy(alpha = alpha * 0.65f), Offset(cx, cy), Offset(cx + cos(ang) * size.maxDimension * 0.7f, cy + sin(ang) * size.maxDimension * 0.7f), strokeWidth = 5f * inten)
            }
          }

          "ani_trails" -> {
            for (i in 0..3) {
              val a0 = phase * tau + i * (tau / 4f)
              val r = unit * (0.85f + i * 0.16f)
              val arcPath = Path().apply {
                for (step in 0..10) {
                  val t = a0 + step * 0.16f
                  val px = cx + cos(t) * r
                  val py = cy + sin(t) * r * 0.65f
                  if (step == 0) moveTo(px, py) else lineTo(px, py)
                }
              }
              drawPath(arcPath, color = if (i % 2 == 0) primary else secondary, style = Stroke(width = 5f * inten + 2f, cap = StrokeCap.Round))
            }
          }

          else -> {
            drawCircle(
              brush = Brush.radialGradient(listOf(primary.copy(alpha = alpha * 0.55f), Color.Transparent), center = Offset(cx, cy), radius = unit * 1.1f),
              radius = unit * 1.1f,
              center = Offset(cx, cy)
            )
          }
        }
      }
    }
  }

  /**
   * Renders stacked VFX layers into a transparent ARGB_8888 Bitmap for Media3 BitmapOverlay export.
   * Uses a memory-safe 540px short-side resolution scaled onto the target frame via StaticOverlaySettings.
   */
  fun renderVfxOverlayBitmap(
    vfxLayers: List<VfxLayerItem>,
    aspectRatio: String,
    shortSidePx: Int = 540
  ): Bitmap? {
    if (vfxLayers.isEmpty()) return null
    val ratio = AspectRatioOption.entries.find { it.label == aspectRatio } ?: AspectRatioOption.RATIO_9_16
    val (bmpW, bmpH) = if (ratio.ratioWidth >= ratio.ratioHeight) {
      val w = ((shortSidePx * (ratio.ratioWidth / ratio.ratioHeight)).toInt() / 2) * 2
      max(64, w) to max(64, shortSidePx)
    } else {
      val h = ((shortSidePx * (ratio.ratioHeight / ratio.ratioWidth)).toInt() / 2) * 2
      max(64, shortSidePx) to max(64, h)
    }

    val master = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val masterCanvas = AndroidCanvas(master)
    val layerBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val layerCanvas = AndroidCanvas(layerBmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val compositePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    vfxLayers.forEachIndexed { idx, vfx ->
      layerBmp.eraseColor(AndroidColor.TRANSPARENT)
      drawAndroidVfxLayer(layerCanvas, bmpW.toFloat(), bmpH.toFloat(), vfx, paint)

      compositePaint.xfermode = if (idx == 0) {
        null
      } else {
        PorterDuffXfermode(
          when (vfx.blendMode) {
            "SCREEN" -> PorterDuff.Mode.SCREEN
            "ADD" -> PorterDuff.Mode.ADD
            "MULTIPLY" -> PorterDuff.Mode.MULTIPLY
            "OVERLAY", "SOFT_LIGHT" -> PorterDuff.Mode.OVERLAY
            else -> PorterDuff.Mode.SRC_OVER
          }
        )
      }
      masterCanvas.drawBitmap(layerBmp, 0f, 0f, compositePaint)
    }

    layerBmp.recycle()
    return master
  }

  private fun drawAndroidVfxLayer(
    canvas: AndroidCanvas,
    w: Float,
    h: Float,
    vfx: VfxLayerItem,
    paint: Paint
  ) {
    val item = EffectCatalogs.vfxItems.find { it.id == vfx.effectId }
    val alphaInt = ((vfx.opacity * (0.45f + 0.55f * vfx.intensity)).coerceIn(0.1f, 0.95f) * 255).toInt()
    val pColor = (((item?.primaryColorHex ?: 0xFF00D4FF).toInt()) and 0x00FFFFFF) or (alphaInt shl 24)
    val sAlpha = (alphaInt * 0.78f).toInt().coerceIn(20, 255)
    val sColor = (((item?.secondaryColorHex ?: 0xFF9D4EDD).toInt()) and 0x00FFFFFF) or (sAlpha shl 24)

    val cx = w * vfx.posX.coerceIn(0.05f, 0.95f)
    val cy = h * vfx.posY.coerceIn(0.05f, 0.95f)
    val sc = vfx.scale.coerceIn(0.3f, 2.5f)
    val inten = vfx.intensity.coerceIn(0.1f, 1f)
    val unit = min(w, h) * 0.25f * sc
    val tau = (2.0 * PI).toFloat()

    canvas.save()
    canvas.rotate(vfx.rotationDeg, cx, cy)
    paint.shader = null
    paint.colorFilter = null

    when (vfx.effectId) {
      "elec_lightning", "elec_thunder" -> {
        val count = if (vfx.effectId == "elec_thunder") 3 else 1
        for (b in 0 until count) {
          val ox = (b - count / 2) * unit * 0.45f
          val path = AndroidPath().apply {
            moveTo(cx + ox - unit * 0.28f, cy - unit * 1.2f)
            lineTo(cx + ox + unit * 0.16f, cy - unit * 0.35f)
            lineTo(cx + ox - unit * 0.20f, cy + unit * 0.10f)
            lineTo(cx + ox + unit * 0.28f, cy + unit * 0.62f)
            lineTo(cx + ox - unit * 0.08f, cy + unit * 1.25f)
          }
          paint.style = Paint.Style.STROKE
          paint.strokeCap = Paint.Cap.ROUND
          paint.strokeJoin = Paint.Join.ROUND
          paint.color = sColor
          paint.strokeWidth = 14f * inten + 4f
          canvas.drawPath(path, paint)
          paint.color = pColor
          paint.strokeWidth = 5f * inten + 2f
          canvas.drawPath(path, paint)
        }
      }

      "elec_aura", "elec_ring" -> {
        paint.style = Paint.Style.STROKE
        for (ring in 0..2) {
          paint.color = if (ring % 2 == 0) pColor else sColor
          paint.strokeWidth = (4f - ring) * inten + 2f
          canvas.drawCircle(cx, cy, unit * (0.72f + ring * 0.28f), paint)
        }
      }

      "elec_sparks" -> {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 3.5f * inten + 1.5f
        for (i in 0 until 18) {
          val ang = (i / 18f) * tau
          val dist = unit * (0.35f + (i % 3) * 0.32f)
          val len = unit * 0.24f
          paint.color = if (i % 3 == 0) sColor else pColor
          canvas.drawLine(cx + cos(ang) * dist, cy + sin(ang) * dist, cx + cos(ang) * (dist + len), cy + sin(ang) * (dist + len), paint)
        }
      }

      "elec_neon" -> {
        val r = unit * 0.95f
        val path = AndroidPath().apply {
          moveTo(cx, cy - r * 1.15f)
          lineTo(cx + r * 0.95f, cy)
          lineTo(cx, cy + r * 1.15f)
          lineTo(cx - r * 0.95f, cy)
          close()
        }
        paint.style = Paint.Style.STROKE
        paint.color = sColor
        paint.strokeWidth = 11f * inten
        canvas.drawPath(path, paint)
        paint.color = pColor
        paint.strokeWidth = 4f * inten + 1.5f
        canvas.drawPath(path, paint)
      }

      "fire_overlay", "fire_smoke", "fire_flame", "cin_flare", "cin_leak", "cin_burn", "wea_cloud" -> {
        paint.style = Paint.Style.FILL
        val rad = unit * 1.65f
        paint.shader = RadialGradient(cx, cy, rad, intArrayOf(sColor, pColor, AndroidColor.TRANSPARENT), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, rad, paint)
        paint.shader = null
      }

      "fire_sparks", "cin_bokeh", "cin_dust", "cin_grain", "wea_snow", "dig_noise" -> {
        paint.style = Paint.Style.FILL
        for (i in 0 until 26) {
          val px = ((i * 73f + cx * 0.2f) % w)
          val py = ((i * 109f + cy * 0.2f) % h)
          val rad = if (vfx.effectId == "cin_bokeh") unit * 0.32f else (3f + (i % 4) * 2f) * sc
          paint.color = if (i % 2 == 0) pColor else sColor
          canvas.drawCircle(px, py, rad, paint)
        }
      }

      "fire_edges" -> {
        paint.style = Paint.Style.FILL
        val edge = min(w, h) * (0.14f + 0.08f * inten)
        paint.shader = LinearGradient(0f, 0f, 0f, edge, pColor, AndroidColor.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, edge, paint)
        paint.shader = LinearGradient(0f, h - edge, 0f, h, AndroidColor.TRANSPARENT, pColor, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h - edge, w, h, paint)
        paint.shader = null
      }

      "dig_rgb", "dig_glitch", "dig_vhs", "dig_hologram" -> {
        paint.style = Paint.Style.FILL
        for (i in 0..7) {
          val y = ((i * 0.13f + 0.05f) % 1f) * h
          paint.color = if (i % 2 == 0) pColor else sColor
          canvas.drawRect(RectF(0f, y, w, y + (6f + 10f * inten)), paint)
        }
      }

      "dig_pixel" -> {
        paint.style = Paint.Style.FILL
        val block = (18f + 16f * inten) * sc
        for (i in 0..15) {
          val bx = cx + ((i % 4) - 1.5f) * block * 1.7f
          val by = cy + ((i / 4) - 1.5f) * block * 1.7f
          paint.color = if (i % 2 == 0) pColor else sColor
          canvas.drawRect(bx, by, bx + block, by + block, paint)
        }
      }

      "wea_rain", "wea_storm" -> {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 2.5f * inten + 1f
        paint.color = pColor
        for (i in 0 until 28) {
          val x = (i * 59f) % w
          val y = (i * 101f) % h
          canvas.drawLine(x, y, x - 12f * sc, y + 26f * sc, paint)
        }
      }

      "wea_fog" -> {
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(AndroidColor.TRANSPARENT, pColor, sColor), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
      }

      "ani_impact", "ani_speed", "ani_flash" -> {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.5f * inten + 1.5f
        val rIn = unit * 0.55f
        val rOut = max(w, h) * 0.72f
        for (i in 0 until 20) {
          val ang = (i / 20f) * tau
          paint.color = if (i % 2 == 0) pColor else sColor
          canvas.drawLine(cx + cos(ang) * rIn, cy + sin(ang) * rIn, cx + cos(ang) * rOut, cy + sin(ang) * rOut, paint)
        }
      }

      else -> {
        paint.style = Paint.Style.STROKE
        paint.color = pColor
        paint.strokeWidth = 4f * inten + 2f
        canvas.drawCircle(cx, cy, unit * 0.9f, paint)
      }
    }

    canvas.restore()
  }
}

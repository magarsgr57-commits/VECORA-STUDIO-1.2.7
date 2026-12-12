package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CubeLutParser
import com.example.model.BlendModeOption
import com.example.model.ColorGradeConfig
import com.example.model.CropRect
import com.example.model.EffectCatalogs
import com.example.model.KeyframePoint
import com.example.model.MembershipTier
import com.example.model.PlanGate
import com.example.model.SpeedRampPoint
import com.example.model.VfxCatalogItem
import com.example.model.VfxLayerItem
import com.example.model.VideoClip
import com.example.ui.components.GateBadge
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import java.util.UUID

@Composable
fun SheetHeader(
  title: String,
  onClose: () -> Unit,
  trailing: (@Composable () -> Unit)? = null
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 6.dp)
  ) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
    if (trailing != null) trailing()
    IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
      Icon(Icons.Default.Close, contentDescription = "Close Panel", tint = Color.White)
    }
  }
}

@Composable
fun EditClipPanel(
  clip: VideoClip?,
  hasClipboard: Boolean,
  onSplit: () -> Unit,
  onTrim: (Long, Long) -> Unit,
  onDelete: () -> Unit,
  onMerge: () -> Unit,
  onCopy: () -> Unit,
  onPaste: () -> Unit,
  onRotate: () -> Unit,
  onCrop: (CropRect) -> Unit,
  onReverse: () -> Unit,
  onFreeze: () -> Unit,
  onSpeed: (Float) -> Unit,
  onSpeedRamp: (List<SpeedRampPoint>) -> Unit,
  onAddKeyframe: (KeyframePoint) -> Unit,
  onClose: () -> Unit
) {
  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader("Edit Clip & Keyframes", onClose)
    if (clip == null) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Import or select a clip first.", color = Color.White.copy(alpha = 0.7f))
      }
      return
    }

    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
      // Action Row
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { ActionChip("Split", Icons.Default.ContentCut, onSplit) }
        item { ActionChip("Merge", Icons.Default.Merge, onMerge) }
        item { ActionChip("Copy", Icons.Default.ContentCopy, onCopy) }
        if (hasClipboard) item { ActionChip("Paste", Icons.Default.ContentPaste, onPaste) }
        item { ActionChip("Rotate 90°", Icons.AutoMirrored.Filled.RotateRight, onRotate) }
        item { ActionChip(if (clip.isReversed) "Un-Reverse" else "Reverse", Icons.Default.Refresh, onReverse) }
        item { ActionChip("Freeze", Icons.Default.Pause, onFreeze) }
        item { ActionChip("Delete", Icons.Default.Delete, onDelete) }
      }

      // Trim Slider
      val maxMs = clip.originalDurationMs.coerceAtLeast(1000L).toFloat()
      var trimRange by remember(clip.id, clip.trimStartMs, clip.trimEndMs) {
        mutableStateOf(clip.trimStartMs.toFloat()..clip.trimEndMs.toFloat())
      }
      Text(
        text = "Trim: ${trimRange.start.toLong() / 1000f}s — ${trimRange.endInclusive.toLong() / 1000f}s",
        style = MaterialTheme.typography.labelMedium,
        color = Color.White
      )
      RangeSlider(
        value = trimRange,
        onValueChange = { trimRange = it },
        onValueChangeFinished = { onTrim(trimRange.start.toLong(), trimRange.endInclusive.toLong()) },
        valueRange = 0f..maxMs
      )

      // Speed Control + Speed Ramp
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Speed: ${String.format("%.2fx", clip.speed)}", color = Color.White, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(12.dp))
        listOf(0.5f, 1.0f, 1.5f, 2.0f, 4.0f).forEach { spd ->
          FilterChip(
            selected = kotlin.math.abs(clip.speed - spd) < 0.05f,
            onClick = { onSpeed(spd) },
            label = { Text("${spd}x") },
            modifier = Modifier.padding(end = 4.dp)
          )
        }
      }
      Slider(
        value = clip.speed,
        onValueChange = { onSpeed(it) },
        valueRange = 0.25f..6.0f
      )

      // Speed Ramp Presets
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
          onSpeedRamp(listOf(SpeedRampPoint(0f, 1f), SpeedRampPoint(0.4f, 3.2f), SpeedRampPoint(1f, 0.5f)))
        }) { Text("Hero Ramp") }
        OutlinedButton(onClick = {
          onSpeedRamp(listOf(SpeedRampPoint(0f, 0.4f), SpeedRampPoint(0.5f, 2.5f), SpeedRampPoint(1f, 1f)))
        }) { Text("Velocity Beat") }
        OutlinedButton(onClick = {
          onCrop(CropRect(0.1f, 0.1f, 0.9f, 0.9f))
        }) { Text("Crop 10%") }
        OutlinedButton(onClick = {
          onCrop(CropRect())
        }) { Text("Reset Crop") }
      }

      // Keyframe Graph Editor
      Text("Keyframe Graph Editor (${clip.keyframes.size} keyframes)", color = VexoraElectricBlue, style = MaterialTheme.typography.labelMedium)
      KeyframeGraphPreview(keyframes = clip.keyframes)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
          onAddKeyframe(
            KeyframePoint(
              id = "kf_${UUID.randomUUID().toString().take(6)}",
              timeOffsetMs = clip.effectiveDurationMs / 2L,
              scale = 1.25f,
              rotationDeg = 8f,
              easing = "EASE_IN_OUT"
            )
          )
        }) { Text("+ Keyframe (Zoom/Ease)") }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun KeyframeGraphPreview(keyframes: List<KeyframePoint>) {
  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(54.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(Color(0xFF19192A))
  ) {
    val path = Path()
    val pts = if (keyframes.isEmpty()) {
      listOf(Offset(0f, size.height * 0.7f), Offset(size.width * 0.5f, size.height * 0.35f), Offset(size.width, size.height * 0.2f))
    } else {
      keyframes.mapIndexed { idx, kf ->
        val x = (idx.toFloat() / (keyframes.size.coerceAtLeast(2) - 1).coerceAtLeast(1)) * size.width
        val y = size.height * (1f - (kf.scale / 2f).coerceIn(0.15f, 0.9f))
        Offset(x, y)
      }
    }
    pts.forEachIndexed { idx, p ->
      if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
      drawCircle(VexoraElectricBlue, radius = 5f, center = p)
    }
    drawPath(path, VexoraPurpleBright, style = Stroke(width = 3f))
  }
}

@Composable
private fun ActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
  Surface(
    color = Color(0xFF1E1E30),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier
      .border(1.dp, Color(0xFF333352), RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
      Icon(icon, contentDescription = label, tint = VexoraElectricBlue, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
  }
}

@Composable
fun VfxLibraryPanel(
  vfxLayers: List<VfxLayerItem>,
  selectedVfx: VfxLayerItem?,
  membershipTier: MembershipTier,
  favoriteIds: Set<String>,
  onSelectVfx: (String) -> Unit,
  onAddVfx: (VfxCatalogItem) -> Unit,
  onUpdateVfx: (VfxLayerItem) -> Unit,
  onRemoveVfx: (String) -> Unit,
  onToggleFavorite: (VfxCatalogItem) -> Unit,
  onOpenProUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  var selectedCategory by remember(selectedVfx?.category) {
    mutableStateOf(selectedVfx?.category ?: "ELECTRIC")
  }
  val items = remember(selectedCategory) {
    EffectCatalogs.vfxItems.filter { it.category == selectedCategory }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader(
      title = "VFX Library",
      onClose = onClose,
      trailing = {
        if (selectedVfx != null) {
          TextButton(onClick = {
            onUpdateVfx(
              selectedVfx.copy(
                intensity = 0.75f,
                opacity = 0.9f,
                posX = 0.5f,
                posY = 0.5f,
                scale = 1f,
                rotationDeg = 0f,
                blendMode = "SCREEN"
              )
            )
          }) { Text("Reset") }
          TextButton(onClick = { onRemoveVfx(selectedVfx.id) }) { Text("Remove", color = Color(0xFFEF4444)) }
        }
      }
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      if (vfxLayers.isNotEmpty()) {
        Text("Active Layers (${vfxLayers.size})", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(vfxLayers, key = { it.id }) { layer ->
            FilterChip(
              selected = layer.id == selectedVfx?.id,
              onClick = { onSelectVfx(layer.id) },
              label = { Text("${layer.name} (${layer.startMs / 1000L}s)") }
            )
          }
        }
        Spacer(Modifier.height(6.dp))
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(EffectCatalogs.vfxCategories) { cat ->
          FilterChip(
            selected = cat == selectedCategory,
            onClick = { selectedCategory = cat },
            label = { Text(cat) }
          )
        }
      }
      Spacer(Modifier.height(6.dp))

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { item ->
          val unlocked = item.tier == PlanGate.FREE ||
            (item.tier == PlanGate.PRO && membershipTier != MembershipTier.FREE) ||
            membershipTier == MembershipTier.PRO_MAX
          val isFav = favoriteIds.contains(item.id)
          val isActiveEffect = selectedVfx?.effectId == item.id
          Surface(
            color = if (isActiveEffect) Color(0xFF282044) else Color(0xFF1D1D30),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .width(126.dp)
              .border(
                width = if (isActiveEffect) 2.dp else 1.dp,
                color = if (isActiveEffect) VexoraElectricBlue else Color(item.primaryColorHex).copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
              )
              .clickable {
                if (unlocked) onAddVfx(item) else onOpenProUpgrade()
              }
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(item.primaryColorHex))
                )
                Spacer(Modifier.weight(1f))
                GateBadge(item.tier, unlocked)
                Icon(
                  imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                  contentDescription = "Favorite ${item.name}",
                  tint = if (isFav) Color(0xFFEC4899) else Color.White.copy(alpha = 0.6f),
                  modifier = Modifier
                    .size(18.dp)
                    .clickable { onToggleFavorite(item) }
                )
              }
              Spacer(Modifier.height(6.dp))
              Text(item.name, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
          }
        }
      }

      if (selectedVfx != null) {
        Spacer(Modifier.height(10.dp))
        Text("Adjust: ${selectedVfx.name}", color = VexoraElectricBlue, style = MaterialTheme.typography.labelMedium)
        LabeledSlider("Intensity", selectedVfx.intensity, 0f..1f) { onUpdateVfx(selectedVfx.copy(intensity = it)) }
        LabeledSlider("Opacity", selectedVfx.opacity, 0f..1f) { onUpdateVfx(selectedVfx.copy(opacity = it)) }
        LabeledSlider("Start Time (s)", selectedVfx.startMs / 1000f, 0f..30f) {
          onUpdateVfx(selectedVfx.copy(startMs = (it * 1000L).toLong().coerceAtLeast(0L)))
        }
        LabeledSlider("Duration (s)", selectedVfx.durationMs / 1000f, 1f..20f) {
          onUpdateVfx(selectedVfx.copy(durationMs = (it * 1000L).toLong()))
        }
        LabeledSlider("Position X", selectedVfx.posX, 0f..1f) { onUpdateVfx(selectedVfx.copy(posX = it)) }
        LabeledSlider("Position Y", selectedVfx.posY, 0f..1f) { onUpdateVfx(selectedVfx.copy(posY = it)) }
        LabeledSlider("Scale", selectedVfx.scale, 0.3f..2.5f) { onUpdateVfx(selectedVfx.copy(scale = it)) }
        LabeledSlider("Rotation", selectedVfx.rotationDeg, 0f..360f) { onUpdateVfx(selectedVfx.copy(rotationDeg = it)) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(BlendModeOption.entries) { bm ->
            FilterChip(
              selected = selectedVfx.blendMode == bm.name,
              onClick = { onUpdateVfx(selectedVfx.copy(blendMode = bm.name)) },
              label = { Text(bm.label) }
            )
          }
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun LutLibraryPanel(
  colorGrade: ColorGradeConfig,
  membershipTier: MembershipTier,
  favoriteIds: Set<String>,
  beforeAfterSplit: Boolean,
  onToggleBeforeAfter: () -> Unit,
  onUpdateGrade: ((ColorGradeConfig) -> ColorGradeConfig) -> Unit,
  onResetGrade: () -> Unit,
  onToggleFavorite: (String, String) -> Unit,
  onSaveCustomLut: (String, String) -> Unit,
  onShowBanner: (String) -> Unit,
  onOpenProUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  var showProControls by remember { mutableStateOf(false) }

  val cubePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      val res = CubeLutParser.parseFromUri(context, uri, uri.lastPathSegment ?: "Custom.cube")
      res.onSuccess { parsed ->
        onUpdateGrade {
          it.copy(
            lutId = "custom_cube",
            lutName = parsed.title,
            customCubeLutName = parsed.title,
            customLutRedScale = parsed.redScale,
            customLutGreenScale = parsed.greenScale,
            customLutBlueScale = parsed.blueScale,
            contrast = parsed.contrastEstimate
          )
        }
        onShowBanner("Imported .cube LUT '${parsed.title}' (${parsed.size}³)")
      }.onFailure { err ->
        onShowBanner("Invalid .cube file: ${err.localizedMessage}")
      }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader(
      title = "LUTs & Color Grading",
      onClose = onClose,
      trailing = {
        TextButton(onClick = onToggleBeforeAfter) {
          Text(if (beforeAfterSplit) "After" else "Before/After", color = VexoraElectricBlue)
        }
        TextButton(onClick = onResetGrade) { Text("Reset") }
      }
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { cubePicker.launch(arrayOf("*/*")) }) {
          Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Import .cube")
        }
        OutlinedButton(onClick = {
          onSaveCustomLut("Grade ${colorGrade.lutName}", "${colorGrade.exposure},${colorGrade.contrast},${colorGrade.saturation}")
        }) { Text("Save Custom LUT") }
        FilterChip(
          selected = showProControls,
          onClick = { showProControls = !showProControls },
          label = { Text("16-Pro Sliders") }
        )
      }

      Spacer(Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EffectCatalogs.luts, key = { it.id }) { lut ->
          val unlocked = lut.tier == PlanGate.FREE ||
            (lut.tier == PlanGate.PRO && membershipTier != MembershipTier.FREE) ||
            membershipTier == MembershipTier.PRO_MAX
          val selected = colorGrade.lutId == lut.id
          val fav = favoriteIds.contains(lut.id)
          Surface(
            color = if (selected) VexoraPurple.copy(alpha = 0.35f) else Color(0xFF1D1D30),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .width(126.dp)
              .border(1.dp, if (selected) VexoraElectricBlue else Color(0xFF31314F), RoundedCornerShape(12.dp))
              .clickable {
                if (unlocked) {
                  onUpdateGrade { it.copy(lutId = lut.id, lutName = lut.name, customCubeLutName = null) }
                } else {
                  onOpenProUpgrade()
                }
              }
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(lut.redGain.coerceIn(0f, 1f), lut.greenGain.coerceIn(0f, 1f), lut.blueGain.coerceIn(0f, 1f)))
                )
                Spacer(Modifier.weight(1f))
                GateBadge(lut.tier, unlocked)
                Icon(
                  if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                  contentDescription = "Favorite ${lut.name}",
                  tint = if (fav) Color(0xFFEC4899) else Color.White.copy(alpha = 0.6f),
                  modifier = Modifier
                    .size(16.dp)
                    .clickable { onToggleFavorite(lut.id, lut.name) }
                )
              }
              Spacer(Modifier.height(4.dp))
              Text(lut.name, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
          }
        }
      }

      LabeledSlider("LUT Intensity", colorGrade.lutIntensity, 0f..1f) { v ->
        onUpdateGrade { it.copy(lutIntensity = v) }
      }

      if (showProControls) {
        LabeledSlider("Exposure", colorGrade.exposure, -1f..1f) { v -> onUpdateGrade { it.copy(exposure = v) } }
        LabeledSlider("Brightness", colorGrade.brightness, -1f..1f) { v -> onUpdateGrade { it.copy(brightness = v) } }
        LabeledSlider("Contrast", colorGrade.contrast, -1f..1f) { v -> onUpdateGrade { it.copy(contrast = v) } }
        LabeledSlider("Saturation", colorGrade.saturation, -1f..1f) { v -> onUpdateGrade { it.copy(saturation = v) } }
        LabeledSlider("Temperature", colorGrade.temperature, -1f..1f) { v -> onUpdateGrade { it.copy(temperature = v) } }
        LabeledSlider("Tint", colorGrade.tint, -1f..1f) { v -> onUpdateGrade { it.copy(tint = v) } }
        LabeledSlider("Highlights", colorGrade.highlights, -1f..1f) { v -> onUpdateGrade { it.copy(highlights = v) } }
        LabeledSlider("Shadows", colorGrade.shadows, -1f..1f) { v -> onUpdateGrade { it.copy(shadows = v) } }
        LabeledSlider("Whites", colorGrade.whites, -1f..1f) { v -> onUpdateGrade { it.copy(whites = v) } }
        LabeledSlider("Blacks", colorGrade.blacks, -1f..1f) { v -> onUpdateGrade { it.copy(blacks = v) } }
        LabeledSlider("HSL Hue", colorGrade.hslHueShift, -180f..180f) { v -> onUpdateGrade { it.copy(hslHueShift = v) } }
        LabeledSlider("RGB Curve Gamma", colorGrade.curveGamma, -0.5f..0.5f) { v -> onUpdateGrade { it.copy(curveGamma = v) } }
        LabeledSlider("Color Wheel Midtone", colorGrade.wheelMidtoneTint, -1f..1f) { v -> onUpdateGrade { it.copy(wheelMidtoneTint = v) } }
        LabeledSlider("Vignette", colorGrade.vignette, 0f..1f) { v -> onUpdateGrade { it.copy(vignette = v) } }
        LabeledSlider("Sharpen", colorGrade.sharpen, 0f..1f) { v -> onUpdateGrade { it.copy(sharpen = v) } }
        LabeledSlider("Film Grain", colorGrade.grain, 0f..1f) { v -> onUpdateGrade { it.copy(grain = v) } }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun LabeledSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit
) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White.copy(alpha = 0.85f),
      modifier = Modifier.width(106.dp)
    )
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.weight(1f)
    )
    Text(
      text = String.format("%.2f", value),
      style = MaterialTheme.typography.labelSmall,
      color = VexoraElectricBlue,
      modifier = Modifier.width(42.dp)
    )
  }
}

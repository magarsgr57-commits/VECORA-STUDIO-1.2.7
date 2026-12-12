package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.CustomPresetEntity
import com.example.engine.AudioStudioEngine
import com.example.engine.VoiceRecorderController
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackItem
import com.example.model.BlendModeOption
import com.example.model.ColorGradeConfig
import com.example.model.EffectCatalogs
import com.example.model.MembershipTier
import com.example.model.OverlayAdvancedConfig
import com.example.model.PlanGate
import com.example.model.SfxCatalogItem
import com.example.model.TextLayerItem
import com.example.model.TransitionConfig
import com.example.model.VideoClip
import com.example.ui.components.GateBadge
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraError
import com.example.ui.theme.VexoraPurple
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun TextEditorPanel(
  selectedText: TextLayerItem?,
  membershipTier: MembershipTier,
  customPresets: List<CustomPresetEntity>,
  playheadMs: Long,
  onAddText: (TextLayerItem) -> Unit,
  onUpdateText: (TextLayerItem) -> Unit,
  onRemoveText: (String) -> Unit,
  onSavePreset: (String, String) -> Unit,
  onOpenProUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  var draftText by remember(selectedText?.id) { mutableStateOf(selectedText?.text ?: "VEXORA STUDIO • नमस्ते") }
  val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
    if (uri != null && selectedText != null) {
      onUpdateText(selectedText.copy(customFontUri = uri.toString()))
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader(
      title = "Text & Typography (English + नेपाली)",
      onClose = onClose,
      trailing = {
        if (selectedText != null) {
          TextButton(onClick = { onRemoveText(selectedText.id) }) {
            Text("Delete", color = VexoraError)
          }
        }
      }
    )

    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = draftText,
          onValueChange = {
            draftText = it
            if (selectedText != null) onUpdateText(selectedText.copy(text = it))
          },
          label = { Text("Enter Title / नेपाली अक्षर") },
          singleLine = true,
          modifier = Modifier.weight(1f)
        )
        Button(onClick = {
          onAddText(
            TextLayerItem(
              id = "txt_${UUID.randomUUID().toString().take(8)}",
              text = draftText.ifBlank { "VEXORA STUDIO" },
              startMs = playheadMs,
              endMs = playheadMs + 4000L
            )
          )
        }) {
          Icon(Icons.Default.Add, contentDescription = "Add Text")
        }
      }

      val active = selectedText
      // Fonts (Nepali + English + Custom Import)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Fonts:", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
        OutlinedButton(onClick = { fontPicker.launch(arrayOf("*/*")) }) {
          Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Import .ttf")
        }
      }
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(EffectCatalogs.fonts, key = { it.id }) { f ->
          val unlocked = f.tier == PlanGate.FREE || membershipTier != MembershipTier.FREE
          FilterChip(
            selected = active?.fontId == f.id,
            onClick = {
              if (!unlocked) onOpenProUpgrade()
              else if (active != null) onUpdateText(active.copy(fontId = f.id))
            },
            label = { Text(f.name) },
            trailingIcon = { GateBadge(f.tier, unlocked) }
          )
        }
      }

      // 12 Text Styles
      Text("Text Styles:", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(EffectCatalogs.textStyles, key = { it.id }) { st ->
          val unlocked = st.tier == PlanGate.FREE ||
            (st.tier == PlanGate.PRO && membershipTier != MembershipTier.FREE) ||
            membershipTier == MembershipTier.PRO_MAX
          FilterChip(
            selected = active?.styleId == st.id,
            onClick = {
              if (!unlocked) onOpenProUpgrade()
              else if (active != null) {
                onUpdateText(
                  active.copy(
                    styleId = st.id,
                    textColorHex = st.textColorHex,
                    strokeColorHex = st.strokeColorHex,
                    backgroundColorHex = st.bgColorHex,
                    shadowRadius = st.shadowRadius
                  )
                )
              }
            },
            label = { Text(st.name) },
            trailingIcon = { GateBadge(st.tier, unlocked) }
          )
        }
      }

      // 10 Text Animations
      Text("Animations:", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(EffectCatalogs.textAnimations, key = { it.id }) { anim ->
          val unlocked = anim.tier == PlanGate.FREE ||
            (anim.tier == PlanGate.PRO && membershipTier != MembershipTier.FREE) ||
            membershipTier == MembershipTier.PRO_MAX
          FilterChip(
            selected = active?.animationId == anim.id,
            onClick = {
              if (!unlocked) onOpenProUpgrade()
              else if (active != null) onUpdateText(active.copy(animationId = anim.id))
            },
            label = { Text(anim.name) },
            trailingIcon = { GateBadge(anim.tier, unlocked) }
          )
        }
      }

      if (active != null) {
        LabeledSlider("Font Size", active.fontSizeSp, 14f..64f) { onUpdateText(active.copy(fontSizeSp = it)) }
        LabeledSlider("Stroke", active.strokeWidth, 0f..10f) { onUpdateText(active.copy(strokeWidth = it)) }
        LabeledSlider("Shadow", active.shadowRadius, 0f..24f) { onUpdateText(active.copy(shadowRadius = it)) }
        LabeledSlider("Char Spacing", active.letterSpacing, -1f..8f) { onUpdateText(active.copy(letterSpacing = it)) }
        LabeledSlider("Line Spacing", active.lineHeightMultiplier, 0.9f..2.2f) { onUpdateText(active.copy(lineHeightMultiplier = it)) }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          listOf("LEFT", "CENTER", "RIGHT").forEach { align ->
            FilterChip(
              selected = active.alignment == align,
              onClick = { onUpdateText(active.copy(alignment = align)) },
              label = { Text(align) }
            )
          }
          FilterChip(
            selected = active.isSubtitleMode,
            onClick = { onUpdateText(active.copy(isSubtitleMode = !active.isSubtitleMode)) },
            label = { Text("Subtitles") }
          )
          FilterChip(
            selected = active.isKaraokeMode,
            onClick = { onUpdateText(active.copy(isKaraokeMode = !active.isKaraokeMode)) },
            label = { Text("Karaoke") }
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = {
            onSavePreset("Text: ${active.text.take(14)}", "${active.styleId}|${active.fontId}|${active.animationId}")
          }) { Text("Save Preset (${customPresets.size})") }
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun FilterLibraryPanel(
  colorGrade: ColorGradeConfig,
  membershipTier: MembershipTier,
  favoriteIds: Set<String>,
  onUpdateGrade: ((ColorGradeConfig) -> ColorGradeConfig) -> Unit,
  onToggleFavorite: (String, String) -> Unit,
  onSaveCustomFilter: (String, String) -> Unit,
  onOpenProUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  var selectedCategory by remember { mutableStateOf("All") }
  val filtered = remember(selectedCategory) {
    if (selectedCategory == "All") EffectCatalogs.filters
    else EffectCatalogs.filters.filter { it.category == selectedCategory }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader(
      title = "Filter Library (12 Categories)",
      onClose = onClose,
      trailing = {
        TextButton(onClick = {
          onSaveCustomFilter("Filter ${colorGrade.filterId}", "${colorGrade.filterId}:${colorGrade.filterIntensity}")
        }) { Text("Save Custom") }
      }
    )
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf("All") + EffectCatalogs.filterCategories) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat) }
          )
        }
      }
      Spacer(Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filtered, key = { it.id }) { f ->
          val unlocked = f.tier == PlanGate.FREE ||
            (f.tier == PlanGate.PRO && membershipTier != MembershipTier.FREE) ||
            membershipTier == MembershipTier.PRO_MAX
          val sel = colorGrade.filterId == f.id
          val fav = favoriteIds.contains(f.id)
          Surface(
            color = if (sel) VexoraPurple.copy(alpha = 0.35f) else Color(0xFF1D1D30),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .width(130.dp)
              .border(1.dp, if (sel) VexoraElectricBlue else Color(0xFF333352), RoundedCornerShape(12.dp))
              .clickable {
                if (unlocked) onUpdateGrade { it.copy(filterId = f.id) } else onOpenProUpgrade()
              }
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.category, style = MaterialTheme.typography.labelSmall, color = VexoraElectricBlue, modifier = Modifier.weight(1f))
                GateBadge(f.tier, unlocked)
                Icon(
                  if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                  contentDescription = "Favorite ${f.name}",
                  tint = if (fav) Color(0xFFEC4899) else Color.White.copy(alpha = 0.6f),
                  modifier = Modifier
                    .size(16.dp)
                    .clickable { onToggleFavorite(f.id, f.name) }
                )
              }
              Spacer(Modifier.height(4.dp))
              Text(f.name, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
          }
        }
      }
      LabeledSlider("Filter Intensity", colorGrade.filterIntensity, 0f..1f) { v ->
        onUpdateGrade { it.copy(filterIntensity = v) }
      }
    }
  }
}

@Composable
fun TransitionPanel(
  clip: VideoClip?,
  membershipTier: MembershipTier,
  onApplyTransition: (TransitionConfig) -> Unit,
  onOpenProUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader("Transitions", onClose)
    if (clip == null) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Select a clip on the timeline.", color = Color.White.copy(alpha = 0.7f))
      }
      return
    }
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EffectCatalogs.transitions, key = { it.id }) { tr ->
          val unlocked = tr.tier == PlanGate.FREE ||
            (tr.tier == PlanGate.PRO && membershipTier != MembershipTier.FREE) ||
            membershipTier == MembershipTier.PRO_MAX
          val sel = clip.transitionIn.id == tr.id
          FilterChip(
            selected = sel,
            onClick = {
              if (!unlocked) onOpenProUpgrade()
              else onApplyTransition(clip.transitionIn.copy(id = tr.id, name = tr.name))
            },
            label = { Text(tr.name) },
            trailingIcon = { GateBadge(tr.tier, unlocked) }
          )
        }
      }
      Spacer(Modifier.height(6.dp))
      LabeledSlider("Duration (s)", clip.transitionIn.durationMs / 1000f, 0.2f..2.5f) { sec ->
        onApplyTransition(clip.transitionIn.copy(durationMs = (sec * 1000L).toLong()))
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("LEFT", "RIGHT", "UP", "DOWN", "IN", "OUT").forEach { dir ->
          FilterChip(
            selected = clip.transitionIn.direction == dir,
            onClick = { onApplyTransition(clip.transitionIn.copy(direction = dir)) },
            label = { Text(dir) }
          )
        }
      }
    }
  }
}

@Composable
fun AdvancedToolsPanel(
  advanced: OverlayAdvancedConfig,
  onUpdate: ((OverlayAdvancedConfig) -> OverlayAdvancedConfig) -> Unit,
  onClose: () -> Unit
) {
  val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) onUpdate { it.copy(pipUriString = uri.toString()) }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader("Advanced Editing & Compositing", onClose)
    Column(
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Chroma Key / Green Screen", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Switch(checked = advanced.chromaKeyEnabled, onCheckedChange = { v -> onUpdate { it.copy(chromaKeyEnabled = v) } })
      }
      if (advanced.chromaKeyEnabled) {
        LabeledSlider("Sensitivity", advanced.chromaSensitivity, 0.05f..1f) { v -> onUpdate { it.copy(chromaSensitivity = v) } }
        LabeledSlider("Spill Suppress", advanced.chromaSpillSuppression, 0f..1f) { v -> onUpdate { it.copy(chromaSpillSuppression = v) } }
      }

      Text("Masking Shape", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf("NONE", "CIRCLE", "RECTANGLE", "LINEAR", "STAR")) { shape ->
          FilterChip(
            selected = advanced.maskShape == shape,
            onClick = { onUpdate { it.copy(maskShape = shape) } },
            label = { Text(shape) }
          )
        }
      }
      if (advanced.maskShape != "NONE") {
        LabeledSlider("Mask Feather", advanced.maskFeather, 0f..1f) { v -> onUpdate { it.copy(maskFeather = v) } }
      }

      Text("Picture in Picture & Blend", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
          pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        }) { Text(if (advanced.pipUriString == null) "Pick PiP Media" else "Change PiP") }
        if (advanced.pipUriString != null) {
          OutlinedButton(onClick = { onUpdate { it.copy(pipUriString = null) } }) { Text("Clear PiP") }
        }
      }
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(BlendModeOption.entries) { bm ->
          FilterChip(
            selected = advanced.pipBlendMode == bm.name,
            onClick = { onUpdate { it.copy(pipBlendMode = bm.name) } },
            label = { Text(bm.label) }
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Video Stabilization", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Switch(checked = advanced.stabilizationEnabled, onCheckedChange = { v -> onUpdate { it.copy(stabilizationEnabled = v) } })
      }
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Motion Tracking Anchor", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Switch(checked = advanced.motionTrackingEnabled, onCheckedChange = { v -> onUpdate { it.copy(motionTrackingEnabled = v) } })
      }

      Text("Background Replacement", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf("NONE", "BLUR", "DARK_STUDIO", "CYBER_GRID")) { mode ->
          FilterChip(
            selected = advanced.bgReplacementMode == mode,
            onClick = { onUpdate { it.copy(bgReplacementMode = mode) } },
            label = { Text(mode) }
          )
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun AudioStudioPanel(
  audioTracks: List<AudioTrackItem>,
  selectedTrack: AudioTrackItem?,
  clipMuted: Boolean,
  clipVolume: Float,
  membershipTier: MembershipTier,
  onToggleClipMute: () -> Unit,
  onSetClipVolume: (Float) -> Unit,
  onAddMusic: (Uri, String) -> Unit,
  onAddSfx: (SfxCatalogItem) -> Unit,
  onAddVoiceover: (String) -> Unit,
  onUpdateTrack: (AudioTrackItem) -> Unit,
  onSplitTrack: () -> Unit,
  onRemoveTrack: (String) -> Unit,
  onSelectTrack: (String) -> Unit,
  onOpenProUpgrade: () -> Unit,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val recorder = remember(context) { VoiceRecorderController(context) }
  var isRecording by remember { mutableStateOf(false) }
  var micDenied by remember { mutableStateOf(false) }

  val sfxPlayer = remember(context) { ExoPlayer.Builder(context).build() }
  DisposableEffect(sfxPlayer, recorder) {
    onDispose {
      sfxPlayer.release()
      recorder.stopRecording()
    }
  }

  val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) onAddMusic(uri, uri.lastPathSegment ?: "Imported Music")
  }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      micDenied = false
      if (recorder.startRecording().isSuccess) isRecording = true
    } else {
      micDenied = true
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader(
      title = "Professional Audio Studio",
      onClose = onClose,
      trailing = {
        if (selectedTrack != null) {
          TextButton(onClick = onSplitTrack) { Text("Split") }
          TextButton(onClick = { onRemoveTrack(selectedTrack.id) }) { Text("Delete", color = VexoraError) }
        }
      }
    )

    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp)
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { musicPicker.launch(arrayOf("audio/*")) }) {
          Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Import Music")
        }
        Button(
          onClick = {
            if (isRecording) {
              val file = recorder.stopRecording()
              isRecording = false
              if (file != null) onAddVoiceover(file.absolutePath)
            } else {
              val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
              if (hasPerm) {
                if (recorder.startRecording().isSuccess) isRecording = true
              } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isRecording) VexoraError else VexoraPurple
          )
        ) {
          Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = "Voice Record", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(if (isRecording) "Stop Voice" else "Record Voice")
        }
      }

      if (micDenied) {
        Text(
          "Microphone permission is required to record voiceovers.",
          color = VexoraError,
          style = MaterialTheme.typography.labelSmall
        )
      }

      // Clip audio controls
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Video Audio", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onToggleClipMute) { Text(if (clipMuted) "Unmute Clip" else "Mute Clip") }
      }
      LabeledSlider("Clip Vol", clipVolume, 0f..1.5f, onSetClipVolume)

      // Synthesized Real WAV Sound Effects Library
      Text("Sound Effects Library (Real Audio)", style = MaterialTheme.typography.labelMedium, color = VexoraElectricBlue)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EffectCatalogs.sfxLibrary, key = { it.id }) { sfx ->
          val unlocked = sfx.tier == PlanGate.FREE || membershipTier != MembershipTier.FREE
          Surface(
            color = Color(0xFF1D1D30),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .border(1.dp, VexoraPurple.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
              .clickable {
                if (!unlocked) {
                  onOpenProUpgrade()
                } else {
                  scope.launch {
                    val wav = AudioStudioEngine.generateSfxWavFile(context, sfx)
                    sfxPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(wav)))
                    sfxPlayer.prepare()
                    sfxPlayer.play()
                  }
                  onAddSfx(sfx)
                }
              }
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = null, tint = VexoraElectricBlue, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(sfx.name, color = Color.White, style = MaterialTheme.typography.labelMedium)
              Spacer(Modifier.width(4.dp))
              GateBadge(sfx.tier, unlocked)
            }
          }
        }
      }

      if (selectedTrack != null) {
        Text("Track Controls: ${selectedTrack.title}", color = VexoraElectricBlue, style = MaterialTheme.typography.labelMedium)
        LabeledSlider("Volume", selectedTrack.volume, 0f..1.5f) { onUpdateTrack(selectedTrack.copy(volume = it)) }
        LabeledSlider("Fade In (s)", selectedTrack.fadeInMs / 1000f, 0f..3f) {
          onUpdateTrack(selectedTrack.copy(fadeInMs = (it * 1000L).toLong()))
        }
        LabeledSlider("Fade Out (s)", selectedTrack.fadeOutMs / 1000f, 0f..3f) {
          onUpdateTrack(selectedTrack.copy(fadeOutMs = (it * 1000L).toLong()))
        }
        LabeledSlider("EQ Low (dB)", selectedTrack.eqLowDb, -12f..12f) { onUpdateTrack(selectedTrack.copy(eqLowDb = it)) }
        LabeledSlider("EQ Mid (dB)", selectedTrack.eqMidDb, -12f..12f) { onUpdateTrack(selectedTrack.copy(eqMidDb = it)) }
        LabeledSlider("EQ High (dB)", selectedTrack.eqHighDb, -12f..12f) { onUpdateTrack(selectedTrack.copy(eqHighDb = it)) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Text("Noise Reduction", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
          Switch(checked = selectedTrack.noiseReduction, onCheckedChange = { onUpdateTrack(selectedTrack.copy(noiseReduction = it)) })
        }
        OutlinedButton(onClick = {
          val marker = selectedTrack.startOffsetMs + 1000L * (selectedTrack.beatMarkersMs.size + 1)
          onUpdateTrack(selectedTrack.copy(beatMarkersMs = selectedTrack.beatMarkersMs + marker))
        }) {
          Text("+ Add Beat Marker (${selectedTrack.beatMarkersMs.size})")
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun RatioPanel(
  currentRatio: String,
  onSelectRatio: (String) -> Unit,
  onClose: () -> Unit
) {
  Column(modifier = Modifier.fillMaxSize()) {
    SheetHeader("Canvas Aspect Ratio", onClose)
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
    ) {
      AspectRatioOption.entries.forEach { opt ->
        val sel = opt.label == currentRatio
        Surface(
          color = if (sel) VexoraPurple.copy(alpha = 0.35f) else Color(0xFF1D1D30),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .border(1.5.dp, if (sel) VexoraElectricBlue else Color(0xFF333352), RoundedCornerShape(14.dp))
            .clickable { onSelectRatio(opt.label) }
            .padding(vertical = 18.dp)
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(opt.label, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
              when (opt) {
                AspectRatioOption.RATIO_9_16 -> "Reels / TikTok"
                AspectRatioOption.RATIO_16_9 -> "YouTube HD"
                AspectRatioOption.RATIO_1_1 -> "Square"
                AspectRatioOption.RATIO_4_5 -> "Portrait"
              },
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.7f)
            )
          }
        }
      }
    }
  }
}

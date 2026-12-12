package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.i18n.AppStrings
import com.example.engine.Media3EffectsBuilder
import com.example.model.AspectRatioOption
import com.example.model.EffectCatalogs
import com.example.model.MembershipTier
import com.example.model.TextLayerItem
import com.example.model.VfxLayerItem
import com.example.model.VideoClip
import com.example.model.VideoProject
import com.example.ui.components.VexoraPrimaryBrush
import com.example.ui.components.formatTimecode
import com.example.ui.theme.BebasNeueFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NotoDevanagariFamily
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.PacificoFamily
import com.example.ui.theme.PlayfairFamily
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraObsidian
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private data class DockTool(
  val tab: EditorToolTab,
  val label: String,
  val icon: ImageVector
)

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
  strings: AppStrings,
  studioVm: StudioViewModel,
  membershipTier: MembershipTier,
  lowResProxyEnabled: Boolean,
  onNavigateBack: () -> Unit,
  onOpenExport: () -> Unit,
  onOpenProUpgrade: () -> Unit,
  onOpenGeminiAssistant: () -> Unit
) {
  val activeTab by studioVm.activeToolTab.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val project by studioVm.project.collectAsStateWithLifecycle()
  val selectedClipId by studioVm.selectedClipId.collectAsStateWithLifecycle()
  val selectedVfxId by studioVm.selectedVfxId.collectAsStateWithLifecycle()
  val selectedTextId by studioVm.selectedTextId.collectAsStateWithLifecycle()
  val selectedAudioId by studioVm.selectedAudioId.collectAsStateWithLifecycle()
  val playheadMs by studioVm.playheadMs.collectAsStateWithLifecycle()
  val isPlaying by studioVm.isPlaying.collectAsStateWithLifecycle()
  val timelineZoom by studioVm.timelineZoom.collectAsStateWithLifecycle()
  val beforeAfterSplit by studioVm.beforeAfterSplit.collectAsStateWithLifecycle()
  val canUndo by studioVm.canUndo.collectAsStateWithLifecycle()
  val canRedo by studioVm.canRedo.collectAsStateWithLifecycle()
  val hasClipboard by studioVm.hasClipboard.collectAsStateWithLifecycle()
  val favorites by studioVm.localFavorites.collectAsStateWithLifecycle()
  val customPresets by studioVm.customPresets.collectAsStateWithLifecycle()
  val banner by studioVm.statusBanner.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(banner) {
    val msg = banner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      studioVm.clearBanner()
    }
  }

  var showRenameDialog by remember { mutableStateOf(false) }
  var renameText by remember(project.title) { mutableStateOf(project.title) }

  val addClipPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
  ) { uris ->
    if (uris.isNotEmpty()) {
      studioVm.importMediaIntoCurrentProject(context, uris)
    }
  }

  val activeClip: VideoClip? = remember(project.clips, selectedClipId) {
    project.clips.find { it.id == selectedClipId } ?: project.clips.firstOrNull()
  }

  var playerErrorText by remember(activeClip?.id) { mutableStateOf<String?>(null) }
  var bypassGpuEffects by remember(activeClip?.id) { mutableStateOf(false) }
  var retryNonce by remember { mutableStateOf(0) }

  // Real ExoPlayer instance tuned with decoder fallback + fast-start LoadControl for lag-free playback
  val exoPlayer = remember(context) {
    val renderersFactory = DefaultRenderersFactory(context)
      .setEnableDecoderFallback(true)
    val loadControl = DefaultLoadControl.Builder()
      .setBufferDurationsMs(1500, 6000, 300, 600)
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()
    ExoPlayer.Builder(context, renderersFactory)
      .setLoadControl(loadControl)
      .build()
      .apply {
        repeatMode = Player.REPEAT_MODE_ONE
      }
  }

  BackHandler {
    if (activeTab != EditorToolTab.NONE) {
      studioVm.setActiveToolTab(EditorToolTab.NONE)
    } else {
      exoPlayer.pause()
      studioVm.setIsPlaying(false)
      onNavigateBack()
    }
  }

  DisposableEffect(exoPlayer) {
    val listener = object : Player.Listener {
      override fun onPlayerError(error: PlaybackException) {
        if (!bypassGpuEffects) {
          bypassGpuEffects = true
        } else {
          playerErrorText = error.localizedMessage ?: "Unable to decode clip on this device."
          studioVm.setIsPlaying(false)
        }
      }

      override fun onRenderedFirstFrame() {
        playerErrorText = null
      }
    }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  DisposableEffect(lifecycleOwner, exoPlayer) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
        exoPlayer.pause()
        studioVm.setIsPlaying(false)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  // Sync ExoPlayer media item & Media3 video effects when active clip / grade / proxy changes
  LaunchedEffect(
    activeClip?.id,
    activeClip?.uriString,
    activeClip?.trimStartMs,
    activeClip?.trimEndMs,
    activeClip?.rotationDegrees,
    activeClip?.cropRect,
    activeClip?.speed,
    activeClip?.audioMuted,
    activeClip?.audioVolume,
    project.colorGrade,
    beforeAfterSplit,
    lowResProxyEnabled,
    bypassGpuEffects,
    retryNonce
  ) {
    val clip = activeClip
    if (clip != null && !clip.isImage) {
      try {
        playerErrorText = null
        val mediaItem = MediaItem.Builder()
          .setUri(Uri.parse(clip.uriString))
          .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
              .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
              .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
              .build()
          )
          .build()
        val effects = if (beforeAfterSplit || bypassGpuEffects) {
          emptyList()
        } else {
          Media3EffectsBuilder.buildClipVideoEffects(
            clip = clip,
            project = project,
            includeOverlays = false,
            membershipTier = membershipTier,
            targetHeight = if (lowResProxyEnabled) 480 else null
          )
        }
        try {
          exoPlayer.setVideoEffects(effects)
        } catch (_: Throwable) {
          try {
            exoPlayer.setVideoEffects(emptyList())
          } catch (_: Throwable) {
          }
        }
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.setPlaybackSpeed(clip.speed.coerceIn(0.25f, 8f))
        exoPlayer.volume = if (clip.audioMuted) 0f else clip.audioVolume.coerceIn(0f, 1f)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = isPlaying
      } catch (t: Throwable) {
        playerErrorText = t.localizedMessage ?: "Unable to load selected video clip."
        studioVm.setIsPlaying(false)
      }
    } else {
      playerErrorText = null
      exoPlayer.stop()
    }
  }

  // Sync play/pause & playhead progression
  LaunchedEffect(isPlaying, activeClip?.id) {
    if (activeClip != null && !activeClip.isImage) {
      exoPlayer.playWhenReady = isPlaying
    }
    while (isPlaying) {
      delay(80L)
      if (activeClip != null && !activeClip.isImage) {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        studioVm.setPlayheadMs(pos)
      } else {
        val next = (playheadMs + 80L) % project.totalDurationMs.coerceAtLeast(1000L)
        studioVm.setPlayheadMs(next)
      }
    }
  }

  val dockTools = remember(strings) {
    listOf(
      DockTool(EditorToolTab.EDIT, strings.edit, Icons.Default.ContentCut),
      DockTool(EditorToolTab.AUDIO, strings.audio, Icons.Default.MusicNote),
      DockTool(EditorToolTab.TEXT, strings.text, Icons.Default.TextFields),
      DockTool(EditorToolTab.VFX, strings.vfx, Icons.Default.Bolt),
      DockTool(EditorToolTab.LUTS, strings.luts, Icons.Default.ColorLens),
      DockTool(EditorToolTab.FILTERS, strings.filters, Icons.Default.FilterVintage),
      DockTool(EditorToolTab.TRANSITIONS, strings.transitions, Icons.Default.SwapHoriz),
      DockTool(EditorToolTab.ADVANCED, strings.advanced, Icons.Default.Layers),
      DockTool(EditorToolTab.RATIO, strings.ratio, Icons.Default.AspectRatio)
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(VexoraObsidian)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Toolbar matching attached reference
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp)
      ) {
        IconButton(
          onClick = {
            exoPlayer.pause()
            studioVm.setIsPlaying(false)
            onNavigateBack()
          },
          modifier = Modifier.testTag("editor_back_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Text(
          text = project.title,
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .clickable {
              renameText = project.title
              showRenameDialog = true
            }
            .padding(horizontal = 4.dp)
        )
        IconButton(
          onClick = { studioVm.undo() },
          enabled = canUndo,
          modifier = Modifier.testTag("editor_undo_button")
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Undo,
            contentDescription = "Undo",
            tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.3f)
          )
        }
        IconButton(
          onClick = { studioVm.redo() },
          enabled = canRedo,
          modifier = Modifier.testTag("editor_redo_button")
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Redo,
            contentDescription = "Redo",
            tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.3f)
          )
        }
        IconButton(
          onClick = onOpenGeminiAssistant,
          modifier = Modifier.testTag("editor_gemini_button")
        ) {
          Icon(
            Icons.Default.AutoAwesome,
            contentDescription = "Gemini Studio Assistant",
            tint = VexoraElectricBlue
          )
        }
        Surface(
          color = Color(0xFF1A1A28),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .clickable { onOpenExport() }
            .padding(end = 6.dp)
        ) {
          Text(
            text = if (lowResProxyEnabled) "PROXY" else "HD",
            style = MaterialTheme.typography.labelSmall,
            color = VexoraElectricBlue,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VexoraPrimaryBrush)
            .clickable { onOpenExport() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("editor_export_button")
        ) {
          Text(
            text = strings.export,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold
          )
        }
      }

      // Preview Viewport (BoxWithConstraints guarantees valid positive dimensions on all screens & orientations)
      BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxWidth()
          .weight(if (activeTab == EditorToolTab.NONE) 1.0f else 0.72f)
          .padding(horizontal = 14.dp, vertical = 4.dp)
      ) {
        val ratioObj = AspectRatioOption.entries.find { it.label == project.aspectRatio } ?: AspectRatioOption.RATIO_9_16
        val targetRatio = (ratioObj.ratioWidth / ratioObj.ratioHeight).coerceAtLeast(0.1f)
        val availW = maxWidth.coerceAtLeast(64.dp)
        val availH = maxHeight.coerceAtLeast(64.dp)
        val containerRatio = availW.value / availH.value
        val (boxW, boxH) = if (targetRatio > containerRatio) {
          availW to (availW / targetRatio)
        } else {
          (availH * targetRatio) to availH
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(width = boxW, height = boxH)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E0E18))
            .border(1.dp, VexoraPurple.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
        ) {
          if (activeClip == null) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .clickable {
                  addClipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                .padding(16.dp)
            ) {
              Icon(Icons.Default.Add, contentDescription = "Import media", tint = VexoraElectricBlue, modifier = Modifier.size(40.dp))
              Spacer(Modifier.height(6.dp))
              Text("Tap to Import Video / Photo", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
          } else {
            val previewColorFilter = remember(project.colorGrade, beforeAfterSplit) {
              if (beforeAfterSplit) null else buildComposeColorFilter(project)
            }
            if (activeClip.isImage) {
              AsyncImage(
                model = activeClip.uriString,
                contentDescription = activeClip.displayName,
                contentScale = ContentScale.Crop,
                colorFilter = previewColorFilter,
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer {
                    rotationZ = activeClip.rotationDegrees
                  }
              )
            } else {
              AndroidView(
                factory = { ctx ->
                  PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setKeepContentOnPlayerReset(true)
                    setShutterBackgroundColor(android.graphics.Color.parseColor("#0E0E18"))
                    layoutParams = FrameLayout.LayoutParams(
                      ViewGroup.LayoutParams.MATCH_PARENT,
                      ViewGroup.LayoutParams.MATCH_PARENT
                    )
                  }
                },
                modifier = Modifier.fillMaxSize()
              )
            }

            if (playerErrorText != null) {
              Surface(
                color = Color(0xCC1B1228),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .align(Alignment.Center)
                  .padding(16.dp)
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.padding(14.dp)
                ) {
                  Text(
                    text = playerErrorText ?: "Playback error",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                  )
                  Spacer(Modifier.height(6.dp))
                  TextButton(onClick = { retryNonce++ }) {
                    Text("Retry Playback", color = VexoraElectricBlue)
                  }
                }
              }
            }

            // Vignette & Chroma Key / Mask indicator overlay
            if (!beforeAfterSplit && project.colorGrade.vignette > 0.02f) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.radialGradient(
                      colors = listOf(Color.Transparent, Color.Black.copy(alpha = project.colorGrade.vignette * 0.78f))
                    )
                  )
              )
            }

            // Live VFX Canvas Overlay
            LiveVfxOverlayCanvas(
              vfxLayers = project.vfxLayers,
              playheadMs = playheadMs,
              isPlaying = isPlaying
            )

            // Live Text Overlays
            project.textLayers.forEach { layer ->
              if (playheadMs in layer.startMs..layer.endMs || project.clips.isEmpty()) {
                LiveTextLayerOverlay(
                  layer = layer,
                  playheadMs = playheadMs
                )
              }
            }

            // PiP Preview Badge if enabled
            if (project.advancedOverlay.pipUriString != null) {
              AsyncImage(
                model = project.advancedOverlay.pipUriString,
                contentDescription = "Picture in Picture Overlay",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(10.dp)
                  .size(72.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.5.dp, VexoraElectricBlue, RoundedCornerShape(10.dp))
              )
            }

            // Before/After badge
            if (beforeAfterSplit) {
              Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(8.dp)
              ) {
                Text(
                  "BEFORE (ORIGINAL)",
                  color = VexoraElectricBlue,
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
          }
        }
      }

      // Playback Transport Controls
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 4.dp)
      ) {
        Text(
          text = "${formatTimecode(playheadMs)} / ${formatTimecode(project.totalDurationMs)}",
          style = MaterialTheme.typography.labelMedium,
          color = Color.White.copy(alpha = 0.88f)
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { studioVm.stepFrame(forward = false) },
            modifier = Modifier.size(38.dp)
          ) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Frame", tint = Color.White)
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(VexoraPurple)
              .clickable { studioVm.setIsPlaying(!isPlaying) }
              .testTag("editor_play_pause_button")
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color.White
            )
          }
          IconButton(
            onClick = { studioVm.stepFrame(forward = true) },
            modifier = Modifier.size(38.dp)
          ) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Next Frame", tint = Color.White)
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { studioVm.toggleBeforeAfterSplit() },
            modifier = Modifier.size(36.dp)
          ) {
            Icon(
              Icons.Default.Compare,
              contentDescription = "Before/After Preview",
              tint = if (beforeAfterSplit) VexoraElectricBlue else Color.White.copy(alpha = 0.7f)
            )
          }
          IconButton(
            onClick = { studioVm.adjustTimelineZoom(-0.25f) },
            modifier = Modifier.size(36.dp)
          ) {
            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out Timeline", tint = Color.White.copy(alpha = 0.8f))
          }
          IconButton(
            onClick = { studioVm.adjustTimelineZoom(0.25f) },
            modifier = Modifier.size(36.dp)
          ) {
            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In Timeline", tint = Color.White.copy(alpha = 0.8f))
          }
        }
      }

      // Multi-Track Interactive Timeline
      if (activeTab == EditorToolTab.NONE || activeTab == EditorToolTab.EDIT || activeTab == EditorToolTab.AUDIO) {
        MultiLayerTimelineView(
          project = project,
          selectedClipId = selectedClipId,
          selectedVfxId = selectedVfxId,
          selectedTextId = selectedTextId,
          selectedAudioId = selectedAudioId,
          timelineZoom = timelineZoom,
          playheadMs = playheadMs,
          onSelectClip = { studioVm.selectClip(it) },
          onSelectVfx = {
            studioVm.selectVfx(it)
            studioVm.setActiveToolTab(EditorToolTab.VFX)
          },
          onSelectText = {
            studioVm.selectText(it)
            studioVm.setActiveToolTab(EditorToolTab.TEXT)
          },
          onSelectAudio = {
            studioVm.selectAudio(it)
            studioVm.setActiveToolTab(EditorToolTab.AUDIO)
          },
          onToggleMuteActive = { studioVm.toggleSelectedClipMute() },
          onAddClipClick = {
            addClipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
          }
        )
      }

      // Expandable Active Tool Studio Sheet
      AnimatedVisibility(visible = activeTab != EditorToolTab.NONE) {
        Surface(
          color = Color(0xFF12121D),
          shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(290.dp)
            .border(1.dp, Color(0xFF2E2E48), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
        ) {
          when (activeTab) {
            EditorToolTab.EDIT -> EditClipPanel(
              clip = activeClip,
              hasClipboard = hasClipboard,
              onSplit = { studioVm.splitSelectedClipAtPlayhead() },
              onTrim = { s, e -> studioVm.trimSelectedClip(s, e) },
              onDelete = { studioVm.deleteSelectedClip() },
              onMerge = { studioVm.mergeSelectedWithNext() },
              onCopy = { studioVm.copySelectedClip() },
              onPaste = { studioVm.pasteClipboardClip() },
              onRotate = { studioVm.rotateSelectedClip(90f) },
              onCrop = { studioVm.updateSelectedClipCrop(it) },
              onReverse = { studioVm.toggleReverseSelectedClip() },
              onFreeze = { studioVm.addFreezeFrameFromSelectedClip() },
              onSpeed = { studioVm.setSelectedClipSpeed(it) },
              onSpeedRamp = { studioVm.setSelectedClipSpeedRamp(it) },
              onAddKeyframe = { studioVm.addKeyframeToSelectedClip(it) },
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.VFX -> VfxLibraryPanel(
              selectedVfx = project.vfxLayers.find { it.id == selectedVfxId } ?: project.vfxLayers.lastOrNull(),
              membershipTier = membershipTier,
              favoriteIds = favorites.filter { it.itemType == "VFX" }.map { it.itemId }.toSet(),
              onAddVfx = { studioVm.addVfxLayer(it) },
              onUpdateVfx = { studioVm.updateVfxLayer(it) },
              onRemoveVfx = { studioVm.removeVfxLayer(it) },
              onToggleFavorite = { item -> studioVm.toggleFavorite("VFX", item.id, item.name) },
              onOpenProUpgrade = onOpenProUpgrade,
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.LUTS -> LutLibraryPanel(
              colorGrade = project.colorGrade,
              membershipTier = membershipTier,
              favoriteIds = favorites.filter { it.itemType == "LUT" }.map { it.itemId }.toSet(),
              beforeAfterSplit = beforeAfterSplit,
              onToggleBeforeAfter = { studioVm.toggleBeforeAfterSplit() },
              onUpdateGrade = { studioVm.updateColorGrade(it) },
              onResetGrade = { studioVm.resetColorGrade() },
              onToggleFavorite = { id, name -> studioVm.toggleFavorite("LUT", id, name) },
              onSaveCustomLut = { name, json -> studioVm.saveCustomPreset("LUT", name, json) },
              onShowBanner = { studioVm.showBanner(it) },
              onOpenProUpgrade = onOpenProUpgrade,
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.TEXT -> TextEditorPanel(
              selectedText = project.textLayers.find { it.id == selectedTextId } ?: project.textLayers.lastOrNull(),
              membershipTier = membershipTier,
              customPresets = customPresets.filter { it.presetType == "TEXT" },
              playheadMs = playheadMs,
              onAddText = { studioVm.addTextLayer(it) },
              onUpdateText = { studioVm.updateTextLayer(it) },
              onRemoveText = { studioVm.removeTextLayer(it) },
              onSavePreset = { name, json -> studioVm.saveCustomPreset("TEXT", name, json) },
              onOpenProUpgrade = onOpenProUpgrade,
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.FILTERS -> FilterLibraryPanel(
              colorGrade = project.colorGrade,
              membershipTier = membershipTier,
              favoriteIds = favorites.filter { it.itemType == "FILTER" }.map { it.itemId }.toSet(),
              onUpdateGrade = { studioVm.updateColorGrade(it) },
              onToggleFavorite = { id, name -> studioVm.toggleFavorite("FILTER", id, name) },
              onSaveCustomFilter = { name, json -> studioVm.saveCustomPreset("FILTER", name, json) },
              onOpenProUpgrade = onOpenProUpgrade,
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.TRANSITIONS -> TransitionPanel(
              clip = activeClip,
              membershipTier = membershipTier,
              onApplyTransition = { studioVm.setSelectedClipTransition(it) },
              onOpenProUpgrade = onOpenProUpgrade,
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.ADVANCED -> AdvancedToolsPanel(
              advanced = project.advancedOverlay,
              onUpdate = { studioVm.updateAdvancedOverlay(it) },
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.AUDIO -> AudioStudioPanel(
              audioTracks = project.audioTracks,
              selectedTrack = project.audioTracks.find { it.id == selectedAudioId } ?: project.audioTracks.lastOrNull(),
              clipMuted = activeClip?.audioMuted ?: false,
              clipVolume = activeClip?.audioVolume ?: 1f,
              membershipTier = membershipTier,
              onToggleClipMute = { studioVm.toggleSelectedClipMute() },
              onSetClipVolume = { studioVm.setSelectedClipVolume(it) },
              onAddMusic = { uri, title -> studioVm.addMusicTrack(context, uri, title) },
              onAddSfx = { sfx -> studioVm.addSynthesizedSfx(context, sfx) },
              onAddVoiceover = { path -> studioVm.addRecordedVoiceover(context, path) },
              onUpdateTrack = { studioVm.updateAudioTrack(it) },
              onSplitTrack = { studioVm.splitSelectedAudioAtPlayhead() },
              onRemoveTrack = { studioVm.removeAudioTrack(it) },
              onSelectTrack = { studioVm.selectAudio(it) },
              onOpenProUpgrade = onOpenProUpgrade,
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.RATIO -> RatioPanel(
              currentRatio = project.aspectRatio,
              onSelectRatio = { studioVm.setAspectRatio(it) },
              onClose = { studioVm.setActiveToolTab(EditorToolTab.NONE) }
            )
            EditorToolTab.NONE -> Unit
          }
        }
      }

      // Bottom Dock Toolbar
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .background(Color(0xFF0D0D17))
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 8.dp, vertical = 8.dp)
      ) {
        dockTools.forEach { tool ->
          val selected = activeTab == tool.tab
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(if (selected) VexoraPurple.copy(alpha = 0.25f) else Color.Transparent)
              .clickable { studioVm.setActiveToolTab(tool.tab) }
              .padding(horizontal = 12.dp, vertical = 6.dp)
              .testTag("dock_tool_${tool.tab.name.lowercase()}")
          ) {
            Icon(
              imageVector = tool.icon,
              contentDescription = tool.label,
              tint = if (selected) VexoraElectricBlue else Color.White.copy(alpha = 0.85f),
              modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
              text = tool.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) VexoraElectricBlue else Color.White.copy(alpha = 0.85f)
            )
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 72.dp)
    )
  }

  if (showRenameDialog) {
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      title = { Text("Rename Project") },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("Project Name") }
        )
      },
      confirmButton = {
        TextButton(onClick = {
          studioVm.renameProject(renameText)
          showRenameDialog = false
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun MultiLayerTimelineView(
  project: VideoProject,
  selectedClipId: String?,
  selectedVfxId: String?,
  selectedTextId: String?,
  selectedAudioId: String?,
  timelineZoom: Float,
  playheadMs: Long,
  onSelectClip: (String) -> Unit,
  onSelectVfx: (String) -> Unit,
  onSelectText: (String) -> Unit,
  onSelectAudio: (String) -> Unit,
  onToggleMuteActive: () -> Unit,
  onAddClipClick: () -> Unit
) {
  val activeMuted = project.clips.find { it.id == selectedClipId }?.audioMuted ?: false
  Column(
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier
      .fillMaxWidth()
      .background(Color(0xFF0E0E17))
      .padding(horizontal = 10.dp, vertical = 8.dp)
  ) {
    // Video Track Row
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onToggleMuteActive, modifier = Modifier.size(34.dp)) {
        Icon(
          imageVector = if (activeMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
          contentDescription = "Mute Video Track",
          tint = if (activeMuted) Color(0xFFEF4444) else Color.White.copy(alpha = 0.8f),
          modifier = Modifier.size(18.dp)
        )
      }
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = Modifier.weight(1f)
      ) {
        items(project.clips, key = { it.id }) { clip ->
          val isSel = clip.id == (selectedClipId ?: project.clips.firstOrNull()?.id)
          val widthDp = ((clip.effectiveDurationMs / 1000f) * 28f * timelineZoom).coerceIn(56f, 220f).dp
          Box(
            modifier = Modifier
              .width(widthDp)
              .height(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF1F1F32))
              .border(
                width = if (isSel) 2.dp else 1.dp,
                color = if (isSel) VexoraElectricBlue else Color(0xFF333352),
                shape = RoundedCornerShape(8.dp)
              )
              .clickable { onSelectClip(clip.id) }
          ) {
            AsyncImage(
              model = clip.uriString,
              contentDescription = clip.displayName,
              contentScale = ContentScale.Crop,
              alpha = 0.72f,
              modifier = Modifier.fillMaxSize()
            )
            Text(
              text = "${clip.displayName} • ${clip.speed}x",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .align(Alignment.BottomStart)
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
            )
          }
        }
        item {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0xFF232336))
              .border(1.dp, VexoraPurple.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
              .clickable(onClick = onAddClipClick)
              .testTag("timeline_add_clip_button")
          ) {
            Icon(Icons.Default.Add, contentDescription = "Add Clip", tint = Color.White)
          }
        }
      }
    }

    // VFX & Text Layer Strip
    if (project.vfxLayers.isNotEmpty() || project.textLayers.isNotEmpty()) {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 34.dp)
      ) {
        items(project.vfxLayers, key = { it.id }) { vfx ->
          Surface(
            color = if (vfx.id == selectedVfxId) VexoraElectricBlue.copy(alpha = 0.35f) else Color(0xFF1D283A),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
              .border(1.dp, VexoraElectricBlue.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
              .clickable { onSelectVfx(vfx.id) }
          ) {
            Text(
              text = "VFX: ${vfx.name}",
              style = MaterialTheme.typography.labelSmall,
              color = VexoraElectricBlue,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }
        items(project.textLayers, key = { it.id }) { txt ->
          Surface(
            color = if (txt.id == selectedTextId) VexoraPurple.copy(alpha = 0.45f) else Color(0xFF281D3A),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
              .border(1.dp, VexoraPurpleBright.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
              .clickable { onSelectText(txt.id) }
          ) {
            Text(
              text = "T: ${txt.text.take(16)}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }
      }
    }

    // Audio Waveform Track
    if (project.audioTracks.isNotEmpty()) {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 34.dp)
      ) {
        items(project.audioTracks, key = { it.id }) { track ->
          val sel = track.id == selectedAudioId
          Box(
            modifier = Modifier
              .width((160f * timelineZoom).coerceIn(120f, 300f).dp)
              .height(34.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (sel) Color(0xFF311B4E) else Color(0xFF1F1633))
              .border(1.dp, if (sel) VexoraElectricBlue else VexoraPurple, RoundedCornerShape(8.dp))
              .clickable { onSelectAudio(track.id) }
              .padding(horizontal = 6.dp, vertical = 4.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val bars = track.waveformSamples.ifEmpty { List(28) { 0.45f } }
              val step = size.width / bars.size
              bars.forEachIndexed { i, amp ->
                val h = (size.height * amp).coerceAtLeast(4f)
                drawRect(
                  color = VexoraPurpleBright.copy(alpha = 0.72f),
                  topLeft = Offset(i * step + 1f, (size.height - h) / 2f),
                  size = Size((step - 2f).coerceAtLeast(2f), h)
                )
              }
            }
            Text(
              text = "${track.trackType}: ${track.title}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.align(Alignment.CenterStart)
            )
          }
        }
      }
    }
  }
}

private fun buildComposeColorFilter(project: VideoProject): ColorFilter {
  val g = project.colorGrade
  val lut = EffectCatalogs.luts.find { it.id == g.lutId }
  val filter = EffectCatalogs.filters.find { it.id == g.filterId }
  val lw = if (lut != null && lut.id != "none") g.lutIntensity else 0f
  val fw = if (filter != null) g.filterIntensity else 0f

  val sat = (1f + g.saturation + (lut?.saturationBoost ?: 0f) * lw + (filter?.saturation ?: 0f) * fw).coerceIn(0f, 2.2f)
  val contrast = (1f + g.contrast + (lut?.contrastBoost ?: 0f) * lw + (filter?.contrast ?: 0f) * fw).coerceIn(0.4f, 2.2f)
  val brightness = ((g.brightness + g.exposure * 0.5f + (filter?.brightness ?: 0f) * fw) * 100f).coerceIn(-120f, 120f)
  val rGain = if (g.customCubeLutName != null) 1f + (g.customLutRedScale - 1f) * lw else 1f + ((lut?.redGain ?: 1f) - 1f) * lw
  val gGain = if (g.customCubeLutName != null) 1f + (g.customLutGreenScale - 1f) * lw else 1f + ((lut?.greenGain ?: 1f) - 1f) * lw
  val bGain = if (g.customCubeLutName != null) 1f + (g.customLutBlueScale - 1f) * lw else 1f + ((lut?.blueGain ?: 1f) - 1f) * lw

  val satMatrix = ColorMatrix().apply { setToSaturation(sat) }
  val t = (1f - contrast) * 128f + brightness
  val scaleMatrix = ColorMatrix(
    floatArrayOf(
      contrast * rGain, 0f, 0f, 0f, t,
      0f, contrast * gGain, 0f, 0f, t,
      0f, 0f, contrast * bGain, 0f, t,
      0f, 0f, 0f, 1f, 0f
    )
  )
  satMatrix.timesAssign(scaleMatrix)
  return ColorFilter.colorMatrix(satMatrix)
}

@Composable
private fun LiveVfxOverlayCanvas(
  vfxLayers: List<VfxLayerItem>,
  playheadMs: Long,
  isPlaying: Boolean
) {
  if (vfxLayers.isEmpty()) return
  val transition = rememberInfiniteTransition(label = "vfx_anim")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
    label = "vfx_phase"
  )

  Canvas(modifier = Modifier.fillMaxSize()) {
    val activePhase = if (isPlaying) phase else ((playheadMs % 1800L) / 1800f)
    vfxLayers.forEach { vfx ->
      val catalogItem = EffectCatalogs.vfxItems.find { it.id == vfx.effectId }
      val primary = Color(catalogItem?.primaryColorHex ?: 0xFF00D4FF).copy(alpha = (vfx.opacity * vfx.intensity).coerceIn(0.1f, 0.95f))
      val secondary = Color(catalogItem?.secondaryColorHex ?: 0xFF9D4EDD).copy(alpha = (vfx.opacity * 0.7f).coerceIn(0.1f, 0.85f))
      val cx = size.width * vfx.posX
      val cy = size.height * vfx.posY

      rotate(degrees = vfx.rotationDeg, pivot = Offset(cx, cy)) {
        when (vfx.category) {
          "ELECTRIC" -> {
            val bolt = Path().apply {
              moveTo(cx - 28f * vfx.scale, cy - 110f * vfx.scale)
              lineTo(cx + 12f * vfx.scale, cy - 20f * vfx.scale)
              lineTo(cx - 18f * vfx.scale, cy + 10f * vfx.scale)
              lineTo(cx + 26f * vfx.scale, cy + 115f * vfx.scale)
            }
            drawPath(bolt, color = primary, style = Stroke(width = 4f + 4f * vfx.intensity))
            drawCircle(
              color = secondary.copy(alpha = 0.25f * vfx.intensity),
              radius = (65f + 25f * sin(activePhase * 6.28f)) * vfx.scale,
              center = Offset(cx, cy),
              style = Stroke(width = 3f)
            )
          }
          "FIRE" -> {
            drawCircle(
              brush = Brush.radialGradient(listOf(primary, secondary, Color.Transparent), center = Offset(cx, cy)),
              radius = 95f * vfx.scale * (0.85f + 0.25f * activePhase),
              center = Offset(cx, cy)
            )
          }
          "DIGITAL" -> {
            for (i in 0..5) {
              val y = ((i * 0.17f + activePhase) % 1f) * size.height
              drawRect(
                color = if (i % 2 == 0) primary.copy(alpha = 0.35f) else secondary.copy(alpha = 0.35f),
                topLeft = Offset(0f, y),
                size = Size(size.width, 6f + 10f * vfx.intensity)
              )
            }
          }
          "WEATHER" -> {
            for (i in 0..18) {
              val x = ((i * 53f + activePhase * 120f) % size.width)
              val y = ((i * 97f + activePhase * size.height) % size.height)
              if (vfx.effectId.contains("snow")) {
                drawCircle(primary, radius = 4f * vfx.scale, center = Offset(x, y))
              } else {
                drawLine(primary, Offset(x, y), Offset(x - 10f, y + 26f), strokeWidth = 2.5f)
              }
            }
          }
          "ANIME" -> {
            for (i in 0 until 16) {
              val angle = (i / 16f) * 6.283f + activePhase * 0.4f
              val rIn = 70f * vfx.scale
              val rOut = size.maxDimension * 0.65f
              drawLine(
                color = primary.copy(alpha = 0.55f),
                start = Offset(cx + cos(angle) * rIn, cy + sin(angle) * rIn),
                end = Offset(cx + cos(angle) * rOut, cy + sin(angle) * rOut),
                strokeWidth = 3f
              )
            }
          }
          else -> {
            drawCircle(
              brush = Brush.radialGradient(listOf(primary.copy(alpha = 0.45f), Color.Transparent), center = Offset(cx, cy)),
              radius = 120f * vfx.scale,
              center = Offset(cx, cy)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LiveTextLayerOverlay(
  layer: TextLayerItem,
  playheadMs: Long
) {
  val fontFamily = when (layer.fontId) {
    "noto_devanagari" -> NotoDevanagariFamily
    "jetbrains_mono" -> JetBrainsMonoFamily
    "orbitron" -> OrbitronFamily
    "playfair" -> PlayfairFamily
    "bebas_neue" -> BebasNeueFamily
    "pacifico" -> PacificoFamily
    "plus_jakarta" -> PlusJakartaFamily
    else -> SpaceGroteskFamily
  }
  val bg = Color(layer.backgroundColorHex)
  val textColor = Color(layer.textColorHex)
  val animScale = if (layer.animationId == "pop" || layer.animationId == "zoom") {
    val t = ((playheadMs - layer.startMs).coerceAtLeast(0L) / 400f).coerceIn(0f, 1f)
    0.7f + 0.3f * t
  } else 1f

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp)
  ) {
    val align = when (layer.alignment) {
      "LEFT" -> Alignment.CenterStart
      "RIGHT" -> Alignment.CenterEnd
      else -> Alignment.Center
    }
    Box(
      modifier = Modifier
        .align(align)
        .graphicsLayer {
          scaleX = animScale
          scaleY = animScale
        }
        .clip(RoundedCornerShape(8.dp))
        .background(bg)
        .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
      val visibleText = if (layer.animationId == "typewriter") {
        val ratio = (((playheadMs - layer.startMs).coerceAtLeast(150L)) / 1200f).coerceIn(0.15f, 1f)
        layer.text.take((layer.text.length * ratio).toInt().coerceAtLeast(1))
      } else layer.text

      Text(
        text = visibleText,
        fontFamily = fontFamily,
        fontSize = layer.fontSizeSp.sp,
        letterSpacing = layer.letterSpacing.sp,
        color = if (textColor.alpha < 0.1f) Color(layer.strokeColorHex) else textColor,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

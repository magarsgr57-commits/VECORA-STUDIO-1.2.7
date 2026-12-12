package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AddToQueue
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.engine.DeviceVideoCapabilityDetector
import com.example.model.MembershipTier
import com.example.model.VideoProject
import com.example.ui.components.VexoraGradientButton
import com.example.ui.components.formatBytes
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraError
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import com.example.ui.theme.VexoraSuccess
import com.example.viewmodel.AiAspectRatioOption
import com.example.viewmodel.AiImageSizeOption
import com.example.viewmodel.AiPhotoModelOption
import com.example.viewmodel.AiPhotoUiState
import com.example.viewmodel.AiVideoUiState
import com.example.viewmodel.GeminiAssistantViewModel
import java.io.File

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProAiPhotoTab(
  assistantVm: GeminiAssistantViewModel,
  onAddPhotoToTimeline: (File, String) -> Unit
) {
  val context = LocalContext.current
  val photoState by assistantVm.photoUiState.collectAsStateWithLifecycle()

  var prompt by remember { mutableStateOf("") }
  var selectedModel by remember { mutableStateOf(AiPhotoModelOption.NANO_BANANA_2_1) }
  var selectedRatio by remember { mutableStateOf(AiAspectRatioOption.PORTRAIT_9_16) }
  var selectedSize by remember { mutableStateOf(AiImageSizeOption.SIZE_1K) }
  var sourceImageUri by remember { mutableStateOf<Uri?>(null) }

  val sourcePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) sourceImageUri = uri
  }

  val proPresets = remember {
    listOf(
      "Cyberpunk neon rain portrait with glowing purple rim light, 85mm lens",
      "Majestic Everest Himalayan peaks at golden hour, dramatic volumetric rays",
      "Anime samurai surrounded by electric blue lightning aura, dark studio",
      "Luxury futuristic sports car on wet Tokyo neon street, cinematic reflection"
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize()
  ) {
    item {
      Text(
        "Create cinema-grade AI photos or remix an existing reference photo with Nano Banana 2.1 & Nano Banana Pro.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }

    item {
      Text("AI Engine Model", style = MaterialTheme.typography.labelLarge)
      Spacer(Modifier.height(6.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AiPhotoModelOption.entries.forEach { opt ->
          FilterChip(
            selected = selectedModel == opt,
            onClick = { selectedModel = opt },
            label = { Text("${opt.label} • ${opt.subtitle}") },
            modifier = Modifier.testTag("ai_photo_model_${opt.name.lowercase()}")
          )
        }
      }
    }

    item {
      Text("Aspect Ratio & Output Resolution", style = MaterialTheme.typography.labelLarge)
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        AiAspectRatioOption.entries.forEach { ratio ->
          FilterChip(
            selected = selectedRatio == ratio,
            onClick = { selectedRatio = ratio },
            label = { Text(ratio.label) }
          )
        }
        AiImageSizeOption.entries.forEach { sz ->
          FilterChip(
            selected = selectedSize == sz,
            onClick = { selectedSize = sz },
            label = { Text(sz.label) }
          )
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(proPresets) { idea ->
          FilterChip(
            selected = prompt == idea,
            onClick = { prompt = idea },
            label = { Text(idea.take(36) + "...") }
          )
        }
      }
    }

    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedButton(
          onClick = {
            sourcePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          modifier = Modifier.testTag("ai_photo_pick_reference")
        ) {
          Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (sourceImageUri == null) "Reference Photo (Optional)" else "Change Reference")
        }
        sourceImageUri?.let { uri ->
          AsyncImage(
            model = uri,
            contentDescription = "Reference Photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(8.dp))
          )
          IconButton(onClick = { sourceImageUri = null }) {
            Icon(Icons.Default.Close, contentDescription = "Remove Reference")
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = prompt,
        onValueChange = { prompt = it },
        label = { Text("Describe your AI photo or edit instruction") },
        minLines = 3,
        maxLines = 5,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("ai_photo_prompt_input")
      )
    }

    item {
      val isBusy = photoState is AiPhotoUiState.Loading
      VexoraGradientButton(
        text = if (isBusy) "Synthesizing AI Photo..." else "Generate Pro AI Photo",
        enabled = !isBusy,
        testTag = "ai_photo_generate_button",
        onClick = {
          assistantVm.generateProPhoto(
            context = context,
            prompt = prompt,
            modelOption = selectedModel,
            aspectRatio = selectedRatio,
            imageSize = selectedSize,
            sourceImageUri = sourceImageUri
          )
        }
      )
    }

    when (val state = photoState) {
      is AiPhotoUiState.Loading -> {
        item {
          AiSynthesisShimmerCard(statusText = state.statusText, progressPercent = null)
        }
      }
      is AiPhotoUiState.Error -> {
        item {
          AiErrorBanner(message = state.message)
        }
      }
      is AiPhotoUiState.Success -> {
        val result = state.result
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.5.dp, VexoraElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(14.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VexoraElectricBlue)
                Spacer(Modifier.width(8.dp))
                Text(
                  "${result.modelLabel} • ${result.aspectRatio} • ${result.resolutionLabel}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold
                )
              }

              Image(
                bitmap = result.bitmap.asImageBitmap(),
                contentDescription = "AI Generated Pro Photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
              )

              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                OutlinedButton(
                  onClick = { assistantVm.saveGeneratedPhotoToGallery(context) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("ai_photo_save_gallery_button")
                ) {
                  Icon(
                    if (result.savedGalleryUri != null) Icons.Default.CheckCircle else Icons.Default.DownloadDone,
                    contentDescription = null,
                    tint = if (result.savedGalleryUri != null) VexoraSuccess else VexoraElectricBlue,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(if (result.savedGalleryUri != null) "Saved" else "Save Gallery")
                }

                Button(
                  onClick = { onAddPhotoToTimeline(result.file, "AI Photo") },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("ai_photo_add_timeline_button")
                ) {
                  Icon(Icons.Default.AddToQueue, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Add to Editor")
                }
              }
            }
          }
        }
      }
      AiPhotoUiState.Idle -> Unit
    }
  }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProAiVideoTab(
  assistantVm: GeminiAssistantViewModel,
  membershipTier: MembershipTier,
  onOpenGeneratedProject: (VideoProject) -> Unit
) {
  val context = LocalContext.current
  val videoState by assistantVm.videoUiState.collectAsStateWithLifecycle()
  val encoderProfile = remember { DeviceVideoCapabilityDetector.detectForCodec("H264") }

  var conceptPrompt by remember { mutableStateOf("") }
  var sceneCount by remember { mutableIntStateOf(3) }
  var selectedRatio by remember { mutableStateOf(AiAspectRatioOption.PORTRAIT_9_16) }
  var selectedModel by remember { mutableStateOf(AiPhotoModelOption.NANO_BANANA_2_1) }
  var selectedRes by remember {
    mutableStateOf(
      encoderProfile.supportedResolutions.find { it.id == "1080p" }?.id
        ?: encoderProfile.supportedResolutions.last().id
    )
  }
  var selectedFps by remember { mutableIntStateOf(30) }

  val videoIdeas = remember {
    listOf(
      "Neon cyberpunk futuristic biker racing through rainy Neo-Tokyo midnight streets",
      "Epic Himalayan sunrise expedition drone journey over snow peaks and prayer flags",
      "Dark anime shadow warrior awakening lightning energy in thunder storm"
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize()
  ) {
    item {
      Text(
        "AI Director plans your storyboard, synthesizes cinematic keyframes, applies LUT + VFX + captions, and renders a playable MP4 video.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(videoIdeas) { idea ->
          FilterChip(
            selected = conceptPrompt == idea,
            onClick = { conceptPrompt = idea },
            label = { Text(idea.take(36) + "...") }
          )
        }
      }
    }

    item {
      OutlinedTextField(
        value = conceptPrompt,
        onValueChange = { conceptPrompt = it },
        label = { Text("Describe your AI video story, vibe & scenes") },
        minLines = 3,
        maxLines = 5,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("ai_video_prompt_input")
      )
    }

    item {
      Text("Scenes & Aspect Ratio", style = MaterialTheme.typography.labelLarge)
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        listOf(3, 4, 5).forEach { count ->
          FilterChip(
            selected = sceneCount == count,
            onClick = { sceneCount = count },
            label = { Text("$count Scenes") }
          )
        }
        AiAspectRatioOption.entries.forEach { ratio ->
          FilterChip(
            selected = selectedRatio == ratio,
            onClick = { selectedRatio = ratio },
            label = { Text(ratio.label) }
          )
        }
      }
    }

    item {
      Text("Render Quality & AI Engine", style = MaterialTheme.typography.labelLarge)
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        AiPhotoModelOption.entries.forEach { opt ->
          FilterChip(
            selected = selectedModel == opt,
            onClick = { selectedModel = opt },
            label = { Text(opt.label) }
          )
        }
        encoderProfile.supportedResolutions.filter { it.id in listOf("720p", "1080p", "2K", "4K") }.forEach { cap ->
          FilterChip(
            selected = selectedRes == cap.id,
            onClick = {
              selectedRes = cap.id
              if (selectedFps > cap.maxSupportedFps) selectedFps = cap.maxSupportedFps
            },
            label = { Text(cap.id) }
          )
        }
        listOf(24, 30, 60).forEach { fps ->
          val resCap = encoderProfile.supportedResolutions.find { it.id == selectedRes }
          if (resCap == null || fps <= resCap.maxSupportedFps) {
            FilterChip(
              selected = selectedFps == fps,
              onClick = { selectedFps = fps },
              label = { Text("${fps}fps") }
            )
          }
        }
      }
    }

    item {
      val isBusy = videoState is AiVideoUiState.Loading
      VexoraGradientButton(
        text = if (isBusy) "Creating AI Video..." else "Create Pro AI Video (MP4)",
        enabled = !isBusy,
        testTag = "ai_video_generate_button",
        onClick = {
          assistantVm.generateProAiVideo(
            context = context,
            conceptPrompt = conceptPrompt,
            sceneCount = sceneCount,
            aspectRatio = selectedRatio,
            modelOption = selectedModel,
            resolution = selectedRes,
            fps = selectedFps,
            membershipTier = membershipTier
          )
        }
      )
    }

    when (val state = videoState) {
      is AiVideoUiState.Loading -> {
        item {
          AiSynthesisShimmerCard(
            statusText = state.stageLabel,
            progressPercent = state.progressPercent
          )
        }
      }
      is AiVideoUiState.Error -> {
        item {
          AiErrorBanner(message = state.message)
        }
      }
      is AiVideoUiState.Success -> {
        val bundle = state.bundle
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.5.dp, VexoraElectricBlue.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(14.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MovieCreation, contentDescription = null, tint = VexoraElectricBlue)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(bundle.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                  Text(
                    "${bundle.scenes.size} AI Scenes • ${bundle.resolution} ${bundle.fps}fps • ${formatBytes(bundle.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VexoraSuccess
                  )
                }
              }

              AiInlineMp4Player(mp4File = bundle.mp4File)

              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                OutlinedButton(
                  onClick = {
                    val shareUri = FileProvider.getUriForFile(
                      context,
                      "${context.packageName}.fileprovider",
                      bundle.mp4File
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                      type = "video/mp4"
                      putExtra(Intent.EXTRA_STREAM, shareUri)
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Vexora AI Video"))
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("ai_video_share_button")
                ) {
                  Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Share MP4")
                }

                Button(
                  onClick = { onOpenGeneratedProject(bundle.project) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("ai_video_open_editor_button")
                ) {
                  Icon(Icons.Default.AddToQueue, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Pro Editor")
                }
              }
            }
          }
        }
      }
      AiVideoUiState.Idle -> Unit
    }
  }
}

@OptIn(UnstableApi::class)
@Composable
private fun AiInlineMp4Player(mp4File: File) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val exoPlayer = remember(mp4File.absolutePath) {
    val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
    ExoPlayer.Builder(context, renderersFactory)
      .build()
      .apply {
        repeatMode = Player.REPEAT_MODE_ALL
        setMediaItem(MediaItem.fromUri(Uri.fromFile(mp4File)))
        prepare()
        playWhenReady = true
      }
  }

  DisposableEffect(exoPlayer, lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
        exoPlayer.pause()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      exoPlayer.release()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aspectRatio(16f / 10f)
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.background)
  ) {
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          useController = true
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
          player = exoPlayer
          layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
          )
        }
      },
      modifier = Modifier.fillMaxSize()
    )
  }
}

@Composable
private fun AiSynthesisShimmerCard(statusText: String, progressPercent: Int?) {
  val transition = rememberInfiniteTransition(label = "ai_shimmer")
  val pulse by transition.animateFloat(
    initialValue = 0.45f,
    targetValue = 0.95f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 900, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulse"
  )

  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, VexoraPurpleBright.copy(alpha = pulse), RoundedCornerShape(16.dp))
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
          modifier = Modifier.size(22.dp),
          color = VexoraElectricBlue,
          strokeWidth = 2.5.dp
        )
        Spacer(Modifier.width(12.dp))
        Text(
          text = statusText,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.alpha(pulse)
        )
      }
      if (progressPercent != null) {
        LinearProgressIndicator(
          progress = { (progressPercent / 100f).coerceIn(0f, 1f) },
          color = VexoraElectricBlue,
          trackColor = VexoraPurple.copy(alpha = 0.25f),
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
        )
      } else {
        LinearProgressIndicator(
          color = VexoraElectricBlue,
          trackColor = VexoraPurple.copy(alpha = 0.25f),
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
        )
      }
    }
  }
}

@Composable
private fun AiErrorBanner(message: String) {
  Surface(
    color = VexoraError.copy(alpha = 0.16f),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, VexoraError, RoundedCornerShape(14.dp))
  ) {
    Text(
      text = message,
      color = VexoraError,
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.padding(14.dp)
    )
  }
}

package com.example.viewmodel

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.DeviceVideoCapabilityDetector
import com.example.engine.VexoraExportManager
import com.example.model.ColorGradeConfig
import com.example.model.EffectCatalogs
import com.example.model.ExportSettings
import com.example.model.MembershipTier
import com.example.model.TextLayerItem
import com.example.model.TransitionConfig
import com.example.model.VfxLayerItem
import com.example.model.VideoClip
import com.example.model.VideoProject
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "GeminiAssistantVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_SYNTHESIS_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded"
)

enum class AiPhotoModelOption(val modelId: String, val label: String, val subtitle: String) {
  NANO_BANANA_2_1("gemini-nano-banana-2.1", "Nano Banana 2.1", "Fast Pro Synthesis"),
  NANO_BANANA_PRO("gemini-3-pro-image", "Nano Banana Pro", "Studio Ultra-Detail")
}

enum class AiAspectRatioOption(val label: String, val sdkRatio: AspectRatio) {
  PORTRAIT_9_16("9:16", AspectRatio.PORTRAIT_9x16),
  LANDSCAPE_16_9("16:9", AspectRatio.LANDSCAPE_16x9),
  SQUARE_1_1("1:1", AspectRatio.SQUARE_1x1),
  PORTRAIT_4_5("4:5", AspectRatio.PORTRAIT_4x5)
}

enum class AiImageSizeOption(val label: String, val sdkSize: ImageSize) {
  SIZE_1K("1K", ImageSize.SIZE_1K),
  SIZE_2K("2K", ImageSize.SIZE_2K),
  SIZE_4K("4K", ImageSize.SIZE_4K)
}

data class AiPhotoResult(
  val bitmap: Bitmap,
  val file: File,
  val prompt: String,
  val modelLabel: String,
  val aspectRatio: String,
  val resolutionLabel: String,
  val savedGalleryUri: Uri? = null
)

sealed interface AiPhotoUiState {
  data object Idle : AiPhotoUiState
  data class Loading(val statusText: String) : AiPhotoUiState
  data class Success(val result: AiPhotoResult) : AiPhotoUiState
  data class Error(val message: String) : AiPhotoUiState
}

data class AiVideoSceneSpec(
  val visualPrompt: String,
  val captionText: String,
  val durationMs: Long,
  val imageFile: File? = null
)

data class AiGeneratedVideoBundle(
  val title: String,
  val mp4File: File,
  val galleryUri: Uri?,
  val project: VideoProject,
  val scenes: List<AiVideoSceneSpec>,
  val fileSizeBytes: Long,
  val resolution: String,
  val fps: Int
)

sealed interface AiVideoUiState {
  data object Idle : AiVideoUiState
  data class Loading(val stageLabel: String, val progressPercent: Int) : AiVideoUiState
  data class Success(val bundle: AiGeneratedVideoBundle) : AiVideoUiState
  data class Error(val message: String) : AiVideoUiState
}

sealed interface GeminiChatUiState {
  data object Idle : GeminiChatUiState
  data object Loading : GeminiChatUiState
  data class Streaming(val text: String) : GeminiChatUiState
  data class Success(val text: String) : GeminiChatUiState
  data class Error(val message: String) : GeminiChatUiState
}

data class StudioRecipe(
  val recipeName: String,
  val lutId: String,
  val vfxId: String,
  val titleOverlay: String,
  val contrastAdjust: Float,
  val saturationAdjust: Float,
  val temperatureAdjust: Float,
  val editingTips: List<String>
)

sealed interface GeminiRecipeUiState {
  data object Idle : GeminiRecipeUiState
  data object Loading : GeminiRecipeUiState
  data class Success(val recipe: StudioRecipe) : GeminiRecipeUiState
  data class Error(val message: String) : GeminiRecipeUiState
}

data class AssistantChatTurn(
  val isUser: Boolean,
  val text: String,
  val hasAttachedFrame: Boolean = false
)

class GeminiAssistantViewModel : ViewModel() {

  private val assistantSystemInstruction = content {
    text(
      "You are the Vexora Studio Pro Director & Assistant inside a professional Android video editing app. " +
        "Help creators design multi-scene AI storyboards, scripts, bilingual English and Nepali captions, " +
        "color grading recipes, pacing advice, and transition ideas concisely and practically."
    )
  }

  private val lutIds = listOf(
    "none", "teal_orange", "dark_moody", "golden_film", "vintage_film",
    "cyberpunk", "nature_film", "kodak_2383", "fuji_eterna", "cinema_blue",
    "orange_blue", "bw_noir", "soft_pastel", "anime_color", "night_city",
    "sunset_glow", "wedding_film", "travel_film"
  )

  private val vfxIds = listOf(
    "elec_lightning", "elec_aura", "elec_sparks", "fire_overlay", "fire_sparks",
    "dig_rgb", "dig_glitch", "cin_flare", "cin_leak", "cin_bokeh", "cin_grain",
    "cin_shake", "wea_rain", "wea_snow", "ani_impact", "ani_speed"
  )

  private val recipeSchema = Schema.obj(
    properties = mapOf(
      "recipeName" to Schema.string(description = "Short creative name for this editing recipe"),
      "lutId" to Schema.enumeration(values = lutIds, description = "Best matching LUT ID"),
      "vfxId" to Schema.enumeration(values = vfxIds, description = "Best matching VFX layer ID"),
      "titleOverlay" to Schema.string(description = "Short punchy overlay title text (max 32 chars)"),
      "contrastAdjust" to Schema.double(description = "Contrast shift between -0.25 and 0.35"),
      "saturationAdjust" to Schema.double(description = "Saturation shift between -0.4 and 0.4"),
      "temperatureAdjust" to Schema.double(description = "Color temperature shift between -0.35 and 0.35"),
      "editingTips" to Schema.array(
        items = Schema.string(),
        description = "3 short actionable timeline editing tips"
      )
    )
  )

  private val storyboardSchema = Schema.obj(
    properties = mapOf(
      "title" to Schema.string(description = "Short cinematic project title"),
      "lutId" to Schema.enumeration(values = lutIds, description = "Best matching LUT ID"),
      "vfxId" to Schema.enumeration(values = vfxIds, description = "Best matching VFX layer ID"),
      "hookTitle" to Schema.string(description = "Punchy opening overlay headline, max 28 characters"),
      "scenes" to Schema.array(
        items = Schema.obj(
          properties = mapOf(
            "visualPrompt" to Schema.string(
              description = "Detailed photorealistic or anime art direction image generation prompt for this scene"
            ),
            "captionText" to Schema.string(description = "Short subtitle caption under 36 chars"),
            "durationMs" to Schema.integer(description = "Scene duration in milliseconds between 2500 and 4500")
          )
        ),
        description = "Ordered list of visual storyboard scenes"
      )
    )
  )

  private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = assistantSystemInstruction
    )

  private fun createJsonModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = assistantSystemInstruction
    )

  private fun createImageModel(
    modelOption: AiPhotoModelOption,
    aspectRatio: AiAspectRatioOption,
    imageSize: AiImageSizeOption
  ): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelOption.modelId,
      generationConfig = generationConfig {
        responseModalities = listOf(ResponseModality.IMAGE)
        imageConfig = ImageConfig.builder()
          .setAspectRatio(aspectRatio.sdkRatio)
          .setImageSize(imageSize.sdkSize)
          .build()
      }
    )

  private val primaryChatModel by lazy {
    createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackChatModel by lazy {
    createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val primaryRecipeModel by lazy {
    createJsonModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW, schema = recipeSchema)
  }

  private val fallbackRecipeModel by lazy {
    createJsonModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL, schema = recipeSchema)
  }

  private val primaryStoryboardModel by lazy {
    createJsonModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW, schema = storyboardSchema)
  }

  private val fallbackStoryboardModel by lazy {
    createJsonModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL, schema = storyboardSchema)
  }

  private val _photoUiState = MutableStateFlow<AiPhotoUiState>(AiPhotoUiState.Idle)
  val photoUiState: StateFlow<AiPhotoUiState> = _photoUiState.asStateFlow()

  private val _videoUiState = MutableStateFlow<AiVideoUiState>(AiVideoUiState.Idle)
  val videoUiState: StateFlow<AiVideoUiState> = _videoUiState.asStateFlow()

  private val _chatUiState = MutableStateFlow<GeminiChatUiState>(GeminiChatUiState.Idle)
  val chatUiState: StateFlow<GeminiChatUiState> = _chatUiState.asStateFlow()

  private val _recipeUiState = MutableStateFlow<GeminiRecipeUiState>(GeminiRecipeUiState.Idle)
  val recipeUiState: StateFlow<GeminiRecipeUiState> = _recipeUiState.asStateFlow()

  private val _chatMessages = MutableStateFlow<List<AssistantChatTurn>>(emptyList())
  val chatMessages: StateFlow<List<AssistantChatTurn>> = _chatMessages.asStateFlow()

  private val modelHistory = mutableListOf<Content>()

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  fun generateProPhoto(
    context: Context,
    prompt: String,
    modelOption: AiPhotoModelOption,
    aspectRatio: AiAspectRatioOption,
    imageSize: AiImageSizeOption,
    sourceImageUri: Uri? = null
  ) {
    val cleanPrompt = prompt.trim()
    if (cleanPrompt.isEmpty()) {
      _photoUiState.value = AiPhotoUiState.Error("Describe the pro photo you want to create or edit.")
      return
    }
    viewModelScope.launch {
      _photoUiState.value = AiPhotoUiState.Loading(
        if (sourceImageUri != null) "Remixing reference photo with ${modelOption.label} (15-45s)..."
        else "Synthesizing ${imageSize.label} ${aspectRatio.label} photo with ${modelOption.label} (15-45s)..."
      )
      try {
        val imageModel = createImageModel(modelOption, aspectRatio, imageSize)
        val sourceBitmap = if (sourceImageUri != null) {
          withContext(Dispatchers.IO) { decodeScaledBitmap(context, sourceImageUri) }
        } else {
          null
        }

        val generatedBitmap = withTimeout(IMAGE_SYNTHESIS_TIMEOUT_MS) {
          val response = if (sourceBitmap != null) {
            imageModel.generateContent(
              content {
                image(sourceBitmap)
                text("Professional cinema-grade photo edit/restyling: $cleanPrompt")
              }
            )
          } else {
            imageModel.generateContent(
              "Ultra-detailed, crisp, dramatic studio lighting photography/cinematic frame, no text watermarks: $cleanPrompt"
            )
          }
          response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()?.image
        }

        if (generatedBitmap == null) {
          _photoUiState.value = AiPhotoUiState.Error("No image was returned by ${modelOption.label}.")
          return@launch
        }

        val savedFile = withContext(Dispatchers.IO) {
          val outDir = File(context.filesDir, "ai_studio/photos").apply { mkdirs() }
          val file = File(outDir, "vexora_ai_photo_${System.currentTimeMillis()}.png")
          FileOutputStream(file).use { out ->
            generatedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
          }
          file
        }

        _photoUiState.value = AiPhotoUiState.Success(
          AiPhotoResult(
            bitmap = generatedBitmap,
            file = savedFile,
            prompt = cleanPrompt,
            modelLabel = modelOption.label,
            aspectRatio = aspectRatio.label,
            resolutionLabel = imageSize.label
          )
        )
      } catch (e: TimeoutCancellationException) {
        _photoUiState.value = AiPhotoUiState.Error("Image synthesis timed out after 60s. Try again.")
      } catch (e: QuotaExceededException) {
        _photoUiState.value = AiPhotoUiState.Error("AI quota/rate limit exceeded: ${e.localizedMessage}")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Pro AI photo generation failed", e)
        _photoUiState.value = AiPhotoUiState.Error(e.localizedMessage ?: "AI photo generation failed.")
      }
    }
  }

  fun saveGeneratedPhotoToGallery(context: Context) {
    val current = (_photoUiState.value as? AiPhotoUiState.Success)?.result ?: return
    viewModelScope.launch {
      val uri = withContext(Dispatchers.IO) {
        runCatching {
          val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Vexora_AI_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VexoraStudio")
              put(MediaStore.Images.Media.IS_PENDING, 1)
            }
          }
          val resolver = context.contentResolver
          val inserted = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@runCatching null
          resolver.openOutputStream(inserted)?.use { out ->
            current.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
          }
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(inserted, values, null, null)
          }
          inserted
        }.getOrNull()
      }
      if (uri != null) {
        _photoUiState.value = AiPhotoUiState.Success(current.copy(savedGalleryUri = uri))
      }
    }
  }

  fun generateProAiVideo(
    context: Context,
    conceptPrompt: String,
    sceneCount: Int,
    aspectRatio: AiAspectRatioOption,
    modelOption: AiPhotoModelOption,
    resolution: String,
    fps: Int,
    membershipTier: MembershipTier
  ) {
    val cleanPrompt = conceptPrompt.trim()
    if (cleanPrompt.isEmpty()) {
      _videoUiState.value = AiVideoUiState.Error("Describe the video story or scene concept first.")
      return
    }
    val safeSceneCount = sceneCount.coerceIn(3, 5)
    viewModelScope.launch {
      try {
        _videoUiState.value = AiVideoUiState.Loading("Stage 1/3: Directing $safeSceneCount-scene AI storyboard...", 8)

        val storyboardJsonStr = runWithFallback(
          primary = primaryStoryboardModel,
          fallback = fallbackStoryboardModel
        ) { model ->
          val fullPrompt = "Create a $safeSceneCount-scene cinematic video storyboard for: \"$cleanPrompt\". " +
            "Each scene needs a vivid visualPrompt optimized for ${aspectRatio.label} cinematography and consistent lighting."
          val sb = StringBuilder()
          model.generateContentStream(fullPrompt).collect { chunk ->
            sb.append(chunk.text.orEmpty())
          }
          sb.toString()
        }

        if (storyboardJsonStr.isBlank()) {
          _videoUiState.value = AiVideoUiState.Error("Storyboard director returned an empty plan.")
          return@launch
        }

        val json = JSONObject(storyboardJsonStr)
        val projectTitle = json.optString("title", "Vexora AI Film").take(42).ifBlank { "Vexora AI Film" }
        val lutId = json.optString("lutId", "teal_orange")
        val vfxId = json.optString("vfxId", "cin_flare")
        val hookTitle = json.optString("hookTitle", "VEXORA AI").take(32)
        val scenesArr = json.optJSONArray("scenes")

        val plannedScenes = mutableListOf<AiVideoSceneSpec>()
        if (scenesArr != null) {
          for (i in 0 until minOf(scenesArr.length(), safeSceneCount)) {
            val obj = scenesArr.optJSONObject(i) ?: continue
            val vp = obj.optString("visualPrompt").ifBlank { "$cleanPrompt cinematic shot ${i + 1}" }
            val cap = obj.optString("captionText").take(40)
            val dur = obj.optLong("durationMs", 3200L).coerceIn(2500L, 4500L)
            plannedScenes.add(AiVideoSceneSpec(visualPrompt = vp, captionText = cap, durationMs = dur))
          }
        }
        while (plannedScenes.size < safeSceneCount) {
          val n = plannedScenes.size + 1
          plannedScenes.add(
            AiVideoSceneSpec(
              visualPrompt = "$cleanPrompt, dynamic angle sequence shot $n, cinematic lighting",
              captionText = "",
              durationMs = 3000L
            )
          )
        }

        val jobId = UUID.randomUUID().toString().take(8)
        val scenesDir = File(context.filesDir, "ai_studio/videos/$jobId").apply { mkdirs() }
        val sceneImageModel = createImageModel(modelOption, aspectRatio, AiImageSizeOption.SIZE_1K)

        val synthesizedScenes = mutableListOf<AiVideoSceneSpec>()
        plannedScenes.forEachIndexed { idx, spec ->
          val progress = 15 + ((idx * 50) / plannedScenes.size)
          _videoUiState.value = AiVideoUiState.Loading(
            stageLabel = "Stage 2/3: Synthesizing AI Scene ${idx + 1}/${plannedScenes.size} (${modelOption.label})...",
            progressPercent = progress
          )

          val frameBitmap = withTimeout(IMAGE_SYNTHESIS_TIMEOUT_MS) {
            val response = sceneImageModel.generateContent(
              "Cinematic film still frame (${aspectRatio.label}), consistent visual continuity, no watermark: ${spec.visualPrompt}"
            )
            response.candidates.firstOrNull()
              ?.content?.parts?.filterIsInstance<ImagePart>()
              ?.firstOrNull()?.image
          } ?: throw IllegalStateException("AI returned empty frame on scene ${idx + 1}.")

          val sceneFile = withContext(Dispatchers.IO) {
            val f = File(scenesDir, "scene_${idx + 1}.png")
            FileOutputStream(f).use { out ->
              frameBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            f
          }
          synthesizedScenes.add(spec.copy(imageFile = sceneFile))
        }

        val lut = EffectCatalogs.luts.find { it.id == lutId }
        val vfx = EffectCatalogs.vfxItems.find { it.id == vfxId }
        val transitionPool = listOf("fade", "zoom", "swipe", "blur")

        val clips = synthesizedScenes.mapIndexed { idx, scene ->
          val transId = if (idx == 0) "fade" else transitionPool[idx % transitionPool.size]
          VideoClip(
            id = "ai_clip_${idx}_${UUID.randomUUID().toString().take(5)}",
            uriString = Uri.fromFile(scene.imageFile!!).toString(),
            displayName = "AI Scene ${idx + 1}",
            isImage = true,
            originalDurationMs = scene.durationMs,
            trimStartMs = 0L,
            trimEndMs = scene.durationMs,
            transitionIn = TransitionConfig(
              id = transId,
              name = transId.replaceFirstChar { it.uppercase() },
              durationMs = 500L,
              direction = "LEFT"
            )
          )
        }

        val textLayers = buildList {
          if (hookTitle.isNotBlank()) {
            add(
              TextLayerItem(
                id = "ai_txt_hook",
                text = hookTitle,
                styleId = "cinematic_title",
                animationId = "zoom",
                startMs = 0L,
                endMs = synthesizedScenes.first().durationMs
              )
            )
          }
          var offset = 0L
          synthesizedScenes.forEachIndexed { idx, s ->
            if (s.captionText.isNotBlank()) {
              add(
                TextLayerItem(
                  id = "ai_cap_$idx",
                  text = s.captionText,
                  styleId = "neon_glow",
                  animationId = "fade",
                  posY = 0.82f,
                  startMs = offset,
                  endMs = offset + s.durationMs,
                  isSubtitleMode = true
                )
              )
            }
            offset += s.durationMs
          }
        }

        val vfxLayers = vfx?.let {
          listOf(
            VfxLayerItem(
              id = "ai_vfx_${UUID.randomUUID().toString().take(6)}",
              effectId = it.id,
              name = it.name,
              category = it.category,
              durationMs = synthesizedScenes.sumOf { s -> s.durationMs }
            )
          )
        } ?: emptyList()

        val generatedProject = VideoProject(
          id = "ai_proj_$jobId",
          title = projectTitle,
          aspectRatio = aspectRatio.label,
          clips = clips,
          vfxLayers = vfxLayers,
          textLayers = textLayers,
          colorGrade = ColorGradeConfig(
            lutId = lut?.id ?: "none",
            lutName = lut?.name ?: "Original",
            contrast = 0.08f,
            saturation = 0.1f
          ),
          thumbnailUri = clips.firstOrNull()?.uriString
        )

        _videoUiState.value = AiVideoUiState.Loading(
          stageLabel = "Stage 3/3: Encoding MP4 ($resolution • ${fps}fps) with Media3...",
          progressPercent = 68
        )

        val encoderProfile = DeviceVideoCapabilityDetector.detectForCodec("H264")
        val targetCap = encoderProfile.supportedResolutions.find { it.id == resolution }
          ?: encoderProfile.supportedResolutions.last()
        val safeFps = fps.coerceIn(24, targetCap.maxSupportedFps)
        val bitrateMbps = DeviceVideoCapabilityDetector.recommendedBitrateMbps(
          resolution = targetCap.id,
          fps = safeFps,
          maxEncoderBitrateMbps = encoderProfile.maxEncoderBitrateMbps
        )

        val exportSettings = ExportSettings(
          resolution = targetCap.id,
          fps = safeFps,
          format = "MP4",
          codec = "H264",
          bitrateMbps = bitrateMbps
        )

        val exporter = VexoraExportManager(context.applicationContext)
        val exportResult = exporter.exportProjectSuspend(
          project = generatedProject,
          settings = exportSettings,
          membershipTier = membershipTier
        ) { pct ->
          _videoUiState.value = AiVideoUiState.Loading(
            stageLabel = "Stage 3/3: Encoding MP4 (${targetCap.id} • ${safeFps}fps)... $pct%",
            progressPercent = 68 + ((pct * 32) / 100)
          )
        }

        val exportUi = exportResult.getOrElse { err ->
          _videoUiState.value = AiVideoUiState.Error(err.localizedMessage ?: "Failed to render MP4 video.")
          return@launch
        }

        val mp4File = exportUi.outputFile
        if (mp4File == null || !mp4File.exists()) {
          _videoUiState.value = AiVideoUiState.Error("Rendered MP4 file was not produced.")
          return@launch
        }

        _videoUiState.value = AiVideoUiState.Success(
          AiGeneratedVideoBundle(
            title = projectTitle,
            mp4File = mp4File,
            galleryUri = exportUi.galleryUri,
            project = generatedProject,
            scenes = synthesizedScenes,
            fileSizeBytes = exportUi.fileSizeBytes,
            resolution = targetCap.id,
            fps = safeFps
          )
        )
      } catch (e: TimeoutCancellationException) {
        _videoUiState.value = AiVideoUiState.Error("AI Video synthesis timed out. Please retry or select fewer scenes.")
      } catch (e: QuotaExceededException) {
        _videoUiState.value = AiVideoUiState.Error("AI quota exceeded: ${e.localizedMessage}")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Pro AI Video generation failed", e)
        _videoUiState.value = AiVideoUiState.Error(e.localizedMessage ?: "AI Video generation failed.")
      }
    }
  }

  fun generateStudioRecipe(sceneDescription: String) {
    val cleanPrompt = sceneDescription.trim()
    if (cleanPrompt.isEmpty()) {
      _recipeUiState.value = GeminiRecipeUiState.Error("Enter a scene mood or video style first.")
      return
    }
    viewModelScope.launch {
      _recipeUiState.value = GeminiRecipeUiState.Loading
      try {
        val jsonString = runWithFallback(
          primary = primaryRecipeModel,
          fallback = fallbackRecipeModel
        ) { model ->
          val buffer = StringBuilder()
          val fullPrompt = "Design a Vexora Studio timeline recipe for this video scene: $cleanPrompt"
          model.generateContentStream(fullPrompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
          }
          buffer.toString()
        }
        if (jsonString.isBlank()) {
          _recipeUiState.value = GeminiRecipeUiState.Error("Gemini returned an empty recipe.")
          return@launch
        }

        val json = JSONObject(jsonString)
        val tipsArray = json.optJSONArray("editingTips")
        val tips = if (tipsArray != null) {
          (0 until tipsArray.length()).map { tipsArray.getString(it) }
        } else {
          emptyList()
        }

        val recipe = StudioRecipe(
          recipeName = json.optString("recipeName", "Custom Studio Look"),
          lutId = json.optString("lutId", "teal_orange"),
          vfxId = json.optString("vfxId", "cin_flare"),
          titleOverlay = json.optString("titleOverlay", "VEXORA STUDIO"),
          contrastAdjust = json.optDouble("contrastAdjust", 0.1).toFloat().coerceIn(-0.4f, 0.4f),
          saturationAdjust = json.optDouble("saturationAdjust", 0.1).toFloat().coerceIn(-0.5f, 0.5f),
          temperatureAdjust = json.optDouble("temperatureAdjust", 0.0).toFloat().coerceIn(-0.4f, 0.4f),
          editingTips = tips
        )
        _recipeUiState.value = GeminiRecipeUiState.Success(recipe)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Recipe generation timed out after fallback attempt", e)
        _recipeUiState.value = GeminiRecipeUiState.Error("Generation timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to generate studio recipe", e)
        _recipeUiState.value = GeminiRecipeUiState.Error(
          e.localizedMessage ?: "Failed to generate recipe."
        )
      }
    }
  }

  fun sendAssistantMessage(context: Context, userMessage: String, attachedImageUri: Uri? = null) {
    val cleanPrompt = userMessage.trim()
    if (cleanPrompt.isEmpty() && attachedImageUri == null) return

    val effectivePrompt = cleanPrompt.ifBlank {
      "Analyze this frame and recommend lighting, color grading, VFX, and pacing edits."
    }

    viewModelScope.launch {
      _chatMessages.value = _chatMessages.value + AssistantChatTurn(
        isUser = true,
        text = effectivePrompt,
        hasAttachedFrame = attachedImageUri != null
      )
      _chatUiState.value = GeminiChatUiState.Loading

      try {
        val bitmap = if (attachedImageUri != null) {
          withContext(Dispatchers.IO) { decodeScaledBitmap(context, attachedImageUri) }
        } else {
          null
        }

        val userTurnContent = content("user") {
          if (bitmap != null) image(bitmap)
          text(effectivePrompt)
        }

        val replyText = runWithFallback(
          primary = primaryChatModel,
          fallback = fallbackChatModel
        ) { model ->
          val chat = model.startChat(history = modelHistory.toList())
          val accumulated = StringBuilder()
          chat.sendMessageStream(userTurnContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              accumulated.append(delta)
              _chatUiState.value = GeminiChatUiState.Streaming(accumulated.toString())
            }
          }
          accumulated.toString()
        }

        if (replyText.isNotBlank()) {
          modelHistory.add(content("user") { text(effectivePrompt) })
          modelHistory.add(content("model") { text(replyText) })
          _chatMessages.value = _chatMessages.value + AssistantChatTurn(isUser = false, text = replyText)
          _chatUiState.value = GeminiChatUiState.Success(replyText)
        } else {
          _chatUiState.value = GeminiChatUiState.Error("Gemini returned an empty response.")
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Assistant stream timed out after fallback attempt", e)
        _chatUiState.value = GeminiChatUiState.Error("Request timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Assistant stream failed", e)
        _chatUiState.value = GeminiChatUiState.Error(
          e.localizedMessage ?: "Failed to connect to Gemini."
        )
      }
    }
  }

  fun clearChatHistory() {
    modelHistory.clear()
    _chatMessages.value = emptyList()
    _chatUiState.value = GeminiChatUiState.Idle
  }

  private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
      val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
          val maxDim = maxOf(info.size.width, info.size.height)
          if (maxDim > 1024) {
            val scale = 1024f / maxDim
            decoder.setTargetSize(
              (info.size.width * scale).toInt().coerceAtLeast(1),
              (info.size.height * scale).toInt().coerceAtLeast(1)
            )
          }
          decoder.isMutableRequired = true
        }
      } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
      }
      val maxDim = maxOf(raw.width, raw.height)
      if (maxDim > 1024) {
        val scale = 1024f / maxDim
        Bitmap.createScaledBitmap(
          raw,
          (raw.width * scale).toInt().coerceAtLeast(1),
          (raw.height * scale).toInt().coerceAtLeast(1),
          true
        )
      } else {
        raw
      }
    } catch (e: Exception) {
      Log.e(TAG, "Failed to decode frame bitmap", e)
      null
    }
  }
}

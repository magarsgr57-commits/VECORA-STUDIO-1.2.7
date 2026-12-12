package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.model.AspectRatioOption
import com.example.model.ExportJobState
import com.example.model.ExportSettings
import com.example.model.MembershipTier
import com.example.model.VideoProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream

data class ExportProgressUi(
  val state: ExportJobState = ExportJobState.IDLE,
  val progressPercent: Int = 0,
  val outputFile: File? = null,
  val galleryUri: Uri? = null,
  val fileSizeBytes: Long = 0L,
  val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class VexoraExportManager(private val context: Context) {

  private val mainHandler = Handler(Looper.getMainLooper())
  private var activeTransformer: Transformer? = null
  private var progressRunnable: Runnable? = null

  private val _exportState = MutableStateFlow(ExportProgressUi())
  val exportState: StateFlow<ExportProgressUi> = _exportState.asStateFlow()

  fun resetState() {
    _exportState.value = ExportProgressUi()
  }

  fun startExport(
    project: VideoProject,
    settings: ExportSettings,
    membershipTier: MembershipTier,
    onCompleted: (ExportProgressUi) -> Unit
  ) {
    if (project.clips.isEmpty()) {
      _exportState.value = ExportProgressUi(
        state = ExportJobState.FAILED,
        errorMessage = "Add at least one video clip or photo before exporting."
      )
      return
    }

    val (targetW, targetH) = resolveTargetDimensions(settings.resolution, project.aspectRatio)
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val safeName = project.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "VexoraExport" }
    val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")

    var timelineCursorMs = 0L
    val editedClips = project.clips.map { clip ->
      val clipStartMs = timelineCursorMs
      timelineCursorMs += clip.effectiveDurationMs
      val itemBuilder = MediaItem.Builder().setUri(Uri.parse(clip.uriString))
      if (clip.isImage) {
        itemBuilder.setImageDurationMs(clip.effectiveDurationMs)
      } else {
        itemBuilder.setClippingConfiguration(
          MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
            .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
            .build()
        )
      }
      val videoEffects = Media3EffectsBuilder.buildClipVideoEffects(
        clip = clip,
        project = project,
        includeOverlays = true,
        membershipTier = membershipTier,
        targetWidth = targetW,
        targetHeight = targetH,
        clipStartTimelineMs = clipStartMs
      )
      val audioProcessors = if (clip.isImage) emptyList() else Media3EffectsBuilder.buildAudioProcessors(clip)

      EditedMediaItem.Builder(itemBuilder.build())
        .setFrameRate(settings.fps)
        .setRemoveAudio(clip.audioMuted && !clip.isImage)
        .setEffects(androidx.media3.transformer.Effects(audioProcessors, videoEffects))
        .build()
    }

    val videoSequence = EditedMediaItemSequence.Builder(editedClips).build()
    val sequences = mutableListOf(videoSequence)

    if (project.audioTracks.isNotEmpty()) {
      val audioEditedItems = project.audioTracks.map { track ->
        val audioMedia = MediaItem.Builder()
          .setUri(Uri.parse(track.uriString))
          .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
              .setStartPositionMs(track.trimStartMs.coerceAtLeast(0L))
              .setEndPositionMs(track.trimEndMs.coerceAtLeast(track.trimStartMs + 300L))
              .build()
          )
          .build()
        EditedMediaItem.Builder(audioMedia)
          .setRemoveVideo(true)
          .build()
      }
      sequences.add(
        EditedMediaItemSequence.Builder(audioEditedItems)
          .setIsLooping(false)
          .build()
      )
    }

    val composition = Composition.Builder(sequences).build()
    val videoMime = if (settings.codec == "H265") MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

    val videoEncoderSettings = VideoEncoderSettings.Builder()
      .setBitrate((settings.bitrateMbps.coerceIn(4, 160)) * 1_000_000)
      .setiFrameIntervalSeconds(1f)
      .setEncoderPerformanceParameters(settings.fps.coerceIn(24, 90), 0)
      .build()

    val encoderFactory = DefaultEncoderFactory.Builder(context)
      .setRequestedVideoEncoderSettings(videoEncoderSettings)
      .setEnableFallback(true)
      .build()

    val transformer = Transformer.Builder(context)
      .setVideoMimeType(videoMime)
      .setEncoderFactory(encoderFactory)
      .addListener(object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
          stopProgressPolling()
          val savedUri = saveMp4ToGallery(outFile, safeName)
          val done = ExportProgressUi(
            state = ExportJobState.SUCCEEDED,
            progressPercent = 100,
            outputFile = outFile,
            galleryUri = savedUri ?: getShareableUri(outFile),
            fileSizeBytes = outFile.length()
          )
          _exportState.value = done
          onCompleted(done)
        }

        override fun onError(
          composition: Composition,
          exportResult: ExportResult,
          exportException: ExportException
        ) {
          stopProgressPolling()
          _exportState.value = ExportProgressUi(
            state = ExportJobState.FAILED,
            errorMessage = exportException.localizedMessage ?: "Export failed on device encoder"
          )
        }
      })
      .build()

    activeTransformer = transformer
    _exportState.value = ExportProgressUi(state = ExportJobState.EXPORTING, progressPercent = 2)

    try {
      transformer.start(composition, outFile.absolutePath)
      startProgressPolling(transformer)
    } catch (e: Exception) {
      stopProgressPolling()
      _exportState.value = ExportProgressUi(
        state = ExportJobState.FAILED,
        errorMessage = e.localizedMessage ?: "Unable to start Media3 Transformer"
      )
    }
  }

  fun cancelExport() {
    stopProgressPolling()
    try {
      activeTransformer?.cancel()
    } catch (_: Exception) {
    }
    activeTransformer = null
    _exportState.value = ExportProgressUi(state = ExportJobState.CANCELLED)
  }

  suspend fun exportProjectSuspend(
    project: VideoProject,
    settings: ExportSettings,
    membershipTier: MembershipTier,
    onProgress: (Int) -> Unit = {}
  ): Result<ExportProgressUi> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
    if (project.clips.isEmpty()) {
      return@withContext Result.failure(IllegalArgumentException("No scenes available to render."))
    }
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
      val (targetW, targetH) = resolveTargetDimensions(settings.resolution, project.aspectRatio)
      val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
      val safeName = project.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "VexoraAIVideo" }
      val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")

      var timelineCursorMs = 0L
      val editedClips = project.clips.map { clip ->
        val clipStartMs = timelineCursorMs
        timelineCursorMs += clip.effectiveDurationMs
        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(clip.uriString))
        if (clip.isImage) {
          itemBuilder.setImageDurationMs(clip.effectiveDurationMs)
        } else {
          itemBuilder.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
              .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
              .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
              .build()
          )
        }
        val videoEffects = Media3EffectsBuilder.buildClipVideoEffects(
          clip = clip,
          project = project,
          includeOverlays = true,
          membershipTier = membershipTier,
          targetWidth = targetW,
          targetHeight = targetH,
          clipStartTimelineMs = clipStartMs
        )
        val audioProcessors = if (clip.isImage) emptyList() else Media3EffectsBuilder.buildAudioProcessors(clip)

        EditedMediaItem.Builder(itemBuilder.build())
          .setFrameRate(settings.fps)
          .setRemoveAudio(clip.audioMuted && !clip.isImage)
          .setEffects(androidx.media3.transformer.Effects(audioProcessors, videoEffects))
          .build()
      }

      val composition = Composition.Builder(
        listOf(EditedMediaItemSequence.Builder(editedClips).build())
      ).build()

      val videoMime = if (settings.codec == "H265") MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264
      val videoEncoderSettings = VideoEncoderSettings.Builder()
        .setBitrate((settings.bitrateMbps.coerceIn(4, 160)) * 1_000_000)
        .setiFrameIntervalSeconds(1f)
        .setEncoderPerformanceParameters(settings.fps.coerceIn(24, 90), 0)
        .build()

      val encoderFactory = DefaultEncoderFactory.Builder(context)
        .setRequestedVideoEncoderSettings(videoEncoderSettings)
        .setEnableFallback(true)
        .build()

      val holder = ProgressHolder()
      var localTransformer: Transformer? = null
      var localRunnable: Runnable? = null

      val stopLocalPolling = {
        localRunnable?.let { mainHandler.removeCallbacks(it) }
        localRunnable = null
      }

      val transformer = Transformer.Builder(context)
        .setVideoMimeType(videoMime)
        .setEncoderFactory(encoderFactory)
        .addListener(object : Transformer.Listener {
          override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            stopLocalPolling()
            val savedUri = saveMp4ToGallery(outFile, safeName)
            val done = ExportProgressUi(
              state = ExportJobState.SUCCEEDED,
              progressPercent = 100,
              outputFile = outFile,
              galleryUri = savedUri ?: getShareableUri(outFile),
              fileSizeBytes = outFile.length()
            )
            onProgress(100)
            if (cont.isActive) cont.resumeWith(Result.success(Result.success(done)))
          }

          override fun onError(
            composition: Composition,
            exportResult: ExportResult,
            exportException: ExportException
          ) {
            stopLocalPolling()
            if (cont.isActive) {
              cont.resumeWith(
                Result.success(
                  Result.failure(
                    IllegalStateException(exportException.localizedMessage ?: "Failed to encode AI video MP4")
                  )
                )
              )
            }
          }
        })
        .build()

      localTransformer = transformer
      cont.invokeOnCancellation {
        mainHandler.post {
          stopLocalPolling()
          try {
            localTransformer?.cancel()
          } catch (_: Exception) {
          }
        }
      }

      try {
        transformer.start(composition, outFile.absolutePath)
        val poll = object : Runnable {
          override fun run() {
            if (!cont.isActive) return
            val state = transformer.getProgress(holder)
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
              onProgress(holder.progress.coerceIn(1, 99))
            }
            mainHandler.postDelayed(this, 200L)
          }
        }
        localRunnable = poll
        mainHandler.postDelayed(poll, 200L)
      } catch (e: Exception) {
        stopLocalPolling()
        if (cont.isActive) {
          cont.resumeWith(Result.success(Result.failure(e)))
        }
      }
    }
  }

  private fun startProgressPolling(transformer: Transformer) {
    val holder = ProgressHolder()
    val runnable = object : Runnable {
      override fun run() {
        val state = transformer.getProgress(holder)
        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
          _exportState.value = _exportState.value.copy(
            progressPercent = holder.progress.coerceIn(1, 99)
          )
        }
        if (_exportState.value.state == ExportJobState.EXPORTING) {
          mainHandler.postDelayed(this, 250L)
        }
      }
    }
    progressRunnable = runnable
    mainHandler.postDelayed(runnable, 250L)
  }

  private fun stopProgressPolling() {
    progressRunnable?.let { mainHandler.removeCallbacks(it) }
    progressRunnable = null
  }

  private fun resolveTargetDimensions(resolution: String, aspectRatio: String): Pair<Int, Int> {
    val shortSide = when (resolution) {
      "480p" -> 480
      "720p" -> 720
      "1080p" -> 1080
      "2K" -> 1440
      "4K" -> 2160
      "8K" -> 4320
      else -> 1080
    }
    val ratio = AspectRatioOption.entries.find { it.label == aspectRatio } ?: AspectRatioOption.RATIO_9_16
    return if (ratio.ratioWidth >= ratio.ratioHeight) {
      val w = ((shortSide * (ratio.ratioWidth / ratio.ratioHeight)).toInt() / 2) * 2
      w to shortSide
    } else {
      val h = ((shortSide * (ratio.ratioHeight / ratio.ratioWidth)).toInt() / 2) * 2
      shortSide to h
    }
  }

  private fun saveMp4ToGallery(file: File, title: String): Uri? {
    if (!file.exists()) return null
    return try {
      val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "$title.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VexoraStudio")
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      }
      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
      resolver.openOutputStream(uri)?.use { out ->
        FileInputStream(file).use { input ->
          input.copyTo(out)
        }
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
      }
      uri
    } catch (_: Exception) {
      null
    }
  }

  fun getShareableUri(file: File): Uri {
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  fun createShareIntent(file: File): Intent {
    val uri = getShareableUri(file)
    return Intent(Intent.ACTION_SEND).apply {
      type = "video/mp4"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  companion object {
    fun readMediaDurationMs(context: Context, uri: Uri): Long {
      return try {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, uri)
        val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        retriever.release()
        durStr?.toLongOrNull()?.coerceAtLeast(500L) ?: 5000L
      } catch (_: Exception) {
        5000L
      }
    }
  }
}

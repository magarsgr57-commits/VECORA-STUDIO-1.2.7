package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CustomPresetEntity
import com.example.data.local.LocalExportEntity
import com.example.data.local.LocalFavoriteEntity
import com.example.data.local.LocalProjectEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesStore
import com.example.data.local.VexoraDao
import com.example.data.remote.CloudExportRecord
import com.example.data.remote.CloudFavoriteAsset
import com.example.data.remote.CloudProjectRecord
import com.example.data.remote.CloudPurchaseRecord
import com.example.data.remote.CloudUserProfile
import com.example.data.remote.VexoraCloudRepository
import com.example.engine.AudioStudioEngine
import com.example.engine.VexoraExportManager
import com.example.model.AudioTrackItem
import com.example.model.ColorGradeConfig
import com.example.model.CropRect
import com.example.model.EffectCatalogs
import com.example.model.KeyframePoint
import com.example.model.MembershipTier
import com.example.model.OverlayAdvancedConfig
import com.example.model.PlanGate
import com.example.model.SfxCatalogItem
import com.example.model.SpeedRampPoint
import com.example.model.TemplateCatalogItem
import com.example.model.TextLayerItem
import com.example.model.TransitionConfig
import com.example.model.VfxCatalogItem
import com.example.model.VfxLayerItem
import com.example.model.VideoClip
import com.example.model.VideoProject
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

enum class EditorToolTab {
  NONE, EDIT, AUDIO, TEXT, VFX, LUTS, FILTERS, TRANSITIONS, ADVANCED, RATIO
}

private val timelineJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

class CloudSessionViewModel(
  private val cloudRepo: VexoraCloudRepository,
  private val currentUserId: String
) : ViewModel() {

  val profileState: StateFlow<UiState<CloudUserProfile?>> =
    wrapFirestoreStream(cloudRepo.observeUserProfile(currentUserId), "profile")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val cloudProjectsState: StateFlow<UiState<List<CloudProjectRecord>>> =
    wrapFirestoreStream(cloudRepo.observeProjects(currentUserId), "projects")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val cloudFavoritesState: StateFlow<UiState<List<CloudFavoriteAsset>>> =
    wrapFirestoreStream(cloudRepo.observeFavorites(currentUserId), "favorites")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val cloudExportsState: StateFlow<UiState<List<CloudExportRecord>>> =
    wrapFirestoreStream(cloudRepo.observeExports(currentUserId), "exports")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val cloudPurchasesState: StateFlow<UiState<List<CloudPurchaseRecord>>> =
    wrapFirestoreStream(cloudRepo.observePurchases(currentUserId), "purchases")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val membershipTier: StateFlow<MembershipTier> = profileState
    .map { state ->
      val raw = (state as? UiState.Success)?.data?.membershipTier ?: "FREE"
      enumValues<MembershipTier>().firstOrNull { it.name == raw } ?: MembershipTier.FREE
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), MembershipTier.FREE)

  private fun <T> wrapFirestoreStream(upstream: Flow<T>, label: String): Flow<UiState<T>> {
    return upstream
      .map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("CloudSessionVM", "Error observing $label", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to sync $label"))
      }
  }

  private val _profileInitState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
  val profileInitState: StateFlow<UiState<Unit>> = _profileInitState.asStateFlow()

  fun initializeProfile(username: String, photoUrl: String?, language: String, themeMode: String) {
    viewModelScope.launch {
      _profileInitState.value = UiState.Loading
      val res = cloudRepo.ensureUserProfileExists(username, photoUrl, language, themeMode)
      _profileInitState.value = res.fold(
        onSuccess = { UiState.Success(Unit) },
        onFailure = { UiState.Error(it.localizedMessage ?: "Failed to sync account profile") }
      )
    }
  }

  fun updateCloudSettings(
    username: String? = null,
    language: String? = null,
    themeMode: String? = null,
    defaultExportQuality: String? = null,
    defaultFps: Int? = null
  ) {
    viewModelScope.launch {
      cloudRepo.updateUserSettings(username, language, themeMode, defaultExportQuality, defaultFps)
    }
  }

  fun submitPurchase(productId: String, orderId: String, purchaseToken: String, onDone: (Result<Unit>) -> Unit) {
    viewModelScope.launch {
      val res = cloudRepo.submitPurchaseForVerification(productId, orderId, purchaseToken)
      onDone(res)
    }
  }
}

class StudioViewModel(
  private val dao: VexoraDao,
  private val prefsStore: UserPreferencesStore,
  private val cloudRepo: VexoraCloudRepository?
) : ViewModel() {

  val preferences: StateFlow<UserPreferences> = prefsStore.preferencesFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPreferences())

  val localProjects: StateFlow<List<LocalProjectEntity>> = dao.observeProjects()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val localFavorites: StateFlow<List<LocalFavoriteEntity>> = dao.observeFavorites()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val localExports: StateFlow<List<LocalExportEntity>> = dao.observeExports()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val customPresets: StateFlow<List<CustomPresetEntity>> = dao.observeCustomPresets()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _project = MutableStateFlow(
    VideoProject(
      id = "proj_${UUID.randomUUID().toString().take(8)}",
      title = "New Vexora Edit"
    )
  )
  val project: StateFlow<VideoProject> = _project.asStateFlow()

  private val _selectedClipId = MutableStateFlow<String?>(null)
  val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

  private val _selectedVfxId = MutableStateFlow<String?>(null)
  val selectedVfxId: StateFlow<String?> = _selectedVfxId.asStateFlow()

  private val _selectedTextId = MutableStateFlow<String?>(null)
  val selectedTextId: StateFlow<String?> = _selectedTextId.asStateFlow()

  private val _selectedAudioId = MutableStateFlow<String?>(null)
  val selectedAudioId: StateFlow<String?> = _selectedAudioId.asStateFlow()

  private val _playheadMs = MutableStateFlow(0L)
  val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _timelineZoom = MutableStateFlow(1f)
  val timelineZoom: StateFlow<Float> = _timelineZoom.asStateFlow()

  private val _beforeAfterSplit = MutableStateFlow(false)
  val beforeAfterSplit: StateFlow<Boolean> = _beforeAfterSplit.asStateFlow()

  private val _activeToolTab = MutableStateFlow(EditorToolTab.NONE)
  val activeToolTab: StateFlow<EditorToolTab> = _activeToolTab.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
  val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

  private val undoStack = ArrayDeque<VideoProject>()
  private val redoStack = ArrayDeque<VideoProject>()
  private var clipboardClip: VideoClip? = null

  private val _canUndo = MutableStateFlow(false)
  val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

  private val _canRedo = MutableStateFlow(false)
  val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

  private val _hasClipboard = MutableStateFlow(false)
  val hasClipboard: StateFlow<Boolean> = _hasClipboard.asStateFlow()

  fun clearBanner() {
    _statusBanner.value = null
  }

  fun showBanner(message: String) {
    _statusBanner.value = message
  }

  fun setActiveToolTab(tab: EditorToolTab) {
    _activeToolTab.value = if (_activeToolTab.value == tab) EditorToolTab.NONE else tab
  }

  fun setPlayheadMs(ms: Long) {
    _playheadMs.value = ms.coerceIn(0L, _project.value.totalDurationMs)
  }

  fun stepFrame(forward: Boolean, fps: Int = 30) {
    val frameMs = (1000L / fps.coerceAtLeast(1)).coerceAtLeast(16L)
    val delta = if (forward) frameMs else -frameMs
    setPlayheadMs(_playheadMs.value + delta)
  }

  fun setIsPlaying(playing: Boolean) {
    _isPlaying.value = playing
  }

  fun adjustTimelineZoom(delta: Float) {
    _timelineZoom.value = (_timelineZoom.value + delta).coerceIn(0.5f, 3.0f)
  }

  fun toggleBeforeAfterSplit() {
    _beforeAfterSplit.value = !_beforeAfterSplit.value
  }

  fun selectClip(clipId: String?) { _selectedClipId.value = clipId }
  fun selectVfx(vfxId: String?) { _selectedVfxId.value = vfxId }
  fun selectText(textId: String?) { _selectedTextId.value = textId }
  fun selectAudio(audioId: String?) { _selectedAudioId.value = audioId }

  private fun commitProjectEdit(mutator: (VideoProject) -> VideoProject) {
    val current = _project.value
    undoStack.addLast(current)
    if (undoStack.size > 30) undoStack.removeFirst()
    redoStack.clear()
    val updated = mutator(current).copy(updatedAtMillis = System.currentTimeMillis())
    _project.value = updated
    _canUndo.value = undoStack.isNotEmpty()
    _canRedo.value = false
    persistProjectAsync(updated)
  }

  fun undo() {
    val prev = undoStack.removeLastOrNull() ?: return
    redoStack.addLast(_project.value)
    _project.value = prev
    _canUndo.value = undoStack.isNotEmpty()
    _canRedo.value = redoStack.isNotEmpty()
    persistProjectAsync(prev)
  }

  fun redo() {
    val next = redoStack.removeLastOrNull() ?: return
    undoStack.addLast(_project.value)
    _project.value = next
    _canUndo.value = undoStack.isNotEmpty()
    _canRedo.value = redoStack.isNotEmpty()
    persistProjectAsync(next)
  }

  private fun persistProjectAsync(proj: VideoProject) {
    viewModelScope.launch {
      val json = timelineJson.encodeToString(proj)
      dao.upsertProject(
        LocalProjectEntity(
          id = proj.id,
          title = proj.title,
          aspectRatio = proj.aspectRatio,
          durationMs = proj.totalDurationMs,
          clipCount = proj.clips.size,
          thumbnailUri = proj.thumbnailUri ?: proj.clips.firstOrNull()?.uriString,
          projectJson = json,
          updatedAtMillis = proj.updatedAtMillis
        )
      )
      prefsStore.setRecoveryProjectId(proj.id)
      cloudRepo?.upsertProject(
        projectId = proj.id,
        title = proj.title,
        durationMs = proj.totalDurationMs,
        aspectRatio = proj.aspectRatio,
        clipCount = proj.clips.size,
        thumbnailUri = proj.thumbnailUri ?: proj.clips.firstOrNull()?.uriString,
        timelineSummary = "${proj.clips.size} clips • ${proj.vfxLayers.size} VFX • ${proj.textLayers.size} Text"
      )
    }
  }

  fun createNewProject(
    context: Context,
    title: String,
    aspectRatio: String,
    uris: List<Uri>,
    template: TemplateCatalogItem? = null
  ) {
    viewModelScope.launch {
      val clips = withContext(Dispatchers.IO) {
        uris.mapIndexed { idx, uri ->
          val mime = context.contentResolver.getType(uri) ?: ""
          val isImage = mime.startsWith("image/")
          val dur = if (isImage) 4000L else VexoraExportManager.readMediaDurationMs(context, uri)
          VideoClip(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            uriString = uri.toString(),
            displayName = "Clip ${idx + 1}",
            isImage = isImage,
            originalDurationMs = dur,
            trimStartMs = 0L,
            trimEndMs = dur
          )
        }
      }
      val newId = "proj_${UUID.randomUUID().toString().take(8)}"
      val vfx = template?.let { tpl ->
        EffectCatalogs.vfxItems.find { it.id == tpl.vfxId }?.let { item ->
          listOf(
            VfxLayerItem(
              id = "vfx_${UUID.randomUUID().toString().take(6)}",
              effectId = item.id,
              name = item.name,
              category = item.category
            )
          )
        }
      } ?: emptyList()

      val texts = template?.let { tpl ->
        listOf(
          TextLayerItem(
            id = "txt_${UUID.randomUUID().toString().take(6)}",
            text = tpl.textPreset,
            styleId = "neon_glow",
            animationId = "fade"
          )
        )
      } ?: emptyList()

      val lut = template?.let { tpl ->
        EffectCatalogs.luts.find { it.id == tpl.lutId }
      }

      val fresh = VideoProject(
        id = newId,
        title = title.ifBlank { "Vexora Edit" },
        aspectRatio = template?.aspectRatio ?: aspectRatio,
        clips = clips,
        vfxLayers = vfx,
        textLayers = texts,
        colorGrade = if (lut != null) ColorGradeConfig(lutId = lut.id, lutName = lut.name) else ColorGradeConfig(),
        thumbnailUri = clips.firstOrNull()?.uriString
      )
      undoStack.clear()
      redoStack.clear()
      _canUndo.value = false
      _canRedo.value = false
      _project.value = fresh
      _selectedClipId.value = clips.firstOrNull()?.id
      _playheadMs.value = 0L
      persistProjectAsync(fresh)
    }
  }

  fun openLocalProject(projectId: String) {
    viewModelScope.launch {
      val entity = dao.getProjectById(projectId) ?: return@launch
      try {
        val loaded = timelineJson.decodeFromString<VideoProject>(entity.projectJson)
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        _project.value = loaded
        _selectedClipId.value = loaded.clips.firstOrNull()?.id
        _playheadMs.value = 0L
      } catch (e: Exception) {
        _statusBanner.value = "Failed to restore project: ${e.localizedMessage}"
      }
    }
  }

  fun deleteProject(projectId: String) {
    viewModelScope.launch {
      dao.deleteProjectById(projectId)
      cloudRepo?.deleteProject(projectId)
    }
  }

  fun importMediaIntoCurrentProject(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      val added = withContext(Dispatchers.IO) {
        uris.mapIndexed { idx, uri ->
          val mime = context.contentResolver.getType(uri) ?: ""
          val isImage = mime.startsWith("image/")
          val dur = if (isImage) 4000L else VexoraExportManager.readMediaDurationMs(context, uri)
          VideoClip(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            uriString = uri.toString(),
            displayName = "Clip ${_project.value.clips.size + idx + 1}",
            isImage = isImage,
            originalDurationMs = dur,
            trimStartMs = 0L,
            trimEndMs = dur
          )
        }
      }
      commitProjectEdit { p ->
        p.copy(
          clips = p.clips + added,
          thumbnailUri = p.thumbnailUri ?: added.firstOrNull()?.uriString
        )
      }
      if (_selectedClipId.value == null) {
        _selectedClipId.value = added.firstOrNull()?.id
      }
    }
  }

  fun openPrebuiltProject(builtProject: VideoProject) {
    undoStack.clear()
    redoStack.clear()
    _canUndo.value = false
    _canRedo.value = false
    _project.value = builtProject
    _selectedClipId.value = builtProject.clips.firstOrNull()?.id
    _playheadMs.value = 0L
    persistProjectAsync(builtProject)
  }

  fun appendImageFileToProject(imageFile: File, label: String, durationMs: Long = 4000L) {
    val clip = VideoClip(
      id = "clip_${UUID.randomUUID().toString().take(8)}",
      uriString = Uri.fromFile(imageFile).toString(),
      displayName = label.ifBlank { "AI Photo" }.take(28),
      isImage = true,
      originalDurationMs = durationMs,
      trimStartMs = 0L,
      trimEndMs = durationMs
    )
    commitProjectEdit { p ->
      p.copy(
        clips = p.clips + clip,
        thumbnailUri = p.thumbnailUri ?: clip.uriString
      )
    }
    _selectedClipId.value = clip.id
  }

  fun renameProject(newTitle: String) {
    val clean = newTitle.trim().take(100)
    if (clean.isEmpty()) return
    commitProjectEdit { it.copy(title = clean) }
  }

  fun setAspectRatio(ratio: String) {
    commitProjectEdit { it.copy(aspectRatio = ratio) }
  }

  fun splitSelectedClipAtPlayhead() {
    val clipId = _selectedClipId.value ?: _project.value.clips.firstOrNull()?.id ?: return
    val p = _project.value
    val idx = p.clips.indexOfFirst { it.id == clipId }
    if (idx < 0) return
    val clip = p.clips[idx]
    val clipStartTimeline = p.clips.take(idx).sumOf { it.effectiveDurationMs }
    val offsetInClipTimeline = (_playheadMs.value - clipStartTimeline).coerceIn(300L, clip.effectiveDurationMs - 300L)
    if (clip.effectiveDurationMs < 700L) {
      _statusBanner.value = "Clip is too short to split."
      return
    }
    val rawOffset = (offsetInClipTimeline * clip.speed).toLong()
    val splitPoint = (clip.trimStartMs + rawOffset).coerceIn(clip.trimStartMs + 300L, clip.trimEndMs - 300L)
    val firstHalf = clip.copy(trimEndMs = splitPoint)
    val secondHalf = clip.copy(
      id = "clip_${UUID.randomUUID().toString().take(8)}",
      displayName = "${clip.displayName} (B)",
      trimStartMs = splitPoint
    )
    commitProjectEdit { proj ->
      val mutable = proj.clips.toMutableList()
      mutable[idx] = firstHalf
      mutable.add(idx + 1, secondHalf)
      proj.copy(clips = mutable)
    }
    _selectedClipId.value = secondHalf.id
  }

  fun trimSelectedClip(startMs: Long, endMs: Long) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(
        clips = proj.clips.map { c ->
          if (c.id == clipId) {
            val safeStart = startMs.coerceIn(0L, c.originalDurationMs - 300L)
            val safeEnd = endMs.coerceIn(safeStart + 300L, c.originalDurationMs)
            c.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
          } else c
        }
      )
    }
  }

  fun deleteSelectedClip() {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.filterNot { it.id == clipId })
    }
    _selectedClipId.value = _project.value.clips.firstOrNull()?.id
  }

  fun mergeSelectedWithNext() {
    val clipId = _selectedClipId.value ?: return
    val p = _project.value
    val idx = p.clips.indexOfFirst { it.id == clipId }
    if (idx < 0 || idx >= p.clips.lastIndex) {
      _statusBanner.value = "Select a clip followed by another clip to merge."
      return
    }
    val first = p.clips[idx]
    val second = p.clips[idx + 1]
    val merged = if (first.uriString == second.uriString) {
      first.copy(
        trimStartMs = minOf(first.trimStartMs, second.trimStartMs),
        trimEndMs = maxOf(first.trimEndMs, second.trimEndMs),
        displayName = "${first.displayName} (Merged)"
      )
    } else {
      first.copy(
        trimEndMs = first.originalDurationMs,
        displayName = "${first.displayName} + ${second.displayName}"
      )
    }
    commitProjectEdit { proj ->
      val list = proj.clips.toMutableList()
      list[idx] = merged
      list.removeAt(idx + 1)
      proj.copy(clips = list)
    }
  }

  fun copySelectedClip() {
    val clipId = _selectedClipId.value ?: return
    clipboardClip = _project.value.clips.find { it.id == clipId }
    _hasClipboard.value = clipboardClip != null
    if (clipboardClip != null) _statusBanner.value = "Clip copied to clipboard"
  }

  fun pasteClipboardClip() {
    val src = clipboardClip ?: return
    val pasted = src.copy(
      id = "clip_${UUID.randomUUID().toString().take(8)}",
      displayName = "${src.displayName} Copy"
    )
    commitProjectEdit { it.copy(clips = it.clips + pasted) }
    _selectedClipId.value = pasted.id
  }

  fun rotateSelectedClip(deltaDegrees: Float = 90f) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(rotationDegrees = (it.rotationDegrees + deltaDegrees) % 360f) else it })
    }
  }

  fun updateSelectedClipCrop(cropRect: CropRect) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(cropRect = cropRect) else it })
    }
  }

  fun toggleReverseSelectedClip() {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(isReversed = !it.isReversed) else it })
    }
  }

  fun addFreezeFrameFromSelectedClip() {
    val clipId = _selectedClipId.value ?: return
    val clip = _project.value.clips.find { it.id == clipId } ?: return
    val freezeClip = clip.copy(
      id = "clip_${UUID.randomUUID().toString().take(8)}",
      displayName = "Freeze Frame",
      isFrozen = true,
      freezePositionMs = _playheadMs.value
    )
    commitProjectEdit { proj ->
      val idx = proj.clips.indexOfFirst { it.id == clipId }
      val list = proj.clips.toMutableList()
      list.add((idx + 1).coerceAtMost(list.size), freezeClip)
      proj.copy(clips = list)
    }
  }

  fun setSelectedClipSpeed(speed: Float) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(speed = speed.coerceIn(0.25f, 8f)) else it })
    }
  }

  fun setSelectedClipSpeedRamp(points: List<SpeedRampPoint>) {
    val clipId = _selectedClipId.value ?: return
    val avg = if (points.isNotEmpty()) points.map { it.speedMultiplier }.average().toFloat() else 1f
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(speedRampPoints = points, speed = avg) else it })
    }
  }

  fun addKeyframeToSelectedClip(keyframe: KeyframePoint) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(keyframes = it.keyframes + keyframe) else it })
    }
  }

  fun setSelectedClipTransition(transition: TransitionConfig) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(transitionIn = transition) else it })
    }
  }

  fun toggleSelectedClipMute() {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(audioMuted = !it.audioMuted) else it })
    }
  }

  fun setSelectedClipVolume(volume: Float) {
    val clipId = _selectedClipId.value ?: return
    commitProjectEdit { proj ->
      proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(audioVolume = volume.coerceIn(0f, 1.5f)) else it })
    }
  }

  // VFX
  fun addVfxLayer(item: VfxCatalogItem) {
    val layer = VfxLayerItem(
      id = "vfx_${UUID.randomUUID().toString().take(8)}",
      effectId = item.id,
      name = item.name,
      category = item.category,
      startMs = _playheadMs.value
    )
    commitProjectEdit { it.copy(vfxLayers = it.vfxLayers + layer) }
    _selectedVfxId.value = layer.id
  }

  fun updateVfxLayer(updated: VfxLayerItem) {
    commitProjectEdit { proj ->
      proj.copy(vfxLayers = proj.vfxLayers.map { if (it.id == updated.id) updated else it })
    }
  }

  fun removeVfxLayer(id: String) {
    commitProjectEdit { proj ->
      proj.copy(vfxLayers = proj.vfxLayers.filterNot { it.id == id })
    }
    if (_selectedVfxId.value == id) _selectedVfxId.value = null
  }

  // Text
  fun addTextLayer(layer: TextLayerItem) {
    commitProjectEdit { it.copy(textLayers = it.textLayers + layer) }
    _selectedTextId.value = layer.id
  }

  fun updateTextLayer(updated: TextLayerItem) {
    commitProjectEdit { proj ->
      proj.copy(textLayers = proj.textLayers.map { if (it.id == updated.id) updated else it })
    }
  }

  fun removeTextLayer(id: String) {
    commitProjectEdit { proj ->
      proj.copy(textLayers = proj.textLayers.filterNot { it.id == id })
    }
    if (_selectedTextId.value == id) _selectedTextId.value = null
  }

  // Color / LUT / Filter
  fun updateColorGrade(transform: (ColorGradeConfig) -> ColorGradeConfig) {
    commitProjectEdit { it.copy(colorGrade = transform(it.colorGrade)) }
  }

  fun resetColorGrade() {
    commitProjectEdit { it.copy(colorGrade = ColorGradeConfig()) }
  }

  // Advanced Overlays
  fun updateAdvancedOverlay(transform: (OverlayAdvancedConfig) -> OverlayAdvancedConfig) {
    commitProjectEdit { it.copy(advancedOverlay = transform(it.advancedOverlay)) }
  }

  // Audio Studio
  fun addMusicTrack(context: Context, uri: Uri, title: String) {
    viewModelScope.launch {
      val dur = withContext(Dispatchers.IO) { VexoraExportManager.readMediaDurationMs(context, uri) }
      val wave = AudioStudioEngine.extractWaveformSamples(context, uri)
      val track = AudioTrackItem(
        id = "aud_${UUID.randomUUID().toString().take(8)}",
        title = title.ifBlank { "Music Track" },
        uriString = uri.toString(),
        trackType = "MUSIC",
        startOffsetMs = _playheadMs.value,
        trimEndMs = dur,
        waveformSamples = wave
      )
      commitProjectEdit { it.copy(audioTracks = it.audioTracks + track) }
      _selectedAudioId.value = track.id
    }
  }

  fun addSynthesizedSfx(context: Context, sfx: SfxCatalogItem) {
    viewModelScope.launch {
      val file = AudioStudioEngine.generateSfxWavFile(context, sfx)
      val uri = Uri.fromFile(file)
      val wave = AudioStudioEngine.extractWaveformSamples(context, uri)
      val track = AudioTrackItem(
        id = "aud_${UUID.randomUUID().toString().take(8)}",
        title = sfx.name,
        uriString = uri.toString(),
        trackType = "SFX",
        startOffsetMs = _playheadMs.value,
        trimEndMs = sfx.durationMs,
        waveformSamples = wave
      )
      commitProjectEdit { it.copy(audioTracks = it.audioTracks + track) }
      _selectedAudioId.value = track.id
    }
  }

  fun addRecordedVoiceover(context: Context, filePath: String) {
    viewModelScope.launch {
      val uri = Uri.parse("file://$filePath")
      val dur = withContext(Dispatchers.IO) { VexoraExportManager.readMediaDurationMs(context, uri) }
      val wave = AudioStudioEngine.extractWaveformSamples(context, uri)
      val track = AudioTrackItem(
        id = "aud_${UUID.randomUUID().toString().take(8)}",
        title = "Voiceover",
        uriString = uri.toString(),
        trackType = "VOICEOVER",
        startOffsetMs = _playheadMs.value,
        trimEndMs = dur,
        waveformSamples = wave
      )
      commitProjectEdit { it.copy(audioTracks = it.audioTracks + track) }
      _selectedAudioId.value = track.id
    }
  }

  fun updateAudioTrack(updated: AudioTrackItem) {
    commitProjectEdit { proj ->
      proj.copy(audioTracks = proj.audioTracks.map { if (it.id == updated.id) updated else it })
    }
  }

  fun splitSelectedAudioAtPlayhead() {
    val audioId = _selectedAudioId.value ?: return
    val track = _project.value.audioTracks.find { it.id == audioId } ?: return
    val len = (track.trimEndMs - track.trimStartMs)
    if (len < 600L) return
    val mid = track.trimStartMs + len / 2L
    val first = track.copy(trimEndMs = mid)
    val second = track.copy(
      id = "aud_${UUID.randomUUID().toString().take(8)}",
      title = "${track.title} (B)",
      startOffsetMs = track.startOffsetMs + (mid - track.trimStartMs),
      trimStartMs = mid
    )
    commitProjectEdit { proj ->
      val list = proj.audioTracks.toMutableList()
      val idx = list.indexOfFirst { it.id == audioId }
      if (idx >= 0) {
        list[idx] = first
        list.add(idx + 1, second)
      }
      proj.copy(audioTracks = list)
    }
  }

  fun removeAudioTrack(id: String) {
    commitProjectEdit { proj -> proj.copy(audioTracks = proj.audioTracks.filterNot { it.id == id }) }
    if (_selectedAudioId.value == id) _selectedAudioId.value = null
  }

  // Favorites & Custom Presets
  fun toggleFavorite(itemType: String, itemId: String, itemName: String, configJson: String? = null) {
    val favId = "${itemType}_$itemId"
    viewModelScope.launch {
      val exists = localFavorites.value.any { it.id == favId }
      if (exists) {
        dao.deleteFavoriteById(favId)
        cloudRepo?.removeFavorite(favId)
      } else {
        dao.upsertFavorite(
          LocalFavoriteEntity(
            id = favId,
            itemType = itemType,
            itemId = itemId,
            itemName = itemName,
            configJson = configJson,
            createdAtMillis = System.currentTimeMillis()
          )
        )
        cloudRepo?.addFavorite(itemType, itemId, itemName, configJson)
      }
    }
  }

  fun saveCustomPreset(presetType: String, name: String, payloadJson: String) {
    val clean = name.trim().ifBlank { "Custom $presetType" }
    val id = "preset_${UUID.randomUUID().toString().take(8)}"
    viewModelScope.launch {
      dao.upsertCustomPreset(
        CustomPresetEntity(
          id = id,
          presetType = presetType,
          name = clean,
          payloadJson = payloadJson,
          createdAtMillis = System.currentTimeMillis()
        )
      )
      cloudRepo?.addFavorite("TEXT_PRESET", id, clean, payloadJson)
      _statusBanner.value = "Saved '$clean' preset"
    }
  }

  fun recordExportCompleted(
    projectTitle: String,
    resolution: String,
    fps: Int,
    format: String,
    codec: String,
    fileSizeBytes: Long,
    durationMs: Long,
    outputUri: String,
    status: String
  ) {
    val id = "exp_${UUID.randomUUID().toString().take(8)}"
    viewModelScope.launch {
      dao.insertExport(
        LocalExportEntity(
          id = id,
          projectTitle = projectTitle,
          resolution = resolution,
          fps = fps,
          format = format,
          codec = codec,
          fileSizeBytes = fileSizeBytes,
          durationMs = durationMs,
          outputUri = outputUri,
          status = status,
          createdAtMillis = System.currentTimeMillis()
        )
      )
      cloudRepo?.recordExport(
        exportId = id,
        projectTitle = projectTitle,
        resolution = resolution,
        fps = fps,
        format = format,
        codec = codec,
        fileSizeBytes = fileSizeBytes,
        durationMs = durationMs,
        outputUri = outputUri,
        status = status
      )
    }
  }

  // Preferences updates
  fun setDarkMode(enabled: Boolean) = viewModelScope.launch { prefsStore.setDarkMode(enabled) }
  fun setLanguage(code: String) = viewModelScope.launch { prefsStore.setLanguage(code) }
  fun setDefaultExportQuality(q: String) = viewModelScope.launch { prefsStore.setDefaultExportQuality(q) }
  fun setDefaultFps(fps: Int) = viewModelScope.launch { prefsStore.setDefaultFps(fps) }
  fun setProxyMode(enabled: Boolean) = viewModelScope.launch { prefsStore.setProxyMode(enabled) }
  fun setHardwareAccel(enabled: Boolean) = viewModelScope.launch { prefsStore.setHardwareAccel(enabled) }
  fun setNotifications(enabled: Boolean) = viewModelScope.launch { prefsStore.setNotificationsEnabled(enabled) }
  fun markPermissionsPromptShown() = viewModelScope.launch { prefsStore.setPermissionsPromptShown(true) }

  fun activateGuestProfile(initialName: String = "Vexora Creator") {
    viewModelScope.launch {
      val cleanName = initialName.trim().ifBlank { "Vexora Creator" }
      val accountId = prefsStore.activateOrGetGuestProfile(cleanName)
      if (cleanName != "Vexora Creator") {
        prefsStore.updateGuestName(cleanName)
      }
      _statusBanner.value = "Account Ready ($accountId) • Pro Max Free Unlocked!"
    }
  }

  fun updateGuestName(name: String) {
    viewModelScope.launch {
      prefsStore.updateGuestName(name)
      _statusBanner.value = "Updated creator display name"
    }
  }

  fun clearGuestProfile() {
    viewModelScope.launch {
      prefsStore.clearGuestProfile()
      _statusBanner.value = "Account session reset."
    }
  }

  fun setUpdateRepoSlug(slug: String) {
    viewModelScope.launch {
      prefsStore.setUpdateRepoSlug(slug)
      checkForAppUpdates(repoSlugOverride = slug, silent = false)
    }
  }

  fun checkForAppUpdates(repoSlugOverride: String? = null, silent: Boolean = false) {
    val slug = (repoSlugOverride ?: preferences.value.updateRepoSlug)
      .ifBlank { AppUpdateManager.defaultRepoSlug() }
    if (slug.isBlank()) {
      if (!silent) {
        _appUpdateState.value = AppUpdateUiState.Error(
          "No GitHub repository linked yet. Enter owner/repo in Settings -> App Updates."
        )
      }
      return
    }
    viewModelScope.launch {
      if (!silent) {
        _appUpdateState.value = AppUpdateUiState.Checking
      }
      val result = AppUpdateManager.checkForUpdate(repoSlug = slug)
      if (!silent || result is AppUpdateUiState.UpdateAvailable) {
        _appUpdateState.value = result
      }
    }
  }

  fun isGateUnlocked(gate: PlanGate, tier: MembershipTier): Boolean = true
}

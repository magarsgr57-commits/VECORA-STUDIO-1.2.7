package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.attemptAutoSignIn
import com.example.auth.configureAppCheck
import com.example.auth.signOutGoogle
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.stringsFor
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesStore
import com.example.data.local.VexoraDatabase
import com.example.data.remote.VexoraCloudRepository
import com.example.model.EffectCatalogs
import com.example.model.MembershipTier
import com.example.model.TemplateCatalogItem
import com.example.model.TextLayerItem
import com.example.permissions.StudioPermissionsDialog
import com.example.permissions.StudioPermissionsHelper
import com.example.ui.components.VexoraPrimaryBrush
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.GeminiAssistantScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProUpgradeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectsLibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraTheme
import com.example.update.AppUpdateAvailableDialog
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateUiState
import com.example.viewmodel.CloudSessionViewModel
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.GeminiAssistantViewModel
import com.example.viewmodel.StudioViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab {
  HOME, TEMPLATES, PROJECTS, PROFILE
}

private enum class FullScreenDestination {
  NONE, EDITOR, EXPORT, SETTINGS, PRO_UPGRADE, GEMINI_ASSISTANT
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    val prefsStore = UserPreferencesStore(applicationContext)

    setContent {
      val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
      val language = remember(prefs.languageCode) {
        AppLanguage.entries.firstOrNull { it.code == prefs.languageCode } ?: AppLanguage.EN
      }
      val strings = remember(language) { stringsFor(language) }

      VexoraTheme(darkTheme = prefs.darkMode) {
        VexoraAppRoot(
          prefs = prefs,
          prefsStore = prefsStore,
          strings = strings
        )
      }
    }
  }
}

@Composable
private fun VexoraAppRoot(
  prefs: UserPreferences,
  prefsStore: UserPreferencesStore,
  strings: com.example.data.i18n.AppStrings
) {
  var showSplash by rememberSaveable { mutableStateOf(true) }

  var currentUser by remember {
    mutableStateOf<FirebaseUser?>(runCatching { Firebase.auth.currentUser }.getOrNull())
  }
  DisposableEffect(Unit) {
    val auth = runCatching { Firebase.auth }.getOrNull()
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      currentUser = firebaseAuth.currentUser
    }
    auth?.addAuthStateListener(listener)
    onDispose {
      auth?.removeAuthStateListener(listener)
    }
  }

  if (showSplash) {
    SplashScreen(
      strings = strings,
      onSplashFinished = { showSplash = false }
    )
  } else {
    VexoraStudioShell(
      currentUser = currentUser,
      prefs = prefs,
      prefsStore = prefsStore,
      strings = strings
    )
  }
}

@Composable
private fun VexoraStudioShell(
  currentUser: FirebaseUser?,
  prefs: UserPreferences,
  prefsStore: UserPreferencesStore,
  strings: com.example.data.i18n.AppStrings
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) {
    runCatching { CredentialManager.create(context) }.getOrNull()
  }

  val database = remember(context) { VexoraDatabase.getInstance(context) }
  val dao = remember(database) { database.vexoraDao() }
  val firestore = remember(context) {
    runCatching {
      FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }.getOrNull()
  }

  val uid = currentUser?.uid
  val cloudRepo = remember(uid, firestore) {
    if (uid != null && firestore != null) VexoraCloudRepository(db = firestore) else null
  }

  val cloudVm: CloudSessionViewModel? = if (uid != null && cloudRepo != null) {
    key(uid) {
      val vm: CloudSessionViewModel = viewModel(
        key = "cloud_session_$uid",
        factory = object : ViewModelProvider.Factory {
          @Suppress("UNCHECKED_CAST")
          override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CloudSessionViewModel(cloudRepo = cloudRepo, currentUserId = uid) as T
          }
        }
      )
      LaunchedEffect(uid) {
        vm.initializeProfile(
          username = currentUser.displayName ?: "Vexora Creator",
          photoUrl = currentUser.photoUrl?.toString(),
          language = prefs.languageCode,
          themeMode = if (prefs.darkMode) "DARK" else "LIGHT"
        )
      }
      vm
    }
  } else {
    null
  }

  val sessionScopeKey = uid ?: "unauthenticated_session"
  val studioVm: StudioViewModel = key(sessionScopeKey) {
    viewModel(
      key = "studio_$sessionScopeKey",
      factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return StudioViewModel(dao = dao, prefsStore = prefsStore, cloudRepo = cloudRepo) as T
        }
      }
    )
  }

  val geminiVm: GeminiAssistantViewModel = viewModel(key = "gemini_studio_$sessionScopeKey")

  val cloudProfileState = cloudVm?.profileState?.collectAsStateWithLifecycle()?.value
  val cloudProfile = (cloudProfileState as? UiState.Success)?.data
  val profileInitState = cloudVm?.profileInitState?.collectAsStateWithLifecycle()?.value
  val profileSyncError = (profileInitState as? UiState.Error)?.message
  val membershipTier = if (cloudVm != null) {
    cloudVm.membershipTier.collectAsStateWithLifecycle().value
  } else {
    MembershipTier.FREE
  }
  val cloudPurchases = if (cloudVm != null) {
    val state = cloudVm.cloudPurchasesState.collectAsStateWithLifecycle().value
    (state as? UiState.Success)?.data.orEmpty()
  } else {
    emptyList()
  }

  val recentProjects by studioVm.localProjects.collectAsStateWithLifecycle()
  val favorites by studioVm.localFavorites.collectAsStateWithLifecycle()
  val exports by studioVm.localExports.collectAsStateWithLifecycle()
  val banner by studioVm.statusBanner.collectAsStateWithLifecycle()
  val appUpdateState by studioVm.appUpdateState.collectAsStateWithLifecycle()

  var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }
  var dismissedUpdateTag by rememberSaveable { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    if (currentUser == null && !autoSignInAttempted && credentialManager != null) {
      autoSignInAttempted = true
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {},
        onUnauthenticated = {},
        scope = scope
      )
    }
    studioVm.checkForAppUpdates(silent = true)
  }

  var activeTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
  var fullScreen by rememberSaveable { mutableStateOf(FullScreenDestination.NONE) }

  var showPermissionsDialog by remember(uid) {
    mutableStateOf(
      !prefs.permissionsPromptShown && !StudioPermissionsHelper.checkAll(context).allGranted
    )
  }
  LaunchedEffect(prefs.permissionsPromptShown) {
    if (prefs.permissionsPromptShown) {
      showPermissionsDialog = false
    }
  }
  if (showPermissionsDialog && fullScreen == FullScreenDestination.NONE) {
    StudioPermissionsDialog(
      onDismiss = {
        showPermissionsDialog = false
        studioVm.markPermissionsPromptShown()
      }
    )
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(banner) {
    val msg = banner
    if (msg != null && fullScreen != FullScreenDestination.EDITOR) {
      snackbarHostState.showSnackbar(msg)
      studioVm.clearBanner()
    }
  }

  val hasGuestAccount = !prefs.guestId.isNullOrBlank()
  val hasCreatorAccount = currentUser != null || hasGuestAccount

  val availableUpdate = appUpdateState as? AppUpdateUiState.UpdateAvailable
  if (availableUpdate != null &&
    dismissedUpdateTag != availableUpdate.info.tagName &&
    fullScreen == FullScreenDestination.NONE
  ) {
    AppUpdateAvailableDialog(
      info = availableUpdate.info,
      currentVersion = AppUpdateManager.currentVersionName(),
      onUpdateNow = {
        dismissedUpdateTag = availableUpdate.info.tagName
        AppUpdateManager.launchUpdateInstall(context, availableUpdate.info)
      },
      onDismiss = {
        dismissedUpdateTag = availableUpdate.info.tagName
      }
    )
  }

  fun requireAccountInProfile(): Boolean {
    if (hasCreatorAccount) return true
    fullScreen = FullScreenDestination.NONE
    activeTab = MainTab.PROFILE
    scope.launch {
      snackbarHostState.showSnackbar("Sign up with Google or create a Guest ID in Profile first.")
    }
    return false
  }

  val newProjectPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
  ) { uris: List<Uri> ->
    if (uris.isNotEmpty() && requireAccountInProfile()) {
      studioVm.createNewProject(
        context = context,
        title = "Vexora Edit ${recentProjects.size + 1}",
        aspectRatio = "9:16",
        uris = uris,
        template = null
      )
      fullScreen = FullScreenDestination.EDITOR
    }
  }

  fun startProjectWithMedia(uris: List<Uri>, template: TemplateCatalogItem?) {
    if (!requireAccountInProfile()) return
    studioVm.createNewProject(
      context = context,
      title = template?.title ?: "Vexora Edit ${recentProjects.size + 1}",
      aspectRatio = template?.aspectRatio ?: "9:16",
      uris = uris,
      template = template
    )
    fullScreen = FullScreenDestination.EDITOR
  }

  val resolvedUsername = cloudProfile?.username
    ?: currentUser?.displayName
    ?: prefs.guestName
    ?: ""
  val resolvedHandle = cloudProfile?.vexoraHandle
    ?: uid?.let { "Vexora_${it.takeLast(4).uppercase()}" }
    ?: prefs.guestId
    ?: ""
  val resolvedPhoto = cloudProfile?.photoUrl ?: currentUser?.photoUrl?.toString()

  if (fullScreen != FullScreenDestination.NONE) {
    BackHandler {
      fullScreen = when (fullScreen) {
        FullScreenDestination.EXPORT -> FullScreenDestination.EDITOR
        else -> FullScreenDestination.NONE
      }
    }
  } else if (activeTab != MainTab.HOME) {
    BackHandler {
      activeTab = MainTab.HOME
    }
  }

  when (fullScreen) {
    FullScreenDestination.EDITOR -> {
      VideoEditorScreen(
        strings = strings,
        studioVm = studioVm,
        membershipTier = membershipTier,
        lowResProxyEnabled = prefs.lowResProxyMode,
        onNavigateBack = { fullScreen = FullScreenDestination.NONE },
        onOpenExport = { fullScreen = FullScreenDestination.EXPORT },
        onOpenProUpgrade = { fullScreen = FullScreenDestination.PRO_UPGRADE },
        onOpenGeminiAssistant = { fullScreen = FullScreenDestination.GEMINI_ASSISTANT }
      )
    }
    FullScreenDestination.GEMINI_ASSISTANT -> {
      GeminiAssistantScreen(
        assistantVm = geminiVm,
        membershipTier = membershipTier,
        onApplyRecipeToTimeline = { recipe ->
          val lut = EffectCatalogs.luts.find { it.id == recipe.lutId }
          studioVm.updateColorGrade { grade ->
            grade.copy(
              lutId = lut?.id ?: grade.lutId,
              lutName = lut?.name ?: grade.lutName,
              contrast = recipe.contrastAdjust,
              saturation = recipe.saturationAdjust,
              temperature = recipe.temperatureAdjust
            )
          }
          EffectCatalogs.vfxItems.find { it.id == recipe.vfxId }?.let { vfx ->
            studioVm.addVfxLayer(vfx)
          }
          if (recipe.titleOverlay.isNotBlank()) {
            studioVm.addTextLayer(
              TextLayerItem(
                id = "txt_${java.util.UUID.randomUUID().toString().take(6)}",
                text = recipe.titleOverlay.take(32),
                styleId = "neon_glow",
                animationId = "fade"
              )
            )
          }
          studioVm.showBanner("Applied Gemini Recipe: ${recipe.recipeName}")
          fullScreen = FullScreenDestination.EDITOR
        },
        onAddAiPhotoToTimeline = { imageFile, label ->
          studioVm.appendImageFileToProject(imageFile, label)
          studioVm.showBanner("AI Photo added to timeline")
          fullScreen = FullScreenDestination.EDITOR
        },
        onOpenAiVideoProject = { generatedProj ->
          studioVm.openPrebuiltProject(generatedProj)
          studioVm.showBanner("Loaded AI Video project into Pro Editor")
          fullScreen = FullScreenDestination.EDITOR
        },
        onBack = { fullScreen = FullScreenDestination.NONE }
      )
    }
    FullScreenDestination.EXPORT -> {
      ExportScreen(
        studioVm = studioVm,
        membershipTier = membershipTier,
        defaultQuality = prefs.defaultExportQuality,
        defaultFps = prefs.defaultFps,
        onBack = { fullScreen = FullScreenDestination.EDITOR },
        onOpenProUpgrade = { fullScreen = FullScreenDestination.PRO_UPGRADE }
      )
    }
    FullScreenDestination.SETTINGS -> {
      SettingsScreen(
        strings = strings,
        prefs = prefs,
        appUpdateState = appUpdateState,
        onSetLanguage = { code ->
          studioVm.setLanguage(code)
          cloudVm?.updateCloudSettings(language = code)
        },
        onSetDarkMode = { dark ->
          studioVm.setDarkMode(dark)
          cloudVm?.updateCloudSettings(themeMode = if (dark) "DARK" else "LIGHT")
        },
        onSetDefaultQuality = { q ->
          studioVm.setDefaultExportQuality(q)
          cloudVm?.updateCloudSettings(defaultExportQuality = q)
        },
        onSetDefaultFps = { fps ->
          studioVm.setDefaultFps(fps)
          cloudVm?.updateCloudSettings(defaultFps = fps)
        },
        onSetProxyMode = { studioVm.setProxyMode(it) },
        onSetHardwareAccel = { studioVm.setHardwareAccel(it) },
        onSetNotifications = { studioVm.setNotifications(it) },
        onCheckForUpdates = { studioVm.checkForAppUpdates(silent = false) },
        onInstallUpdate = { info -> AppUpdateManager.launchUpdateInstall(context, info) },
        onSetUpdateRepoSlug = { slug -> studioVm.setUpdateRepoSlug(slug) },
        onRestorePurchases = { fullScreen = FullScreenDestination.PRO_UPGRADE },
        onBack = { fullScreen = FullScreenDestination.NONE }
      )
    }
    FullScreenDestination.PRO_UPGRADE -> {
      ProUpgradeScreen(
        membershipTier = membershipTier,
        isSignedIn = currentUser != null,
        purchases = cloudPurchases,
        onSubmitPurchaseToken = { productId, orderId, token ->
          cloudVm?.submitPurchase(productId, orderId, token) { res ->
            if (res.isSuccess) {
              studioVm.showBanner("Receipt submitted for server verification.")
            } else {
              studioVm.showBanner("Failed to submit receipt: ${res.exceptionOrNull()?.localizedMessage}")
            }
          }
        },
        onBack = { fullScreen = FullScreenDestination.NONE }
      )
    }
    FullScreenDestination.NONE -> {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.background)
      ) {
        val isWideScreen = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
          Box(
            modifier = contentModifier
              .fillMaxSize()
              .statusBarsPadding()
          ) {
            when (activeTab) {
              MainTab.HOME -> HomeDashboardScreen(
                strings = strings,
                username = resolvedUsername,
                hasCreatorAccount = hasCreatorAccount,
                membershipTier = membershipTier,
                recentProjects = if (hasCreatorAccount) recentProjects else emptyList(),
                recoveryProjectId = if (hasCreatorAccount) prefs.autoSaveRecoveryProjectId else null,
                appUpdateState = appUpdateState,
                onInstallUpdate = { info -> AppUpdateManager.launchUpdateInstall(context, info) },
                onOpenAppUpdates = { fullScreen = FullScreenDestination.SETTINGS },
                onRequireProfileSignUp = { requireAccountInProfile() },
                onStartNewProjectWithMedia = { uris, tpl -> startProjectWithMedia(uris, tpl) },
                onOpenProject = { id ->
                  if (requireAccountInProfile()) {
                    studioVm.openLocalProject(id)
                    fullScreen = FullScreenDestination.EDITOR
                  }
                },
                onDeleteProject = { studioVm.deleteProject(it) },
                onQuickOpenEditorTab = { toolTab: EditorToolTab ->
                  if (requireAccountInProfile()) {
                    studioVm.setActiveToolTab(toolTab)
                    fullScreen = FullScreenDestination.EDITOR
                  }
                },
                onOpenTemplatesTab = { activeTab = MainTab.TEMPLATES },
                onOpenProjectsTab = { activeTab = MainTab.PROJECTS },
                onOpenSettings = { fullScreen = FullScreenDestination.SETTINGS },
                onOpenProUpgrade = { fullScreen = FullScreenDestination.PRO_UPGRADE },
                onOpenGeminiAssistant = {
                  if (requireAccountInProfile()) {
                    fullScreen = FullScreenDestination.GEMINI_ASSISTANT
                  }
                }
              )
              MainTab.TEMPLATES -> TemplatesScreen(
                hasCreatorAccount = hasCreatorAccount,
                membershipTier = membershipTier,
                onRequireProfileSignUp = { requireAccountInProfile() },
                onUseTemplate = { uris, tpl -> startProjectWithMedia(uris, tpl) },
                onOpenProUpgrade = { fullScreen = FullScreenDestination.PRO_UPGRADE }
              )
              MainTab.PROJECTS -> ProjectsLibraryScreen(
                strings = strings,
                hasCreatorAccount = hasCreatorAccount,
                projects = if (hasCreatorAccount) recentProjects else emptyList(),
                onRequireProfileSignUp = { requireAccountInProfile() },
                onOpenProject = { id ->
                  if (requireAccountInProfile()) {
                    studioVm.openLocalProject(id)
                    fullScreen = FullScreenDestination.EDITOR
                  }
                },
                onDeleteProject = { studioVm.deleteProject(it) },
                onCreateNew = { uris -> startProjectWithMedia(uris, null) }
              )
              MainTab.PROFILE -> ProfileScreen(
                strings = strings,
                username = resolvedUsername,
                userHandle = resolvedHandle,
                photoUrl = resolvedPhoto,
                isSignedIn = currentUser != null,
                isGuestActive = hasGuestAccount && currentUser == null,
                profileSyncError = profileSyncError,
                membershipTier = membershipTier,
                projectCount = recentProjects.size,
                favorites = favorites,
                exports = exports,
                onUpdateUsername = { newName ->
                  if (cloudVm != null) {
                    cloudVm.updateCloudSettings(username = newName)
                  } else if (hasGuestAccount) {
                    studioVm.updateGuestName(newName)
                  } else {
                    studioVm.showBanner("Sign up with Google or create a Guest ID first.")
                  }
                },
                onRetryCloudProfileSync = {
                  if (currentUser != null && cloudVm != null) {
                    cloudVm.initializeProfile(
                      username = currentUser.displayName ?: "Vexora Creator",
                      photoUrl = currentUser.photoUrl?.toString(),
                      language = prefs.languageCode,
                      themeMode = if (prefs.darkMode) "DARK" else "LIGHT"
                    )
                  }
                },
                onActivateGuestId = { studioVm.activateGuestProfile() },
                onClearGuestSession = { studioVm.clearGuestProfile() },
                onOpenProjects = { activeTab = MainTab.PROJECTS },
                onOpenSettings = { fullScreen = FullScreenDestination.SETTINGS },
                onOpenProUpgrade = { fullScreen = FullScreenDestination.PRO_UPGRADE },
                onSignOutClicked = {
                  val cm = credentialManager
                  if (cm != null) {
                    signOutGoogle(
                      credentialManager = cm,
                      scope = scope,
                      onSignOutComplete = {
                        studioVm.showBanner("Signed out.")
                      }
                    )
                  } else {
                    runCatching { Firebase.auth.signOut() }
                    studioVm.showBanner("Signed out.")
                  }
                }
              )
            }
          }
        }

        if (isWideScreen) {
          Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
            ) {
              Spacer(Modifier.height(12.dp))
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(VexoraPrimaryBrush)
                  .clickable {
                    if (requireAccountInProfile()) {
                      newProjectPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                      )
                    }
                  }
                  .testTag("rail_new_project_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = strings.newProject, tint = Color.White)
              }
              Spacer(Modifier.height(18.dp))
              NavigationRailItem(
                selected = activeTab == MainTab.HOME,
                onClick = { activeTab = MainTab.HOME },
                icon = { Icon(if (activeTab == MainTab.HOME) Icons.Filled.Home else Icons.Outlined.Home, contentDescription = strings.home) },
                label = { Text(strings.home, maxLines = 1, overflow = TextOverflow.Ellipsis) }
              )
              NavigationRailItem(
                selected = activeTab == MainTab.TEMPLATES,
                onClick = { activeTab = MainTab.TEMPLATES },
                icon = { Icon(if (activeTab == MainTab.TEMPLATES) Icons.Filled.GridView else Icons.Outlined.GridView, contentDescription = strings.templates) },
                label = { Text(strings.templates, maxLines = 1, overflow = TextOverflow.Ellipsis) }
              )
              NavigationRailItem(
                selected = activeTab == MainTab.PROJECTS,
                onClick = { activeTab = MainTab.PROJECTS },
                icon = { Icon(if (activeTab == MainTab.PROJECTS) Icons.Filled.FolderOpen else Icons.Outlined.FolderOpen, contentDescription = strings.projects) },
                label = { Text(strings.projects, maxLines = 1, overflow = TextOverflow.Ellipsis) }
              )
              NavigationRailItem(
                selected = activeTab == MainTab.PROFILE,
                onClick = { activeTab = MainTab.PROFILE },
                icon = { Icon(if (activeTab == MainTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person, contentDescription = strings.profile) },
                label = { Text(strings.profile, maxLines = 1, overflow = TextOverflow.Ellipsis) }
              )
            }
            Scaffold(
              snackbarHost = { SnackbarHost(snackbarHostState) },
              contentWindowInsets = WindowInsets(0, 0, 0, 0),
              modifier = Modifier.weight(1f)
            ) { innerPadding ->
              mainContent(Modifier.padding(innerPadding).navigationBarsPadding())
            }
          }
        } else {
          Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
              VexoraBottomNavigationBar(
                strings = strings,
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                onCreateNewClick = {
                  if (requireAccountInProfile()) {
                    newProjectPicker.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                  }
                }
              )
            }
          ) { innerPadding ->
            mainContent(Modifier.padding(innerPadding))
          }
        }
      }
    }
  }
}

@Composable
private fun VexoraBottomNavigationBar(
  strings: com.example.data.i18n.AppStrings,
  activeTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  onCreateNewClick: () -> Unit
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 8.dp,
    modifier = Modifier
      .fillMaxWidth()
      .border(0.5.dp, MaterialTheme.colorScheme.outline)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceAround,
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
      BottomNavTabButton(
        selected = activeTab == MainTab.HOME,
        label = strings.home,
        icon = if (activeTab == MainTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
        testTag = "nav_home",
        onClick = { onSelectTab(MainTab.HOME) },
        modifier = Modifier.weight(1f)
      )
      BottomNavTabButton(
        selected = activeTab == MainTab.TEMPLATES,
        label = strings.templates,
        icon = if (activeTab == MainTab.TEMPLATES) Icons.Filled.GridView else Icons.Outlined.GridView,
        testTag = "nav_templates",
        onClick = { onSelectTab(MainTab.TEMPLATES) },
        modifier = Modifier.weight(1f)
      )

      // Center Glowing '+' Create Action matching Reference 1 & 2
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .padding(horizontal = 6.dp)
          .size(48.dp)
          .clip(RoundedCornerShape(15.dp))
          .background(VexoraPrimaryBrush)
          .clickable(onClick = onCreateNewClick)
          .testTag("nav_center_create")
      ) {
        Icon(
          imageVector = Icons.Default.Add,
          contentDescription = strings.newProject,
          tint = Color.White,
          modifier = Modifier.size(28.dp)
        )
      }

      BottomNavTabButton(
        selected = activeTab == MainTab.PROJECTS,
        label = strings.projects,
        icon = if (activeTab == MainTab.PROJECTS) Icons.Filled.FolderOpen else Icons.Outlined.FolderOpen,
        testTag = "nav_projects",
        onClick = { onSelectTab(MainTab.PROJECTS) },
        modifier = Modifier.weight(1f)
      )
      BottomNavTabButton(
        selected = activeTab == MainTab.PROFILE,
        label = strings.profile,
        icon = if (activeTab == MainTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
        testTag = "nav_profile",
        onClick = { onSelectTab(MainTab.PROFILE) },
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
private fun BottomNavTabButton(
  selected: Boolean,
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tint = if (selected) VexoraElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 6.dp)
      .testTag(testTag)
  ) {
    Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = tint,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

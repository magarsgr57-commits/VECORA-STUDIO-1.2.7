package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.i18n.AppStrings
import com.example.data.local.LocalProjectEntity
import com.example.model.EffectCatalogs
import com.example.model.MembershipTier
import com.example.model.TemplateCatalogItem
import com.example.ui.components.GateBadge
import com.example.ui.components.ProBadgePill
import com.example.ui.components.VexoraEmptyState
import com.example.ui.components.VexoraLogoImage
import com.example.ui.components.VexoraPrimaryBrush
import com.example.ui.components.formatTimecode
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateUiState
import com.example.viewmodel.EditorToolTab
import java.io.File

private data class QuickToolAction(
  val title: String,
  val icon: ImageVector,
  val accent: Color,
  val action: () -> Unit
)

@Composable
fun HomeDashboardScreen(
  strings: AppStrings,
  username: String,
  hasCreatorAccount: Boolean,
  membershipTier: MembershipTier,
  recentProjects: List<LocalProjectEntity>,
  recoveryProjectId: String?,
  appUpdateState: AppUpdateUiState,
  onInstallUpdate: (AppUpdateInfo) -> Unit,
  onOpenAppUpdates: () -> Unit,
  onRequireProfileSignUp: () -> Unit,
  onStartNewProjectWithMedia: (List<Uri>, TemplateCatalogItem?) -> Unit,
  onOpenProject: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
  onQuickOpenEditorTab: (EditorToolTab) -> Unit,
  onOpenTemplatesTab: () -> Unit,
  onOpenProjectsTab: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenProUpgrade: () -> Unit,
  onOpenGeminiAssistant: () -> Unit
) {
  val context = LocalContext.current
  var pendingTemplate by remember { mutableStateOf<TemplateCatalogItem?>(null) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var showPermissionDeniedNote by remember { mutableStateOf(false) }

  val mediaPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
  ) { uris ->
    if (uris.isNotEmpty()) {
      onStartNewProjectWithMedia(uris, pendingTemplate)
    }
    pendingTemplate = null
  }

  val cameraCaptureLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CaptureVideo()
  ) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
      onStartNewProjectWithMedia(listOf(uri), null)
    }
  }

  fun launchCameraCapture() {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "vexora_cam_${System.currentTimeMillis()}.mp4")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    pendingCameraUri = uri
    cameraCaptureLauncher.launch(uri)
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      showPermissionDeniedNote = false
      launchCameraCapture()
    } else {
      showPermissionDeniedNote = true
    }
  }

  val quickTools = remember(context, hasCreatorAccount) {
    listOf(
      QuickToolAction("Beat Sync", Icons.Default.ContentCut, VexoraElectricBlue) {
        onQuickOpenEditorTab(EditorToolTab.AUDIO)
      },
      QuickToolAction("Templates", Icons.Default.GridView, VexoraPurpleBright) {
        onOpenTemplatesTab()
      },
      QuickToolAction("VFX", Icons.Default.Bolt, Color(0xFF38BDF8)) {
        onQuickOpenEditorTab(EditorToolTab.VFX)
      },
      QuickToolAction("Filters", Icons.Default.FilterVintage, Color(0xFFC084FC)) {
        onQuickOpenEditorTab(EditorToolTab.FILTERS)
      },
      QuickToolAction("LUTs", Icons.Default.ColorLens, Color(0xFFF59E0B)) {
        onQuickOpenEditorTab(EditorToolTab.LUTS)
      },
      QuickToolAction("Text", Icons.Default.TextFields, Color(0xFFEC4899)) {
        onQuickOpenEditorTab(EditorToolTab.TEXT)
      },
      QuickToolAction("Audio", Icons.Default.MusicNote, Color(0xFF10B981)) {
        onQuickOpenEditorTab(EditorToolTab.AUDIO)
      },
      QuickToolAction("Camera", Icons.Default.Videocam, Color(0xFF00D4FF)) {
        if (!hasCreatorAccount) {
          onRequireProfileSignUp()
        } else {
          val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
          if (granted) {
            launchCameraCapture()
          } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
          }
        }
      },
      QuickToolAction("Chroma Key", Icons.Default.Layers, Color(0xFF22C55E)) {
        onQuickOpenEditorTab(EditorToolTab.ADVANCED)
      }
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
    modifier = Modifier.fillMaxSize()
  ) {
    // Top Header matching Reference 1 & 2
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        VexoraLogoImage(size = 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.appName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold
          )
          Text(
            text = if (username.isNotBlank()) "Hello, $username" else strings.tagline,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        ProBadgePill(
          tier = membershipTier,
          onClick = onOpenProUpgrade,
          modifier = Modifier.testTag("home_pro_badge")
        )
        Spacer(Modifier.width(4.dp))
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("home_settings_button")
        ) {
          Icon(Icons.Default.Settings, contentDescription = strings.settings)
        }
      }
    }

    if (appUpdateState is AppUpdateUiState.UpdateAvailable) {
      val info = appUpdateState.info
      item {
        Surface(
          color = Color(0xFF112238),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VexoraElectricBlue.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable { onOpenAppUpdates() }
            .testTag("home_update_banner")
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
          ) {
            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = VexoraElectricBlue)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "New App Update • v${info.latestVersionName}",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "Tap Update Now to install the latest release.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f)
              )
            }
            Button(
              onClick = { onInstallUpdate(info) },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("home_update_now_button")
            ) {
              Text("Update")
            }
          }
        }
      }
    }

    if (!hasCreatorAccount) {
      item {
        Surface(
          color = Color(0xFF1A142D),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VexoraPurpleBright.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .clickable { onRequireProfileSignUp() }
            .testTag("home_google_account_required_banner")
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VexoraElectricBlue)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = strings.signUpAccountTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "Tap here to create your account in Profile & unlock all Pro Max features free.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f)
              )
            }
            Icon(Icons.Default.PlayArrow, contentDescription = "Go to Profile", tint = VexoraElectricBlue)
          }
        }
      }
    }

    if (showPermissionDeniedNote) {
      item {
        Surface(
          color = Color(0xFF3F1D2B),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenSettings() }
        ) {
          Text(
            text = "Camera permission is required to record video. Tap to grant in Settings.",
            color = Color(0xFFFCA5A5),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp)
          )
        }
      }
    }

    // Crash Recovery Banner if active draft exists
    if (hasCreatorAccount && recoveryProjectId != null && recentProjects.any { it.id == recoveryProjectId }) {
      val draft = recentProjects.first { it.id == recoveryProjectId }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VexoraElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .clickable { onOpenProject(draft.id) }
            .testTag("crash_recovery_banner")
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
          ) {
            Icon(Icons.Default.Restore, contentDescription = "Resume Draft", tint = VexoraElectricBlue)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Resume Auto-Saved Draft", style = MaterialTheme.typography.labelLarge, color = VexoraElectricBlue)
              Text(
                "${draft.title} • ${formatTimecode(draft.durationMs)}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Icon(Icons.Default.PlayArrow, contentDescription = "Open Draft")
          }
        }
      }
    }

    // Hero New Project Card matching attached Reference
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(VexoraPrimaryBrush)
          .clickable {
            if (!hasCreatorAccount) {
              onRequireProfileSignUp()
            } else {
              pendingTemplate = null
              mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }
          }
          .padding(horizontal = 20.dp, vertical = 22.dp)
          .testTag("new_project_hero_card")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(54.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(Color.Black.copy(alpha = 0.25f))
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesomeMotion,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(30.dp)
            )
          }
          Spacer(Modifier.width(16.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.newProject,
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = strings.startEditingNow,
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.88f)
            )
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.35f))
          ) {
            Icon(Icons.Default.Add, contentDescription = strings.newProject, tint = Color.White)
          }
        }
      }
    }

    // Vexora Gemini Studio Assistant Card
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, VexoraElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
          .clip(RoundedCornerShape(18.dp))
          .clickable { onOpenGeminiAssistant() }
          .testTag("home_gemini_assistant_card")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(VexoraPurple.copy(alpha = 0.25f))
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = "Gemini Studio Assistant",
              tint = VexoraElectricBlue
            )
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Pro AI Photo & Video Studio",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = "Create AI Photos, Multi-Scene MP4 Videos & Recipes",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = "Open Gemini Studio",
            tint = VexoraElectricBlue
          )
        }
      }
    }

    // 3x3 Quick Studio Grid matching Reference 1
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (rowIdx in 0 until 3) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            for (colIdx in 0 until 3) {
              val item = quickTools[rowIdx * 3 + colIdx]
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                  .weight(1f)
                  .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { item.action() }
                  .testTag("quick_tool_${item.title.lowercase().replace(" ", "_")}")
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                  modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp)
                ) {
                  Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = item.accent,
                    modifier = Modifier.size(26.dp)
                  )
                  Spacer(Modifier.height(6.dp))
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }
      }
    }

    // Recent Projects Row
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = strings.recentProjects,
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f)
        )
        Text(
          text = strings.seeAll,
          style = MaterialTheme.typography.labelLarge,
          color = VexoraElectricBlue,
          modifier = Modifier
            .clickable { onOpenProjectsTab() }
            .padding(8.dp)
        )
      }
    }

    if (recentProjects.isEmpty()) {
      item {
        VexoraEmptyState(
          title = strings.noProjectsYet,
          subtitle = strings.createFirstHint
        )
      }
    } else {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          items(recentProjects.take(10), key = { it.id }) { proj ->
            ProjectThumbnailCard(
              project = proj,
              onClick = { onOpenProject(proj.id) },
              onDelete = { onDeleteProject(proj.id) },
              modifier = Modifier.width(156.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
fun ProjectThumbnailCard(
  project: LocalProjectEntity,
  onClick: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .testTag("project_card_${project.id}")
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 10f)
          .background(Color(0xFF141422))
      ) {
        if (project.thumbnailUri != null) {
          AsyncImage(
            model = project.thumbnailUri,
            contentDescription = project.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Icon(
            Icons.Default.FolderOpen,
            contentDescription = null,
            tint = VexoraPurpleBright,
            modifier = Modifier.align(Alignment.Center).size(32.dp)
          )
        }
        Surface(
          color = Color.Black.copy(alpha = 0.72f),
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(6.dp)
        ) {
          Text(
            text = formatTimecode(project.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .size(36.dp)
        ) {
          Icon(
            Icons.Default.DeleteOutline,
            contentDescription = "Delete ${project.title}",
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
          )
        }
      }
      Column(modifier = Modifier.padding(10.dp)) {
        Text(
          text = project.title,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${project.aspectRatio} • ${project.clipCount} clips",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
fun TemplatesScreen(
  hasCreatorAccount: Boolean,
  membershipTier: MembershipTier,
  onRequireProfileSignUp: () -> Unit,
  onUseTemplate: (List<Uri>, TemplateCatalogItem) -> Unit,
  onOpenProUpgrade: () -> Unit
) {
  var pendingTemplate by remember { mutableStateOf<TemplateCatalogItem?>(null) }
  val picker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
  ) { uris ->
    val tpl = pendingTemplate
    if (uris.isNotEmpty() && tpl != null) {
      onUseTemplate(uris, tpl)
    }
    pendingTemplate = null
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp)
  ) {
    Text("Studio Templates", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
      "Choose a preset timeline with curated LUTs, VFX, and typography",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(14.dp))

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 160.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize()
    ) {
      items(EffectCatalogs.templates, key = { it.id }) { tpl ->
        val unlocked = tpl.tier == com.example.model.PlanGate.FREE || membershipTier != MembershipTier.FREE
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .border(1.dp, Color(tpl.accentHex).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable {
              if (!hasCreatorAccount) {
                onRequireProfileSignUp()
              } else if (!unlocked) {
                onOpenProUpgrade()
              } else {
                pendingTemplate = tpl
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
              }
            }
            .testTag("template_card_${tpl.id}")
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                  Brush.linearGradient(listOf(Color(tpl.accentHex), Color(0xFF12121D)))
                )
                .padding(10.dp)
            ) {
              Text(
                text = tpl.textPreset,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center)
              )
              Box(modifier = Modifier.align(Alignment.TopEnd)) {
                GateBadge(tpl.tier, unlocked)
              }
            }
            Spacer(Modifier.height(10.dp))
            Text(tpl.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
              tpl.subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2
            )
          }
        }
      }
    }
  }
}

@Composable
fun ProjectsLibraryScreen(
  strings: AppStrings,
  hasCreatorAccount: Boolean,
  projects: List<LocalProjectEntity>,
  onRequireProfileSignUp: () -> Unit,
  onOpenProject: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
  onCreateNew: (List<Uri>) -> Unit
) {
  val picker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
  ) { uris ->
    if (uris.isNotEmpty()) onCreateNew(uris)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(16.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth()
    ) {
      Text(strings.myProjects, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
      Surface(
        color = VexoraPurple,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .clickable {
            if (!hasCreatorAccount) {
              onRequireProfileSignUp()
            } else {
              picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }
          }
          .testTag("projects_add_btn")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
          Icon(Icons.Default.Add, contentDescription = "New", tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.newProject, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
      }
    }

    Spacer(Modifier.height(14.dp))

    if (!hasCreatorAccount) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, VexoraPurpleBright.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
          .clickable { onRequireProfileSignUp() }
          .testTag("projects_require_signup_card")
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(24.dp)
        ) {
          Text(strings.signUpAccountTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            strings.signUpNoLocalNotice,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    } else if (projects.isEmpty()) {
      VexoraEmptyState(
        title = strings.noProjectsYet,
        subtitle = strings.createFirstHint,
        modifier = Modifier.weight(1f)
      )
    } else {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
      ) {
        items(projects, key = { it.id }) { project ->
          ProjectThumbnailCard(
            project = project,
            onClick = { onOpenProject(project.id) },
            onDelete = { onDeleteProject(project.id) }
          )
        }
      }
    }
  }
}

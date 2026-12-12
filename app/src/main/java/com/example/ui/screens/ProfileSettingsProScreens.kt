package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.billing.BillingFlowStatus
import com.example.billing.PlayBillingManager
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.AppStrings
import com.example.data.local.LocalExportEntity
import com.example.data.local.LocalFavoriteEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.CloudPurchaseRecord
import com.example.engine.DeviceVideoCapabilityDetector
import com.example.model.BillingPlanOption
import com.example.model.EffectCatalogs
import com.example.model.MembershipTier
import com.example.permissions.StudioPermissionsDialog
import com.example.permissions.StudioPermissionsHelper
import com.example.ui.components.VexoraEmptyState
import com.example.ui.components.VexoraGradientButton
import com.example.ui.components.VexoraPrimaryBrush
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimecode
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraError
import com.example.ui.theme.VexoraGold
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import com.example.ui.theme.VexoraSuccess
import com.example.ui.theme.VexoraWarning
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateUiState
import java.io.File

@Composable
fun ProfileScreen(
  strings: AppStrings,
  username: String,
  userHandle: String,
  photoUrl: String?,
  isSignedIn: Boolean,
  isGuestActive: Boolean,
  profileSyncError: String?,
  membershipTier: MembershipTier,
  projectCount: Int,
  favorites: List<LocalFavoriteEntity>,
  exports: List<LocalExportEntity>,
  onUpdateUsername: (String) -> Unit,
  onRetryCloudProfileSync: () -> Unit,
  onActivateGuestId: () -> Unit,
  onClearGuestSession: () -> Unit,
  onOpenProjects: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenProUpgrade: () -> Unit,
  onSignOutClicked: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) {
    runCatching { CredentialManager.create(context) }.getOrNull()
  }
  val clipboard = LocalClipboardManager.current
  var isSigningIn by remember { mutableStateOf(false) }
  var authError by remember { mutableStateOf<String?>(null) }
  var showEditName by remember { mutableStateOf(false) }
  var showFavoritesDialog by remember { mutableStateOf(false) }
  var showExportsDialog by remember { mutableStateOf(false) }
  var showAboutDialog by remember { mutableStateOf(false) }
  var showHelpDialog by remember { mutableStateOf(false) }
  var nameDraft by remember(username) { mutableStateOf(username) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize()
  ) {
    // Top Profile Card (Google Cloud Account Only - Local Accounts Disabled)
    item {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth()
        ) {
          IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("profile_settings_icon")) {
            Icon(Icons.Default.Settings, contentDescription = strings.settings)
          }
        }

        if (isSignedIn || isGuestActive) {
          Box(
            modifier = Modifier
              .size(92.dp)
              .clip(CircleShape)
              .border(2.5.dp, VexoraPrimaryBrush, CircleShape)
          ) {
            val avatarModel: Any = if (isSignedIn && photoUrl != null) {
              photoUrl
            } else {
              R.drawable.img_creator_avatar_1797014468844
            }
            AsyncImage(
              model = avatarModel,
              contentDescription = if (isSignedIn && photoUrl != null) "Profile Photo" else "Creator Avatar",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
            )
          }

          Spacer(Modifier.height(10.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable {
              nameDraft = username
              showEditName = true
            }
          ) {
            Text(
              text = username.ifBlank { if (isSignedIn) "Vexora Creator" else "Guest Creator" },
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            Icon(
              imageVector = if (isSignedIn) Icons.Default.Verified else Icons.Default.PersonAdd,
              contentDescription = if (isSignedIn) "Verified Creator" else "Guest Creator",
              tint = if (isSignedIn) VexoraElectricBlue else VexoraPurpleBright,
              modifier = Modifier.size(18.dp)
            )
          }

          Spacer(Modifier.height(4.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { clipboard.setText(AnnotatedString(userHandle)) }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Text(
              text = "ID: $userHandle",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy User ID", modifier = Modifier.size(14.dp))
          }

          if (isSignedIn) {
            Spacer(Modifier.height(4.dp))
            if (profileSyncError != null) {
              Surface(
                color = Color(0xFF3F1D2B),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 6.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                  Icon(Icons.Default.Warning, contentDescription = null, tint = VexoraWarning, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "Account sync pending: $profileSyncError",
                    color = Color(0xFFFCA5A5),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                  )
                  TextButton(onClick = onRetryCloudProfileSync) {
                    Text("Retry", color = VexoraElectricBlue)
                  }
                }
              }
            } else {
              Surface(
                color = VexoraSuccess.copy(alpha = 0.14f),
                shape = RoundedCornerShape(20.dp)
              ) {
                Text(
                  text = "Google Cloud Account Active",
                  color = VexoraSuccess,
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }
          } else {
            Spacer(Modifier.height(10.dp))
            Surface(
              color = Color(0xFF141423),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, VexoraElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .testTag("profile_upgrade_google_card")
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
              ) {
                Text(
                  text = "Guest ID Active • Upgrade with Google",
                  style = MaterialTheme.typography.titleSmall,
                  color = Color.White,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Sign up with Google to auto-create your cloud account, sync projects, and unlock Pro upgrades.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.78f)
                )
                Button(
                  onClick = {
                    authError = null
                    isSigningIn = true
                    onGoogleSignInClicked(
                      context = context,
                      credentialManager = credentialManager,
                      onAuthSuccess = {
                        isSigningIn = false
                      },
                      onAuthError = { msg ->
                        isSigningIn = false
                        authError = msg
                      },
                      scope = scope,
                      onAuthCancelled = {
                        isSigningIn = false
                      }
                    )
                  },
                  enabled = !isSigningIn,
                  shape = RoundedCornerShape(14.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(VexoraPrimaryBrush, RoundedCornerShape(14.dp))
                    .testTag("profile_google_signup_button")
                ) {
                  if (isSigningIn) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      color = Color.White,
                      strokeWidth = 2.dp
                    )
                  } else {
                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = strings.signInWithGoogle,
                      style = MaterialTheme.typography.labelLarge,
                      color = Color.White,
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
                if (authError != null) {
                  Surface(
                    color = Color(0xFF3F1D2B),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Text(
                      text = authError!!,
                      color = Color(0xFFFCA5A5),
                      style = MaterialTheme.typography.bodySmall,
                      modifier = Modifier.padding(10.dp)
                    )
                  }
                }
              }
            }
          }
        } else {
          Surface(
            color = Color(0xFF141423),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, VexoraPurple.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
              .testTag("profile_signup_card")
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(20.dp)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(64.dp)
                  .clip(CircleShape)
                  .background(VexoraPrimaryBrush)
              ) {
                Icon(
                  imageVector = Icons.Default.AccountCircle,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(36.dp)
                )
              }
              Text(
                text = strings.signUpAccountTitle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
              )
              Text(
                text = strings.signUpNoLocalNotice,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
              )
              Spacer(Modifier.height(4.dp))
              Button(
                onClick = {
                  authError = null
                  isSigningIn = true
                  onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                      isSigningIn = false
                    },
                    onAuthError = { msg ->
                      isSigningIn = false
                      authError = msg
                    },
                    scope = scope,
                    onAuthCancelled = {
                      isSigningIn = false
                    }
                  )
                },
                enabled = !isSigningIn,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = Color.Transparent,
                  contentColor = Color.White
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .background(VexoraPrimaryBrush, RoundedCornerShape(16.dp))
                  .testTag("profile_google_signup_button")
              ) {
                if (isSigningIn) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                  )
                } else {
                  Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color.White)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = strings.signInWithGoogle,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                  )
                }
              }

              OutlinedButton(
                onClick = onActivateGuestId,
                enabled = !isSigningIn,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("profile_guest_signup_button")
              ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, tint = VexoraElectricBlue)
                Spacer(Modifier.width(8.dp))
                Text(
                  text = strings.createGuestIdBtn,
                  style = MaterialTheme.typography.titleSmall,
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold
                )
              }

              if (authError != null) {
                Surface(
                  color = Color(0xFF3F1D2B),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Text(
                    text = authError!!,
                    color = Color(0xFFFCA5A5),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                  )
                }
              }
            }
          }
        }
      }
    }

    // Membership Banner matching Reference 1 & 2
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(
            Brush.horizontalGradient(listOf(Color(0xFF281948), Color(0xFF1B2340)))
          )
          .border(1.dp, VexoraPurple.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
          .clickable(onClick = onOpenProUpgrade)
          .testTag("profile_membership_card")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(16.dp)
        ) {
          Icon(
            Icons.Default.WorkspacePremium,
            contentDescription = null,
            tint = if (membershipTier == MembershipTier.FREE) VexoraPurpleBright else VexoraGold,
            modifier = Modifier.size(32.dp)
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = membershipTier.label,
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              fontWeight = FontWeight.Bold
            )
            Text(
              text = if (membershipTier == MembershipTier.FREE)
                "Unlock 4K Export, No Watermark & Pro VFX"
              else "Verified Play Billing Entitlement Active",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.78f)
            )
          }
          Surface(
            color = Color.White,
            shape = RoundedCornerShape(20.dp)
          ) {
            Text(
              text = if (membershipTier == MembershipTier.FREE) "Upgrade" else "Manage",
              style = MaterialTheme.typography.labelLarge,
              color = Color(0xFF1A1033),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
          }
        }
      }
    }

    // Profile Menu Items matching Reference 1 & 2
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
      ) {
        Column {
          ProfileRowItem(Icons.Default.FolderOpen, "${strings.myProjects} ($projectCount)", onOpenProjects)
          ProfileRowItem(Icons.Default.Favorite, "${strings.favorites} (${favorites.size})") { showFavoritesDialog = true }
          ProfileRowItem(Icons.Default.DownloadDone, "${strings.exportHistory} (${exports.size})") { showExportsDialog = true }
          ProfileRowItem(Icons.AutoMirrored.Filled.ReceiptLong, strings.purchaseHistory, onOpenProUpgrade)
          ProfileRowItem(Icons.Default.Settings, strings.settings, onOpenSettings)
          ProfileRowItem(Icons.AutoMirrored.Filled.HelpOutline, strings.helpSupport) { showHelpDialog = true }
          ProfileRowItem(Icons.Default.Info, strings.aboutVexora) { showAboutDialog = true }
        }
      }
    }

    if (isSignedIn) {
      item {
        OutlinedButton(
          onClick = onSignOutClicked,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("profile_sign_out_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = VexoraError)
          Spacer(Modifier.width(8.dp))
          Text(strings.signOut, color = VexoraError)
        }
      }
    } else if (isGuestActive) {
      item {
        OutlinedButton(
          onClick = onClearGuestSession,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("profile_clear_guest_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = VexoraError)
          Spacer(Modifier.width(8.dp))
          Text("Reset Guest ID Session", color = VexoraError)
        }
      }
    }
  }

  if (showEditName) {
    AlertDialog(
      onDismissRequest = { showEditName = false },
      title = { Text("Update Username") },
      text = {
        OutlinedTextField(
          value = nameDraft,
          onValueChange = { nameDraft = it },
          singleLine = true,
          label = { Text("Username") }
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onUpdateUsername(nameDraft)
          showEditName = false
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showEditName = false }) { Text("Cancel") }
      }
    )
  }

  if (showFavoritesDialog) {
    AlertDialog(
      onDismissRequest = { showFavoritesDialog = false },
      title = { Text(strings.favorites) },
      text = {
        if (favorites.isEmpty()) {
          Text("No favorites saved yet. Tap the heart icon on any LUT, Filter, or VFX.")
        } else {
          LazyColumn(modifier = Modifier.height(220.dp)) {
            items(favorites, key = { it.id }) { fav ->
              Text("• [${fav.itemType}] ${fav.itemName}", modifier = Modifier.padding(vertical = 4.dp))
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showFavoritesDialog = false }) { Text("Close") }
      }
    )
  }

  if (showExportsDialog) {
    AlertDialog(
      onDismissRequest = { showExportsDialog = false },
      title = { Text(strings.exportHistory) },
      text = {
        if (exports.isEmpty()) {
          Text("No exported videos yet.")
        } else {
          LazyColumn(modifier = Modifier.height(240.dp)) {
            items(exports, key = { it.id }) { exp ->
              Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text("${exp.projectTitle} (${exp.resolution} • ${exp.fps}fps)", fontWeight = FontWeight.Bold)
                Text("${exp.format}/${exp.codec} • ${formatBytes(exp.fileSizeBytes)} • ${formatTimecode(exp.durationMs)}", style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showExportsDialog = false }) { Text("Close") }
      }
    )
  }

  if (showAboutDialog) {
    AlertDialog(
      onDismissRequest = { showAboutDialog = false },
      title = { Text("Vexora Studio") },
      text = {
        Text("Version ${AppUpdateManager.currentVersionName()}\nPackage: com.vexora.studio\nPowered by Android Media3 Transformer, ExoPlayer, OpenGL Effects, and Firebase.\n\nOriginal VEXORA branding & independently created presets.")
      },
      confirmButton = {
        TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
      }
    )
  }

  if (showHelpDialog) {
    AlertDialog(
      onDismissRequest = { showHelpDialog = false },
      title = { Text(strings.helpSupport) },
      text = {
        Text("• Use Photo Picker (+) to import videos & photos without storage permissions.\n• Enable 3GB RAM Proxy Preview in Settings for ultra-smooth playback.\n• Purchases are validated via Google Play Billing and backend verification.")
      },
      confirmButton = {
        TextButton(onClick = { showHelpDialog = false }) { Text("Got It") }
      }
    )
  }
}

@Composable
private fun ProfileRowItem(icon: ImageVector, label: String, onClick: () -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    Icon(icon, contentDescription = label, tint = VexoraElectricBlue, modifier = Modifier.size(22.dp))
    Spacer(Modifier.width(14.dp))
    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  strings: AppStrings,
  prefs: UserPreferences,
  appUpdateState: AppUpdateUiState,
  onSetLanguage: (String) -> Unit,
  onSetDarkMode: (Boolean) -> Unit,
  onSetDefaultQuality: (String) -> Unit,
  onSetDefaultFps: (Int) -> Unit,
  onSetProxyMode: (Boolean) -> Unit,
  onSetHardwareAccel: (Boolean) -> Unit,
  onSetNotifications: (Boolean) -> Unit,
  onCheckForUpdates: () -> Unit,
  onInstallUpdate: (AppUpdateInfo) -> Unit,
  onSetUpdateRepoSlug: (String) -> Unit,
  onRestorePurchases: () -> Unit,
  onBack: () -> Unit
) {
  BackHandler { onBack() }
  val context = LocalContext.current

  fun computeCacheBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }

  var cacheSizeBytes by remember { mutableStateOf(computeCacheBytes(context.cacheDir)) }
  var showPermissionsModal by remember { mutableStateOf(false) }
  var showEditRepoDialog by remember { mutableStateOf(false) }
  var repoSlugDraft by remember(prefs.updateRepoSlug) {
    mutableStateOf(prefs.updateRepoSlug.ifBlank { AppUpdateManager.defaultRepoSlug() })
  }

  if (showPermissionsModal) {
    StudioPermissionsDialog(onDismiss = { showPermissionsModal = false })
  }

  if (showEditRepoDialog) {
    AlertDialog(
      onDismissRequest = { showEditRepoDialog = false },
      title = { Text("GitHub Update Repository") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Enter your GitHub repository slug (e.g. username/vexora-studio) to fetch new APK releases.",
            style = MaterialTheme.typography.bodySmall
          )
          OutlinedTextField(
            value = repoSlugDraft,
            onValueChange = { repoSlugDraft = it },
            singleLine = true,
            label = { Text("owner/repo") }
          )
        }
      },
      confirmButton = {
        TextButton(onClick = {
          onSetUpdateRepoSlug(repoSlugDraft)
          showEditRepoDialog = false
        }) { Text("Save & Check") }
      },
      dismissButton = {
        TextButton(onClick = { showEditRepoDialog = false }) { Text("Cancel") }
      }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
      }
      Text(strings.settings, style = MaterialTheme.typography.titleLarge)
    }

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize()
    ) {
      item {
        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          AppLanguage.entries.forEach { lang ->
            FilterChip(
              selected = prefs.languageCode == lang.code,
              onClick = { onSetLanguage(lang.code) },
              label = { Text(lang.displayName) }
            )
          }
        }
      }

      item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium)
            Text(if (prefs.darkMode) strings.darkMode else strings.lightMode, style = MaterialTheme.typography.bodyMedium)
          }
          Switch(checked = prefs.darkMode, onCheckedChange = onSetDarkMode)
        }
      }

      item {
        val capProfile = remember { DeviceVideoCapabilityDetector.detectForCodec("H264") }
        val activeCap = remember(capProfile, prefs.defaultExportQuality) {
          capProfile.supportedResolutions.find { it.id == prefs.defaultExportQuality }
            ?: capProfile.supportedResolutions.last()
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(strings.exportQuality, style = MaterialTheme.typography.titleMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            capProfile.supportedResolutions.forEach { resCap ->
              FilterChip(
                selected = activeCap.id == resCap.id,
                onClick = {
                  onSetDefaultQuality(resCap.id)
                  if (prefs.defaultFps > resCap.maxSupportedFps) {
                    onSetDefaultFps(resCap.maxSupportedFps)
                  }
                },
                label = { Text("${resCap.id} (≤${resCap.maxSupportedFps}fps)") }
              )
            }
          }
          Spacer(Modifier.height(4.dp))
          val clampedFps = prefs.defaultFps.coerceIn(24, activeCap.maxSupportedFps)
          Text("${strings.fpsLabel}: $clampedFps FPS (Max ${activeCap.maxSupportedFps})", style = MaterialTheme.typography.titleMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            activeCap.fpsPresets.forEach { fps ->
              FilterChip(
                selected = clampedFps == fps,
                onClick = { onSetDefaultFps(fps) },
                label = { Text("$fps FPS") }
              )
            }
          }
          if (activeCap.maxSupportedFps > 24) {
            Slider(
              value = clampedFps.toFloat(),
              onValueChange = { onSetDefaultFps(it.toInt()) },
              valueRange = 24f..activeCap.maxSupportedFps.toFloat()
            )
          }
        }
      }

      item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings.proxyPreview, style = MaterialTheme.typography.titleMedium)
            Text("480p proxy decoding for 3GB RAM devices", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = prefs.lowResProxyMode, onCheckedChange = onSetProxyMode)
        }
      }

      item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings.hardwareAccel, style = MaterialTheme.typography.titleMedium)
            Text("Use MediaCodec GPU video pipeline", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = prefs.hardwareAcceleration, onCheckedChange = onSetHardwareAccel)
        }
      }

      item {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Text("Export & Project Notifications", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
          Switch(checked = prefs.notificationsEnabled, onCheckedChange = onSetNotifications)
        }
      }

      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
          ) {
            Icon(Icons.Default.CleaningServices, contentDescription = null, tint = VexoraElectricBlue)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Storage & Cache", style = MaterialTheme.typography.titleMedium)
              Text("Cached exports, SFX & voiceovers: ${formatBytes(cacheSizeBytes)}", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = {
              context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
              cacheSizeBytes = computeCacheBytes(context.cacheDir)
            }) { Text(strings.clearCache) }
          }
        }
      }

      item {
        val permStatus = remember(context, showPermissionsModal) { StudioPermissionsHelper.checkAll(context) }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Security, contentDescription = null, tint = VexoraElectricBlue)
              Spacer(Modifier.width(10.dp))
              Text("Studio Permissions Manager", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              text = "Camera: ${if (permStatus.cameraGranted) "Granted" else "Needed"} • Mic: ${if (permStatus.micGranted) "Granted" else "Needed"} • Notifications: ${if (permStatus.notificationsGranted) "Granted" else "Needed"}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
              onClick = { showPermissionsModal = true },
              modifier = Modifier.testTag("settings_manage_permissions_button")
            ) {
              Text(if (permStatus.allGranted) "All Permissions Granted" else "Grant Required Permissions")
            }
          }
        }
      }

      item {
        val activeSlug = prefs.updateRepoSlug.ifBlank { AppUpdateManager.defaultRepoSlug() }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VexoraElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = VexoraElectricBlue)
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("App Updates & Version", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Installed: v${AppUpdateManager.currentVersionName()} (Build ${AppUpdateManager.currentVersionCode()})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              TextButton(onClick = {
                repoSlugDraft = activeSlug
                showEditRepoDialog = true
              }) {
                Text("Source")
              }
            }

            Text(
              text = "Release Source: ${activeSlug.ifBlank { "Not configured" }}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (appUpdateState) {
              AppUpdateUiState.Checking -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                  Text("Checking GitHub Releases for updates...", style = MaterialTheme.typography.bodyMedium)
                }
              }
              is AppUpdateUiState.UpdateAvailable -> {
                Surface(
                  color = VexoraElectricBlue.copy(alpha = 0.14f),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                    Text(
                      text = "New Version Available: v${appUpdateState.info.latestVersionName}",
                      color = VexoraElectricBlue,
                      fontWeight = FontWeight.Bold,
                      style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                      onClick = { onInstallUpdate(appUpdateState.info) },
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_install_update_button")
                    ) {
                      Text("Update Now (v${appUpdateState.info.latestVersionName})")
                    }
                  }
                }
              }
              is AppUpdateUiState.UpToDate -> {
                Text(
                  text = "You are running the latest version (v${appUpdateState.currentVersion}).",
                  color = VexoraSuccess,
                  style = MaterialTheme.typography.bodyMedium
                )
              }
              is AppUpdateUiState.Error -> {
                Text(
                  text = appUpdateState.message,
                  color = VexoraWarning,
                  style = MaterialTheme.typography.bodySmall
                )
              }
              AppUpdateUiState.Idle -> {
                Text(
                  text = "Tap below to check if a newer APK release is available.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            OutlinedButton(
              onClick = onCheckForUpdates,
              enabled = appUpdateState != AppUpdateUiState.Checking,
              modifier = Modifier.testTag("settings_check_updates_button")
            ) {
              Text("Check for Updates")
            }
          }
        }
      }

      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Security, contentDescription = null, tint = VexoraElectricBlue)
              Spacer(Modifier.width(10.dp))
              Text("Privacy & Account Security", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              "Zero storage permissions required. Google-signed-in cloud data is strictly isolated by Auth UID; Guest IDs store edits locally on device.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onRestorePurchases) {
              Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.restorePurchases)
            }
          }
        }
      }
    }
  }
}

@Composable
fun ProUpgradeScreen(
  membershipTier: MembershipTier,
  isSignedIn: Boolean,
  purchases: List<CloudPurchaseRecord>,
  onSubmitPurchaseToken: (productId: String, orderId: String, purchaseToken: String) -> Unit,
  onBack: () -> Unit
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) {
    runCatching { CredentialManager.create(context) }.getOrNull()
  }
  var authError by remember { mutableStateOf<String?>(null) }
  val billingManager = remember(context) {
    PlayBillingManager(context) { productId, orderId, token ->
      onSubmitPurchaseToken(productId, orderId, token)
    }
  }

  LaunchedEffect(Unit) {
    billingManager.startConnection()
  }
  DisposableEffect(billingManager) {
    onDispose { billingManager.release() }
  }

  val billingStatus by billingManager.status.collectAsStateWithLifecycle()
  val productDetailsMap by billingManager.productDetailsMap.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = PRO, 1 = PRO MAX
  var selectedPlan by remember { mutableStateOf<BillingPlanOption?>(null) }

  val targetTier = if (selectedTab == 0) MembershipTier.PRO else MembershipTier.PRO_MAX
  val plans = remember(targetTier) { EffectCatalogs.billingPlans.filter { it.tier == targetTier } }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("pro_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
      }
      Text("Vexora Membership & Billing", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      TextButton(onClick = { billingManager.restorePurchases() }) {
        Text("Restore")
      }
    }

    TabRow(selectedTabIndex = selectedTab) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Vexora Pro") })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Vexora Pro Max") })
    }

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize()
    ) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VexoraPurple.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(14.dp)) {
            Text("Current Status: ${membershipTier.label}", fontWeight = FontWeight.Bold, color = VexoraElectricBlue)
            val features = if (selectedTab == 0) listOf(
              "Premium LUT Packs & Pro Filters",
              "Pro VFX Library & Transitions",
              "Premium Fonts & Keyframe Tools",
              "4K Export (supported devices) & No Watermark"
            ) else listOf(
              "Everything in Vexora Pro",
              "Exclusive Pro Max VFX Collections",
              "Exclusive Pro Max LUT Packs",
              "Advanced Motion Tools & Pro Presets"
            )
            features.forEach { f ->
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VexoraSuccess, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(f, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }
      }

      items(plans, key = { it.productId }) { plan ->
        val livePrice = productDetailsMap[plan.productId]?.let { details ->
          details.oneTimePurchaseOfferDetails?.formattedPrice
            ?: details.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
        } ?: plan.fallbackPrice

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, if (selectedPlan?.productId == plan.productId) VexoraElectricBlue else MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable { selectedPlan = plan }
            .testTag("billing_plan_${plan.productId}")
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (plan.savingsBadge != null) {
                  Spacer(Modifier.width(8.dp))
                  Surface(color = VexoraPurple.copy(alpha = 0.25f), shape = RoundedCornerShape(6.dp)) {
                    Text(plan.savingsBadge, style = MaterialTheme.typography.labelSmall, color = VexoraPurpleBright, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                  }
                }
              }
              Text(plan.renewalPeriod, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(livePrice, style = MaterialTheme.typography.titleLarge, color = VexoraElectricBlue, fontWeight = FontWeight.ExtraBold)
          }
        }
      }

      // Honest Google Play Billing status & backend verification notice
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Text(
              "Google Play Billing & Backend Verification",
              style = MaterialTheme.typography.titleMedium
            )
            when (val s = billingStatus) {
              is BillingFlowStatus.Connecting -> Text(s.message, style = MaterialTheme.typography.bodyMedium)
              is BillingFlowStatus.Ready -> Text(
                "Connected to Google Play Billing (${s.productsFound} Play Console products matched). Subscriptions auto-renew unless cancelled in Google Play Subscriptions at least 24 hours before renewal.",
                style = MaterialTheme.typography.bodyMedium
              )
              is BillingFlowStatus.PurchaseSubmittedForVerification -> Text(
                "Purchase ${s.orderId} submitted to backend (PENDING_VERIFICATION). Entitlement unlocks automatically once server receipt verification completes.",
                color = VexoraSuccess,
                style = MaterialTheme.typography.bodyMedium
              )
              is BillingFlowStatus.PendingPayment -> Text(s.message, color = VexoraWarning, style = MaterialTheme.typography.bodyMedium)
              is BillingFlowStatus.Cancelled -> Text(s.message, style = MaterialTheme.typography.bodyMedium)
              is BillingFlowStatus.Failed -> Text(s.message, color = VexoraError, style = MaterialTheme.typography.bodyMedium)
              BillingFlowStatus.Idle -> Unit
            }

            if (!isSignedIn) {
              if (authError != null) {
                Text(
                  text = authError!!,
                  color = VexoraError,
                  style = MaterialTheme.typography.bodySmall
                )
              }
              VexoraGradientButton(
                text = "Sign Up / Sign In with Google to Subscribe",
                onClick = {
                  authError = null
                  onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {},
                    onAuthError = { authError = it },
                    scope = scope
                  )
                }
              )
            } else {
              VexoraGradientButton(
                text = selectedPlan?.let { "Continue with Google Play • ${it.title}" } ?: "Select a Plan Above",
                enabled = selectedPlan != null,
                testTag = "launch_play_billing_button",
                onClick = {
                  selectedPlan?.let { plan ->
                    billingManager.launchPurchase(context, plan.productId)
                  }
                }
              )
            }
          }
        }
      }

      item {
        Text("Purchase History (${purchases.size})", style = MaterialTheme.typography.titleMedium)
      }

      if (purchases.isEmpty()) {
        item {
          VexoraEmptyState(
            title = "No Purchases Recorded",
            subtitle = "Verified Google Play purchases and subscription receipts appear here."
          )
        }
      } else {
        items(purchases, key = { it.id }) { p ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text("${p.productId} • ${p.verificationStatus}", fontWeight = FontWeight.Bold)
              Text("Order: ${p.orderId}", style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
    }
  }
}

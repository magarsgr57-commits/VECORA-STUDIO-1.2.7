package com.example.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraSuccess
import com.example.ui.theme.VexoraWarning

data class StudioPermissionStatus(
  val cameraGranted: Boolean,
  val micGranted: Boolean,
  val notificationsGranted: Boolean
) {
  val allGranted: Boolean
    get() = cameraGranted && micGranted && notificationsGranted
}

object StudioPermissionsHelper {
  fun requiredRuntimePermissions(): Array<String> = buildList {
    add(Manifest.permission.CAMERA)
    add(Manifest.permission.RECORD_AUDIO)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      add(Manifest.permission.POST_NOTIFICATIONS)
    }
  }.toTypedArray()

  fun isGranted(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
  }

  fun checkAll(context: Context): StudioPermissionStatus {
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
    } else {
      true
    }
    return StudioPermissionStatus(
      cameraGranted = isGranted(context, Manifest.permission.CAMERA),
      micGranted = isGranted(context, Manifest.permission.RECORD_AUDIO),
      notificationsGranted = notifGranted
    )
  }

  fun openAppPermissionSettings(context: Context) {
    val intent = Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.fromParts("package", context.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
  }
}

@Composable
fun StudioPermissionsDialog(
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  var refreshTick by remember { mutableIntStateOf(0) }
  val status = remember(context, refreshTick) { StudioPermissionsHelper.checkAll(context) }

  val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) {
    refreshTick++
    if (StudioPermissionsHelper.checkAll(context).allGranted) {
      onDismiss()
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Default.Security,
        contentDescription = null,
        tint = VexoraElectricBlue,
        modifier = Modifier.size(30.dp)
      )
    },
    title = {
      Text(
        text = "Studio Permissions Required",
        fontWeight = FontWeight.Bold
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Grant hardware permissions for Vexora Pro Camera, AI Voiceover recording, and render alerts. Media library selection uses zero-permission Android Photo Picker.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PermissionStatusRow(
          icon = Icons.Default.CameraAlt,
          title = "Camera Access",
          subtitle = "Record 4K video clips & capture reference frames",
          granted = status.cameraGranted
        )
        PermissionStatusRow(
          icon = Icons.Default.Mic,
          title = "Microphone Access",
          subtitle = "Record studio voiceovers & audio tracks",
          granted = status.micGranted
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          PermissionStatusRow(
            icon = Icons.Default.NotificationsActive,
            title = "Render Notifications",
            subtitle = "Notify when AI video & 4K/8K exports complete",
            granted = status.notificationsGranted
          )
        }
      }
    },
    confirmButton = {
      if (status.allGranted) {
        Button(
          onClick = onDismiss,
          modifier = Modifier.testTag("permissions_done_button")
        ) {
          Text("All Granted")
        }
      } else {
        Button(
          onClick = { launcher.launch(StudioPermissionsHelper.requiredRuntimePermissions()) },
          modifier = Modifier.testTag("grant_permissions_button")
        ) {
          Text("Grant Permissions")
        }
      }
    },
    dismissButton = {
      Row {
        if (!status.allGranted) {
          TextButton(onClick = { StudioPermissionsHelper.openAppPermissionSettings(context) }) {
            Text("Settings")
          }
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("dismiss_permissions_button")
        ) {
          Text("Later")
        }
      }
    }
  )
}

@Composable
fun PermissionStatusRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(
        1.dp,
        if (granted) VexoraSuccess.copy(alpha = 0.5f) else VexoraPurple.copy(alpha = 0.4f),
        RoundedCornerShape(12.dp)
      )
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(10.dp)
    ) {
      Icon(icon, contentDescription = null, tint = VexoraElectricBlue, modifier = Modifier.size(22.dp))
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      if (granted) {
        Icon(Icons.Default.CheckCircle, contentDescription = "Granted", tint = VexoraSuccess, modifier = Modifier.size(20.dp))
      } else {
        Text(
          text = "Required",
          style = MaterialTheme.typography.labelSmall,
          color = VexoraWarning,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}

package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.formatBytes
import com.example.ui.theme.VexoraElectricBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
  val latestVersionName: String,
  val tagName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String?,
  val releasePageUrl: String,
  val apkSizeBytes: Long
)

sealed interface AppUpdateUiState {
  data object Idle : AppUpdateUiState
  data object Checking : AppUpdateUiState
  data class UpToDate(val currentVersion: String) : AppUpdateUiState
  data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateUiState
  data class Error(val message: String) : AppUpdateUiState
}

object AppUpdateManager {

  fun currentVersionName(): String = BuildConfig.VERSION_NAME

  fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

  fun defaultRepoSlug(): String = BuildConfig.GITHUB_REPOSITORY.trim()

  fun compareVersions(remote: String, local: String): Int {
    val remoteParts = parseNumericParts(remote)
    val localParts = parseNumericParts(local)
    val maxLen = maxOf(remoteParts.size, localParts.size)
    for (i in 0 until maxLen) {
      val r = remoteParts.getOrElse(i) { 0 }
      val l = localParts.getOrElse(i) { 0 }
      if (r != l) return r.compareTo(l)
    }
    return 0
  }

  private fun parseNumericParts(version: String): List<Int> {
    return version
      .trim()
      .removePrefix("v")
      .removePrefix("V")
      .split('.', '-', '_', '+')
      .mapNotNull { seg ->
        seg.takeWhile { it.isDigit() }.toIntOrNull()
      }
      .ifEmpty { listOf(0) }
  }

  suspend fun checkForUpdate(
    repoSlug: String,
    currentVersion: String = currentVersionName()
  ): AppUpdateUiState = withContext(Dispatchers.IO) {
    val cleanSlug = repoSlug.trim()
      .removePrefix("https://github.com/")
      .removePrefix("http://github.com/")
      .trim('/')
    if (cleanSlug.isEmpty() || !cleanSlug.contains('/')) {
      return@withContext AppUpdateUiState.Error(
        "Update source repository not configured. Enter your GitHub owner/repo in Settings -> App Updates."
      )
    }

    var conn: HttpURLConnection? = null
    try {
      val apiUrl = URL("https://api.github.com/repos/$cleanSlug/releases/latest")
      conn = (apiUrl.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 10_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "VexoraStudio-Android/${BuildConfig.VERSION_NAME}")
      }

      val status = conn.responseCode
      if (status == 404) {
        return@withContext AppUpdateUiState.UpToDate(currentVersion)
      }
      if (status !in 200..299) {
        return@withContext AppUpdateUiState.Error("Update check returned HTTP $status")
      }

      val body = conn.inputStream.bufferedReader().use { it.readText() }
      val json = JSONObject(body)
      val tag = json.optString("tag_name", "").trim()
      val cleanRemoteVersion = tag.removePrefix("v").removePrefix("V").ifBlank { tag }
      val releaseUrl = json.optString("html_url", "https://github.com/$cleanSlug/releases")
      val notes = json.optString("body", "").take(600)

      var apkUrl: String? = null
      var apkSize = 0L
      val assets = json.optJSONArray("assets")
      if (assets != null) {
        for (i in 0 until assets.length()) {
          val asset = assets.optJSONObject(i) ?: continue
          val name = asset.optString("name", "")
          val download = asset.optString("browser_download_url", "")
          if (name.endsWith(".apk", ignoreCase = true) && download.isNotBlank()) {
            apkUrl = download
            apkSize = asset.optLong("size", 0L)
            break
          }
        }
      }

      if (tag.isNotBlank() && compareVersions(cleanRemoteVersion, currentVersion) > 0) {
        AppUpdateUiState.UpdateAvailable(
          AppUpdateInfo(
            latestVersionName = cleanRemoteVersion,
            tagName = tag,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            releasePageUrl = releaseUrl,
            apkSizeBytes = apkSize
          )
        )
      } else {
        AppUpdateUiState.UpToDate(currentVersion)
      }
    } catch (e: Exception) {
      AppUpdateUiState.Error(e.localizedMessage ?: "Unable to reach update server")
    } finally {
      conn?.disconnect()
    }
  }

  fun launchUpdateInstall(context: Context, info: AppUpdateInfo) {
    val targetUrl = info.apkDownloadUrl?.takeIf { it.isNotBlank() } ?: info.releasePageUrl
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
  }
}

@Composable
fun AppUpdateAvailableDialog(
  info: AppUpdateInfo,
  currentVersion: String,
  onUpdateNow: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Default.SystemUpdate,
        contentDescription = null,
        tint = VexoraElectricBlue,
        modifier = Modifier.size(30.dp)
      )
    },
    title = {
      Text("Update Available • v${info.latestVersionName}", fontWeight = FontWeight.Bold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Installed: v$currentVersion -> New: v${info.latestVersionName}" +
            if (info.apkSizeBytes > 0L) " (${formatBytes(info.apkSizeBytes)})" else "",
          style = MaterialTheme.typography.bodyMedium,
          color = VexoraElectricBlue
        )
        if (info.releaseNotes.isNotBlank()) {
          Spacer(Modifier.height(2.dp))
          Text(
            text = info.releaseNotes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onUpdateNow,
        modifier = Modifier.testTag("app_update_now_button")
      ) {
        Text("Update Now")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("app_update_later_button")
      ) {
        Text("Later")
      }
    }
  )
}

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.DeviceVideoCapabilityDetector
import com.example.engine.VexoraExportManager
import com.example.model.ExportJobState
import com.example.model.ExportSettings
import com.example.model.MembershipTier
import com.example.ui.components.VexoraGradientButton
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimecode
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraError
import com.example.ui.theme.VexoraGold
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import com.example.ui.theme.VexoraSuccess
import com.example.viewmodel.StudioViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(
  studioVm: StudioViewModel,
  membershipTier: MembershipTier,
  defaultQuality: String,
  defaultFps: Int,
  onBack: () -> Unit,
  onOpenProUpgrade: () -> Unit
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val project by studioVm.project.collectAsStateWithLifecycle()
  val exportManager = remember(context) { VexoraExportManager(context) }
  val exportUi by exportManager.exportState.collectAsStateWithLifecycle()

  DisposableEffect(exportManager) {
    onDispose {
      if (exportUi.state == ExportJobState.EXPORTING) {
        exportManager.cancelExport()
      }
    }
  }

  val initialCodec = remember {
    if (DeviceVideoCapabilityDetector.isHevcEncodingSupported()) "H264" else "H264"
  }

  var settings by remember(defaultQuality, defaultFps) {
    val startRes = if (membershipTier == MembershipTier.FREE && defaultQuality in listOf("2K", "4K", "8K")) {
      "1080p"
    } else {
      defaultQuality
    }
    val initialCap = DeviceVideoCapabilityDetector.detectForCodec(initialCodec)
    val matchedRes = initialCap.supportedResolutions.find { it.id == startRes }
      ?: initialCap.supportedResolutions.last()
    val safeFps = defaultFps.coerceIn(24, matchedRes.maxSupportedFps)
    ExportSettings(
      resolution = matchedRes.id,
      fps = safeFps,
      codec = initialCodec,
      bitrateMbps = DeviceVideoCapabilityDetector.recommendedBitrateMbps(
        matchedRes.id,
        safeFps,
        initialCap.maxEncoderBitrateMbps
      )
    ).let { mutableStateOf(it) }
  }

  var autoScaleBitrate by remember { mutableStateOf(true) }

  val deviceProfile = remember(settings.codec) {
    DeviceVideoCapabilityDetector.detectForCodec(settings.codec)
  }

  val activeResCap = remember(deviceProfile, settings.resolution) {
    deviceProfile.supportedResolutions.find { it.id == settings.resolution }
      ?: deviceProfile.supportedResolutions.last()
  }

  val safeCurrentFps = settings.fps.coerceIn(24, activeResCap.maxSupportedFps)

  fun applyResolutionAndFps(newRes: String, newFps: Int) {
    val resCap = deviceProfile.supportedResolutions.find { it.id == newRes } ?: activeResCap
    val clampedFps = newFps.coerceIn(24, resCap.maxSupportedFps)
    val nextBitrate = if (autoScaleBitrate) {
      DeviceVideoCapabilityDetector.recommendedBitrateMbps(
        resolution = resCap.id,
        fps = clampedFps,
        maxEncoderBitrateMbps = deviceProfile.maxEncoderBitrateMbps
      )
    } else {
      settings.bitrateMbps.coerceIn(4, deviceProfile.maxEncoderBitrateMbps)
    }
    settings = settings.copy(
      resolution = resCap.id,
      fps = clampedFps,
      bitrateMbps = nextBitrate
    )
  }

  val quickTargetCombos = remember(deviceProfile, membershipTier) {
    listOf(
      "1080p" to 90,
      "2K" to 60,
      "4K" to 40,
      "8K" to 30
    ).mapNotNull { (resId, desiredFps) ->
      val cap = deviceProfile.supportedResolutions.find { it.id == resId } ?: return@mapNotNull null
      val actualFps = desiredFps.coerceAtMost(cap.maxSupportedFps)
      Triple(resId, actualFps, cap)
    }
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
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("export_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Editor")
      }
      Text("Export Video", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp)
      ) {
        Text(
          text = membershipTier.badge,
          style = MaterialTheme.typography.labelMedium,
          color = VexoraElectricBlue,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
      }
    }

    Column(
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(16.dp)
    ) {
      // Project Summary Card
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(14.dp)
        ) {
          Icon(Icons.Default.Movie, contentDescription = null, tint = VexoraElectricBlue, modifier = Modifier.size(32.dp))
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(project.title, style = MaterialTheme.typography.titleMedium)
            Text(
              "${project.clips.size} clips • ${project.aspectRatio} • ${formatTimecode(project.totalDurationMs)}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // Hardware Capability Detector Card (Device-Supported Only)
      val highestCap = deviceProfile.supportedResolutions.last()
      Surface(
        color = VexoraPurple.copy(alpha = 0.14f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, VexoraElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
          .testTag("device_capability_card")
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Memory, contentDescription = null, tint = VexoraElectricBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Device Hardware Encoder (${settings.codec})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            text = "Max Supported: ${highestCap.id} (Up to ${highestCap.maxSupportedFps} FPS) • Max ${deviceProfile.maxEncoderBitrateMbps} Mbps",
            style = MaterialTheme.typography.bodyMedium,
            color = VexoraElectricBlue
          )
          deviceProfile.unsupportedTiersNote?.let { note ->
            Text(
              text = note,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // Quick Hardware-Supported Pro Combos (1080p-90, 2K-60, 4K-40, 8K-30)
      if (quickTargetCombos.isNotEmpty()) {
        Text("Supported Studio Presets", style = MaterialTheme.typography.titleMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          quickTargetCombos.forEach { (resId, fpsVal, _) ->
            val proOnly = resId in listOf("2K", "4K", "8K") && membershipTier == MembershipTier.FREE
            val isSelected = activeResCap.id == resId && safeCurrentFps == fpsVal
            FilterChip(
              selected = isSelected,
              onClick = {
                if (proOnly) onOpenProUpgrade() else applyResolutionAndFps(resId, fpsVal)
              },
              label = { Text("$resId • $fpsVal FPS") },
              leadingIcon = if (proOnly) {
                { Icon(Icons.Default.Lock, contentDescription = "Pro required", tint = VexoraGold, modifier = Modifier.size(14.dp)) }
              } else null
            )
          }
        }
      }

      // Independent Resolution Customization (Only Device-Supported Resolutions Shown)
      Text("Custom Resolution (Device Supported)", style = MaterialTheme.typography.titleMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        deviceProfile.supportedResolutions.forEach { cap ->
          val proOnly = cap.id in listOf("2K", "4K", "8K") && membershipTier == MembershipTier.FREE
          val selected = activeResCap.id == cap.id
          Surface(
            color = if (selected) VexoraPurple.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .border(
                1.5.dp,
                if (selected) VexoraElectricBlue else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(12.dp)
              )
              .clickable {
                if (proOnly) onOpenProUpgrade() else applyResolutionAndFps(cap.id, safeCurrentFps)
              }
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("export_res_${cap.id}")
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(cap.id, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              Text(
                text = "Max ${cap.maxSupportedFps}fps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              if (proOnly) {
                Icon(Icons.Default.Lock, contentDescription = "Pro required", tint = VexoraGold, modifier = Modifier.size(12.dp))
              }
            }
          }
        }
      }

      // Independent Frame Rate Customization (Chips + Custom FPS Slider up to Hardware Cap)
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Speed, contentDescription = null, tint = VexoraElectricBlue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          text = "Custom Frame Rate: $safeCurrentFps FPS",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f)
        )
        Text(
          text = "Max ${activeResCap.maxSupportedFps} FPS",
          style = MaterialTheme.typography.labelMedium,
          color = VexoraPurpleBright
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        activeResCap.fpsPresets.forEach { fps ->
          FilterChip(
            selected = safeCurrentFps == fps,
            onClick = { applyResolutionAndFps(activeResCap.id, fps) },
            label = { Text("$fps FPS") },
            modifier = Modifier.testTag("export_fps_$fps")
          )
        }
      }

      if (activeResCap.maxSupportedFps > 24) {
        Slider(
          value = safeCurrentFps.toFloat(),
          onValueChange = { applyResolutionAndFps(activeResCap.id, it.toInt()) },
          valueRange = 24f..activeResCap.maxSupportedFps.toFloat(),
          modifier = Modifier.testTag("export_custom_fps_slider")
        )
      }

      // Codec & Container
      Text("Codec & Container", style = MaterialTheme.typography.titleMedium)
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(
          selected = settings.codec == "H264",
          onClick = {
            settings = settings.copy(codec = "H264")
          },
          label = { Text("H.264 (Hardware)") }
        )
        FilterChip(
          selected = settings.codec == "H265",
          onClick = {
            if (deviceProfile.hevcSupported) {
              settings = settings.copy(codec = "H265")
            }
          },
          enabled = deviceProfile.hevcSupported,
          label = { Text(if (deviceProfile.hevcSupported) "H.265 / HEVC (4K/8K)" else "H.265 (Unsupported)") }
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(
          selected = settings.format == "MP4",
          onClick = { settings = settings.copy(format = "MP4") },
          label = { Text("MP4 (Media3 Native)") }
        )
        FilterChip(
          selected = settings.format == "MOV",
          onClick = { settings = settings.copy(format = "MOV") },
          label = { Text("MOV (QuickTime MP4)") }
        )
      }

      // Quality & Auto-Scale Bitrate Control
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Auto-Scale Quality with Resolution & FPS", style = MaterialTheme.typography.titleMedium)
          Text(
            "Boosts bitrate & encoder rate for crisp, lag-free playback",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Switch(
          checked = autoScaleBitrate,
          onCheckedChange = { enabled ->
            autoScaleBitrate = enabled
            if (enabled) {
              applyResolutionAndFps(activeResCap.id, safeCurrentFps)
            }
          }
        )
      }

      Text(
        text = "Video Quality Bitrate: ${settings.bitrateMbps} Mbps",
        style = MaterialTheme.typography.titleMedium
      )
      Slider(
        value = settings.bitrateMbps.toFloat().coerceIn(4f, deviceProfile.maxEncoderBitrateMbps.toFloat()),
        onValueChange = {
          autoScaleBitrate = false
          settings = settings.copy(bitrateMbps = it.toInt())
        },
        valueRange = 4f..deviceProfile.maxEncoderBitrateMbps.toFloat().coerceAtLeast(25f),
        modifier = Modifier.testTag("export_bitrate_slider")
      )

      // Watermark disclosure
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(12.dp)
        ) {
          Text(
            text = if (membershipTier == MembershipTier.FREE)
              "Create a free account in Profile to unlock 2K/4K/8K & remove watermarks."
            else "Pro Max Active (Free): Zero watermark & all resolutions unlocked.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
          )
          if (membershipTier == MembershipTier.FREE) {
            OutlinedButton(onClick = onOpenProUpgrade) { Text("Unlock Free") }
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Keep Export Active in Foreground", modifier = Modifier.weight(1f))
        Switch(
          checked = settings.backgroundExport,
          onCheckedChange = { settings = settings.copy(backgroundExport = it) }
        )
      }

      // Export Progress & Result Card
      if (exportUi.state != ExportJobState.IDLE) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VexoraElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
          ) {
            when (exportUi.state) {
              ExportJobState.EXPORTING -> {
                Text("Rendering with Media3 Hardware Pipeline... ${exportUi.progressPercent}%", fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                  progress = { exportUi.progressPercent / 100f },
                  modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
                OutlinedButton(
                  onClick = { exportManager.cancelExport() },
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = VexoraError)
                ) {
                  Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Cancel Export")
                }
              }
              ExportJobState.SUCCEEDED -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VexoraSuccess)
                  Spacer(Modifier.width(8.dp))
                  Text("Saved to Gallery (Movies/VexoraStudio)", fontWeight = FontWeight.Bold, color = VexoraSuccess)
                }
                Text("Size: ${formatBytes(exportUi.fileSizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                exportUi.outputFile?.let { outFile ->
                  Button(
                    onClick = {
                      context.startActivity(
                        android.content.Intent.createChooser(
                          exportManager.createShareIntent(outFile),
                          "Share Vexora Video"
                        )
                      )
                    },
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Share Video")
                  }
                }
              }
              ExportJobState.FAILED -> {
                Text("Export Failed: ${exportUi.errorMessage}", color = VexoraError)
              }
              ExportJobState.CANCELLED -> {
                Text("Export cancelled.", color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              ExportJobState.IDLE -> Unit
            }
          }
        }
      }
    }

    Box(modifier = Modifier.padding(16.dp)) {
      VexoraGradientButton(
        text = if (exportUi.state == ExportJobState.EXPORTING) {
          "Rendering ${exportUi.progressPercent}%..."
        } else {
          "Start Export (${activeResCap.id} • $safeCurrentFps FPS • ${settings.bitrateMbps}Mbps)"
        },
        enabled = exportUi.state != ExportJobState.EXPORTING && project.clips.isNotEmpty(),
        testTag = "start_export_button",
        onClick = {
          val finalSettings = settings.copy(resolution = activeResCap.id, fps = safeCurrentFps)
          exportManager.startExport(
            project = project,
            settings = finalSettings,
            membershipTier = membershipTier
          ) { done ->
            studioVm.recordExportCompleted(
              projectTitle = project.title,
              resolution = finalSettings.resolution,
              fps = finalSettings.fps,
              format = finalSettings.format,
              codec = finalSettings.codec,
              fileSizeBytes = done.fileSizeBytes,
              durationMs = project.totalDurationMs,
              outputUri = done.galleryUri?.toString() ?: done.outputFile?.absolutePath ?: "local",
              status = "COMPLETED"
            )
          }
        }
      )
    }
  }
}

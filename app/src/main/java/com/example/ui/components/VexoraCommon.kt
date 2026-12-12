package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.MembershipTier
import com.example.model.PlanGate
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraGold
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleDeep

val VexoraPrimaryBrush = Brush.horizontalGradient(
  colors = listOf(VexoraPurpleDeep, VexoraPurple, VexoraElectricBlue)
)

@Composable
fun VexoraLogoImage(
  size: Dp = 40.dp,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(64) }
  AsyncImage(
    model = ImageRequest.Builder(context)
      .data(R.drawable.vexora_logo_icon_1797014468910)
      .size(px, px)
      .crossfade(false)
      .build(),
    contentDescription = "Vexora Studio V Logo",
    contentScale = ContentScale.Crop,
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape((size.value * 0.26f).dp))
      .border(1.dp, VexoraPurple.copy(alpha = 0.5f), RoundedCornerShape((size.value * 0.26f).dp))
  )
}

@Composable
fun VexoraGradientButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  testTag: String = "vexora_gradient_btn"
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    colors = ButtonDefaults.buttonColors(
      containerColor = Color.Transparent,
      contentColor = Color.White,
      disabledContainerColor = Color.Gray.copy(alpha = 0.3f)
    ),
    contentPadding = PaddingValues(0.dp),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .testTag(testTag)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .background(
          brush = if (enabled) VexoraPrimaryBrush else Brush.horizontalGradient(listOf(Color.Gray, Color.DarkGray)),
          shape = RoundedCornerShape(16.dp)
        )
        .padding(horizontal = 20.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        if (icon != null) {
          Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.White)
          Spacer(Modifier.width(8.dp))
        }
        Text(
          text = text,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}

@Composable
fun ProBadgePill(
  tier: MembershipTier,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val bg = when (tier) {
    MembershipTier.FREE -> Brush.horizontalGradient(listOf(VexoraPurpleDeep, VexoraPurple))
    MembershipTier.PRO -> Brush.horizontalGradient(listOf(VexoraGold, Color(0xFFF59E0B)))
    MembershipTier.PRO_MAX -> VexoraPrimaryBrush
  }
  val text = when (tier) {
    MembershipTier.FREE -> "PRO FREE"
    MembershipTier.PRO -> "PRO FREE"
    MembershipTier.PRO_MAX -> "PRO MAX"
  }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .clip(CircleShape)
      .background(bg)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(horizontal = 10.dp, vertical = 5.dp)
  ) {
    Icon(
      imageVector = Icons.Default.WorkspacePremium,
      contentDescription = "Membership Tier",
      tint = Color.White,
      modifier = Modifier.size(14.dp)
    )
    Spacer(Modifier.width(4.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = Color.White,
      fontWeight = FontWeight.Bold
    )
  }
}

@Composable
fun GateBadge(gate: PlanGate, unlocked: Boolean) {
  if (gate == PlanGate.FREE || unlocked) return
  Surface(
    color = if (gate == PlanGate.PRO_MAX) VexoraElectricBlue.copy(alpha = 0.2f) else VexoraGold.copy(alpha = 0.2f),
    shape = RoundedCornerShape(6.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
      Icon(
        imageVector = Icons.Default.Lock,
        contentDescription = "${gate.name} feature locked",
        tint = if (gate == PlanGate.PRO_MAX) VexoraElectricBlue else VexoraGold,
        modifier = Modifier.size(10.dp)
      )
      Spacer(Modifier.width(2.dp))
      Text(
        text = if (gate == PlanGate.PRO_MAX) "MAX" else "PRO",
        style = MaterialTheme.typography.labelSmall,
        color = if (gate == PlanGate.PRO_MAX) VexoraElectricBlue else VexoraGold,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
fun VexoraEmptyState(
  title: String,
  subtitle: String,
  icon: ImageVector = Icons.Default.MovieCreation,
  modifier: Modifier = Modifier
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .fillMaxWidth()
      .padding(24.dp)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(64.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    ) {
      Icon(icon, contentDescription = title, tint = VexoraElectricBlue, modifier = Modifier.size(30.dp))
    }
    Spacer(Modifier.height(12.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Spacer(Modifier.height(4.dp))
    Text(
      subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center
    )
  }
}

fun formatTimecode(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return "%02d:%02d".format(mins, secs)
}

fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 KB"
  val mb = bytes / (1024.0 * 1024.0)
  return if (mb >= 1.0) String.format("%.1f MB", mb) else String.format("%d KB", (bytes / 1024L).coerceAtLeast(1L))
}

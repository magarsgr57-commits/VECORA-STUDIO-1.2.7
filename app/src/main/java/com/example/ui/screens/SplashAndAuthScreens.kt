package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.data.i18n.AppStrings
import com.example.ui.components.VexoraLogoImage
import com.example.ui.components.VexoraPrimaryBrush
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraObsidian
import com.example.ui.theme.VexoraPurpleBright
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  strings: AppStrings,
  onSplashFinished: () -> Unit
) {
  var targetProgress by remember { mutableFloatStateOf(0.08f) }
  val progress by animateFloatAsState(
    targetValue = targetProgress,
    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
    label = "splash_progress"
  )

  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    try {
      val credentialManager = CredentialManager.create(context)
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {},
        onUnauthenticated = {},
        scope = scope
      )
    } catch (_: Throwable) {
      // Never block or crash splash startup on devices without Play Services / Credential Provider
    } finally {
      targetProgress = 0.75f
      delay(450)
      targetProgress = 1.0f
      delay(450)
      onSplashFinished()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(VexoraObsidian)
  ) {
    AsyncImage(
      model = ImageRequest.Builder(context)
        .data(R.drawable.img_splash_bg_1797014484571)
        .size(720, 1280)
        .crossfade(false)
        .build(),
      contentDescription = "Vexora Studio Atmospheric Splash Background",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
      alpha = 0.85f
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              VexoraObsidian.copy(alpha = 0.35f),
              VexoraObsidian.copy(alpha = 0.6f),
              VexoraObsidian.copy(alpha = 0.94f)
            )
          )
        )
    )

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(32.dp)
    ) {
      Spacer(Modifier.weight(1f))

      VexoraLogoImage(size = 112.dp)

      Spacer(Modifier.height(24.dp))

      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
            append("VEXORA\n")
          }
          withStyle(SpanStyle(color = VexoraPurpleBright, fontWeight = FontWeight.Bold)) {
            append("STUDIO")
          }
        },
        style = MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp, lineHeight = 38.sp),
        textAlign = TextAlign.Center
      )

      Spacer(Modifier.height(10.dp))

      Text(
        text = strings.tagline,
        style = MaterialTheme.typography.titleMedium,
        color = VexoraElectricBlue
      )

      Spacer(Modifier.weight(1f))

      Box(
        modifier = Modifier
          .widthIn(max = 260.dp)
          .fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(50))
          .background(Color.White.copy(alpha = 0.14f))
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(progress.coerceIn(0.05f, 1f))
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(VexoraPrimaryBrush)
        )
      }

      Spacer(Modifier.height(10.dp))

      Text(
        text = "${strings.loading} ${(progress * 100).toInt()}%",
        style = MaterialTheme.typography.labelMedium,
        color = Color.White.copy(alpha = 0.78f)
      )

      Spacer(Modifier.height(32.dp))
    }
  }
}

package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.model.EffectCatalogs
import com.example.ui.components.VexoraGradientButton
import com.example.ui.theme.VexoraElectricBlue
import com.example.ui.theme.VexoraError
import com.example.ui.theme.VexoraPurple
import com.example.ui.theme.VexoraPurpleBright
import com.example.ui.theme.VexoraSuccess
import com.example.viewmodel.GeminiAssistantViewModel
import com.example.viewmodel.GeminiChatUiState
import com.example.viewmodel.GeminiRecipeUiState
import com.example.viewmodel.StudioRecipe
import androidx.compose.material3.ScrollableTabRow
import com.example.model.MembershipTier
import com.example.model.VideoProject
import java.io.File

@Composable
fun GeminiAssistantScreen(
  assistantVm: GeminiAssistantViewModel,
  membershipTier: MembershipTier,
  onApplyRecipeToTimeline: (StudioRecipe) -> Unit,
  onAddAiPhotoToTimeline: (File, String) -> Unit,
  onOpenAiVideoProject: (VideoProject) -> Unit,
  onBack: () -> Unit
) {
  BackHandler { onBack() }

  var selectedTab by remember { mutableIntStateOf(0) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding()
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("gemini_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
      }
      Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VexoraElectricBlue)
      Spacer(Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text("Vexora Pro AI Studio", style = MaterialTheme.typography.titleLarge)
        Text(
          "AI Photo • AI Video • Timeline Director",
          style = MaterialTheme.typography.labelSmall,
          color = VexoraPurpleBright
        )
      }
      if (selectedTab == 3) {
        IconButton(onClick = { assistantVm.clearChatHistory() }) {
          Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat")
        }
      }
    }

    ScrollableTabRow(
      selectedTabIndex = selectedTab,
      edgePadding = 12.dp
    ) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("AI Photo") })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("AI Video") })
      Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Scene Recipe") })
      Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Advisor Chat") })
    }

    when (selectedTab) {
      0 -> ProAiPhotoTab(
        assistantVm = assistantVm,
        onAddPhotoToTimeline = onAddAiPhotoToTimeline
      )
      1 -> ProAiVideoTab(
        assistantVm = assistantVm,
        membershipTier = membershipTier,
        onOpenGeneratedProject = onOpenAiVideoProject
      )
      2 -> SceneRecipeTab(
        assistantVm = assistantVm,
        onApplyRecipeToTimeline = onApplyRecipeToTimeline
      )
      else -> ScriptAndFrameTab(assistantVm = assistantVm)
    }
  }
}

@Composable
private fun SceneRecipeTab(
  assistantVm: GeminiAssistantViewModel,
  onApplyRecipeToTimeline: (StudioRecipe) -> Unit
) {
  val recipeState by assistantVm.recipeUiState.collectAsStateWithLifecycle()
  var prompt by remember { mutableStateOf("") }
  val quickIdeas = remember {
    listOf(
      "Cyberpunk night bike ride in rain",
      "Himalayan mountain travel cinematic",
      "High-energy anime fight AMV edit",
      "Golden hour wedding highlight reel"
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize()
  ) {
    item {
      Text(
        "Describe your video scene and Gemini will build a matching LUT, VFX, color grade, and overlay recipe for your timeline.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(quickIdeas) { idea ->
          FilterChip(
            selected = prompt == idea,
            onClick = { prompt = idea },
            label = { Text(idea) }
          )
        }
      }
    }

    item {
      OutlinedTextField(
        value = prompt,
        onValueChange = { prompt = it },
        label = { Text("Scene mood, location, or edit style") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("gemini_recipe_input")
      )
    }

    item {
      VexoraGradientButton(
        text = if (recipeState is GeminiRecipeUiState.Loading) "Designing Recipe..." else "Generate Studio Recipe",
        enabled = recipeState !is GeminiRecipeUiState.Loading,
        testTag = "gemini_generate_recipe_button",
        onClick = { assistantVm.generateStudioRecipe(prompt) }
      )
    }

    when (val state = recipeState) {
      is GeminiRecipeUiState.Loading -> {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp)
          ) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp), color = VexoraElectricBlue)
            Spacer(Modifier.width(12.dp))
            Text("Generating structured LUT + VFX recipe...")
          }
        }
      }
      is GeminiRecipeUiState.Error -> {
        item {
          Surface(
            color = VexoraError.copy(alpha = 0.16f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, VexoraError, RoundedCornerShape(14.dp))
          ) {
            Text(
              text = state.message,
              color = VexoraError,
              modifier = Modifier.padding(14.dp)
            )
          }
        }
      }
      is GeminiRecipeUiState.Success -> {
        val recipe = state.recipe
        val lutName = EffectCatalogs.luts.find { it.id == recipe.lutId }?.name ?: recipe.lutId
        val vfxName = EffectCatalogs.vfxItems.find { it.id == recipe.vfxId }?.name ?: recipe.vfxId
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.5.dp, VexoraPurple.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(16.dp)
            ) {
              Text(recipe.recipeName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
              Text("LUT Preset: $lutName", color = VexoraElectricBlue, fontWeight = FontWeight.Medium)
              Text("VFX Layer: $vfxName", color = VexoraPurpleBright, fontWeight = FontWeight.Medium)
              Text("Overlay Title: \"${recipe.titleOverlay}\"")
              Text(
                "Grade: Contrast ${"%.2f".format(recipe.contrastAdjust)} • Saturation ${"%.2f".format(recipe.saturationAdjust)} • Temp ${"%.2f".format(recipe.temperatureAdjust)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )

              if (recipe.editingTips.isNotEmpty()) {
                Text("Timeline Tips:", style = MaterialTheme.typography.labelLarge)
                recipe.editingTips.forEach { tip ->
                  Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VexoraSuccess, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tip, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }

              Spacer(Modifier.height(4.dp))
              Button(
                onClick = { onApplyRecipeToTimeline(recipe) },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("gemini_apply_recipe_button")
              ) {
                Text("Apply Recipe to Timeline")
              }
            }
          }
        }
      }
      GeminiRecipeUiState.Idle -> Unit
    }
  }
}

@Composable
private fun ScriptAndFrameTab(assistantVm: GeminiAssistantViewModel) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val messages by assistantVm.chatMessages.collectAsStateWithLifecycle()
  val uiState by assistantVm.chatUiState.collectAsStateWithLifecycle()

  var messageInput by remember { mutableStateOf("") }
  var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

  val framePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) selectedImageUri = uri
  }

  Column(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
    ) {
      if (messages.isEmpty() && uiState is GeminiChatUiState.Idle) {
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
              Text("Ask Gemini Anything About Your Edit", style = MaterialTheme.typography.titleMedium)
              Text(
                "Write bilingual English/Nepali hooks, craft voiceover scripts, or attach a video frame photo for framing & color advice.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              OutlinedButton(
                onClick = {
                  messageInput = "Write a punchy 15-second travel reel hook in English and Nepali."
                }
              ) {
                Text("Try Sample Reel Hook")
              }
            }
          }
        }
      }

      items(messages) { turn ->
        Surface(
          color = if (turn.isUser) VexoraPurple.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(
              1.dp,
              if (turn.isUser) VexoraPurple else MaterialTheme.colorScheme.outline,
              RoundedCornerShape(16.dp)
            )
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = if (turn.isUser) "You" else "Gemini Assistant",
                style = MaterialTheme.typography.labelLarge,
                color = if (turn.isUser) VexoraPurpleBright else VexoraElectricBlue,
                modifier = Modifier.weight(1f)
              )
              if (!turn.isUser) {
                IconButton(
                  onClick = { clipboard.setText(AnnotatedString(turn.text)) },
                  modifier = Modifier.size(28.dp)
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = "Copy response", modifier = Modifier.size(16.dp))
                }
              }
            }
            if (turn.hasAttachedFrame) {
              Text("[Frame Photo Attached]", style = MaterialTheme.typography.labelSmall, color = VexoraElectricBlue)
            }
            Spacer(Modifier.height(4.dp))
            Text(turn.text, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }

      when (val s = uiState) {
        is GeminiChatUiState.Loading -> {
          item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VexoraElectricBlue)
              Spacer(Modifier.width(10.dp))
              Text("Thinking...")
            }
          }
        }
        is GeminiChatUiState.Streaming -> {
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, VexoraElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text("Gemini Assistant", style = MaterialTheme.typography.labelLarge, color = VexoraElectricBlue)
                Spacer(Modifier.height(4.dp))
                Text(s.text, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }
        is GeminiChatUiState.Error -> {
          item {
            Surface(
              color = VexoraError.copy(alpha = 0.16f),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(s.message, color = VexoraError, modifier = Modifier.padding(12.dp))
            }
          }
        }
        else -> Unit
      }
    }

    // Selected frame preview chip
    selectedImageUri?.let { uri ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 4.dp)
      ) {
        AsyncImage(
          model = uri,
          contentDescription = "Attached Frame",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.width(10.dp))
        Text("Frame ready for Gemini analysis", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = { selectedImageUri = null }) {
          Icon(Icons.Default.Close, contentDescription = "Remove Frame")
        }
      }
    }

    // Input bar
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
      IconButton(
        onClick = {
          framePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        modifier = Modifier.testTag("gemini_attach_frame_button")
      ) {
        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Attach Frame Photo", tint = VexoraElectricBlue)
      }
      OutlinedTextField(
        value = messageInput,
        onValueChange = { messageInput = it },
        placeholder = { Text("Ask for script, captions, or edit advice...") },
        maxLines = 3,
        modifier = Modifier
          .weight(1f)
          .testTag("gemini_chat_input")
      )
      Spacer(Modifier.width(6.dp))
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(VexoraPurple)
          .clickable(enabled = uiState !is GeminiChatUiState.Loading && uiState !is GeminiChatUiState.Streaming) {
            val txt = messageInput
            val img = selectedImageUri
            messageInput = ""
            selectedImageUri = null
            assistantVm.sendAssistantMessage(context, txt, img)
          }
          .testTag("gemini_send_button")
      ) {
        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
      }
    }
  }
}

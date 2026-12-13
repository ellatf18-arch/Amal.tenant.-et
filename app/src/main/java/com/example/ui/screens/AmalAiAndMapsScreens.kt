package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import java.util.Locale
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ai.AiChatBubble
import com.example.ai.AiChatRole
import com.example.ai.AiGenerationState
import com.example.ai.AmalAiAssistantViewModel
import com.example.ai.LiveVoiceMode
import com.example.ai.LiveVoiceStatus
import com.example.ai.TranslationUiState
import com.example.data.remote.CloudChatMessage
import com.example.data.remote.CloudTranslationRecord
import com.example.model.AppLanguage
import com.example.model.PublicStorefrontDto
import com.example.ui.localization.AmalStrings
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.Emerald
import com.example.ui.theme.Forest
import com.example.ui.theme.Gold
import com.example.ui.theme.GoldDarkText
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.Mint
import com.example.ui.theme.MintSoft
import com.example.ui.theme.Pine
import com.example.util.ExternalIntents
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

enum class AmalAiHubTab { CHAT, VOICE, TRANSLATE, MAP }

private data class JimmaVenuePin(
  val businessId: String,
  val latLng: LatLng,
  val district: String,
)

private val JIMMA_CENTER = LatLng(7.6739, 36.8344)

private fun resolveVenuePin(storefront: PublicStorefrontDto): JimmaVenuePin =
  when (storefront.id) {
    "kebena" -> JimmaVenuePin("kebena", LatLng(7.6746, 36.8371), "Kochi Road")
    "abay" -> JimmaVenuePin("abay", LatLng(7.6719, 36.8344), "Merkato Square")
    "genet" -> JimmaVenuePin("genet", LatLng(7.6778, 36.8321), "Awetu Mendera")
    "grand_hotel" -> JimmaVenuePin("grand_hotel", LatLng(7.6661, 36.8174), "Airport Blvd")
    "sweet_mango" -> JimmaVenuePin("sweet_mango", LatLng(7.6733, 36.8358), "Hermata Street")
    else -> {
      val hashOffset = ((storefront.id.hashCode() % 18) - 9) * 0.0007
      JimmaVenuePin(
        storefront.id,
        LatLng(7.6739 + hashOffset, 36.8344 - hashOffset),
        storefront.address.ifBlank { "Jimma, Oromia" },
      )
    }
  }

@Composable
fun AmalAiAndMapsHubScreen(
  initialTab: AmalAiHubTab,
  initialFocusBusinessId: String?,
  language: AppLanguage,
  storefronts: List<PublicStorefrontDto>,
  aiViewModel: AmalAiAssistantViewModel,
  isGoogleSignedIn: Boolean,
  cloudChatHistory: List<CloudChatMessage>,
  cloudTranslations: List<CloudTranslationRecord>,
  onSaveChatTurnToCloud: (role: String, text: String, modelId: String) -> Unit,
  onSaveTranslationToCloud: (srcLang: String, tgtLang: String, srcText: String, tgtText: String, pron: String?, note: String?) -> Unit,
  onOpenStorefront: (String) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler { onClose() }
  var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
  val aiState by aiViewModel.state.collectAsStateWithLifecycle()

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Dark Forest Branded Header (Reference Image Panel #7)
      Surface(color = Forest) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(Forest, Pine)))
            .padding(horizontal = 12.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              IconButton(
                onClick = onClose,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("ai_hub_back_btn"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = "Back",
                  tint = Color.White,
                )
              }
              Column {
                Text(
                  text = AmalStrings.get(language, "ai_hub_title"),
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
                Text(
                  text = "Gemini Chat · Live Voice · EN/አማ/OM Translate · Jimma Maps",
                  style = MaterialTheme.typography.labelSmall,
                  color = Mint,
                )
              }
            }
            if (isGoogleSignedIn) {
              Surface(shape = RoundedCornerShape(99.dp), color = MintSoft) {
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = Forest, modifier = Modifier.size(14.dp))
                  Text(
                    text = "Synced",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Forest,
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = activeTab == AmalAiHubTab.CHAT,
              onClick = { activeTab = AmalAiHubTab.CHAT },
              leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(AmalStrings.get(language, "ai_tab_chat")) },
              modifier = Modifier.testTag("ai_tab_chat"),
            )
            FilterChip(
              selected = activeTab == AmalAiHubTab.VOICE,
              onClick = { activeTab = AmalAiHubTab.VOICE },
              leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(AmalStrings.get(language, "ai_tab_voice")) },
              modifier = Modifier.testTag("ai_tab_voice"),
            )
            FilterChip(
              selected = activeTab == AmalAiHubTab.TRANSLATE,
              onClick = { activeTab = AmalAiHubTab.TRANSLATE },
              leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(AmalStrings.get(language, "ai_tab_translate")) },
              modifier = Modifier.testTag("ai_tab_translate"),
            )
            FilterChip(
              selected = activeTab == AmalAiHubTab.MAP,
              onClick = { activeTab = AmalAiHubTab.MAP },
              leadingIcon = { Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(AmalStrings.get(language, "ai_tab_map")) },
              modifier = Modifier.testTag("ai_tab_map"),
            )
          }
        }
      }

      when (activeTab) {
        AmalAiHubTab.CHAT -> GeminiChatbotTab(
          language = language,
          storefronts = storefronts,
          messages = aiState.chatMessages,
          cloudChatHistory = cloudChatHistory,
          fastModeEnabled = aiState.fastModeEnabled,
          generationState = aiState.chatGenerationState,
          onToggleFastMode = { aiViewModel.setFastMode(it) },
          onClearChat = { aiViewModel.clearChat() },
          onSendMessage = { prompt ->
            aiViewModel.sendChatMessage(
              userText = prompt,
              language = language,
              storefronts = storefronts,
              onTurnCompleted = { role, text, modelId ->
                if (isGoogleSignedIn) onSaveChatTurnToCloud(role, text, modelId)
              },
            )
          },
        )
        AmalAiHubTab.VOICE -> GeminiLiveVoiceTab(
          aiViewModel = aiViewModel,
        )
        AmalAiHubTab.TRANSLATE -> LiveTranslationTab(
          aiViewModel = aiViewModel,
          isGoogleSignedIn = isGoogleSignedIn,
          cloudTranslations = cloudTranslations,
          onSaveToCloud = onSaveTranslationToCloud,
        )
        AmalAiHubTab.MAP -> JimmaGoogleMapTab(
          storefronts = storefronts,
          initialFocusBusinessId = initialFocusBusinessId,
          language = language,
          onOpenStorefront = onOpenStorefront,
        )
      }
    }
  }
}

@Composable
private fun GeminiChatbotTab(
  language: AppLanguage,
  storefronts: List<PublicStorefrontDto>,
  messages: List<AiChatBubble>,
  cloudChatHistory: List<CloudChatMessage>,
  fastModeEnabled: Boolean,
  generationState: AiGenerationState,
  onToggleFastMode: (Boolean) -> Unit,
  onClearChat: () -> Unit,
  onSendMessage: (String) -> Unit,
) {
  var draft by remember { mutableStateOf("") }
  val quickPrompts = remember(language) {
    when (language) {
      AppLanguage.AM -> listOf(
        "በጅማ የጾም ምግብ የት አገኛለሁ?",
        "የኬበና ቡና ቤት ዋጋዎችን ንገረኝ",
        "የQR ሜኑ እንዴት ልፍጠር?",
      )
      AppLanguage.OM -> listOf(
        "Jimma keessatti nyaata soomaa eessan argadha?",
        "Gatii buna Kebena natti himi",
        "Meenuu QR akkamitti banuu danda'a?",
      )
      AppLanguage.EN -> listOf(
        "Find fasting lunch in Jimma",
        "Compare Kebena Coffee prices",
        "How do I set up a QR menu?",
      )
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = if (fastModeEnabled) "Model: gemini-3.5-flash-lite (Fast)" else "Model: gemini-4-hydrogen",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = Emerald,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Fast", style = MaterialTheme.typography.labelSmall)
        Switch(
          checked = fastModeEnabled,
          onCheckedChange = onToggleFastMode,
          modifier = Modifier.testTag("ai_fast_mode_switch"),
        )
        IconButton(
          onClick = onClearChat,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_clear_chat_btn"),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear chat")
        }
      }
    }

    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          quickPrompts.forEach { q ->
            Surface(
              shape = RoundedCornerShape(99.dp),
              color = GoldSoft,
              border = BorderStroke(1.dp, Gold),
              modifier = Modifier
                .clickable { onSendMessage(q) }
                .testTag("ai_quick_prompt"),
            ) {
              Text(
                text = q,
                style = MaterialTheme.typography.labelMedium,
                color = GoldDarkText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }
        }
      }

      items(messages, key = { it.id }) { msg ->
        val isUser = msg.role == AiChatRole.USER
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isUser) Forest else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.widthIn(max = 520.dp),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
              )
              if (!isUser) {
                Text(
                  text = msg.modelUsed,
                  style = MaterialTheme.typography.labelSmall,
                  color = Emerald,
                )
              }
            }
          }
        }
      }

      when (generationState) {
        AiGenerationState.Loading -> {
          item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text("AMAL Assistant is thinking...", style = MaterialTheme.typography.labelMedium, color = Emerald)
            }
          }
        }
        is AiGenerationState.Streaming -> {
          item {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, Mint),
            ) {
              Text(
                text = generationState.partialText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }
        is AiGenerationState.Error -> {
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = DangerRedSoft,
              border = BorderStroke(1.dp, DangerRed),
            ) {
              Text(
                text = generationState.message,
                style = MaterialTheme.typography.bodySmall,
                color = DangerRed,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
              )
            }
          }
        }
        else -> Unit
      }

      if (cloudChatHistory.isNotEmpty() && messages.size <= 1) {
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MintSoft.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, Mint),
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Recent Cloud-Synced Turns (${cloudChatHistory.size})",
                style = MaterialTheme.typography.labelLarge,
                color = Forest,
              )
              cloudChatHistory.takeLast(3).forEach { saved ->
                Text(
                  text = "${if (saved.role == "user") "You" else "AMAL"}: ${saved.text.take(90)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Pine,
                )
              }
            }
          }
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          placeholder = { Text("Ask about menus, dishes, or Jimma (${storefronts.size} venues)...") },
          modifier = Modifier
            .weight(1f)
            .testTag("ai_chat_input"),
          maxLines = 3,
        )
        Button(
          onClick = {
            val text = draft
            draft = ""
            onSendMessage(text)
          },
          enabled = draft.isNotBlank() && generationState != AiGenerationState.Loading,
          colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
          modifier = Modifier
            .height(48.dp)
            .testTag("ai_chat_send_btn"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
        }
      }
    }
  }
}

@Composable
private fun GeminiLiveVoiceTab(
  aiViewModel: AmalAiAssistantViewModel,
) {
  val context = LocalContext.current
  val state by aiViewModel.state.collectAsStateWithLifecycle()
  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
    )
  }
  var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

  val micLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasMicPermission = granted
    if (granted) {
      permissionDeniedMsg = null
      aiViewModel.startLiveVoiceConversation(state.liveVoiceMode)
    } else {
      permissionDeniedMsg = "Microphone permission is required for real-time Gemini Live voice conversations."
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = Forest,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(Forest, Pine)))
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Gemini Live Bidirectional Audio",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Surface(
              shape = RoundedCornerShape(99.dp),
              color = if (state.liveVoiceStatus == LiveVoiceStatus.ACTIVE) MintSoft else GoldSoft,
            ) {
              Text(
                text = state.liveVoiceStatus.name,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (state.liveVoiceStatus == LiveVoiceStatus.ACTIVE) Forest else GoldDarkText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          Text(
            text = "Speak naturally with AMAL Assistant or use Live Voice Interpreter across English, አማርኛ, and Afaan Oromo via gemini-3.1-flash-live-preview.",
            style = MaterialTheme.typography.bodySmall,
            color = MintSoft,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = state.liveVoiceMode == LiveVoiceMode.CONVERSATION,
              onClick = { aiViewModel.setLiveVoiceMode(LiveVoiceMode.CONVERSATION) },
              label = { Text("Hospitality Assistant") },
            )
            FilterChip(
              selected = state.liveVoiceMode == LiveVoiceMode.INTERPRETER,
              onClick = { aiViewModel.setLiveVoiceMode(LiveVoiceMode.INTERPRETER) },
              label = { Text("Voice Interpreter") },
            )
          }
          if (state.liveVoiceStatus == LiveVoiceStatus.ACTIVE || state.liveVoiceStatus == LiveVoiceStatus.CONNECTING) {
            Button(
              onClick = { aiViewModel.stopLiveVoiceConversation() },
              colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("live_voice_stop_btn"),
            ) {
              Icon(Icons.Rounded.Stop, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("End Live Voice Session", fontWeight = FontWeight.Bold)
            }
          } else {
            Button(
              onClick = {
                if (hasMicPermission) {
                  aiViewModel.startLiveVoiceConversation(state.liveVoiceMode)
                } else {
                  micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("live_voice_start_btn"),
            ) {
              Icon(Icons.Rounded.Mic, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                if (hasMicPermission) "Start Live Voice Conversation" else "Allow Microphone & Connect",
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }

    if (permissionDeniedMsg != null) {
      item {
        Surface(shape = RoundedCornerShape(14.dp), color = DangerRedSoft, border = BorderStroke(1.dp, DangerRed)) {
          Text(
            text = permissionDeniedMsg!!,
            style = MaterialTheme.typography.bodySmall,
            color = DangerRed,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          )
        }
      }
    }

    if (state.liveVoiceError != null) {
      item {
        Surface(shape = RoundedCornerShape(14.dp), color = DangerRedSoft, border = BorderStroke(1.dp, DangerRed)) {
          Text(
            text = state.liveVoiceError!!,
            style = MaterialTheme.typography.bodySmall,
            color = DangerRed,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          )
        }
      }
    }

    item {
      Text(
        text = "Live Audio Transcripts",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      )
    }

    if (state.liveTranscripts.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Text(
            text = "Tap Start Live Voice Conversation to begin a real-time duplex voice session. Live transcriptions from you and Gemini appear here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          )
        }
      }
    } else {
      items(state.liveTranscripts, key = { it.id }) { line ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (line.speaker == "You") Forest else MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = line.speaker,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (line.speaker == "You") Gold else Emerald,
            )
            Text(
              text = line.text,
              style = MaterialTheme.typography.bodyMedium,
              color = if (line.speaker == "You") Color.White else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LiveTranslationTab(
  aiViewModel: AmalAiAssistantViewModel,
  isGoogleSignedIn: Boolean,
  cloudTranslations: List<CloudTranslationRecord>,
  onSaveToCloud: (srcLang: String, tgtLang: String, srcText: String, tgtText: String, pron: String?, note: String?) -> Unit,
) {
  val state by aiViewModel.state.collectAsStateWithLifecycle()
  var inputText by remember { mutableStateOf("") }
  val langOptions = listOf("English", "አማርኛ (Amharic)", "Afaan Oromo", "العربية (Arabic)", "Français")
  val quickPhrases = listOf(
    "Is this dish fasting (vegan)?" to "English",
    "ቡና ስንት ብር ነው?" to "አማርኛ (Amharic)",
    "Meenuun keessan maal qaba?" to "Afaan Oromo",
  )

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Hospitality & Menu Translator (EN · አማ · OM)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text("From:", style = MaterialTheme.typography.labelMedium, color = Emerald)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            (listOf("Auto-Detect") + langOptions).forEach { lang ->
              FilterChip(
                selected = state.translationSourceLang == lang,
                onClick = { aiViewModel.setTranslationLanguages(lang, state.translationTargetLang) },
                label = { Text(lang) },
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("To:", style = MaterialTheme.typography.labelMedium, color = Emerald)
            TextButton(onClick = { aiViewModel.swapTranslationLanguages() }) {
              Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
              Spacer(Modifier.width(4.dp))
              Text("Swap")
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            langOptions.forEach { lang ->
              FilterChip(
                selected = state.translationTargetLang == lang,
                onClick = { aiViewModel.setTranslationLanguages(state.translationSourceLang, lang) },
                label = { Text(lang) },
              )
            }
          }

          OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("Enter dish name, order request, or hospitality phrase") },
            modifier = Modifier.fillMaxWidth().testTag("translate_input"),
            minLines = 2,
            maxLines = 4,
          )

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            quickPhrases.forEach { (phrase, src) ->
              Surface(
                shape = RoundedCornerShape(99.dp),
                color = GoldSoft,
                modifier = Modifier.clickable {
                  inputText = phrase
                  aiViewModel.setTranslationLanguages(src, state.translationTargetLang)
                },
              ) {
                Text(
                  text = phrase,
                  style = MaterialTheme.typography.labelSmall,
                  color = GoldDarkText,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
          }

          Button(
            onClick = {
              aiViewModel.translateText(inputText) { res ->
                if (isGoogleSignedIn) {
                  onSaveToCloud(
                    res.detectedSourceLang,
                    res.targetLang,
                    res.sourceText,
                    res.translatedText,
                    res.pronunciation,
                    res.culturalNote,
                  )
                }
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("translate_submit_btn"),
          ) {
            Icon(Icons.Rounded.Translate, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Translate Now", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    when (val tState = state.translationState) {
      TranslationUiState.Loading -> {
        item {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Translating via Gemini...", style = MaterialTheme.typography.bodySmall)
          }
        }
      }
      is TranslationUiState.Success -> {
        item {
          val res = tState.result
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MintSoft.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, Mint),
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "${res.detectedSourceLang} → ${res.targetLang}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Emerald,
              )
              Text(
                text = res.translatedText,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Forest,
              )
              if (res.pronunciation.isNotBlank()) {
                Text(
                  text = "Pronunciation: ${res.pronunciation}",
                  style = MaterialTheme.typography.bodySmall,
                  color = Pine,
                )
              }
              if (res.culturalNote.isNotBlank()) {
                Text(
                  text = res.culturalNote,
                  style = MaterialTheme.typography.labelMedium,
                  color = Emerald,
                )
              }
            }
          }
        }
      }
      is TranslationUiState.Error -> {
        item {
          Surface(shape = RoundedCornerShape(14.dp), color = DangerRedSoft, border = BorderStroke(1.dp, DangerRed)) {
            Text(
              text = tState.message,
              style = MaterialTheme.typography.bodySmall,
              color = DangerRed,
              modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
          }
        }
      }
      TranslationUiState.Idle -> Unit
    }

    if (cloudTranslations.isNotEmpty()) {
      item {
        Text(
          text = "Saved Phrasebook (${cloudTranslations.size})",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
      }
      items(cloudTranslations.take(6), key = { it.id }) { rec ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("${rec.sourceLang} → ${rec.targetLang}", style = MaterialTheme.typography.labelSmall, color = Emerald)
            Text(rec.sourceText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rec.translatedText, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
          }
        }
      }
    }
  }
}

@Composable
private fun JimmaGoogleMapTab(
  storefronts: List<PublicStorefrontDto>,
  initialFocusBusinessId: String?,
  language: AppLanguage,
  onOpenStorefront: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val hasMapsKey = remember {
    val k = BuildConfig.MAPS_API_KEY
    k.isNotBlank() && k != "MAPS_API_KEY_DEFAULT_VALUE" && !k.startsWith("MY_")
  }

  var hasLocationPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED,
    )
  }

  val locationLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions(),
  ) { result ->
    hasLocationPermission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
  }

  var selectedStorefront by remember(storefronts, initialFocusBusinessId) {
    mutableStateOf(
      storefronts.find { it.id == initialFocusBusinessId } ?: storefronts.firstOrNull(),
    )
  }

  val pins = remember(storefronts) {
    storefronts.map { it to resolveVenuePin(it) }
  }

  val cameraPositionState = rememberCameraPositionState {
    val startTarget = selectedStorefront?.let { resolveVenuePin(it).latLng } ?: JIMMA_CENTER
    position = CameraPosition.fromLatLngZoom(startTarget, 14.5f)
  }

  LaunchedEffect(selectedStorefront?.id) {
    if (hasMapsKey && selectedStorefront != null) {
      val target = resolveVenuePin(selectedStorefront!!).latLng
      cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(target, 15.3f))
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("jimma_map_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      if (hasMapsKey) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier
            .fillMaxWidth()
            .height(290.dp)
            .testTag("jimma_google_map"),
        ) {
          GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
            uiSettings = MapUiSettings(myLocationButtonEnabled = hasLocationPermission, zoomControlsEnabled = true),
          ) {
            pins.forEach { (storefront, pin) ->
              Marker(
                state = remember(pin.businessId) { MarkerState(position = pin.latLng) },
                title = storefront.name,
                snippet = "${storefront.category.get(language)} · ${pin.district}",
                onClick = {
                  selectedStorefront = storefront
                  false
                },
              )
            }
          }
        }
      } else {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = GoldSoft,
          border = BorderStroke(1.dp, Gold),
          modifier = Modifier.fillMaxWidth().testTag("maps_key_setup_banner"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.Map, contentDescription = null, tint = GoldDarkText)
              Text(
                text = "Google Maps Platform Ready",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = GoldDarkText,
              )
            }
            Text(
              text = "To render interactive in-app map tiles, add MAPS_API_KEY in the AI Studio Secrets panel. You can already explore all ${storefronts.size} Jimma pins below and launch turn-by-turn directions.",
              style = MaterialTheme.typography.bodySmall,
              color = GoldDarkText,
            )
          }
        }
      }
    }

    if (!hasLocationPermission) {
      item {
        OutlinedButton(
          onClick = {
            locationLauncher.launch(
              arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("map_enable_location_btn"),
        ) {
          Icon(Icons.Rounded.MyLocation, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("Show My Location in Jimma")
        }
      }
    }

    if (selectedStorefront != null) {
      val s = selectedStorefront!!
      val pin = resolveVenuePin(s)
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Forest,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(
              "${s.category.get(language)} · ${pin.district} (${String.format(Locale.US, "%.4f", pin.latLng.latitude)}, ${String.format(Locale.US, "%.4f", pin.latLng.longitude)})",
              style = MaterialTheme.typography.bodySmall,
              color = MintSoft,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { onOpenStorefront(s.id) },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDarkText),
                modifier = Modifier.weight(1f).height(48.dp).testTag("map_open_menu_btn"),
              ) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Open Menu", fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                onClick = { ExternalIntents.openMap(context, s.address, s.name) },
                border = BorderStroke(1.dp, Mint),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                modifier = Modifier.weight(1f).height(48.dp).testTag("map_directions_btn"),
              ) {
                Icon(Icons.Rounded.Directions, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Directions")
              }
            }
          }
        }
      }
    }

    items(pins, key = { it.first.id }) { (storefront, pin) ->
      val isSelected = selectedStorefront?.id == storefront.id
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clickable {
            selectedStorefront = storefront
            if (hasMapsKey) {
              scope.launch {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(pin.latLng, 15.5f))
              }
            }
          }
          .testTag("map_venue_card_${storefront.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MintSoft.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (isSelected) Emerald else MaterialTheme.colorScheme.outline),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(storefront.accentHex)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color.White)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(storefront.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text("${storefront.address} · ${storefront.hours}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text(
            text = "${storefront.items.size} items",
            style = MaterialTheme.typography.labelSmall,
            color = Emerald,
          )
        }
      }
    }
  }
}

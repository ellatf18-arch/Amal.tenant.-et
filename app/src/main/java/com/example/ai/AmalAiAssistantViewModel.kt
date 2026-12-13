package com.example.ai

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AppLanguage
import com.example.model.PublicStorefrontDto
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Transcription
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AmalAiAssistant"
private const val PRIMARY_MODEL_ID = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
private const val LIVE_AUDIO_MODEL_ID = "gemini-3.1-flash-live-preview"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

enum class AiChatRole { USER, MODEL }

data class AiChatBubble(
  val id: String,
  val role: AiChatRole,
  val text: String,
  val modelUsed: String = PRIMARY_MODEL_ID,
)

sealed interface AiGenerationState {
  data object Idle : AiGenerationState
  data object Loading : AiGenerationState
  data class Streaming(val partialText: String) : AiGenerationState
  data object Success : AiGenerationState
  data class Error(val message: String) : AiGenerationState
}

enum class LiveVoiceMode { CONVERSATION, INTERPRETER }

enum class LiveVoiceStatus { DISCONNECTED, CONNECTING, ACTIVE, ERROR }

data class LiveTranscriptLine(
  val id: String,
  val speaker: String,
  val text: String,
)

data class StructuredTranslationResult(
  val sourceText: String,
  val detectedSourceLang: String,
  val targetLang: String,
  val translatedText: String,
  val pronunciation: String,
  val culturalNote: String,
)

sealed interface TranslationUiState {
  data object Idle : TranslationUiState
  data object Loading : TranslationUiState
  data class Success(val result: StructuredTranslationResult) : TranslationUiState
  data class Error(val message: String) : TranslationUiState
}

data class AmalAiHubState(
  val chatMessages: List<AiChatBubble> = listOf(
    AiChatBubble(
      id = "welcome",
      role = AiChatRole.MODEL,
      text = "Selam & Akkam! I am AMAL Assistant, powered by Gemini. Ask about Jimma restaurants, fasting dishes, ETB prices, or QR menu setup in English, አማርኛ, or Afaan Oromo.",
    ),
  ),
  val fastModeEnabled: Boolean = false,
  val chatGenerationState: AiGenerationState = AiGenerationState.Idle,
  val liveVoiceMode: LiveVoiceMode = LiveVoiceMode.CONVERSATION,
  val liveVoiceStatus: LiveVoiceStatus = LiveVoiceStatus.DISCONNECTED,
  val liveVoiceError: String? = null,
  val liveTranscripts: List<LiveTranscriptLine> = emptyList(),
  val translationSourceLang: String = "English",
  val translationTargetLang: String = "አማርኛ (Amharic)",
  val translationState: TranslationUiState = TranslationUiState.Idle,
  val recentTranslations: List<StructuredTranslationResult> = emptyList(),
)

@OptIn(PublicPreviewAPI::class)
class AmalAiAssistantViewModel(application: Application) : AndroidViewModel(application) {

  private val _state = MutableStateFlow(AmalAiHubState())
  val state: StateFlow<AmalAiHubState> = _state.asStateFlow()

  private var chatJob: Job? = null
  private var translationJob: Job? = null
  private var liveConnectJob: Job? = null

  private var activeLiveSession: LiveSession? = null

  private val chatSystemPrompt = content {
    text(
      """
      You are AMAL Assistant (አመል / أمل), the hospitality & digital menu assistant for Jimma, Oromia, Ethiopia (expanding Ethiopia -> Global).
      Help diners discover restaurants, cafés, bakeries, hotels, and juice bars in Jimma, explain Ethiopian dishes (such as Shiro Tegamino, Beyaynetu fasting platters, Doro Wat, Shekla Tibs, Spris, and Jimma roasted Buna), quote ETB prices accurately from the storefront context provided, and assist merchants with digital QR menus on AMAL (https://amal.et).
      Respond concisely in the user's preferred language (English, አማርኛ, or Afaan Oromo). Never invent fake orders or claim AMAL processes customer payments directly (customers pay businesses directly via Telebirr/CBE or cash).
      """.trimIndent(),
    )
  }

  private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = chatSystemPrompt,
    )

  private val primaryChatModel by lazy {
    createChatModel(PRIMARY_MODEL_ID, ThinkingLevel.LOW)
  }

  private val fallbackChatModel by lazy {
    createChatModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL)
  }

  private val translationSchema = Schema.obj(
    properties = mapOf(
      "detectedSourceLang" to Schema.string(description = "Detected source language name"),
      "translatedText" to Schema.string(description = "Accurate, natural translation in the target language"),
      "pronunciation" to Schema.string(description = "Helpful Latin phonetic pronunciation guide for travelers and staff"),
      "culturalNote" to Schema.string(description = "Brief hospitality or menu context note in Jimma/Ethiopia"),
    ),
    optionalProperties = listOf("pronunciation", "culturalNote"),
  )

  private fun createTranslationConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = translationSchema
    maxOutputTokens = 4096
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryTranslationModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL_ID,
      generationConfig = createTranslationConfig(ThinkingLevel.LOW),
      systemInstruction = content {
        text(
          "You are an expert Ethiopian hospitality & culinary translator specializing in English, Amharic (አማርኛ in Ge'ez script), Afaan Oromo (Qubee), Arabic, French, and Swahili. Always return valid JSON matching the schema.",
        )
      },
    )
  }

  private val fallbackTranslationModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL_ID,
      generationConfig = createTranslationConfig(ThinkingLevel.MINIMAL),
      systemInstruction = content {
        text(
          "You are an expert Ethiopian hospitality & culinary translator specializing in English, Amharic (አማርኛ in Ge'ez script), Afaan Oromo (Qubee), Arabic, French, and Swahili. Always return valid JSON matching the schema.",
        )
      },
    )
  }

  fun setFastMode(enabled: Boolean) {
    _state.update { it.copy(fastModeEnabled = enabled) }
  }

  fun setTranslationLanguages(source: String, target: String) {
    _state.update { it.copy(translationSourceLang = source, translationTargetLang = target) }
  }

  fun swapTranslationLanguages() {
    _state.update { s ->
      if (s.translationSourceLang == "Auto-Detect") s
      else s.copy(translationSourceLang = s.translationTargetLang, translationTargetLang = s.translationSourceLang)
    }
  }

  fun setLiveVoiceMode(mode: LiveVoiceMode) {
    _state.update { it.copy(liveVoiceMode = mode) }
  }

  fun sendChatMessage(
    userText: String,
    language: AppLanguage,
    storefronts: List<PublicStorefrontDto>,
    onTurnCompleted: ((role: String, text: String, modelId: String) -> Unit)? = null,
  ) {
    val cleanInput = userText.trim()
    if (cleanInput.isEmpty()) return

    val userBubble = AiChatBubble(
      id = "u_${System.currentTimeMillis()}",
      role = AiChatRole.USER,
      text = cleanInput,
    )
    val historySnapshot = _state.value.chatMessages
      .filter { it.id != "welcome" }
      .takeLast(12)
      .map { msg ->
        content(if (msg.role == AiChatRole.USER) "user" else "model") {
          text(msg.text)
        }
      }

    _state.update {
      it.copy(
        chatMessages = it.chatMessages + userBubble,
        chatGenerationState = AiGenerationState.Loading,
      )
    }
    onTurnCompleted?.invoke("user", cleanInput, PRIMARY_MODEL_ID)

    val directoryBrief = buildString {
      append("Live AMAL Jimma venues:\n")
      storefronts.take(6).forEach { s ->
        val sampleItems = s.items.take(4).joinToString("; ") { "${it.name.en} (ETB ${it.priceEtb})" }
        append("- ${s.name} (${s.category.en}, ${s.address}, ${if (s.isOpen) "Open" else "Closed"} ${s.hours}): $sampleItems\n")
      }
      append("Current UI language: ${language.label}.")
    }

    val promptWithContext = "$directoryBrief\n\nUser message: $cleanInput"

    chatJob?.cancel()
    chatJob = viewModelScope.launch {
      try {
        var usedModel = if (_state.value.fastModeEnabled) FALLBACK_MODEL_ID else PRIMARY_MODEL_ID
        val fullReply = if (_state.value.fastModeEnabled) {
          withTimeout(FALLBACK_TIMEOUT_MS) {
            streamChatTurn(fallbackChatModel, historySnapshot, promptWithContext)
          }
        } else {
          runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel,
            onFallbackTriggered = { usedModel = FALLBACK_MODEL_ID },
          ) { model ->
            streamChatTurn(model, historySnapshot, promptWithContext)
          }
        }

        if (fullReply.isNotBlank()) {
          val replyBubble = AiChatBubble(
            id = "m_${System.currentTimeMillis()}",
            role = AiChatRole.MODEL,
            text = fullReply.trim(),
            modelUsed = usedModel,
          )
          _state.update {
            it.copy(
              chatMessages = it.chatMessages + replyBubble,
              chatGenerationState = AiGenerationState.Success,
            )
          }
          onTurnCompleted?.invoke("model", replyBubble.text, usedModel)
        } else {
          _state.update {
            it.copy(chatGenerationState = AiGenerationState.Error("Gemini returned an empty response."))
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Chat generation timed out", e)
        _state.update {
          it.copy(chatGenerationState = AiGenerationState.Error("Request timed out after failover. Please try again."))
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Chat generation failed", e)
        _state.update {
          it.copy(chatGenerationState = AiGenerationState.Error(e.localizedMessage ?: "AI request failed."))
        }
      }
    }
  }

  private suspend fun streamChatTurn(
    model: GenerativeModel,
    history: List<Content>,
    prompt: String,
  ): String {
    val chat = model.startChat(history = history)
    val buffer = StringBuilder()
    chat.sendMessageStream(prompt).collect { chunk ->
      val delta = chunk.text
      if (!delta.isNullOrEmpty()) {
        buffer.append(delta)
        _state.update { it.copy(chatGenerationState = AiGenerationState.Streaming(buffer.toString())) }
      }
    }
    return buffer.toString()
  }

  fun clearChat() {
    chatJob?.cancel()
    _state.update {
      it.copy(
        chatMessages = it.chatMessages.take(1),
        chatGenerationState = AiGenerationState.Idle,
      )
    }
  }

  fun translateText(
    sourceText: String,
    sourceLang: String = _state.value.translationSourceLang,
    targetLang: String = _state.value.translationTargetLang,
    onSaved: ((StructuredTranslationResult) -> Unit)? = null,
  ) {
    val clean = sourceText.trim()
    if (clean.isEmpty()) {
      _state.update { it.copy(translationState = TranslationUiState.Error("Enter text or a menu phrase to translate.")) }
      return
    }

    translationJob?.cancel()
    translationJob = viewModelScope.launch {
      _state.update { it.copy(translationState = TranslationUiState.Loading) }
      val prompt = """
        Translate the following text for an Ethiopian hospitality/dining setting in Jimma.
        Source language: $sourceLang
        Target language: $targetLang
        Text to translate: "$clean"
      """.trimIndent()

      try {
        val jsonRaw = runWithFallback(
          primary = primaryTranslationModel,
          fallback = fallbackTranslationModel,
        ) { model ->
          val buffer = StringBuilder()
          model.generateContentStream(prompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
          }
          buffer.toString()
        }

        if (jsonRaw.isBlank()) {
          _state.update { it.copy(translationState = TranslationUiState.Error("Translation returned empty output.")) }
          return@launch
        }

        val json = JSONObject(jsonRaw)
        val result = StructuredTranslationResult(
          sourceText = clean,
          detectedSourceLang = json.optString("detectedSourceLang", sourceLang),
          targetLang = targetLang,
          translatedText = json.getString("translatedText"),
          pronunciation = json.optString("pronunciation", ""),
          culturalNote = json.optString("culturalNote", ""),
        )
        _state.update { s ->
          s.copy(
            translationState = TranslationUiState.Success(result),
            recentTranslations = (listOf(result) + s.recentTranslations).take(10),
          )
        }
        onSaved?.invoke(result)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Translation timed out", e)
        _state.update { it.copy(translationState = TranslationUiState.Error("Translation timed out. Please retry.")) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Translation failed", e)
        _state.update {
          it.copy(translationState = TranslationUiState.Error(e.localizedMessage ?: "Translation failed."))
        }
      }
    }
  }

  fun startLiveVoiceConversation(
    mode: LiveVoiceMode = _state.value.liveVoiceMode,
    sourceLang: String = _state.value.translationSourceLang,
    targetLang: String = _state.value.translationTargetLang,
  ) {
    if (_state.value.liveVoiceStatus == LiveVoiceStatus.CONNECTING ||
      _state.value.liveVoiceStatus == LiveVoiceStatus.ACTIVE
    ) {
      return
    }

    if (
      ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.RECORD_AUDIO) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      _state.update {
        it.copy(
          liveVoiceStatus = LiveVoiceStatus.ERROR,
          liveVoiceError = "Microphone permission is required for Live Voice conversation.",
        )
      }
      return
    }

    liveConnectJob?.cancel()
    liveConnectJob = viewModelScope.launch {
      _state.update {
        it.copy(
          liveVoiceMode = mode,
          liveVoiceStatus = LiveVoiceStatus.CONNECTING,
          liveVoiceError = null,
        )
      }

      try {
        val liveInstruction = when (mode) {
          LiveVoiceMode.CONVERSATION -> content {
            text(
              "You are AMAL Live Voice Assistant for Jimma, Oromia, Ethiopia. Speak naturally, warmly, and concisely. Help diners explore Ethiopian food, coffee, fasting options, and digital menus in English, Amharic, or Afaan Oromo.",
            )
          }
          LiveVoiceMode.INTERPRETER -> content {
            text(
              "You are AMAL Simultaneous Hospitality Interpreter between $sourceLang and $targetLang. Immediately translate whatever the user speaks into $targetLang accurately and politely without extra chatter.",
            )
          }
        }

        val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
          modelName = LIVE_AUDIO_MODEL_ID,
          generationConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice("Aoede"))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
          },
          systemInstruction = liveInstruction,
        )

        val session = liveModel.connect()
        activeLiveSession = session
        _state.update { s ->
          s.copy(
            liveVoiceStatus = LiveVoiceStatus.ACTIVE,
            liveTranscripts = s.liveTranscripts + LiveTranscriptLine(
              id = "sys_${System.currentTimeMillis()}",
              speaker = "AMAL Live",
              text = if (mode == LiveVoiceMode.INTERPRETER) {
                "Connected ($LIVE_AUDIO_MODEL_ID) · Simultaneous interpreter ($sourceLang -> $targetLang). Speak now."
              } else {
                "Connected ($LIVE_AUDIO_MODEL_ID) · Voice conversation active. Speak naturally."
              },
            ),
          )
        }

        if (
          ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.RECORD_AUDIO) !=
          PackageManager.PERMISSION_GRANTED
        ) {
          throw SecurityException("RECORD_AUDIO permission not granted")
        }

        session.startAudioConversation(
          functionCallHandler = null,
          transcriptHandler = { input: Transcription?, output: Transcription? ->
            val lines = mutableListOf<LiveTranscriptLine>()
            val inText = input?.text?.trim()
            if (!inText.isNullOrEmpty()) {
              lines += LiveTranscriptLine("in_${System.nanoTime()}", "You", inText)
            }
            val outText = output?.text?.trim()
            if (!outText.isNullOrEmpty()) {
              lines += LiveTranscriptLine(
                "out_${System.nanoTime()}",
                if (mode == LiveVoiceMode.INTERPRETER) "Interpreter" else "AMAL AI",
                outText,
              )
            }
            if (lines.isNotEmpty()) {
              _state.update { s ->
                s.copy(liveTranscripts = (s.liveTranscripts + lines).takeLast(30))
              }
            }
          },
        )
      } catch (e: SecurityException) {
        Log.e(TAG, "Microphone permission rejected for Gemini Live audio", e)
        stopLiveVoiceSessionInternal()
        _state.update {
          it.copy(
            liveVoiceStatus = LiveVoiceStatus.ERROR,
            liveVoiceError = "Microphone permission is required for Live Voice conversation.",
          )
        }
      } catch (e: CancellationException) {
        stopLiveVoiceSessionInternal()
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Gemini Live API voice error", e)
        stopLiveVoiceSessionInternal()
        _state.update {
          it.copy(
            liveVoiceStatus = LiveVoiceStatus.ERROR,
            liveVoiceError = e.localizedMessage ?: "Could not start Gemini Live audio conversation.",
          )
        }
      }
    }
  }

  fun stopLiveVoiceConversation() {
    liveConnectJob?.cancel()
    liveConnectJob = null
    viewModelScope.launch {
      stopLiveVoiceSessionInternal()
      _state.update { it.copy(liveVoiceStatus = LiveVoiceStatus.DISCONNECTED) }
    }
  }

  private suspend fun stopLiveVoiceSessionInternal() {
    val session = activeLiveSession ?: return
    activeLiveSession = null
    runCatching { session.stopAudioConversation() }
    runCatching { session.close() }
  }

  override fun onCleared() {
    super.onCleared()
    val session = activeLiveSession
    activeLiveSession = null
    if (session != null) {
      runCatching { session.stopAudioConversation() }
    }
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    onFallbackTriggered: () -> Unit = {},
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_ID", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL_ID", e)
    }
    onFallbackTriggered()
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }
}

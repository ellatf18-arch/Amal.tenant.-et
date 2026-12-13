package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CloudChatMessage
import com.example.data.remote.CloudFavorite
import com.example.data.remote.CloudTranslationRecord
import com.example.data.remote.CloudUserProfile
import com.example.data.remote.FirebaseCloudRepository
import com.example.model.AppLanguage
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>
  data class Success<T>(val data: T) : CloudUiState<T>
  data class Error(val message: String) : CloudUiState<Nothing>
}

class AmalCloudViewModel(
  private val user: FirebaseUser,
  private val cloudRepo: FirebaseCloudRepository,
  initialLanguage: AppLanguage,
) : ViewModel() {

  private val _syncMessage = MutableStateFlow<String?>(null)
  val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

  val userProfileState: StateFlow<CloudUiState<CloudUserProfile?>> = cloudRepo.observeUserProfile()
    .map<CloudUserProfile?, CloudUiState<CloudUserProfile?>> { CloudUiState.Success(it) }
    .catch { error -> emit(CloudUiState.Error(unwrapFirestoreMessage(error, "Failed to sync profile"))) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CloudUiState.Loading)

  val favoritesState: StateFlow<CloudUiState<List<CloudFavorite>>> = cloudRepo.observeFavorites()
    .map<List<CloudFavorite>, CloudUiState<List<CloudFavorite>>> { CloudUiState.Success(it) }
    .catch { error -> emit(CloudUiState.Error(unwrapFirestoreMessage(error, "Failed to sync favorites"))) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CloudUiState.Loading)

  val aiMessagesState: StateFlow<CloudUiState<List<CloudChatMessage>>> = cloudRepo.observeAiMessages()
    .map<List<CloudChatMessage>, CloudUiState<List<CloudChatMessage>>> { CloudUiState.Success(it) }
    .catch { error -> emit(CloudUiState.Error(unwrapFirestoreMessage(error, "Failed to sync AI chat history"))) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CloudUiState.Loading)

  val translationsState: StateFlow<CloudUiState<List<CloudTranslationRecord>>> = cloudRepo.observeTranslations()
    .map<List<CloudTranslationRecord>, CloudUiState<List<CloudTranslationRecord>>> { CloudUiState.Success(it) }
    .catch { error -> emit(CloudUiState.Error(unwrapFirestoreMessage(error, "Failed to sync translations"))) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CloudUiState.Loading)

  init {
    viewModelScope.launch {
      cloudRepo.ensureUserProfileSynced(user, initialLanguage)
        .onFailure { _syncMessage.value = it.localizedMessage ?: "Could not sync cloud profile" }
    }
  }

  fun updateLanguagePreference(lang: AppLanguage) {
    viewModelScope.launch {
      cloudRepo.ensureUserProfileSynced(user, lang)
    }
  }

  fun syncFavoriteToggle(
    itemId: String,
    businessId: String,
    businessName: String,
    itemName: String,
    priceEtb: Int,
    nowFavorite: Boolean,
  ) {
    viewModelScope.launch {
      val res = if (nowFavorite) {
        cloudRepo.upsertFavorite(itemId, businessId, businessName, itemName, priceEtb)
      } else {
        cloudRepo.removeFavorite(itemId)
      }
      res.onFailure { _syncMessage.value = it.localizedMessage ?: "Cloud favorite sync failed" }
    }
  }

  fun saveAiTurn(role: String, text: String, modelId: String, mode: String = "chat") {
    viewModelScope.launch {
      cloudRepo.saveAiMessage(role, text, modelId, mode)
        .onFailure { _syncMessage.value = it.localizedMessage ?: "Cloud chat sync failed" }
    }
  }

  fun saveTranslation(
    sourceLang: String,
    targetLang: String,
    sourceText: String,
    translatedText: String,
    pronunciation: String?,
    culturalNote: String?,
  ) {
    viewModelScope.launch {
      cloudRepo.saveTranslation(
        sourceLang, targetLang, sourceText, translatedText, pronunciation, culturalNote,
      ).onFailure { _syncMessage.value = it.localizedMessage ?: "Cloud translation sync failed" }
    }
  }

  fun clearSyncMessage() {
    _syncMessage.value = null
  }

  private fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    return (firestoreError ?: error).message ?: fallback
  }

  companion object {
    fun factory(
      context: Context,
      user: FirebaseUser,
      initialLanguage: AppLanguage,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          AmalCloudViewModel(
            user = user,
            cloudRepo = FirebaseCloudRepository.create(context),
            initialLanguage = initialLanguage,
          ) as T
      }
  }
}

package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.amalDataStore: DataStore<Preferences> by preferencesDataStore(name = "amal_prefs")

class AmalPreferences(private val context: Context) {

  private object Keys {
    val LANGUAGE = stringPreferencesKey("language")
    val REDUCED_DATA = booleanPreferencesKey("reduced_data")
    val SESSION_TOKEN = stringPreferencesKey("session_token")
    val GUEST_VISITOR_ID = stringPreferencesKey("guest_visitor_id")
    val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
  }

  val languageFlow: Flow<AppLanguage> = context.amalDataStore.data.map { prefs ->
    val code = prefs[Keys.LANGUAGE]
    AppLanguage.entries.find { it.name == code } ?: AppLanguage.EN
  }

  val reducedDataFlow: Flow<Boolean> = context.amalDataStore.data.map { prefs ->
    prefs[Keys.REDUCED_DATA] ?: false
  }

  val hasCompletedOnboardingFlow: Flow<Boolean> = context.amalDataStore.data.map { prefs ->
    prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
  }

  val notificationsEnabledFlow: Flow<Boolean> = context.amalDataStore.data.map { prefs ->
    prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
  }

  suspend fun setLanguage(lang: AppLanguage) {
    context.amalDataStore.edit { it[Keys.LANGUAGE] = lang.name }
  }

  suspend fun setReducedData(enabled: Boolean) {
    context.amalDataStore.edit { it[Keys.REDUCED_DATA] = enabled }
  }

  suspend fun getHasCompletedOnboarding(): Boolean =
    context.amalDataStore.data.map { it[Keys.HAS_COMPLETED_ONBOARDING] ?: false }.first()

  suspend fun setHasCompletedOnboarding(completed: Boolean) {
    context.amalDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.amalDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
  }

  suspend fun getSessionToken(): String? =
    context.amalDataStore.data.map { it[Keys.SESSION_TOKEN] }.first()

  suspend fun setSessionToken(token: String?) {
    context.amalDataStore.edit { prefs ->
      if (token == null) prefs.remove(Keys.SESSION_TOKEN) else prefs[Keys.SESSION_TOKEN] = token
    }
  }

  suspend fun getOrCreateGuestVisitorId(): String {
    val existing = context.amalDataStore.data.map { it[Keys.GUEST_VISITOR_ID] }.first()
    if (!existing.isNullOrBlank()) return existing
    val created = "guest_${System.currentTimeMillis()}"
    context.amalDataStore.edit { it[Keys.GUEST_VISITOR_ID] = created }
    return created
  }
}

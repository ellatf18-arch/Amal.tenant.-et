package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.model.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String,
) {
  val user = try {
    Firebase.auth.currentUser
  } catch (_: Exception) {
    null
  }
  val json = JSONObject().apply {
    put("error", exception.localizedMessage ?: exception.toString())
    put("operationType", operationType.name.lowercase())
    put("path", path)
    put("authInfo", JSONObject().apply {
      put("userId", user?.uid ?: "unauthenticated")
      put("email", user?.email ?: "")
      put("emailVerified", user?.isEmailVerified ?: false)
      put("isAnonymous", user?.isAnonymous ?: false)
      put(
        "providerInfo",
        JSONArray().apply {
          user?.providerData?.forEach { info ->
            put(JSONObject().apply {
              put("providerId", info.providerId)
              put("displayName", info.displayName ?: "")
              put("email", info.email ?: "")
            })
          }
        },
      )
    })
  }
  Log.e("FirestoreError", json.toString(), exception)
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
  val uid: String = "",
  val displayName: String = "",
  val email: String = "",
  val photoUrl: String? = null,
  val preferredLanguage: String = AppLanguage.EN.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudFavorite(
  @com.google.firebase.firestore.DocumentId val id: String = "",
  val businessId: String = "",
  val businessName: String = "",
  val itemName: String = "",
  val priceEtb: Int = 0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
  @com.google.firebase.firestore.DocumentId val id: String = "",
  val role: String = "user",
  val text: String = "",
  val modelId: String = "gemini-4-hydrogen",
  val mode: String = "chat",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudTranslationRecord(
  @com.google.firebase.firestore.DocumentId val id: String = "",
  val sourceLang: String = "EN",
  val targetLang: String = "AM",
  val sourceText: String = "",
  val translatedText: String = "",
  val pronunciation: String? = null,
  val culturalNote: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

class FirebaseCloudRepository(
  private val db: FirebaseFirestore,
) {
  private val auth = Firebase.auth

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  suspend fun ensureUserProfileSynced(
    user: FirebaseUser,
    preferredLanguage: AppLanguage,
  ): Result<Unit> {
    val uid = user.uid
    val docRef = db.collection("users").document(uid)
    return try {
      require(uid == requireUserId()) { "UID mismatch during profile sync." }
      val snapshot = docRef.get().await()
      val displayName = (user.displayName ?: user.email ?: "AMAL User").trim().take(120)
      val email = (user.email ?: "").trim().take(200)
      val photo = user.photoUrl?.toString()?.take(1024)
      val langCode = preferredLanguage.name
      if (snapshot.exists()) {
        val updates = mutableMapOf<String, Any?>(
          "displayName" to displayName,
          "email" to email,
          "preferredLanguage" to langCode,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!photo.isNullOrBlank()) updates["photoUrl"] = photo
        docRef.update(updates.filterValues { it != null }).await()
      } else {
        val payload = buildMap<String, Any?> {
          put("uid", uid)
          put("displayName", displayName)
          put("email", email)
          if (!photo.isNullOrBlank()) put("photoUrl", photo)
          put("preferredLanguage", langCode)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  fun observeUserProfile(): Flow<CloudUserProfile?> = flow {
    val uid = requireUserId()
    val docRef = db.collection("users").document(uid)
    emitAll(
      docRef.snapshots()
        .map { snap -> snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
          }
          throw error
        },
    )
  }

  fun observeFavorites(): Flow<List<CloudFavorite>> = flow {
    val uid = requireUserId()
    val path = "users/$uid/favorites"
    emitAll(
      db.collection("users").document(uid).collection("favorites")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snap -> snap.toObjects(CloudFavorite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun upsertFavorite(
    itemId: String,
    businessId: String,
    businessName: String,
    itemName: String,
    priceEtb: Int,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorites/$itemId"
    return try {
      val uid = requireUserId()
      require(itemId.isNotBlank() && !itemId.contains('/')) { "Invalid itemId" }
      val docRef = db.collection("users").document(uid).collection("favorites").document(itemId)
      docPath = docRef.path
      val payload = mapOf(
        "businessId" to businessId.trim().take(80),
        "businessName" to businessName.trim().take(120),
        "itemName" to itemName.trim().take(160),
        "priceEtb" to priceEtb.coerceIn(0, 10_000_000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun removeFavorite(itemId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorites/$itemId"
    return try {
      val uid = requireUserId()
      require(itemId.isNotBlank()) { "itemId required" }
      val docRef = db.collection("users").document(uid).collection("favorites").document(itemId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  fun observeAiMessages(): Flow<List<CloudChatMessage>> = flow {
    val uid = requireUserId()
    val path = "users/$uid/ai_conversations"
    emitAll(
      db.collection("users").document(uid).collection("ai_conversations")
        .orderBy("createdAt", Query.Direction.ASCENDING)
        .snapshots()
        .map { snap -> snap.toObjects(CloudChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun saveAiMessage(
    role: String,
    text: String,
    modelId: String,
    mode: String = "chat",
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ai_conversations"
    return try {
      val uid = requireUserId()
      val cleanRole = if (role == "model") "model" else "user"
      val cleanMode = if (mode == "voice") "voice" else "chat"
      val cleanText = text.trim().take(8000)
      require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
      val docRef = db.collection("users").document(uid).collection("ai_conversations").document()
      docPath = docRef.path
      val payload = mapOf(
        "role" to cleanRole,
        "text" to cleanText,
        "modelId" to modelId.trim().take(80),
        "mode" to cleanMode,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  fun observeTranslations(): Flow<List<CloudTranslationRecord>> = flow {
    val uid = requireUserId()
    val path = "users/$uid/translations"
    emitAll(
      db.collection("users").document(uid).collection("translations")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snap -> snap.toObjects(CloudTranslationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun saveTranslation(
    sourceLang: String,
    targetLang: String,
    sourceText: String,
    translatedText: String,
    pronunciation: String?,
    culturalNote: String?,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/translations"
    return try {
      val uid = requireUserId()
      val src = sourceText.trim().take(2000)
      val dst = translatedText.trim().take(4000)
      require(src.isNotEmpty() && dst.isNotEmpty()) { "Translation text cannot be empty" }
      val docRef = db.collection("users").document(uid).collection("translations").document()
      docPath = docRef.path
      val payload = buildMap<String, Any?> {
        put("sourceLang", sourceLang.trim().take(40))
        put("targetLang", targetLang.trim().take(40))
        put("sourceText", src)
        put("translatedText", dst)
        if (!pronunciation.isNullOrBlank()) put("pronunciation", pronunciation.trim().take(2000))
        if (!culturalNote.isNullOrBlank()) put("culturalNote", culturalNote.trim().take(1000))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
      }.filterValues { it != null }
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  companion object {
    fun create(context: Context): FirebaseCloudRepository {
      val appCtx = context.applicationContext
      val dbId = appCtx.getString(R.string.firestore_database_id)
      return FirebaseCloudRepository(FirebaseFirestore.getInstance(dbId))
    }
  }
}

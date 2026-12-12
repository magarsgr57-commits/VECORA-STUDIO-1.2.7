package com.example.data.remote

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VexoraCloudRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing cloud storage.")
  }

  private fun sanitizeDocId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
    return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
  }

  fun observeUserProfile(userId: String): Flow<CloudUserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureUserProfileExists(
    username: String,
    photoUrl: String?,
    language: String,
    themeMode: String
  ): Result<Unit> {
    var docPath = "users/unknown"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (!existing.exists()) {
        val cleanName = username.trim().ifBlank { "Vexora Creator" }.take(50)
        val suffix = uid.takeLast(4).uppercase()
        val payload = mapOf(
          "userId" to uid,
          "username" to cleanName,
          "vexoraHandle" to "Vexora_$suffix",
          "photoUrl" to photoUrl?.take(500),
          "membershipTier" to "FREE",
          "language" to if (language in listOf("EN", "NE")) language else "EN",
          "themeMode" to if (themeMode in listOf("DARK", "LIGHT")) themeMode else "DARK",
          "defaultExportQuality" to "1080p",
          "defaultFps" to 30,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateUserSettings(
    username: String? = null,
    language: String? = null,
    themeMode: String? = null,
    defaultExportQuality: String? = null,
    defaultFps: Int? = null
  ): Result<Unit> {
    var docPath = "users/unknown"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      if (!docRef.get().await().exists()) {
        ensureUserProfileExists(
          username = username ?: auth.currentUser?.displayName ?: "Vexora Creator",
          photoUrl = auth.currentUser?.photoUrl?.toString(),
          language = language ?: "EN",
          themeMode = themeMode ?: "DARK"
        ).getOrThrow()
      }
      val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
      username?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["username"] = it.take(50) }
      language?.takeIf { it in listOf("EN", "NE") }?.let { updates["language"] = it }
      themeMode?.takeIf { it in listOf("DARK", "LIGHT") }?.let { updates["themeMode"] = it }
      defaultExportQuality?.takeIf { it in listOf("480p", "720p", "1080p", "2K", "4K", "8K") }?.let {
        updates["defaultExportQuality"] = it
      }
      defaultFps?.takeIf { it in 15..90 }?.let { updates["defaultFps"] = it }
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  fun observeProjects(userId: String): Flow<List<CloudProjectRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/projects"
    emitAll(
      db.collection("users").document(uid).collection("projects")
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudProjectRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun upsertProject(
    projectId: String,
    title: String,
    durationMs: Long,
    aspectRatio: String,
    clipCount: Int,
    thumbnailUri: String?,
    timelineSummary: String?
  ): Result<Unit> {
    val safeId = sanitizeDocId(projectId)
    var docPath = "users/unknown/projects/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("projects").document(safeId)
      docPath = docRef.path
      val existing = docRef.get().await()
      val safeRatio = if (aspectRatio in listOf("9:16", "16:9", "1:1", "4:5")) aspectRatio else "9:16"
      val safeTitle = title.trim().ifBlank { "Untitled Edit" }.take(100)
      if (existing.exists()) {
        val updates = mutableMapOf<String, Any>(
          "title" to safeTitle,
          "durationMs" to durationMs.coerceIn(0L, 86400000L),
          "aspectRatio" to safeRatio,
          "clipCount" to clipCount.coerceIn(0, 500),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        thumbnailUri?.take(500)?.let { updates["thumbnailUri"] = it }
        timelineSummary?.take(2000)?.let { updates["timelineSummary"] = it }
        docRef.update(updates).await()
      } else {
        val payload = mapOf(
          "userId" to uid,
          "title" to safeTitle,
          "durationMs" to durationMs.coerceIn(0L, 86400000L),
          "aspectRatio" to safeRatio,
          "clipCount" to clipCount.coerceIn(0, 500),
          "thumbnailUri" to thumbnailUri?.take(500),
          "timelineSummary" to timelineSummary?.take(2000),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteProject(projectId: String): Result<Unit> {
    val safeId = sanitizeDocId(projectId)
    var docPath = "users/unknown/projects/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("projects").document(safeId)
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

  fun observeFavorites(userId: String): Flow<List<CloudFavoriteAsset>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/favorites"
    emitAll(
      db.collection("users").document(uid).collection("favorites")
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudFavoriteAsset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun addFavorite(
    itemType: String,
    itemId: String,
    itemName: String,
    configJson: String? = null
  ): Result<Unit> {
    val safeId = sanitizeDocId("${itemType}_$itemId")
    var docPath = "users/unknown/favorites/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("favorites").document(safeId)
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "itemType" to itemType,
        "itemId" to itemId.take(80),
        "itemName" to itemName.take(100),
        "configJson" to configJson?.take(2000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun removeFavorite(favoriteId: String): Result<Unit> {
    val safeId = sanitizeDocId(favoriteId)
    var docPath = "users/unknown/favorites/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("favorites").document(safeId)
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

  fun observeExports(userId: String): Flow<List<CloudExportRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/exports"
    emitAll(
      db.collection("users").document(uid).collection("exports")
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudExportRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun recordExport(
    exportId: String,
    projectTitle: String,
    resolution: String,
    fps: Int,
    format: String,
    codec: String,
    fileSizeBytes: Long,
    durationMs: Long,
    outputUri: String,
    status: String
  ): Result<Unit> {
    val safeId = sanitizeDocId(exportId)
    var docPath = "users/unknown/exports/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("exports").document(safeId)
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "projectTitle" to projectTitle.trim().ifBlank { "Vexora Export" }.take(100),
        "resolution" to if (resolution in listOf("480p", "720p", "1080p", "2K", "4K", "8K")) resolution else "1080p",
        "fps" to if (fps in 15..90) fps else 30,
        "format" to if (format in listOf("MP4", "MOV")) format else "MP4",
        "codec" to if (codec in listOf("H264", "H265")) codec else "H264",
        "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
        "durationMs" to durationMs.coerceAtLeast(0L),
        "outputUri" to outputUri.take(500).ifBlank { "local_export" },
        "status" to if (status in listOf("COMPLETED", "FAILED", "CANCELLED")) status else "COMPLETED",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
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

  fun observePurchases(userId: String): Flow<List<CloudPurchaseRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId)
    val path = "users/$uid/purchases"
    emitAll(
      db.collection("users").document(uid).collection("purchases")
        .snapshots()
        .map { snap ->
          snap.toObjects(CloudPurchaseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun submitPurchaseForVerification(
    productId: String,
    orderId: String,
    purchaseToken: String
  ): Result<Unit> {
    val safeId = sanitizeDocId(orderId)
    var docPath = "users/unknown/purchases/$safeId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("purchases").document(safeId)
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "productId" to productId,
        "orderId" to orderId.take(128),
        "purchaseToken" to purchaseToken.take(500),
        "verificationStatus" to "PENDING_VERIFICATION",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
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
}

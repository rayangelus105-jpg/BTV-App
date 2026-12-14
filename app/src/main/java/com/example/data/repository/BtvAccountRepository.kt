package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.SavedItem
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class BtvAccountRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
            .ifBlank { "item_${System.currentTimeMillis()}" }
        return cleaned
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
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
                }
        )
    }

    fun observeSavedItems(userId: String): Flow<List<SavedItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = db.collection("users").document(uid).collection("savedItems")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "BTV Viewer").take(80)
            val safeEmail = (user.email ?: "").take(120)
            val safePhoto = (user.photoUrl?.toString() ?: "").take(500)

            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail.isNotEmpty()) put("email", safeEmail)
                    if (safePhoto.isNotEmpty()) put("photoUrl", safePhoto)
                    put("preferredTheme", ThemeMode.SYSTEM.name)
                    put("dynamicColorEnabled", true)
                    put("autoPlayStreams", true)
                    put("newsNotificationsEnabled", true)
                    put("compactNewsLayout", false)
                    put("channelHandle", "@btveverywhere")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (safeEmail.isNotEmpty()) put("email", safeEmail)
                    if (safePhoto.isNotEmpty()) put("photoUrl", safePhoto)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        userId: String,
        preferredTheme: ThemeMode? = null,
        dynamicColorEnabled: Boolean? = null,
        autoPlayStreams: Boolean? = null,
        newsNotificationsEnabled: Boolean? = null,
        compactNewsLayout: Boolean? = null,
        displayName: String? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val updates = buildMap<String, Any> {
                preferredTheme?.let { put("preferredTheme", it.name) }
                dynamicColorEnabled?.let { put("dynamicColorEnabled", it) }
                autoPlayStreams?.let { put("autoPlayStreams", it) }
                newsNotificationsEnabled?.let { put("newsNotificationsEnabled", it) }
                compactNewsLayout?.let { put("compactNewsLayout", it) }
                displayName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    put("displayName", it.take(80))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSaveItem(
        userId: String,
        itemType: String,
        externalId: String,
        title: String,
        summary: String,
        thumbnailUrl: String,
        publishedLabel: String,
        url: String,
        currentlySaved: Boolean
    ): Result<Boolean> {
        val docId = sanitizeDocId("${itemType.lowercase()}_$externalId")
        val path = "users/$userId/savedItems/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid).collection("savedItems").document(docId)
            if (currentlySaved) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val safeTitle = title.trim().ifBlank { "BTV Item" }.take(240)
                val safeUrl = url.trim().ifBlank { "https://www.youtube.com/@btveverywhere" }.take(500)
                val safeExtId = sanitizeDocId(externalId)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("itemType", if (itemType == "NEWS") "NEWS" else "STREAM")
                    put("externalId", safeExtId)
                    put("title", safeTitle)
                    if (summary.isNotBlank()) put("summary", summary.trim().take(1000))
                    if (thumbnailUrl.isNotBlank()) put("thumbnailUrl", thumbnailUrl.trim().take(500))
                    if (publishedLabel.isNotBlank()) put("publishedLabel", publishedLabel.trim().take(80))
                    put("url", safeUrl)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlySaved) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllSavedItems(userId: String): Result<Unit> {
        val path = "users/$userId/savedItems"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val colRef = db.collection("users").document(uid).collection("savedItems")
            val docs = colRef.get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

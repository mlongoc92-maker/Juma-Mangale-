package com.example.data

import android.content.Context
import android.graphics.Bitmap
import com.example.R
import com.example.media.MediaExportHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudGalleryRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        appContext = context.applicationContext
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeCreations(userId: String): Flow<List<CreationItem>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/creations"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("creations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CreationItem::class.java,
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
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCreation(
        kind: CreationKind,
        title: String,
        prompt: String,
        textContent: String? = null,
        subtitle: String? = null,
        bitmap: Bitmap? = null,
        localFileName: String? = null,
        aspectRatio: String? = null
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creations"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { kind.name }.take(200)
            val cleanPrompt = prompt.trim().take(2000)
            val cleanText = textContent?.trim()?.takeIf { it.isNotBlank() }?.take(20000)
            val cleanSubtitle = subtitle?.trim()?.takeIf { it.isNotBlank() }?.take(200)
            val cleanAspect = aspectRatio?.trim()?.takeIf { it.isNotBlank() }?.take(20)

            val docRef = db.collection("users").document(uid).collection("creations").document()
            docPath = docRef.path

            var resolvedLocalFileName = localFileName?.trim()?.takeIf { it.isNotBlank() }?.take(200)
            if (bitmap != null && resolvedLocalFileName == null) {
                val pngName = "mtalibani_${docRef.id}.png"
                MediaExportHelper.saveBitmapToAppFiles(appContext, bitmap, pngName)
                resolvedLocalFileName = pngName
            }

            val encodedImage = if (bitmap != null) {
                MediaExportHelper.bitmapToCompressedBase64(bitmap)
            } else {
                null
            }

            val rawPayload = mapOf<String, Any?>(
                "userId" to uid,
                "kind" to kind.name,
                "title" to cleanTitle,
                "prompt" to cleanPrompt,
                "textContent" to cleanText,
                "subtitle" to cleanSubtitle,
                "imageBase64" to encodedImage,
                "localFileName" to resolvedLocalFileName,
                "aspectRatio" to cleanAspect,
                "favorite" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(creationId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creations/$creationId"
        return try {
            val uid = requireUserId()
            require(creationId.isNotBlank()) { "Creation ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("creations").document(creationId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLocalFileName(creationId: String, localFileName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creations/$creationId"
        return try {
            val uid = requireUserId()
            require(creationId.isNotBlank()) { "Creation ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("creations").document(creationId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "localFileName" to localFileName.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCreation(creationId: String, localFileName: String?): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/creations/$creationId"
        return try {
            val uid = requireUserId()
            require(creationId.isNotBlank()) { "Creation ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("creations").document(creationId)
            docPath = docRef.path
            docRef.delete().await()
            MediaExportHelper.getLocalFile(appContext, localFileName)?.delete()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

package com.example.drawingappteamrcz

import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Writes cloud-backup metadata; image bytes remain on the Ktor server. */
class CloudBackupRepository(
    private val firestore: FirebaseFirestore = Firebase.firestore
) {
    suspend fun saveBackup(
        userId: String,
        userEmail: String?,
        imageUrl: String,
        imagePath: String,
        title: String
    ): String {
        val metadata = mapOf(
            "userId" to userId,
            "userEmail" to userEmail,
            "imageUrl" to imageUrl,
            "imagePath" to imagePath,
            "title" to title.ifBlank { "Untitled drawing" },
            "timestamp" to FieldValue.serverTimestamp()
        )
        return firestore.collection(USER_DRAWINGS_COLLECTION)
            .add(metadata)
            .await()
            .id
    }

    suspend fun getMyBackups(userId: String): List<CloudDrawing> = firestore
        .collection(USER_DRAWINGS_COLLECTION)
        .whereEqualTo("userId", userId)
        .get()
        .await()
        .documents
        .mapNotNull { document ->
            val imageUrl = document.getString("imageUrl") ?: return@mapNotNull null
            val imagePath = document.getString("imagePath") ?: return@mapNotNull null
            CloudDrawing(
                id = document.id,
                userId = document.getString("userId") ?: return@mapNotNull null,
                title = document.getString("title") ?: "Untitled drawing",
                imageUrl = imageUrl,
                imagePath = imagePath,
                timestamp = document.getTimestamp("timestamp")
            )
        }
        .sortedByDescending { it.timestamp }

    private companion object {
        const val USER_DRAWINGS_COLLECTION = "user_drawings"
    }
}

data class CloudDrawing(
    val id: String,
    val userId: String,
    val title: String,
    val imageUrl: String,
    val imagePath: String,
    val timestamp: Timestamp?
)

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            continuation.resume(requireNotNull(task.result))
        } else {
            continuation.resumeWithException(task.exception ?: IllegalStateException("Firebase request failed."))
        }
    }
}

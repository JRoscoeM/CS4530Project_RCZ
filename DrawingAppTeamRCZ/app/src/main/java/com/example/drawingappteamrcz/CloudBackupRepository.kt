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

    /** Reuses the existing Ktor-hosted image and writes only sharing metadata to Firestore. */
    suspend fun shareDrawing(
        drawing: CloudDrawing,
        senderId: String,
        senderEmail: String,
        receiverEmail: String
    ) {
        val normalizedRecipient = receiverEmail.trim().lowercase()
        require(normalizedRecipient.contains('@')) { "Enter a valid recipient email." }
        val shareId = "${drawing.id}--$normalizedRecipient"
        val metadata = mapOf(
            "sourceDrawingId" to drawing.id,
            "imageUrl" to drawing.imageUrl,
            "imagePath" to drawing.imagePath,
            "title" to drawing.title,
            "senderId" to senderId,
            "senderEmail" to senderEmail,
            "receiverEmail" to normalizedRecipient,
            "timestamp" to FieldValue.serverTimestamp()
        )
        firestore.collection(SHARED_DRAWINGS_COLLECTION)
            .document(shareId)
            .set(metadata)
            .awaitCompletion()
    }

    suspend fun getSharedByMe(senderId: String): List<SharedDrawing> = firestore
        .collection(SHARED_DRAWINGS_COLLECTION)
        .whereEqualTo("senderId", senderId)
        .get()
        .await()
        .documents
        .mapNotNull(::sharedDrawingFrom)
        .sortedByDescending { it.timestamp }

    suspend fun getSharedWithMe(receiverEmail: String): List<SharedDrawing> = firestore
        .collection(SHARED_DRAWINGS_COLLECTION)
        .whereEqualTo("receiverEmail", receiverEmail.trim().lowercase())
        .get()
        .await()
        .documents
        .mapNotNull(::sharedDrawingFrom)
        .sortedByDescending { it.timestamp }

    suspend fun unshare(sharedDrawingId: String) {
        firestore.collection(SHARED_DRAWINGS_COLLECTION)
            .document(sharedDrawingId)
            .delete()
            .awaitCompletion()
    }

    private fun sharedDrawingFrom(document: com.google.firebase.firestore.DocumentSnapshot): SharedDrawing? {
        val imageUrl = document.getString("imageUrl") ?: return null
        val imagePath = document.getString("imagePath") ?: return null
        val senderId = document.getString("senderId") ?: return null
        val receiverEmail = document.getString("receiverEmail") ?: return null
        return SharedDrawing(
            id = document.id,
            sourceDrawingId = document.getString("sourceDrawingId") ?: return null,
            imageUrl = imageUrl,
            imagePath = imagePath,
            title = document.getString("title") ?: "Untitled drawing",
            senderId = senderId,
            senderEmail = document.getString("senderEmail") ?: "Unknown sender",
            receiverEmail = receiverEmail,
            timestamp = document.getTimestamp("timestamp")
        )
    }

    private companion object {
        const val USER_DRAWINGS_COLLECTION = "user_drawings"
        const val SHARED_DRAWINGS_COLLECTION = "shared_drawings"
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

data class SharedDrawing(
    val id: String,
    val sourceDrawingId: String,
    val imageUrl: String,
    val imagePath: String,
    val title: String,
    val senderId: String,
    val senderEmail: String,
    val receiverEmail: String,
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

private suspend fun Task<Void>.awaitCompletion(): Unit = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            continuation.resume(Unit)
        } else {
            continuation.resumeWithException(task.exception ?: IllegalStateException("Firebase request failed."))
        }
    }
}

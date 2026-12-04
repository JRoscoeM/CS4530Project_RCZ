package com.example.drawingappteamrcz.HTTPClient

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.drawingappteamrcz.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Serializable
data class UploadedImage(
    val ownerUid: String,
    val imageId: String,
    val imagePath: String
)

/** Client for the local Ktor image host. Firestore metadata is handled separately. */
class KtorImageClient(
    private val client: HttpClient = createClient(),
    private val baseUrl: String = BuildConfig.KTOR_SERVER_BASE_URL.trimEnd('/')
) {
    suspend fun uploadPng(bitmap: Bitmap): Result<UploadedImage> = runCatching {
        val user = checkNotNull(Firebase.auth.currentUser) { "Sign in before uploading a drawing." }
        val token = user.idToken()
        val png = bitmap.asPngBytes()

        client.post("$baseUrl/images") {
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            key = "image",
                            value = png,
                            headers = Headers.build {
                                append(HttpHeaders.ContentType, ContentType.Image.PNG.toString())
                                append(HttpHeaders.ContentDisposition, "filename=\"drawing.png\"")
                            }
                        )
                    }
                )
            )
        }.body()
    }

    fun imageUrl(imagePath: String): String = "$baseUrl/${imagePath.trimStart('/')}"

    suspend fun downloadImage(imagePath: String): Result<Bitmap> = runCatching {
        val user = checkNotNull(Firebase.auth.currentUser) { "Sign in before viewing cloud drawings." }
        val token = user.idToken()
        val imageBytes: ByteArray = client.get(imageUrl(imagePath)) {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: error("The server returned an invalid image.")
    }

    companion object {
        private fun createClient(): HttpClient = HttpClient(Android) {
            expectSuccess = true
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 30_000
                socketTimeoutMillis = 30_000
            }
        }
    }
}

private suspend fun Bitmap.asPngBytes(): ByteArray = withContext(Dispatchers.Default) {
    ByteArrayOutputStream().use { output ->
        check(compress(Bitmap.CompressFormat.PNG, 100, output)) { "Unable to encode drawing as PNG." }
        output.toByteArray()
    }
}

private suspend fun FirebaseUser.idToken(): String = suspendCancellableCoroutine { continuation ->
    getIdToken(false).addOnCompleteListener { task ->
        if (!task.isSuccessful) {
            continuation.resumeWithException(task.exception ?: IllegalStateException("Unable to get Firebase ID token."))
        } else {
            val token = task.result?.token
            if (token.isNullOrBlank()) {
                continuation.resumeWithException(IllegalStateException("Firebase returned an empty ID token."))
            } else {
                continuation.resume(token)
            }
        }
    }
}

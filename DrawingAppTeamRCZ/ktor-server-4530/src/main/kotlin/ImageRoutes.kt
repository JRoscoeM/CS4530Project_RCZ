package com.example

import com.google.firebase.auth.FirebaseAuthException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

private val imageStorage = ImageStorageService()

@Serializable
data class ImageUploadResponse(
    val ownerUid: String,
    val imageId: String,
    val imagePath: String
)

/**
 * Local image host used by requirement 3. Firestore stores the returned [ImageUploadResponse.imagePath]
 * together with its backup and sharing metadata.
 */
fun Route.imageRoutes() {
    route("/images") {
        post {
            val ownerUid = call.firebaseUserId() ?: return@post
            val multipart = call.receiveMultipart()
            var imageId: String? = null

            multipart.forEachPart { part ->
                if (part is PartData.FileItem && part.name == "image" && imageId == null) {
                    if (part.contentType?.contentType != "image") {
                        call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Only image uploads are accepted."))
                    } else {
                        imageId = imageStorage.save(ownerUid, part.contentType?.toString(), part.provider())
                    }
                }
                part.release()
            }

            val savedImageId = imageId
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to "Add the image file using the multipart field named image.")
                )
            val imagePath = "/images/$ownerUid/$savedImageId"
            call.respond(HttpStatusCode.Created, ImageUploadResponse(ownerUid, savedImageId, imagePath))
        }

        get("/{ownerUid}/{imageId}") {
            // Files are only retrievable by a signed-in Firebase user. Sharing authorization itself
            // is enforced by Firestore metadata queries in the Android app.
            if (call.firebaseUserId() == null) return@get
            val ownerUid = call.parameters["ownerUid"] ?: return@get call.respond(HttpStatusCode.NotFound)
            val imageId = call.parameters["imageId"] ?: return@get call.respond(HttpStatusCode.NotFound)
            val image = imageStorage.find(ownerUid, imageId) ?: return@get call.respond(HttpStatusCode.NotFound)
            call.respondFile(image.toFile())
        }

        delete("/{ownerUid}/{imageId}") {
            val callerUid = call.firebaseUserId() ?: return@delete
            val ownerUid = call.parameters["ownerUid"] ?: return@delete call.respond(HttpStatusCode.NotFound)
            val imageId = call.parameters["imageId"] ?: return@delete call.respond(HttpStatusCode.NotFound)
            if (callerUid != ownerUid) {
                return@delete call.respond(HttpStatusCode.Forbidden, mapOf("error" to "You can only delete your own images."))
            }

            if (imageStorage.delete(ownerUid, imageId)) {
                call.respond(HttpStatusCode.NoContent)
            } else {
                call.respond(HttpStatusCode.NotFound)
            }
        }
    }
}

private suspend fun ApplicationCall.firebaseUserId(): String? {
    val header = request.headers[HttpHeaders.Authorization]
    val idToken = header?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
        ?.substringAfter(' ')
        ?.trim()
    if (idToken.isNullOrBlank()) {
        respond(HttpStatusCode.Unauthorized, mapOf("error" to "A Firebase ID token is required."))
        return null
    }

    return try {
        FirebaseTokenVerifier.verify(idToken).uid
    } catch (_: FirebaseAuthException) {
        respond(HttpStatusCode.Unauthorized, mapOf("error" to "The Firebase ID token is invalid or expired."))
        null
    }
}

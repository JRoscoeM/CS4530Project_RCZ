package com.example

import io.ktor.util.cio.writeChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.copyAndClose
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

/** Stores uploaded images on the local machine, outside of Firestore. */
class ImageStorageService(
    private val uploadRoot: Path = Paths.get("uploads").toAbsolutePath().normalize()
) {
    suspend fun save(ownerUid: String, contentType: String?, imageChannel: ByteReadChannel): String {
        val extension = when (contentType) {
            "image/jpeg" -> "jpg"
            "image/webp" -> "webp"
            else -> "png"
        }
        val imageId = "${UUID.randomUUID()}.$extension"
        val ownerDirectory = uploadRoot.resolve(ownerUid).normalize()
        require(ownerDirectory.startsWith(uploadRoot)) { "Invalid user ID" }

        Files.createDirectories(ownerDirectory)
        imageChannel.copyAndClose(ownerDirectory.resolve(imageId).toFile().writeChannel())
        return imageId
    }

    fun find(ownerUid: String, imageId: String): Path? = safeImagePath(ownerUid, imageId)
        ?.takeIf { Files.isRegularFile(it) }

    fun delete(ownerUid: String, imageId: String): Boolean = safeImagePath(ownerUid, imageId)
        ?.let(Files::deleteIfExists)
        ?: false

    private fun safeImagePath(ownerUid: String, imageId: String): Path? {
        if (!ownerUid.matches(Regex("[A-Za-z0-9_-]+")) || !imageId.matches(Regex("[A-Za-z0-9._-]+"))) {
            return null
        }
        val path = uploadRoot.resolve(ownerUid).resolve(imageId).normalize()
        return path.takeIf { it.startsWith(uploadRoot) }
    }
}

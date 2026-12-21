package com.majyd.casa.data.files

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StoredTripAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val localPath: String,
)

@Singleton
class TripAttachmentStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val directory: File get() = File(context.filesDir, DIRECTORY_NAME)

    suspend fun importUri(uri: Uri, displayName: String, mimeType: String): StoredTripAttachment = withContext(Dispatchers.IO) {
        val normalizedMime = mimeType.lowercase().substringBefore(';').trim()
        require(normalizedMime == "application/pdf" || normalizedMime.startsWith("image/")) { "Solo se admiten documentos PDF e imágenes." }
        val safeName = displayName.trim().substringAfterLast('/').substringAfterLast('\\').take(MAX_NAME_LENGTH).ifBlank { "Documento" }
        check(directory.exists() || directory.mkdirs()) { "No se pudo preparar el almacenamiento privado." }
        val id = UUID.randomUUID().toString()
        val temporary = File(directory, "$id.part")
        val destination = File(directory, id)
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            val source = context.contentResolver.openInputStream(uri) ?: error("No se pudo leer el documento seleccionado.")
            source.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MAX_BYTES) { "El archivo supera el límite de ${MAX_BYTES / (1024 * 1024)} MB." }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
            require(total > 0) { "El archivo está vacío." }
            check(temporary.renameTo(destination)) { "No se pudo publicar el archivo completo." }
            StoredTripAttachment(id, safeName, normalizedMime, total, digest.digest().joinToString("") { "%02x".format(it) }, destination.absolutePath)
        } catch (error: Exception) {
            temporary.delete()
            destination.delete()
            throw error
        }
    }

    suspend fun delete(localPath: String) = withContext(Dispatchers.IO) {
        val candidate = File(localPath).canonicalFile
        check(candidate.parentFile == directory.canonicalFile) { "La referencia no pertenece al almacenamiento privado de viajes." }
        if (candidate.exists()) check(candidate.delete()) { "No se pudo eliminar el archivo local." }
    }

    fun isAvailable(localPath: String, byteSize: Long): Boolean {
        val file = runCatching { File(localPath).canonicalFile }.getOrNull() ?: return false
        return runCatching { file.parentFile == directory.canonicalFile && file.isFile && file.length() == byteSize }.getOrDefault(false)
    }

    fun contentUri(localPath: String) = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(localPath))

    companion object {
        const val MAX_BYTES = 25L * 1024L * 1024L
        private const val DIRECTORY_NAME = "trip-attachments"
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_NAME_LENGTH = 180
    }
}

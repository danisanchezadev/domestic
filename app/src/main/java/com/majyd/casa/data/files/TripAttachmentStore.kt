package com.majyd.casa.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

data class StoredTripAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    /** Stable private-file identity, never an absolute device path. */
    val localPath: String,
)

@Singleton
class TripAttachmentStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val directory: File get() = File(context.filesDir, DIRECTORY_NAME)
    private val verifiedFiles = mutableMapOf<String, VerificationStamp>()
    private val fileLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun writeCoverDraft(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_COVER_BYTES) { "La fotografía optimizada está vacía o supera el límite permitido." }
        check(directory.exists() || directory.mkdirs()) { "No se pudo preparar el almacenamiento privado." }
        val id = UUID.randomUUID().toString()
        val temporary = File(directory, "$id.part")
        val destination = File(directory, "$id.draft")
        try {
            FileOutputStream(temporary).use { output -> output.write(bytes); output.fd.sync() }
            validateContent(temporary, "image/jpeg")
            check(temporary.renameTo(destination)) { "No se pudo conservar el borrador de fotografía." }
            id
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            temporary.delete(); destination.delete(); throw cancelled
        } catch (error: Exception) {
            temporary.delete(); destination.delete(); throw error
        }
    }

    suspend fun readCoverDraft(id: String): ByteArray = withContext(Dispatchers.IO) {
        val file = resolveDraft(id)
        require(file.isFile && file.length() in 1..MAX_COVER_BYTES.toLong()) { "El borrador de fotografía ya no está disponible." }
        check(file.setLastModified(System.currentTimeMillis())) { "No se pudo renovar el borrador local de fotografía." }
        file.readBytes()
    }

    fun coverDraftUri(id: String) = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", resolveDraft(id))

    fun retainCoverDraft(id: String) {
        val file = resolveDraft(id)
        require(file.isFile) { "El borrador de fotografía ya no está disponible." }
        check(file.setLastModified(System.currentTimeMillis())) { "No se pudo renovar el borrador local de fotografía." }
    }

    suspend fun deleteCoverDraft(id: String) = withContext(Dispatchers.IO) {
        val file = resolveDraft(id)
        if (file.exists()) check(file.delete()) { "No se pudo limpiar el borrador local." }
    }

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
            validateContent(temporary, normalizedMime)
            val hash = digest.digest().toHex()
            check(temporary.renameTo(destination)) { "No se pudo publicar el archivo completo." }
            synchronized(verifiedFiles) { verifiedFiles[id] = VerificationStamp(total, destination.lastModified(), hash) }
            StoredTripAttachment(id, safeName, normalizedMime, total, hash, id)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            temporary.delete()
            destination.delete()
            throw cancelled
        } catch (error: Exception) {
            temporary.delete()
            destination.delete()
            throw error
        }
    }

    /** Creates a separate, orientation-correct preview without modifying the source image. */
    suspend fun createCaptureThumbnail(source: StoredTripAttachment): StoredTripAttachment = withContext(Dispatchers.IO) {
        val sourceFile = resolve(source.localPath)
        require(verifyIntegrity(source.localPath, source.byteSize, source.sha256)) { "La captura original no está disponible o está dañada." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "No se pudo leer la captura original." }
        val options = BitmapFactory.Options().apply { inSampleSize = thumbnailSampleSize(bounds.outWidth, bounds.outHeight) }
        val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, options)
            ?: error("No se pudo generar la vista previa de la captura.")
        val oriented = try {
            orientThumbnail(decoded, sourceFile)
        } catch (error: Throwable) {
            decoded.recycle()
            throw error
        }
        val scaled = if (maxOf(oriented.width, oriented.height) > CAPTURE_THUMBNAIL_SIDE) {
            val scale = CAPTURE_THUMBNAIL_SIDE.toFloat() / maxOf(oriented.width, oriented.height)
            Bitmap.createScaledBitmap(oriented, (oriented.width * scale).toInt().coerceAtLeast(1), (oriented.height * scale).toInt().coerceAtLeast(1), true)
                .also { if (it !== oriented) oriented.recycle() }
        } else oriented
        try {
            val bytes = ByteArrayOutputStream().use { output ->
                check(scaled.compress(Bitmap.CompressFormat.PNG, 100, output)) { "No se pudo codificar la vista previa de la captura." }
                output.toByteArray()
            }
            importImageBytesWithMime(bytes, "Vista previa.png", "image/png")
        } finally {
            scaled.recycle()
        }
    }

    private suspend fun importImageBytesWithMime(bytes: ByteArray, displayName: String, mimeType: String): StoredTripAttachment = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_THUMBNAIL_BYTES) { "La vista previa de la captura no es válida." }
        check(directory.exists() || directory.mkdirs()) { "No se pudo preparar el almacenamiento privado." }
        val id = UUID.randomUUID().toString()
        val temporary = File(directory, "$id.part")
        val destination = File(directory, id)
        try {
            FileOutputStream(temporary).use { output -> output.write(bytes); output.fd.sync() }
            validateContent(temporary, mimeType)
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
            check(temporary.renameTo(destination)) { "No se pudo publicar la vista previa de la captura." }
            synchronized(verifiedFiles) { verifiedFiles[id] = VerificationStamp(destination.length(), destination.lastModified(), hash) }
            StoredTripAttachment(id, displayName, mimeType, destination.length(), hash, id)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            temporary.delete(); destination.delete(); throw cancelled
        } catch (error: Exception) {
            temporary.delete(); destination.delete(); throw error
        }
    }

    private fun orientThumbnail(bitmap: Bitmap, source: File): Bitmap {
        val orientation = source.inputStream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { if (it !== bitmap) bitmap.recycle() }
    }

    private fun thumbnailSampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (maxOf(width / sample, height / sample) > CAPTURE_THUMBNAIL_SIDE * 2) sample *= 2
        return sample
    }

    suspend fun importImageBytes(bytes: ByteArray, displayName: String = "Carátula.jpg"): StoredTripAttachment = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_COVER_BYTES) { "La imagen optimizada está vacía o supera el límite permitido." }
        check(directory.exists() || directory.mkdirs()) { "No se pudo preparar el almacenamiento privado." }
        val id = UUID.randomUUID().toString()
        val temporary = File(directory, "$id.part")
        val destination = File(directory, id)
        try {
            FileOutputStream(temporary).use { output -> output.write(bytes); output.fd.sync() }
            validateContent(temporary, "image/jpeg")
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
            check(temporary.renameTo(destination)) { "No se pudo publicar la carátula completa." }
            synchronized(verifiedFiles) { verifiedFiles[id] = VerificationStamp(destination.length(), destination.lastModified(), hash) }
            StoredTripAttachment(id, displayName.take(MAX_NAME_LENGTH), "image/jpeg", destination.length(), hash, id)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            temporary.delete(); destination.delete(); throw cancelled
        } catch (error: Exception) {
            temporary.delete(); destination.delete(); throw error
        }
    }

    suspend fun delete(localReference: String) {
        withAttachmentLocks(listOf(localReference)) { deleteUnderAttachmentLock(localReference) }
    }

    /** Caller must hold [withAttachmentLocks] for this reference. */
    suspend fun deleteUnderAttachmentLock(localReference: String): Unit = withContext(Dispatchers.IO) {
        val file = resolve(localReference)
        if (file.exists()) check(file.delete()) { "No se pudo eliminar el archivo local." }
        synchronized(verifiedFiles) { verifiedFiles.remove(localReference) }
        Unit
    }

    /** Serializes a multi-file Room commit against discard, cleanup and transfer for the same files. */
    suspend fun <T> withAttachmentLocks(localReferences: Collection<String>, block: suspend () -> T): T {
        val locks = localReferences.distinct().sorted().map(::lockFor)
        val acquired = ArrayList<Mutex>(locks.size)
        try {
            for (lock in locks) {
                lock.lock()
                acquired += lock
            }
            return block()
        } finally {
            for (lock in acquired.asReversed()) lock.unlock()
        }
    }

    fun isAvailable(localReference: String, byteSize: Long): Boolean {
        val file = runCatching { resolve(localReference) }.getOrNull() ?: return false
        return file.isFile && file.length() == byteSize
    }

    fun exists(localReference: String): Boolean {
        val file = runCatching { resolve(localReference) }.getOrNull() ?: return false
        return file.isFile
    }

    suspend fun verifyIntegrity(localReference: String, byteSize: Long, expectedSha256: String): Boolean = withContext(Dispatchers.IO) {
        val file = runCatching { resolve(localReference) }.getOrNull() ?: return@withContext false
        if (!file.isFile || file.length() != byteSize || expectedSha256.length != 64) return@withContext false
        val stamp = VerificationStamp(file.length(), file.lastModified(), expectedSha256.lowercase())
        synchronized(verifiedFiles) { if (verifiedFiles[localReference] == stamp) return@withContext true }
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(BUFFER_SIZE).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val valid = digest.digest().toHex().equals(expectedSha256, ignoreCase = true)
        if (valid) synchronized(verifiedFiles) { verifiedFiles[localReference] = stamp }
        valid
    }

    suspend fun openVerified(localReference: String, byteSize: Long, expectedSha256: String): InputStream = withContext(Dispatchers.IO) {
        val lock = lockFor(localReference)
        lock.lock()
        try {
            require(verifyIntegrity(localReference, byteSize, expectedSha256)) { "El archivo local no superó la verificación de integridad." }
            val stream = resolve(localReference).inputStream().buffered(BUFFER_SIZE)
            object : FilterInputStream(stream) {
                private var released = false
                override fun close() {
                    if (released) return
                    released = true
                    try { super.close() } finally { lock.unlock() }
                }
            }
        } catch (error: Throwable) {
            lock.unlock()
            throw error
        }
    }

    suspend fun receiveVerified(
        sharedId: String,
        expectedSize: Long,
        expectedMimeType: String,
        expectedSha256: String,
        source: InputStream,
    ): Boolean = withContext(Dispatchers.IO) {
        require(sharedId.matches(UUID_PATTERN)) { "La identidad del adjunto no es válida." }
        require(expectedSize in 1..MAX_BYTES && expectedSha256.matches(Regex("[0-9a-fA-F]{64}"))) {
            "Los metadatos del adjunto no son válidos."
        }
        require(expectedMimeType in SUPPORTED_MIME_TYPES) { "El formato del adjunto no está admitido." }
        lockFor(sharedId).withLock {
            val destination = resolve(sharedId)
            if (destination.isFile && destination.length() == expectedSize && verifyIntegrity(sharedId, expectedSize, expectedSha256)) {
                source.use { input ->
                    val scratch = ByteArray(BUFFER_SIZE)
                    while (input.read(scratch) >= 0) kotlinx.coroutines.currentCoroutineContext().ensureActive()
                }
                return@withContext false
            }
            check(directory.exists() || directory.mkdirs()) { "No se pudo preparar el almacenamiento privado." }
            val temporary = File(directory, "$sharedId.part")
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            try {
                source.buffered(BUFFER_SIZE).use { input ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            require(total <= expectedSize && total <= MAX_BYTES) { "La transferencia excede el tamaño anunciado." }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                        output.fd.sync()
                    }
                }
                require(total == expectedSize) { "La transferencia quedó incompleta." }
                require(digest.digest().toHex().equals(expectedSha256, ignoreCase = true)) { "El SHA-256 recibido no coincide." }
                validateContent(temporary, expectedMimeType)
                if (destination.exists()) check(destination.delete()) { "No se pudo sustituir el adjunto local dañado." }
                check(temporary.renameTo(destination)) { "No se pudo publicar el adjunto verificado." }
                synchronized(verifiedFiles) { verifiedFiles[sharedId] = VerificationStamp(total, destination.lastModified(), expectedSha256.lowercase()) }
                true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                temporary.delete()
                throw cancelled
            } catch (error: Exception) {
                temporary.delete()
                throw error
            }
        }
    }

    fun contentUri(localReference: String) = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", resolve(localReference))

    suspend fun findOldOrphanFileIds(maximum: Int, minimumAgeMs: Long): List<String> = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - minimumAgeMs
        directory.listFiles()?.asSequence()
            ?.filter { it.isFile && !it.name.endsWith(".part") && it.lastModified() < cutoff && UUID_PATTERN.matches(it.name) }
            ?.take(maximum)
            ?.map { it.name }
            ?.toList()
            .orEmpty()
    }

    suspend fun removeStaleTemporaryFiles(maximum: Int = 4, minimumAgeMs: Long = STALE_FILE_AGE_MS) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - minimumAgeMs
        val candidates = directory.listFiles()?.asSequence()?.filter { file ->
            file.isFile && file.lastModified() < cutoff && (
                file.name.endsWith(".part") || (file.name.endsWith(".draft") && UUID_PATTERN.matches(file.name.removeSuffix(".draft")))
            )
        }?.take(maximum)?.toList().orEmpty()
        for (file in candidates) {
            val isPart = file.name.endsWith(".part")
            val id = file.name.removeSuffix(if (isPart) ".part" else ".draft")
            if (!UUID_PATTERN.matches(id)) continue
            val deleteIfStillStale = {
                if (file.exists() && file.lastModified() < cutoff &&
                    runCatching { file.canonicalFile.parentFile == directory.canonicalFile }.getOrDefault(false)
                ) file.delete()
            }
            if (isPart) lockFor(id).withLock { deleteIfStillStale() } else deleteIfStillStale()
        }
    }

    private fun resolveDraft(id: String): File {
        require(id.matches(UUID_PATTERN)) { "La referencia del borrador no es válida." }
        val base = directory.canonicalFile
        val file = File(base, "$id.draft").canonicalFile
        check(file.parentFile == base) { "La referencia no pertenece al almacenamiento privado de viajes." }
        return file
    }

    private fun resolve(reference: String): File {
        require(reference.matches(UUID_PATTERN)) { "La referencia del archivo no es válida." }
        val base = directory.canonicalFile
        val file = File(base, reference).canonicalFile
        check(file.parentFile == base) { "La referencia no pertenece al almacenamiento privado de viajes." }
        return file
    }

    private fun lockFor(id: String): Mutex = fileLocks.computeIfAbsent(id) { Mutex() }

    private fun validateContent(file: File, declaredMime: String) {
        val detectedMime = when {
            file.inputStream().use { it.readPrefix(5).contentEquals("%PDF-".toByteArray(Charsets.US_ASCII)) } -> "application/pdf"
            file.inputStream().use { it.readPrefix(8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)) } -> "image/png"
            file.inputStream().use { it.readPrefix(3).contentEquals(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())) } -> "image/jpeg"
            file.inputStream().use { val h = it.readPrefix(12); h.size == 12 && String(h, 0, 4, Charsets.US_ASCII) == "RIFF" && String(h, 8, 4, Charsets.US_ASCII) == "WEBP" } -> "image/webp"
            file.inputStream().use { val h = it.readPrefix(6); h.contentEquals("GIF87a".toByteArray()) || h.contentEquals("GIF89a".toByteArray()) } -> "image/gif"
            else -> null
        } ?: error("El contenido no corresponde a una imagen compatible ni a un PDF válido.")
        require(declaredMime == detectedMime || (declaredMime == "image/*" && detectedMime.startsWith("image/"))) {
            "El tipo de contenido no coincide con el archivo seleccionado."
        }
        if (detectedMime == "application/pdf") {
            require(file.length() >= 12) { "El PDF está incompleto o dañado." }
            val eofPresent = RandomAccessFile(file, "r").use { raf ->
                val size = minOf(2048L, raf.length()).toInt()
                val bytes = ByteArray(size)
                raf.seek(raf.length() - size)
                raf.readFully(bytes)
                String(bytes, Charsets.ISO_8859_1).contains("%%EOF")
            }
            require(eofPresent) { "El PDF está incompleto o dañado." }
            return
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width in 1..MAX_IMAGE_DIMENSION && height in 1..MAX_IMAGE_DIMENSION && width.toLong() * height <= MAX_IMAGE_PIXELS) {
            "La imagen tiene dimensiones demasiado grandes para procesarse de forma segura."
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sampleSize(width, height) })
        require(decoded != null) { "La imagen está dañada o no se puede interpretar." }
        decoded.recycle()
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width / sample > MAX_DECODE_SIDE || height / sample > MAX_DECODE_SIDE) sample *= 2
        return sample
    }

    private data class VerificationStamp(val size: Long, val modifiedAt: Long, val hash: String)
    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    private fun java.io.InputStream.readPrefix(count: Int): ByteArray {
        val result = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = read(result, offset, count - offset)
            if (read < 0) return result.copyOf(offset)
            offset += read
        }
        return result
    }

    companion object {
        const val MAX_BYTES = 25L * 1024L * 1024L
        const val MAX_COVER_BYTES = 8 * 1024 * 1024
        private const val MAX_THUMBNAIL_BYTES = 4 * 1024 * 1024
        private const val CAPTURE_THUMBNAIL_SIDE = 512
        private const val DIRECTORY_NAME = "trip-attachments"
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_NAME_LENGTH = 180
        private const val MAX_IMAGE_DIMENSION = 20_000
        private const val MAX_IMAGE_PIXELS = 80_000_000L
        private const val MAX_DECODE_SIDE = 2048
        private val SUPPORTED_MIME_TYPES = setOf("application/pdf", "image/jpeg", "image/png", "image/webp", "image/gif")
        const val STALE_FILE_AGE_MS = 24L * 60L * 60L * 1000L
        private val UUID_PATTERN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    }
}

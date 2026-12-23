package com.majyd.casa.sync.transport

import com.majyd.casa.sync.SharedFileManifest
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** ARC03's bounded binary channel; old peers simply do not expose this derived endpoint. */
@Singleton
class SocketAttachmentFileTransport @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = false }

    suspend fun exchange(
        host: String,
        port: Int,
        authToken: String,
        localDeviceId: String,
        householdId: String,
        requestedIds: List<String>,
        openFile: suspend (String, String) -> Pair<SharedFileManifest, InputStream>?,
        receiveFile: suspend (SharedFileManifest, InputStream) -> Boolean,
    ): FileSyncOutcome = withContext(Dispatchers.IO) {
        require(requestedIds.size <= MAX_FILES && requestedIds.all(UUID_PATTERN::matches))
        Socket().apply {
            connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            soTimeout = READ_TIMEOUT_MS
        }.use { socket ->
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val crypto = authenticateClient(input, output, localDeviceId, authToken)
            val request = json.encodeToString(FileRequest(householdId, requestedIds.distinct()))
            writeSecureText(output, crypto, request)
            val peerIds = decodeSecureText(input, crypto, MAX_CONTROL_CHARS)
                .let { json.decodeFromString<FileRequest>(it) }
            require(peerIds.householdId == householdId && peerIds.ids.size <= MAX_FILES && peerIds.ids.all(UUID_PATTERN::matches))
            val receivedFromPeer = receiveFiles(input, output, crypto, householdId, requestedIds.toSet(), receiveFile)
            val sentToPeer = sendFiles(input, output, crypto, householdId, peerIds.ids, openFile)
            FileSyncOutcome(receivedFromPeer, sentToPeer, negotiated = true)
        }
    }

    suspend fun acceptOnce(
        port: Int,
        authToken: String,
        localDeviceId: String,
        householdId: suspend () -> String,
        authorizedAuthToken: suspend (String) -> String?,
        isAuthorized: suspend (String, String) -> Boolean,
        missingIds: suspend (String) -> List<String>,
        openFile: suspend (String, String) -> Pair<SharedFileManifest, InputStream>?,
        receiveFile: suspend (SharedFileManifest, InputStream) -> Boolean,
    ): Int = withContext(Dispatchers.IO) {
        ServerSocket(port).use { server ->
            server.reuseAddress = true
            server.soTimeout = ACCEPT_TIMEOUT_MS
            server.accept().use { socket ->
                socket.soTimeout = READ_TIMEOUT_MS
                val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                val remoteId = readBoundedPlainText(input, MAX_HELLO_CHARS)
                    .takeIf { it.startsWith(HELLO_PREFIX) }
                    ?.removePrefix(HELLO_PREFIX)
                    ?.split(':', limit = 2)
                    ?: throw SecurityException("Handshake ARC03 inválido")
                require(remoteId.size == 2 && remoteId[0].isNotBlank() && remoteId[1].isNotBlank())
                val deviceId = remoteId[0]
                val clientNonce = remoteId[1]
                val serverNonce = SyncCrypto.nonce()
                writePlainText(output, CHALLENGE_PREFIX + serverNonce)
                val token = authorizedAuthToken(deviceId) ?: authToken
                val crypto = SyncCrypto(token)
                val proof = readBoundedPlainText(input, MAX_HELLO_CHARS).removePrefix(RESPONSE_PREFIX)
                if (!SyncCrypto.constantTimeEquals(proof, crypto.proof(clientNonce, serverNonce))) {
                    writePlainText(output, AUTH_FAILED)
                    return@use 0
                }
                val home = householdId()
                if (!isAuthorized(deviceId, home)) {
                    writePlainText(output, AUTH_FAILED)
                    return@use 0
                }
                writePlainText(output, AUTH_OK)
                writePlainText(output, CAPABILITY_V1)
                val request = json.decodeFromString<FileRequest>(decodeSecureText(input, crypto, MAX_CONTROL_CHARS))
                if (request.householdId != home || request.ids.size > MAX_FILES || request.ids.any { !UUID_PATTERN.matches(it) }) {
                    throw SecurityException("Solicitud de archivos fuera del hogar autorizado")
                }
                val ownMissing = missingIds(home).distinct().take(MAX_FILES)
                writeSecureText(output, crypto, json.encodeToString(FileRequest(home, ownMissing)))
                val sent = sendFiles(input, output, crypto, home, request.ids, openFile)
                val received = receiveFiles(input, output, crypto, home, ownMissing.toSet(), receiveFile)
                received + sent
            }
        }
    }

    private suspend fun authenticateClient(
        input: DataInputStream,
        output: DataOutputStream,
        deviceId: String,
        token: String,
    ): SyncCrypto {
        val crypto = SyncCrypto(token)
        val clientNonce = SyncCrypto.nonce()
        writePlainText(output, "$HELLO_PREFIX$deviceId:$clientNonce")
        val challenge = readBoundedPlainText(input, MAX_HELLO_CHARS)
        require(challenge.startsWith(CHALLENGE_PREFIX)) { "El otro dispositivo no anuncia transferencia ARC03" }
        val serverNonce = challenge.removePrefix(CHALLENGE_PREFIX)
        writePlainText(output, RESPONSE_PREFIX + crypto.proof(clientNonce, serverNonce))
        val auth = readBoundedPlainText(input, MAX_HELLO_CHARS)
        if (auth == AUTH_FAILED) throw SecurityException("Dispositivo no autorizado para transferencia de archivos")
        require(auth == AUTH_OK && readBoundedPlainText(input, MAX_HELLO_CHARS) == CAPABILITY_V1) {
            "El otro dispositivo no admite transferencia ARC03"
        }
        return crypto
    }

    private suspend fun receiveFiles(
        input: DataInputStream,
        output: DataOutputStream,
        crypto: SyncCrypto,
        householdId: String,
        requestedIds: Set<String>,
        receiveFile: suspend (SharedFileManifest, InputStream) -> Boolean,
    ): Int {
        val count = input.readInt().also { require(it in 0..MAX_FILES) }
        var received = 0
        var total = 0L
        repeat(count) {
            val header = json.decodeFromString<FileHeader>(decodeSecureText(input, crypto, MAX_CONTROL_CHARS))
            require(header.id in requestedIds)
            val manifest = header.manifest ?: return@repeat
            require(header.id == manifest.id)
            require(manifest.id in requestedIds && manifest.householdId == householdId &&
                manifest.byteSize in 1..MAX_FILE_BYTES && manifest.sha256.matches(SHA256_PATTERN) &&
                manifest.displayName.length <= MAX_NAME_CHARS && manifest.mimeType in SUPPORTED_TYPES)
            total += manifest.byteSize
            require(total <= MAX_SESSION_BYTES) { "El lote de archivos supera el límite de ARC03" }
            val blockStream = AuthenticatedBlockInputStream(input, crypto, householdId, manifest.id, manifest.byteSize)
            val accepted = try { receiveFile(manifest, blockStream) } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                runCatching { blockStream.drain() }
                false
            }
            require(blockStream.finished) { "La transferencia no terminó en el límite anunciado" }
            writeSecureText(output, crypto, json.encodeToString(FileAck(manifest.id, accepted)))
            if (accepted) received++
        }
        return received
    }

    private suspend fun sendFiles(
        input: DataInputStream,
        output: DataOutputStream,
        crypto: SyncCrypto,
        householdId: String,
        ids: List<String>,
        openFile: suspend (String, String) -> Pair<SharedFileManifest, InputStream>?,
    ): Int {
        val requested = ids.distinct().take(MAX_FILES)
        output.writeInt(requested.size)
        var sent = 0
        var totalSessionBytes = 0L
        requested.forEach { id ->
            val source = openFile(householdId, id)
            if (source == null) {
                writeSecureText(output, crypto, json.encodeToString(FileHeader(id, null)))
                return@forEach
            }
            val (manifest, stream) = source
            if (manifest.id != id || manifest.householdId != householdId || manifest.byteSize !in 1..MAX_FILE_BYTES ||
                !manifest.sha256.matches(SHA256_PATTERN) || manifest.displayName.length > MAX_NAME_CHARS ||
                manifest.mimeType !in SUPPORTED_TYPES || totalSessionBytes + manifest.byteSize > MAX_SESSION_BYTES
            ) {
                stream.close()
                writeSecureText(output, crypto, json.encodeToString(FileHeader(id, null)))
                return@forEach
            }
            totalSessionBytes += manifest.byteSize
            stream.use {
                writeSecureText(output, crypto, json.encodeToString(FileHeader(id, manifest)))
                var index = 0L
                var total = 0L
                val buffer = ByteArray(BLOCK_BYTES)
                while (true) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= manifest.byteSize && total <= MAX_FILE_BYTES) { "El archivo de origen cambió durante la transferencia" }
                    val aad = blockAad(householdId, manifest.id, index++)
                    val encrypted = crypto.encryptBytes(buffer.copyOf(count), aad)
                    output.writeInt(encrypted.size)
                    output.write(encrypted)
                }
                require(total == manifest.byteSize) { "El archivo de origen quedó truncado" }
                output.writeInt(0)
                output.flush()
            }
            val ack = json.decodeFromString<FileAck>(decodeSecureText(input, crypto, MAX_CONTROL_CHARS))
            require(ack.id == manifest.id)
            if (ack.accepted) sent++
        }
        return sent
    }

    private class AuthenticatedBlockInputStream(
        private val input: DataInputStream,
        private val crypto: SyncCrypto,
        private val householdId: String,
        private val id: String,
        private val expectedSize: Long,
    ) : InputStream() {
        private var block = ByteArray(0)
        private var offset = 0
        private var index = 0L
        private var total = 0L
        var finished: Boolean = false
            private set

        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xff
        }

        override fun read(destination: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (finished) return -1
            if (this.offset >= block.size) {
                val size = input.readInt()
                if (size == 0) {
                    require(total == expectedSize) { "La transferencia quedó incompleta" }
                    finished = true
                    return -1
                }
                require(size in (12 + 16 + 1)..(BLOCK_BYTES + 12 + 16)) { "Tamaño de bloque no válido" }
                block = crypto.decryptBytes(ByteArray(size).also(input::readFully), blockAad(householdId, id, index++))
                require(block.isNotEmpty() && block.size <= BLOCK_BYTES && total + block.size <= expectedSize)
                total += block.size
                this.offset = 0
            }
            val count = minOf(length, block.size - this.offset)
            block.copyInto(destination, offset, this.offset, this.offset + count)
            this.offset += count
            return count
        }

        fun drain() {
            val scratch = ByteArray(BLOCK_BYTES)
            while (read(scratch) >= 0) Unit
        }
    }

    private fun writeSecureText(output: DataOutputStream, crypto: SyncCrypto, value: String) {
        val encrypted = crypto.encrypt(value)
        require(encrypted.length <= MAX_CONTROL_CHARS)
        output.writeUTF(encrypted)
        output.flush()
    }

    private fun decodeSecureText(input: DataInputStream, crypto: SyncCrypto, maximum: Int): String {
        val encrypted = readBoundedPlainText(input, maximum)
        return crypto.decrypt(encrypted).also { require(it.length <= maximum) }
    }

    private fun readBoundedPlainText(input: DataInputStream, maximum: Int): String {
        val value = input.readUTF()
        require(value.length <= maximum) { "Control ARC03 demasiado grande" }
        return value
    }

    private fun writePlainText(output: DataOutputStream, value: String) {
        output.writeUTF(value)
        output.flush()
    }

    @Serializable private data class FileRequest(val householdId: String, val ids: List<String>)
    @Serializable private data class FileHeader(val id: String, val manifest: SharedFileManifest?)
    @Serializable private data class FileAck(val id: String, val accepted: Boolean)
    data class FileSyncOutcome(val received: Int, val sent: Int, val negotiated: Boolean)

    companion object {
        const val PORT_OFFSET = 1
        private const val HELLO_PREFIX = "CASA_FILES_HELLO:"
        private const val CHALLENGE_PREFIX = "CASA_FILES_CHALLENGE:"
        private const val RESPONSE_PREFIX = "CASA_FILES_RESPONSE:"
        private const val AUTH_OK = "CASA_FILES_AUTH_OK"
        private const val AUTH_FAILED = "CASA_FILES_AUTH_FAILED"
        private const val CAPABILITY_V1 = "CASA_FILES_CAPABILITIES:ARC03_V1"
        private const val CONNECT_TIMEOUT_MS = 3_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val ACCEPT_TIMEOUT_MS = 30_000
        private const val MAX_FILES = 32
        private const val BLOCK_BYTES = 64 * 1024
        private const val MAX_FILE_BYTES = 25L * 1024L * 1024L
        private const val MAX_SESSION_BYTES = 50L * 1024L * 1024L
        private const val MAX_CONTROL_CHARS = 32 * 1024
        private const val MAX_HELLO_CHARS = 1024
        private const val MAX_NAME_CHARS = 180
        private val UUID_PATTERN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
        private val SUPPORTED_TYPES = setOf("application/pdf", "image/jpeg", "image/png", "image/webp", "image/gif")
        private fun blockAad(household: String, id: String, index: Long) = "domestic-arc03:$household:$id:$index".toByteArray(Charsets.UTF_8)
    }
}

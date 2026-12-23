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
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
        remoteDeviceId: String,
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
            withSessionDeadline(socket) {
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val channel = authenticateClient(input, output, localDeviceId, remoteDeviceId, householdId, authToken)
            val request = json.encodeToString(FileRequest(householdId, requestedIds.distinct()))
            channel.writeSecureText(output, request, "file-request")
            val peerIds = channel.decodeSecureText(input, "file-offer")
                .let { json.decodeFromString<FileRequest>(it) }
            require(peerIds.householdId == householdId && peerIds.ids.size <= MAX_FILES && peerIds.ids.all(UUID_PATTERN::matches))
            val receivedFromPeer = receiveFiles(input, output, channel, householdId, requestedIds.toSet(), "server", receiveFile)
            val sentToPeer = sendFiles(input, output, channel, householdId, peerIds.ids, "client", openFile)
            FileSyncOutcome(receivedFromPeer.count, sentToPeer.count, negotiated = true,
                unavailable = receivedFromPeer.unavailable + sentToPeer.unavailable,
                rejected = receivedFromPeer.rejected + sentToPeer.rejected)
            }
        }
    }

    suspend fun acceptOnce(
        port: Int,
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
                withSessionDeadline(socket) {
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
                if (deviceId == localDeviceId || !UUID_PATTERN.matches(deviceId)) {
                    writePlainText(output, AUTH_FAILED)
                    return@withSessionDeadline 0
                }
                val home = householdId()
                if (!isAuthorized(deviceId, home)) {
                    writePlainText(output, AUTH_FAILED)
                    return@withSessionDeadline 0
                }
                val token = authorizedAuthToken(deviceId)
                if (token.isNullOrBlank()) {
                    writePlainText(output, AUTH_FAILED)
                    return@withSessionDeadline 0
                }
                val serverNonce = SyncCrypto.nonce()
                writePlainText(output, "$CHALLENGE_PREFIX$localDeviceId:$home:$serverNonce")
                val baseCrypto = SyncCrypto(token)
                val response = readBoundedPlainText(input, MAX_HELLO_CHARS)
                val proof = response.takeIf { it.startsWith(RESPONSE_PREFIX) }
                    ?.removePrefix(RESPONSE_PREFIX)
                    ?: throw SecurityException("Respuesta ARC03 invalida")
                val proofContext = arc03ProofContext(deviceId, localDeviceId, home, clientNonce, serverNonce)
                if (!SyncCrypto.constantTimeEquals(proof, baseCrypto.proofContext("client", *proofContext))) {
                    writePlainText(output, AUTH_FAILED)
                    return@withSessionDeadline 0
                }
                val serverProof = baseCrypto.proofContext("server", *proofContext)
                writePlainText(output, "$AUTH_OK_PREFIX$serverProof:$CAPABILITY_V1")
                val channel = createChannel(baseCrypto, deviceId, localDeviceId, home, clientNonce, serverNonce, "server")
                val request = json.decodeFromString<FileRequest>(channel.decodeSecureText(input, "file-request"))
                if (request.householdId != home || request.ids.size > MAX_FILES || request.ids.any { !UUID_PATTERN.matches(it) }) {
                    throw SecurityException("Solicitud de archivos fuera del hogar autorizado")
                }
                val ownMissing = missingIds(home).distinct().take(MAX_FILES)
                channel.writeSecureText(output, json.encodeToString(FileRequest(home, ownMissing)), "file-offer")
                val sent = sendFiles(input, output, channel, home, request.ids, "server", openFile)
                val received = receiveFiles(input, output, channel, home, ownMissing.toSet(), "client", receiveFile)
                received.count + sent.count
                }
            }
        }
    }

    private suspend fun authenticateClient(
        input: DataInputStream,
        output: DataOutputStream,
        deviceId: String,
        expectedServerDeviceId: String,
        expectedHouseholdId: String,
        token: String,
    ): SecureChannel {
        require(deviceId != expectedServerDeviceId && UUID_PATTERN.matches(deviceId) && UUID_PATTERN.matches(expectedServerDeviceId))
        val baseCrypto = SyncCrypto(token)
        val clientNonce = SyncCrypto.nonce()
        writePlainText(output, "$HELLO_PREFIX$deviceId:$clientNonce")
        val challenge = readBoundedPlainText(input, MAX_HELLO_CHARS)
        val challengeFields = challenge.takeIf { it.startsWith(CHALLENGE_PREFIX) }
            ?.removePrefix(CHALLENGE_PREFIX)
            ?.split(':', limit = 3)
        if (challengeFields?.size != 3) throw AttachmentTransportUnsupportedException()
        val serverId = challengeFields[0]
        val home = challengeFields[1]
        val serverNonce = challengeFields[2]
        require(serverId == expectedServerDeviceId && home == expectedHouseholdId && serverNonce.isNotBlank()) {
            "La identidad del peer o del hogar no coincide"
        }
        val proofContext = arc03ProofContext(deviceId, serverId, home, clientNonce, serverNonce)
        writePlainText(output, RESPONSE_PREFIX + baseCrypto.proofContext("client", *proofContext))
        val auth = readBoundedPlainText(input, MAX_HELLO_CHARS)
        if (auth == AUTH_FAILED) throw SecurityException("Dispositivo no autorizado para transferencia de archivos")
        val authFields = auth.takeIf { it.startsWith(AUTH_OK_PREFIX) }
            ?.removePrefix(AUTH_OK_PREFIX)
            ?.split(':', limit = 2)
        val validServerProof = authFields?.let {
            it.size == 2 && it[1] == CAPABILITY_V1 &&
                SyncCrypto.constantTimeEquals(it[0], baseCrypto.proofContext("server", *proofContext))
        } == true
        if (!validServerProof) {
            throw SecurityException("No se pudo autenticar la identidad del servidor ARC03")
        }
        return createChannel(baseCrypto, deviceId, serverId, home, clientNonce, serverNonce, "client")
    }

    private fun createChannel(
        baseCrypto: SyncCrypto,
        clientDeviceId: String,
        serverDeviceId: String,
        householdId: String,
        clientNonce: String,
        serverNonce: String,
        localRole: String,
    ): SecureChannel {
        val contextFields = listOf(clientDeviceId, serverDeviceId, householdId, clientNonce, serverNonce)
        val sessionCrypto = baseCrypto.deriveArc03Session(*contextFields.toTypedArray())
        val sessionContext = java.io.ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).use { output ->
                contextFields.forEach { value ->
                    val encoded = value.toByteArray(Charsets.UTF_8)
                    output.writeInt(encoded.size)
                    output.write(encoded)
                }
            }
        }.toByteArray()
        return SecureChannel(
            sessionCrypto,
            sessionContext,
            if (localRole == "client") "client-to-server" else "server-to-client",
            if (localRole == "client") "server-to-client" else "client-to-server",
        )
    }

    private fun arc03ProofContext(
        clientDeviceId: String,
        serverDeviceId: String,
        householdId: String,
        clientNonce: String,
        serverNonce: String,
    ) = arrayOf(clientDeviceId, serverDeviceId, householdId, clientNonce, serverNonce, CAPABILITY_V1)

    private class SecureChannel(
        private val crypto: SyncCrypto,
        private val sessionContext: ByteArray,
        private val outboundDirection: String,
        private val inboundDirection: String,
    ) {
        private var outgoingControlSequence = 0L
        private var incomingControlSequence = 0L
        private var sessionBytes = 0L

        fun reserveSessionBytes(bytes: Long): Boolean {
            if (bytes < 0 || sessionBytes > MAX_SESSION_BYTES - bytes) return false
            sessionBytes += bytes
            return true
        }

        fun writeSecureText(output: DataOutputStream, value: String, type: String) {
            val plain = value.toByteArray(Charsets.UTF_8)
            require(plain.size <= MAX_CONTROL_BYTES)
            val encrypted = crypto.encryptBytes(plain, controlAad(outboundDirection, type, outgoingControlSequence++))
            output.writeInt(encrypted.size)
            output.write(encrypted)
            output.flush()
        }

        fun decodeSecureText(input: DataInputStream, type: String): String {
            val size = input.readInt().also { require(it in MIN_ENCRYPTED_CONTROL_BYTES..MAX_ENCRYPTED_CONTROL_BYTES) }
            val encrypted = ByteArray(size).also(input::readFully)
            val plaintext = crypto.decryptBytes(encrypted, controlAad(inboundDirection, type, incomingControlSequence++))
            return plaintext.toString(Charsets.UTF_8).also { require(plaintext.size <= MAX_CONTROL_BYTES) }
        }

        fun blockAad(direction: String, id: String, index: Long) =
            sessionContext + "|$direction|file-block|$id|$index".toByteArray(Charsets.UTF_8)

        fun encryptBlock(block: ByteArray, direction: String, id: String, index: Long) =
            crypto.encryptBytes(block, blockAad(direction, id, index))

        fun decryptBlock(encrypted: ByteArray, direction: String, id: String, index: Long) =
            crypto.decryptBytes(encrypted, blockAad(direction, id, index))

        private fun controlAad(direction: String, type: String, sequence: Long) =
            sessionContext + "|$direction|control|$type|$sequence".toByteArray(Charsets.UTF_8)
    }

    private suspend fun receiveFiles(
        input: DataInputStream,
        output: DataOutputStream,
        channel: SecureChannel,
        householdId: String,
        requestedIds: Set<String>,
        sourceDirection: String,
        receiveFile: suspend (SharedFileManifest, InputStream) -> Boolean,
    ): FileBatchOutcome {
        val count = channel.decodeSecureText(input, "batch-count:$sourceDirection").toInt().also { require(it in 0..MAX_FILES) }
        var received = 0
        var unavailable = 0
        var rejected = 0
        repeat(count) {
            val header = json.decodeFromString<FileHeader>(channel.decodeSecureText(input, "file-header:$sourceDirection"))
            require(header.id in requestedIds)
            val manifest = header.manifest ?: run { unavailable++; return@repeat }
            require(header.id == manifest.id)
            require(manifest.id in requestedIds && manifest.householdId == householdId &&
                manifest.byteSize in 1..MAX_FILE_BYTES && manifest.sha256.matches(SHA256_PATTERN) &&
                manifest.displayName.length <= MAX_NAME_CHARS && manifest.mimeType in SUPPORTED_TYPES)
            require(channel.reserveSessionBytes(manifest.byteSize)) { "La sesión ARC03 supera el límite conjunto de bytes" }
            val blockStream = AuthenticatedBlockInputStream(input, channel, manifest.id, manifest.byteSize, sourceDirection)
            val accepted = try { receiveFile(manifest, blockStream) } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                runCatching { blockStream.drain() }
                false
            }
            require(blockStream.finished) { "La transferencia no terminó en el límite anunciado" }
            channel.writeSecureText(output, json.encodeToString(FileAck(manifest.id, accepted)), "file-ack:$sourceDirection")
            if (accepted) received++
            else rejected++
        }
        return FileBatchOutcome(received, unavailable, rejected)
    }

    private suspend fun sendFiles(
        input: DataInputStream,
        output: DataOutputStream,
        channel: SecureChannel,
        householdId: String,
        ids: List<String>,
        destinationDirection: String,
        openFile: suspend (String, String) -> Pair<SharedFileManifest, InputStream>?,
    ): FileBatchOutcome {
        val requested = ids.distinct().take(MAX_FILES)
        channel.writeSecureText(output, requested.size.toString(), "batch-count:$destinationDirection")
        var sent = 0
        var unavailable = 0
        var rejected = 0
        requested.forEach { id ->
            val source = openFile(householdId, id)
            if (source == null) {
                channel.writeSecureText(output, json.encodeToString(FileHeader(id, null)), "file-header:$destinationDirection")
                unavailable++
                return@forEach
            }
            val (manifest, stream) = source
            if (manifest.id != id || manifest.householdId != householdId || manifest.byteSize !in 1..MAX_FILE_BYTES ||
                !manifest.sha256.matches(SHA256_PATTERN) || manifest.displayName.length > MAX_NAME_CHARS ||
                manifest.mimeType !in SUPPORTED_TYPES || !channel.reserveSessionBytes(manifest.byteSize)
            ) {
                stream.close()
                channel.writeSecureText(output, json.encodeToString(FileHeader(id, null)), "file-header:$destinationDirection")
                unavailable++
                return@forEach
            }
            stream.use {
                channel.writeSecureText(output, json.encodeToString(FileHeader(id, manifest)), "file-header:$destinationDirection")
                var index = 0L
                var total = 0L
                val buffer = ByteArray(BLOCK_BYTES)
                while (true) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= manifest.byteSize && total <= MAX_FILE_BYTES) { "El archivo de origen cambió durante la transferencia" }
                    val encrypted = channel.encryptBlock(buffer.copyOf(count), destinationDirection, manifest.id, index++)
                    output.writeInt(encrypted.size)
                    output.write(encrypted)
                }
                require(total == manifest.byteSize) { "El archivo de origen quedó truncado" }
                output.writeInt(0)
                output.flush()
            }
            val ack = json.decodeFromString<FileAck>(channel.decodeSecureText(input, "file-ack:$destinationDirection"))
            require(ack.id == manifest.id)
            if (ack.accepted) sent++ else rejected++
        }
        return FileBatchOutcome(sent, unavailable, rejected)
    }

    private class AuthenticatedBlockInputStream(
        private val input: DataInputStream,
        private val channel: SecureChannel,
        private val id: String,
        private val expectedSize: Long,
        private val direction: String,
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
                block = channel.decryptBlock(ByteArray(size).also(input::readFully), direction, id, index++)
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

    private fun readBoundedPlainText(input: DataInputStream, maximum: Int): String {
        val value = input.readUTF()
        require(value.length <= maximum) { "Control ARC03 demasiado grande" }
        return value
    }

    private fun writePlainText(output: DataOutputStream, value: String) {
        output.writeUTF(value)
        output.flush()
    }

    private suspend fun <T> withSessionDeadline(socket: Socket, block: suspend () -> T): T {
        val expired = AtomicBoolean(false)
        val task = sessionDeadline.schedule({
            expired.set(true)
            runCatching { socket.close() }
        }, MAX_SESSION_DURATION_MS, TimeUnit.MILLISECONDS)
        return try {
            block()
        } catch (error: Exception) {
            if (expired.get()) throw java.net.SocketTimeoutException("La sesión ARC03 superó su duración máxima").also { it.initCause(error) }
            throw error
        } finally {
            task.cancel(false)
        }
    }

    @Serializable private data class FileRequest(val householdId: String, val ids: List<String>)
    @Serializable private data class FileHeader(val id: String, val manifest: SharedFileManifest?)
    @Serializable private data class FileAck(val id: String, val accepted: Boolean)
    private data class FileBatchOutcome(val count: Int, val unavailable: Int, val rejected: Int)
    data class FileSyncOutcome(val received: Int, val sent: Int, val negotiated: Boolean, val unavailable: Int, val rejected: Int)

    companion object {
        const val PORT_OFFSET = 1
        private const val HELLO_PREFIX = "CASA_FILES_HELLO:"
        private const val CHALLENGE_PREFIX = "CASA_FILES_CHALLENGE:"
        private const val RESPONSE_PREFIX = "CASA_FILES_RESPONSE:"
        private const val AUTH_OK_PREFIX = "CASA_FILES_AUTH_OK:"
        private const val AUTH_FAILED = "CASA_FILES_AUTH_FAILED"
        private const val CAPABILITY_V1 = "CASA_FILES_CAPABILITIES:ARC03_V1"
        private const val CONNECT_TIMEOUT_MS = 3_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val ACCEPT_TIMEOUT_MS = 30_000
        private const val MAX_SESSION_DURATION_MS = 120_000L
        private const val MAX_FILES = 32
        private const val BLOCK_BYTES = 64 * 1024
        private const val MAX_FILE_BYTES = 25L * 1024L * 1024L
        private const val MAX_SESSION_BYTES = 50L * 1024L * 1024L
        private const val MAX_CONTROL_BYTES = 32 * 1024
        private const val MIN_ENCRYPTED_CONTROL_BYTES = 12 + 16
        private const val MAX_ENCRYPTED_CONTROL_BYTES = MAX_CONTROL_BYTES + MIN_ENCRYPTED_CONTROL_BYTES
        private const val MAX_HELLO_CHARS = 1024
        private const val MAX_NAME_CHARS = 180
        private val UUID_PATTERN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
        private val SUPPORTED_TYPES = setOf("application/pdf", "image/jpeg", "image/png", "image/webp", "image/gif")
        private val sessionDeadline = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "arc03-session-deadline").apply { isDaemon = true }
        }
    }
}

internal class AttachmentTransportUnsupportedException : IOException("El dispositivo remoto no anuncia ARC03")

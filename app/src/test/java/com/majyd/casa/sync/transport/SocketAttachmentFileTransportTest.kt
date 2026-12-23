package com.majyd.casa.sync.transport

import com.majyd.casa.sync.SharedFileManifest
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SocketAttachmentFileTransportTest {
    @Test
    fun authenticatedPeersExchangeChunkedFilesInBothDirections() = runBlocking {
        val token = "authorized-house-token-with-enough-entropy"
        val home = "home-arc03-test"
        val clientId = "e8ac55c1-943e-43f3-964d-7bf777cf67e1"
        val serverId = "e0ee8a23-0715-4c45-8b04-a4ad68fd00ec"
        val sourceBytes = ByteArray(190_123) { (it * 17).toByte() }
        val reverseBytes = ByteArray(91_007) { (it * 7).toByte() }
        val source = manifest("60c14b62-37d1-457f-8bf5-09cb2d61d192", home, "ticket.pdf", "application/pdf", sourceBytes)
        val reverse = manifest("6089bf45-7c83-4d34-a976-3df01674ac36", home, "photo.png", "image/png", reverseBytes)
        val acceptedAtServer = mutableMapOf<String, ByteArray>()
        val acceptedAtClient = mutableMapOf<String, ByteArray>()
        val transport = SocketAttachmentFileTransport()
        val port = ServerSocket(0).use { it.localPort }

        val server = async {
            transport.acceptOnce(
                port = port,
                localDeviceId = serverId,
                householdId = { home },
                authorizedAuthToken = { id -> token.takeIf { id == clientId } },
                isAuthorized = { id, requestedHome -> id == clientId && requestedHome == home },
                missingIds = { listOf(reverse.id) },
                openFile = { requestedHome, id ->
                    if (requestedHome == home && id == source.id) source to ByteArrayInputStream(sourceBytes) else null
                },
                receiveFile = { file, input -> acceptedAtServer[file.id] = input.readBytes(); true },
            )
        }
        delay(50)
        val result = transport.exchange(
            host = "127.0.0.1",
            port = port,
            authToken = token,
            localDeviceId = clientId,
            remoteDeviceId = serverId,
            householdId = home,
            requestedIds = listOf(source.id),
            openFile = { requestedHome, id ->
                if (requestedHome == home && id == reverse.id) reverse to ByteArrayInputStream(reverseBytes) else null
            },
            receiveFile = { file, input -> acceptedAtClient[file.id] = input.readBytes(); true },
        )
        server.await()

        assertTrue(result.negotiated)
        assertEquals(1, result.received)
        assertEquals(1, result.sent)
        assertArrayEquals(sourceBytes, acceptedAtClient[source.id])
        assertArrayEquals(reverseBytes, acceptedAtServer[reverse.id])
        assertEquals(0, result.unavailable)
        assertEquals(0, result.rejected)
    }

    @Test
    fun unavailableSourceIsReportedAsPartialInsteadOfSuccessfulNegotiation() = runBlocking {
        val token = "authorized-house-token-with-enough-entropy"
        val home = "home-arc03-test"
        val clientId = "e8ac55c1-943e-43f3-964d-7bf777cf67e1"
        val serverId = "e0ee8a23-0715-4c45-8b04-a4ad68fd00ec"
        val requestedId = "60c14b62-37d1-457f-8bf5-09cb2d61d192"
        val port = ServerSocket(0).use { it.localPort }
        val transport = SocketAttachmentFileTransport()
        val server = async {
            transport.acceptOnce(
                port = port,
                localDeviceId = serverId,
                householdId = { home },
                authorizedAuthToken = { id -> token.takeIf { id == clientId } },
                isAuthorized = { id, requestedHome -> id == clientId && requestedHome == home },
                missingIds = { emptyList() },
                openFile = { _, _ -> null },
                receiveFile = { _, _ -> false },
            )
        }
        delay(30)
        val result = transport.exchange(
            host = "127.0.0.1", port = port, authToken = token,
            localDeviceId = clientId, remoteDeviceId = serverId, householdId = home,
            requestedIds = listOf(requestedId), openFile = { _, _ -> null },
            receiveFile = { _, _ -> false },
        )
        server.await()
        assertTrue(result.negotiated)
        assertEquals(1, result.unavailable)
        assertEquals(0, result.received)
    }

    @Test
    fun serverMustProveItsIdentityBeforeClientSendsFileRequests() = runBlocking {
        val token = "authorized-house-token-with-enough-entropy"
        val home = "home-arc03-test"
        val clientId = "e8ac55c1-943e-43f3-964d-7bf777cf67e1"
        val serverId = "e0ee8a23-0715-4c45-8b04-a4ad68fd00ec"
        val serverSocket = ServerSocket(0)
        val port = serverSocket.localPort
        val fakeServer = async(Dispatchers.IO) {
            serverSocket.use { server ->
                server.accept().use { socket ->
                    val input = DataInputStream(socket.getInputStream())
                    val output = DataOutputStream(socket.getOutputStream())
                    assertTrue(input.readUTF().startsWith("CASA_FILES_HELLO:$clientId:"))
                    output.writeUTF("CASA_FILES_CHALLENGE:$serverId:$home:server-nonce")
                    output.flush()
                    assertTrue(input.readUTF().startsWith("CASA_FILES_RESPONSE:"))
                    output.writeUTF("CASA_FILES_AUTH_OK:unauthenticated:CASA_FILES_CAPABILITIES:ARC03_V1")
                    output.flush()
                }
            }
        }
        kotlinx.coroutines.delay(30)

        val failure = runCatching {
            SocketAttachmentFileTransport().exchange(
                host = "127.0.0.1",
                port = port,
                authToken = token,
                localDeviceId = clientId,
                remoteDeviceId = serverId,
                householdId = home,
                requestedIds = emptyList(),
                openFile = { _, _ -> null },
                receiveFile = { _, _ -> false },
            )
        }.exceptionOrNull()
        fakeServer.await()
        assertTrue(failure is SecurityException)
    }

    private fun manifest(id: String, home: String, name: String, mime: String, bytes: ByteArray) = SharedFileManifest(
        id = id,
        householdId = home,
        displayName = name,
        mimeType = mime,
        byteSize = bytes.size.toLong(),
        sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) },
    )
}

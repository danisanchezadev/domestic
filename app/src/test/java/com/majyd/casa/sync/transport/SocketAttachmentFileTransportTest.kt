package com.majyd.casa.sync.transport

import com.majyd.casa.sync.SharedFileManifest
import java.io.ByteArrayInputStream
import java.net.ServerSocket
import java.security.MessageDigest
import kotlinx.coroutines.async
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
                authToken = token,
                localDeviceId = "device-b",
                householdId = { home },
                authorizedAuthToken = { id -> token.takeIf { id == "device-a" } },
                isAuthorized = { id, requestedHome -> id == "device-a" && requestedHome == home },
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
            localDeviceId = "device-a",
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

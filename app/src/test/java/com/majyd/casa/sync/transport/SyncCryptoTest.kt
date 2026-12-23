package com.majyd.casa.sync.transport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncCryptoTest {
    @Test
    fun encryptsAndDecryptsWithIntegrity() {
        val crypto = SyncCrypto("123456")
        val encrypted = crypto.encrypt("contenido privado")
        val tampered = encrypted.toCharArray().also { chars ->
            val index = chars.size / 2
            chars[index] = if (chars[index] == 'A') 'B' else 'A'
        }.concatToString()

        assertEquals("contenido privado", crypto.decrypt(encrypted))
        assertNotEquals(encrypted, crypto.encrypt("contenido privado"))
        assertThrows(Exception::class.java) { crypto.decrypt(tampered) }
    }

    @Test
    fun proofRequiresTheSharedToken() {
        val proof = SyncCrypto("123456").proof("client", "server")

        assertEquals(proof, SyncCrypto("123456").proof("client", "server"))
        assertNotEquals(proof, SyncCrypto("000000").proof("client", "server"))
    }

    @Test
    fun binaryBlocksAreAuthenticatedAndBoundToTheirFilePosition() {
        val crypto = SyncCrypto("pair-token")
        val bytes = ByteArray(64 * 1024) { (it * 31).toByte() }
        val aad = "home:file:0".toByteArray()
        val encrypted = crypto.encryptBytes(bytes, aad)

        assertEquals(bytes.toList(), crypto.decryptBytes(encrypted, aad).toList())
        assertThrows(Exception::class.java) { crypto.decryptBytes(encrypted, "home:file:1".toByteArray()) }
        val tampered = encrypted.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertThrows(Exception::class.java) { crypto.decryptBytes(tampered, aad) }
    }

    @Test
    fun arc03ProofAndSessionKeyAreBoundToRolesAndFullTranscript() {
        val crypto = SyncCrypto("household-secret")
        val common = arrayOf("client-id", "server-id", "home-id", "client-nonce", "server-nonce", "ARC03_V1")
        val clientProof = crypto.proofContext("client", *common)
        val serverProof = crypto.proofContext("server", *common)

        assertNotEquals(clientProof, serverProof)
        assertNotEquals(clientProof, crypto.proofContext("client", *common.copyOf().also { it[1] = "other-server" }))

        val session = crypto.deriveArc03Session(*common)
        val encrypted = session.encryptBytes(byteArrayOf(1, 2, 3), "client-to-server|file|0".toByteArray())
        assertEquals(listOf<Byte>(1, 2, 3), session.decryptBytes(encrypted, "client-to-server|file|0".toByteArray()).toList())
        assertThrows(Exception::class.java) {
            session.decryptBytes(encrypted, "server-to-client|file|0".toByteArray())
        }
    }
}

package com.majyd.casa.sync.transport

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.Mac

internal class SyncCrypto private constructor(private val key: SecretKeySpec) {
    private val random = SecureRandom()

    constructor(authToken: String) : this(tokenKey(authToken))

    fun encrypt(value: String): String {
        val nonce = ByteArray(NONCE_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        return Base64.getEncoder().encodeToString(nonce + cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8)))
    }

    fun decrypt(value: String): String {
        val data = Base64.getDecoder().decode(value)
        require(data.size > NONCE_SIZE) { "Mensaje cifrado inválido" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, data.copyOfRange(0, NONCE_SIZE)))
        return cipher.doFinal(data.copyOfRange(NONCE_SIZE, data.size)).toString(StandardCharsets.UTF_8)
    }

    fun encryptBytes(value: ByteArray, associatedData: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(associatedData)
        return nonce + cipher.doFinal(value)
    }

    fun decryptBytes(value: ByteArray, associatedData: ByteArray): ByteArray {
        require(value.size in (NONCE_SIZE + TAG_BYTES)..MAX_ENCRYPTED_BLOCK_SIZE) { "Bloque cifrado inválido" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, value.copyOfRange(0, NONCE_SIZE)))
        cipher.updateAAD(associatedData)
        return cipher.doFinal(value.copyOfRange(NONCE_SIZE, value.size))
    }

    fun proof(clientNonce: String, serverNonce: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.encoded, "HmacSHA256"))
        return Base64.getEncoder().encodeToString(
            mac.doFinal((clientNonce + serverNonce).toByteArray(StandardCharsets.UTF_8)),
        )
    }

    fun proofContext(vararg fields: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.encoded, "HmacSHA256"))
        return Base64.getEncoder().encodeToString(mac.doFinal(encodeContext("domestic-sync-proof-v1", *fields)))
    }

    fun deriveArc03Session(vararg transcript: String): SyncCrypto {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.encoded, "HmacSHA256"))
        val sessionKey = mac.doFinal(encodeContext("domestic-arc03-session-key-v1", *transcript))
        return SyncCrypto(SecretKeySpec(sessionKey, "AES"))
    }

    companion object {
        fun nonce(): String = Base64.getEncoder().encodeToString(ByteArray(24).also(SecureRandom()::nextBytes))
        fun constantTimeEquals(first: String, second: String): Boolean = MessageDigest.isEqual(
            first.toByteArray(StandardCharsets.UTF_8),
            second.toByteArray(StandardCharsets.UTF_8),
        )

        private fun tokenKey(authToken: String) = SecretKeySpec(
            MessageDigest.getInstance("SHA-256").digest(authToken.toByteArray(StandardCharsets.UTF_8)),
            "AES",
        )

        private fun encodeContext(label: String, vararg fields: String): ByteArray {
            val output = java.io.ByteArrayOutputStream()
            java.io.DataOutputStream(output).use { data ->
                (listOf(label) + fields).forEach { field ->
                    val bytes = field.toByteArray(StandardCharsets.UTF_8)
                    data.writeInt(bytes.size)
                    data.write(bytes)
                }
            }
            return output.toByteArray()
        }

        private const val NONCE_SIZE = 12
        private const val TAG_BITS = 128
        private const val TAG_BYTES = 16
        private const val MAX_ENCRYPTED_BLOCK_SIZE = 64 * 1024 + NONCE_SIZE + TAG_BYTES
    }
}

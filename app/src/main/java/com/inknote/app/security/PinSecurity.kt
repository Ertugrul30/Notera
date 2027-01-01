package com.inknote.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Defter kilidi PIN kodlarını düz metin (plaintext) yerine tuzlanmış
 * PBKDF2-HMAC-SHA256 özetleriyle saklar ve sabit zamanlı (constant-time) doğrular.
 */
object PinSecurity {
    private const val PREFIX = "pbkdf2"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = deriveKey(pin, salt)
        return "$PREFIX$${salt.toHex()}$${derived.toHex()}"
    }

    fun verifyPin(enteredPin: String, storedValue: String?): Boolean {
        if (storedValue.isNullOrBlank()) return false
        val parts = storedValue.split('$')
        if (parts.size == 3 && parts[0] == PREFIX) {
            val salt = parts[1].fromHex() ?: return false
            val expectedHash = parts[2].fromHex() ?: return false
            val actualHash = deriveKey(enteredPin, salt)
            return MessageDigest.isEqual(actualHash, expectedHash)
        }
        // Eski sürümlerden kalan düz metin PIN için geriye dönük uyumluluk
        return MessageDigest.isEqual(
            enteredPin.toByteArray(Charsets.UTF_8),
            storedValue.toByteArray(Charsets.UTF_8)
        )
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0) return null
        return runCatching {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}

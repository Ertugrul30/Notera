package com.inknote.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes notebook PINs with salted PBKDF2-HMAC-SHA256 and verifies them with constant-time
 * comparisons.
 *
 * Supported stored formats:
 * - Current: `pbkdf2$<iterations>$<saltHex>$<hashHex>`
 * - Legacy hash: `pbkdf2$<saltHex>$<hashHex>` (10,000 iterations)
 * - Legacy plaintext PIN from older versions, accepted once and migrated on startup/unlock
 */
object PinSecurity {
    private const val PREFIX = "pbkdf2"
    internal const val CURRENT_ITERATIONS = 600_000
    private const val LEGACY_ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val MAX_ITERATIONS = 1_000_000

    data class VerificationResult(
        val matches: Boolean,
        val needsRehash: Boolean
    )

    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = deriveKey(pin, salt, CURRENT_ITERATIONS)
        return "$PREFIX${'$'}$CURRENT_ITERATIONS${'$'}${salt.toHex()}${'$'}${derived.toHex()}"
    }

    fun verifyPin(enteredPin: String, storedValue: String?): Boolean =
        verifyPinDetailed(enteredPin, storedValue).matches

    /**
     * Verifies [enteredPin] against [storedValue].
     *
     * [VerificationResult.needsRehash] is true when the stored value still uses the legacy
     * plaintext or legacy iteration format and must be replaced with [hashPin].
     */
    fun verifyPinDetailed(enteredPin: String, storedValue: String?): VerificationResult {
        if (storedValue.isNullOrBlank()) return VerificationResult(false, false)
        val parts = storedValue.split('$')
        val iterations: Int
        val saltHex: String
        val expectedHex: String
        when {
            parts.size == 4 && parts[0] == PREFIX -> {
                val parsedIterations = parts[1].toIntOrNull()
                    ?.takeIf { it in 1..MAX_ITERATIONS }
                    ?: return VerificationResult(false, false)
                iterations = parsedIterations
                saltHex = parts[2]
                expectedHex = parts[3]
            }
            parts.size == 3 && parts[0] == PREFIX -> {
                iterations = LEGACY_ITERATIONS
                saltHex = parts[1]
                expectedHex = parts[2]
            }
            else -> {
                val matches = MessageDigest.isEqual(
                    enteredPin.toByteArray(Charsets.UTF_8),
                    storedValue.toByteArray(Charsets.UTF_8)
                )
                return VerificationResult(matches, needsRehash = matches)
            }
        }
        val salt = saltHex.fromHex() ?: return VerificationResult(false, false)
        val expected = expectedHex.fromHex() ?: return VerificationResult(false, false)
        val actual = deriveKey(enteredPin, salt, iterations)
        val matches = MessageDigest.isEqual(actual, expected)
        return VerificationResult(
            matches = matches,
            needsRehash = matches && iterations < CURRENT_ITERATIONS
        )
    }

    /** Returns true when [storedValue] is a legacy plaintext PIN that should be hashed. */
    fun isLegacyPlaintext(storedValue: String?): Boolean =
        !storedValue.isNullOrBlank() && !storedValue.startsWith("$PREFIX${'$'}")

    private fun deriveKey(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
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

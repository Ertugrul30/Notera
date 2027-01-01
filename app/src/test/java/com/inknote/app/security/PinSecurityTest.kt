package com.inknote.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class PinSecurityTest {

    @Test
    fun hashPin_usesCurrentIterationsAndVerifies() {
        val hashed = PinSecurity.hashPin("1234")

        assertTrue(hashed.startsWith("pbkdf2${'$'}600000${'$'}"))
        assertFalse(hashed.contains("1234"))
        assertTrue(PinSecurity.verifyPin("1234", hashed))
        assertFalse(PinSecurity.verifyPin("1235", hashed))
        assertEquals(PinSecurity.VerificationResult(true, false), PinSecurity.verifyPinDetailed("1234", hashed))
    }

    @Test
    fun legacyPlaintextPin_matchesAndRequestsRehash() {
        assertEquals(PinSecurity.VerificationResult(true, true), PinSecurity.verifyPinDetailed("1234", "1234"))
        assertEquals(PinSecurity.VerificationResult(false, false), PinSecurity.verifyPinDetailed("4321", "1234"))
        assertTrue(PinSecurity.isLegacyPlaintext("1234"))
        assertFalse(PinSecurity.isLegacyPlaintext(PinSecurity.hashPin("1234")))
        assertFalse(PinSecurity.isLegacyPlaintext(null))
    }

    @Test
    fun legacyTenThousandIterationHash_stillVerifiesAndRequestsRehash() {
        val saltHex = "0102030405060708090a0b0c0d0e0f10"
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val spec = PBEKeySpec("1234".toCharArray(), salt, 10_000, 256)
        val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val legacyHash = "pbkdf2${'$'}$saltHex${'$'}${derived.toHex()}"

        assertEquals(PinSecurity.VerificationResult(true, true), PinSecurity.verifyPinDetailed("1234", legacyHash))
        assertEquals(PinSecurity.VerificationResult(false, false), PinSecurity.verifyPinDetailed("0000", legacyHash))
    }

    @Test
    fun malformedOrMissingValues_areRejected() {
        assertFalse(PinSecurity.verifyPin("1234", null))
        assertFalse(PinSecurity.verifyPin("1234", ""))
        assertFalse(PinSecurity.verifyPin("1234", "pbkdf2${'$'}nothex${'$'}nothex"))
        assertFalse(PinSecurity.verifyPin("1234", "pbkdf2${'$'}99999999${'$'}aa${'$'}bb"))
        assertFalse(PinSecurity.verifyPin("1234", "pbkdf2${'$'}600000${'$'}aa${'$'}bb"))
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

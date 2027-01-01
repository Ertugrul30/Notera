package com.inknote.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    private val validHex = "6912dcd78163ea8e6527512ec827d63e02ab291fca59eabc58d7e3e843d8df71"

    @Test
    fun normalizeSha256Digest_acceptsGithubDigest() {
        assertEquals(validHex, AppUpdateManager.normalizeSha256Digest("sha256:$validHex"))
        assertEquals(validHex, AppUpdateManager.normalizeSha256Digest("SHA256:${validHex.uppercase()}"))
        assertEquals(validHex, AppUpdateManager.normalizeSha256Digest("  sha256:$validHex  "))
    }

    @Test
    fun normalizeSha256Digest_rejectsMalformedDigests() {
        assertNull(AppUpdateManager.normalizeSha256Digest(null))
        assertNull(AppUpdateManager.normalizeSha256Digest(""))
        assertNull(AppUpdateManager.normalizeSha256Digest("md5:$validHex"))
        assertNull(AppUpdateManager.normalizeSha256Digest("sha256:1234"))
        assertNull(AppUpdateManager.normalizeSha256Digest("sha256:${validHex.dropLast(1)}g"))
    }

    @Test
    fun compareSemanticVersions_handlesPrefixesAndOrdering() {
        assertEquals(0, AppUpdateManager.compareSemanticVersions("v1.2.1", "1.2.1"))
        assertTrue(AppUpdateManager.compareSemanticVersions("1.3.0", "1.2.9") > 0)
        assertTrue(AppUpdateManager.compareSemanticVersions("1.2.0", "1.2.1") < 0)
        assertTrue(AppUpdateManager.compareSemanticVersions("2.0", "1.9.9") > 0)
    }
}

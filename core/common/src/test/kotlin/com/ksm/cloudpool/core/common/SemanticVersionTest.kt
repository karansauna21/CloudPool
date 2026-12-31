package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun comparesStableVersionsCorrectly() {
        assertTrue(SemanticVersion.isNewer("1.0.0", "v1.1.0"))
        assertTrue(SemanticVersion.isNewer("v1.0.0", "v2.0.0"))
        assertTrue(SemanticVersion.isNewer("1.9.9", "1.10.0"))
        assertTrue(SemanticVersion.isNewer("2.0", "2.0.1"))
        assertFalse(SemanticVersion.isNewer("v2.0.0", "2.0.0"))
        assertFalse(SemanticVersion.isNewer("2.0", "v2.0.0"))
        assertFalse(SemanticVersion.isNewer("2.1.0", "v2.0.9"))
        assertFalse(SemanticVersion.isNewer("2.0.0", "1.9.9"))
    }

    @Test
    fun comparesPreReleasePrecedencePerSemVer() {
        assertTrue(SemanticVersion.isNewer("2.0.0-alpha.1", "2.0.0-alpha.2"))
        assertTrue(SemanticVersion.isNewer("2.0.0-alpha.2", "2.0.0-alpha.10"))
        assertTrue(SemanticVersion.isNewer("2.0.0-alpha.1", "2.0.0-beta.1"))
        assertTrue(SemanticVersion.isNewer("2.0.0-rc.1", "2.0.0"))
        assertFalse(SemanticVersion.isNewer("2.0.0", "2.0.0-rc.1"))
    }

    @Test
    fun handlesBuildMetadataAndInvalidStringsSafely() {
        assertFalse(SemanticVersion.isNewer("2.0.0+build.1", "2.0.0+build.2"))
        assertTrue(SemanticVersion.isNewer("2.0.0+build.1", "v2.0.1+build.9"))
        assertTrue(SemanticVersion.isNewer("3.0.2", "CloudPool-v3.0.3"))
        assertTrue(SemanticVersion.isNewer("CloudPool-v3.0.2", "v3.0.4"))
        assertNull(SemanticVersion.parse("latest"))
        assertNull(SemanticVersion.parse(""))
        assertFalse(SemanticVersion.isNewer("2.0.0", "nightly"))
        assertFalse(SemanticVersion.isNewer("invalid", "2.0.0"))
    }

    @Test
    fun extractsSha256FromDigestChecksumFileOrNotes() {
        val sample = "a".repeat(64)
        assertEquals(sample, SemanticVersion.extractSha256("sha256:${sample.uppercase()}"))
        assertEquals(sample, SemanticVersion.extractSha256("$sample  CloudPool-v2.0.0.apk\n"))
        assertEquals(sample, SemanticVersion.extractSha256("Checksum: $sample (verified)"))
        assertNull(SemanticVersion.extractSha256("no checksum here"))
        assertNull(SemanticVersion.extractSha256(null))
    }

    @Test
    fun autoUpdateCheckThrottlesToOncePerDay() {
        val day = UpdateCheckThrottle.DEFAULT_INTERVAL_MILLIS
        assertFalse(UpdateCheckThrottle.shouldAutoCheck(false, 0L, day))
        assertTrue(UpdateCheckThrottle.shouldAutoCheck(true, 0L, 1_000L))
        assertFalse(UpdateCheckThrottle.shouldAutoCheck(true, 10_000L, 10_000L + day - 1L))
        assertTrue(UpdateCheckThrottle.shouldAutoCheck(true, 10_000L, 10_000L + day))
    }
}

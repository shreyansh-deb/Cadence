package com.cadence.routine

import com.cadence.routine.core.update.UpdateVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionComparatorTest {

    @Test
    fun `numeric minor and patch ordering compares numerically not lexicographically`() {
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.0.2", "v1.0.10"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("v1.0.9", "1.1.0"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.0.0", "v1.1.0"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.0.0", "2.0.0"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("1.0.10", "v1.0.2"))
    }

    @Test
    fun `equal versions return false including leading v and build metadata`() {
        assertFalse(UpdateVersionComparator.isRemoteNewer("1.0.0", "v1.0.0"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("1.1.0", "v1.1"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("v1.2.3", "1.2.3"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("1.2.3", "v1.2.3+45"))
    }

    @Test
    fun `stable release is treated as newer than prerelease of same base version`() {
        assertTrue(UpdateVersionComparator.isRemoteNewer("v1.0.10-beta.1", "v1.0.10"))
        assertFalse(UpdateVersionComparator.isRemoteNewer("1.0.10", "v1.0.10-beta.1"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.0.10-beta.1", "v1.0.10-beta.2"))
        assertTrue(UpdateVersionComparator.isRemoteNewer("1.0.10-alpha.9", "v1.0.10-beta.1"))
    }

    @Test
    fun `malformed strings fail safely with null parse and false comparison`() {
        val invalidInputs = listOf("", "  ", "v", "release-latest", "1.2.3.4", "1.x.0", "1.-2.0")
        invalidInputs.forEach { bad ->
            assertNull("Expected null for '$bad'", UpdateVersionComparator.parse(bad))
            assertFalse(UpdateVersionComparator.isRemoteNewer("1.0.0", bad))
            assertFalse(UpdateVersionComparator.isRemoteNewer(bad, "2.0.0"))
        }
    }

    @Test
    fun `normalizeVersion strips leading v cleanly`() {
        assertEquals("1.0.2", UpdateVersionComparator.normalizeVersion("v1.0.2"))
        assertEquals("1.0.10-beta.1", UpdateVersionComparator.normalizeVersion("V1.0.10-beta.1"))
        assertEquals("2.1.0", UpdateVersionComparator.normalizeVersion(" 2.1.0+102 "))
    }
}

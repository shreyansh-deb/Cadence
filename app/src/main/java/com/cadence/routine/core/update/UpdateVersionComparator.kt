package com.cadence.routine.core.update

/**
 * Pure SemVer parser and comparator supporting tags like `v1.0.2`, `1.0.10`, and `v1.0.10-beta.1`.
 */
object UpdateVersionComparator {

    data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val prerelease: String? = null,
    ) : Comparable<SemVer> {

        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)

            val thisPre = prerelease
            val otherPre = other.prerelease
            if (thisPre == null && otherPre == null) return 0
            if (thisPre == null) return 1
            if (otherPre == null) return -1

            val leftParts = thisPre.split(".")
            val rightParts = otherPre.split(".")
            val maxLen = maxOf(leftParts.size, rightParts.size)
            for (i in 0 until maxLen) {
                if (i >= leftParts.size) return -1
                if (i >= rightParts.size) return 1
                val left = leftParts[i]
                val right = rightParts[i]
                val leftNum = left.toIntOrNull()
                val rightNum = right.toIntOrNull()
                val cmp = when {
                    leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
                    leftNum != null -> -1
                    rightNum != null -> 1
                    else -> left.compareTo(right)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }

    fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim().substringBefore('+').trim()
        return if (trimmed.startsWith("v", ignoreCase = true) && trimmed.length > 1 && trimmed[1].isDigit()) {
            trimmed.substring(1)
        } else {
            trimmed
        }
    }

    fun parse(raw: String): SemVer? {
        val cleaned = normalizeVersion(raw)
        if (cleaned.isBlank()) return null

        val dashIdx = cleaned.indexOf('-')
        val basePart = if (dashIdx >= 0) cleaned.substring(0, dashIdx) else cleaned
        val prerelease = if (dashIdx >= 0) {
            cleaned.substring(dashIdx + 1).takeIf { it.isNotBlank() }
        } else {
            null
        }

        val segments = basePart.split(".")
        if (segments.isEmpty() || segments.size > 3 || segments.any { it.isEmpty() }) {
            return null
        }

        val major = segments[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val minor = if (segments.size >= 2) {
            segments[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        } else {
            0
        }
        val patch = if (segments.size >= 3) {
            segments[2].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        } else {
            0
        }

        return SemVer(
            major = major,
            minor = minor,
            patch = patch,
            prerelease = prerelease,
        )
    }

    fun isRemoteNewer(currentVersion: String, remoteVersion: String): Boolean {
        val current = parse(currentVersion) ?: return false
        val remote = parse(remoteVersion) ?: return false
        return remote > current
    }
}

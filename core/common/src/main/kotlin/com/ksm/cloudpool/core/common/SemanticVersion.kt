package com.ksm.cloudpool.core.common

/**
 * Lightweight, strict semantic version parser and comparator for GitHub Releases
 * (e.g. "v1.0.0", "2.0.0", "v2.1.0-beta.1", "2.0").
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        major.compareTo(other.major).takeIf { it != 0 }?.let { return it }
        minor.compareTo(other.minor).takeIf { it != 0 }?.let { return it }
        patch.compareTo(other.patch).takeIf { it != 0 }?.let { return it }

        // Per SemVer 2.0.0: a stable release has higher precedence than a pre-release.
        val a = preRelease
        val b = other.preRelease
        return when {
            a == null && b == null -> 0
            a == null -> 1
            b == null -> -1
            else -> comparePreRelease(a, b)
        }
    }

    private fun comparePreRelease(a: String, b: String): Int {
        val partsA = a.split('.')
        val partsB = b.split('.')
        val minLen = minOf(partsA.size, partsB.size)
        for (i in 0 until minLen) {
            val pa = partsA[i]
            val pb = partsB[i]
            if (pa == pb) continue
            val na = pa.toIntOrNull()
            val nb = pb.toIntOrNull()
            return when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1 // Numeric identifiers always have lower precedence
                nb != null -> 1
                else -> pa.compareTo(pb)
            }
        }
        return partsA.size.compareTo(partsB.size)
    }

    companion object {
        private val SEMVER_REGEX = Regex(
            pattern = """^(?:[a-z][a-z0-9._-]*[-_])?v?(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""",
            option = RegexOption.IGNORE_CASE,
        )

        fun parse(raw: String): SemanticVersion? {
            val trimmed = raw.trim()
            val match = SEMVER_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val preRelease = match.groupValues[4].takeIf { it.isNotEmpty() }
            return SemanticVersion(major, minor, patch, preRelease)
        }

        /**
         * Returns true strictly when [candidateVersion] parses cleanly as a SemVer
         * greater than [currentVersion].
         */
        fun isNewer(currentVersion: String, candidateVersion: String): Boolean {
            val current = parse(currentVersion) ?: return false
            val candidate = parse(candidateVersion) ?: return false
            return candidate > current
        }

        /**
         * Extracts a 64-char SHA-256 hex checksum from a `.sha256` file, GitHub API
         * `digest` field (`sha256:...`), or release notes text.
         */
        fun extractSha256(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val match = Regex("""\b([a-fA-F0-9]{64})\b""").find(raw) ?: return null
            return match.groupValues[1].lowercase()
        }
    }
}

/**
 * Ensures automatic background update checks run at most once per day.
 */
object UpdateCheckThrottle {
    const val DEFAULT_INTERVAL_MILLIS: Long = 24L * 60L * 60L * 1000L

    fun shouldAutoCheck(
        autoCheckEnabled: Boolean,
        lastCheckedAtMillis: Long,
        nowMillis: Long,
        minIntervalMillis: Long = DEFAULT_INTERVAL_MILLIS,
    ): Boolean {
        if (!autoCheckEnabled) return false
        if (lastCheckedAtMillis <= 0L) return true
        return (nowMillis - lastCheckedAtMillis) >= minIntervalMillis
    }
}

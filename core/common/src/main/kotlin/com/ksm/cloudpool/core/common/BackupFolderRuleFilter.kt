package com.ksm.cloudpool.core.common

/**
 * Pure Kotlin helper for selective backup folder rule normalization and matching.
 * Shared by MediaStore scanning and JVM unit tests.
 */
object BackupFolderRuleFilter {

    fun normalizeFolderKey(rawPath: String): String {
        var cleaned = rawPath.replace('\\', '/').trim('/')
        val emulatedPrefix = "storage/emulated/0/"
        val idx = cleaned.lowercase().indexOf(emulatedPrefix)
        if (idx >= 0) {
            cleaned = cleaned.substring(idx + emulatedPrefix.length)
        }
        return cleaned.trim('/').ifBlank { "Root" }
    }

    /**
     * Returns true when a folder should be backed up under the given rule map.
     * - When [onlySelectedMode] is false (default): folders without an explicit rule default
     *   to INCLUDED (true).
     * - When [onlySelectedMode] is true (whitelist mode): ONLY folders explicitly marked
     *   true (or nested under an explicitly included folder without a false child override)
     *   are backed up — new random folders are automatically skipped!
     * - Matching is case-insensitive and checks normalized folder keys.
     */
    fun isFolderIncluded(
        rawFolderPath: String,
        rulesByNormalizedKey: Map<String, Boolean>,
        onlySelectedMode: Boolean = false,
    ): Boolean {
        val key = normalizeFolderKey(rawFolderPath).lowercase()
        val lowerRules = rulesByNormalizedKey.entries.associate { (k, v) ->
            normalizeFolderKey(k).lowercase() to v
        }

        lowerRules[key]?.let { return it }

        var bestPrefixLen = -1
        var bestIncluded = !onlySelectedMode
        for ((ruleKey, included) in lowerRules) {
            if (ruleKey == "root") continue
            if (key.startsWith("$ruleKey/") && ruleKey.length > bestPrefixLen) {
                bestPrefixLen = ruleKey.length
                bestIncluded = included
            }
        }
        return bestIncluded
    }

    fun filterPaths(
        folderPaths: List<String>,
        rulesByNormalizedKey: Map<String, Boolean>,
        onlySelectedMode: Boolean = false,
    ): List<String> = folderPaths.filter {
        isFolderIncluded(it, rulesByNormalizedKey, onlySelectedMode)
    }
}

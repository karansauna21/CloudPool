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
     * - Folders without an explicit rule default to INCLUDED (true).
     * - Matching is case-insensitive and checks normalized folder keys.
     * - If a parent folder is explicitly excluded (e.g. "Android/media/com.whatsapp"),
     *   its descendants are excluded unless a more specific child rule overrides it.
     */
    fun isFolderIncluded(
        rawFolderPath: String,
        rulesByNormalizedKey: Map<String, Boolean>,
    ): Boolean {
        val key = normalizeFolderKey(rawFolderPath).lowercase()
        val lowerRules = rulesByNormalizedKey.entries.associate { (k, v) ->
            normalizeFolderKey(k).lowercase() to v
        }

        lowerRules[key]?.let { return it }

        var bestPrefixLen = -1
        var bestIncluded = true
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
    ): List<String> = folderPaths.filter { isFolderIncluded(it, rulesByNormalizedKey) }
}

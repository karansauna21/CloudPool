package com.ksm.cloudpool.data.backup

import com.ksm.cloudpool.domain.model.MasterIndexCatalog
import com.ksm.cloudpool.domain.model.MasterIndexEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MasterIndexEntryDto(
    val md5: String,
    val size: Long,
    val name: String,
    val folder: String,
    val email: String,
    val fileId: String,
    val ts: Long,
    val mime: String = "application/octet-stream",
    val uri: String = "",
)

@Serializable
data class MasterIndexCatalogDto(
    val version: Int = 1,
    val updatedAt: Long,
    val entries: List<MasterIndexEntryDto>,
)

/**
 * Pure Kotlin JSON serializer/deserializer and conflict-resolution merger for
 * CloudPool's Master Index catalog (reinstall protection).
 */
class MasterIndexCodec(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    },
) {
    fun encode(catalog: MasterIndexCatalog): String {
        val dto = MasterIndexCatalogDto(
            version = catalog.version,
            updatedAt = catalog.updatedAt,
            entries = catalog.entries.map { it.toDto() },
        )
        return json.encodeToString(dto)
    }

    fun decode(rawJson: String): MasterIndexCatalog {
        val dto = json.decodeFromString<MasterIndexCatalogDto>(rawJson)
        val validEntries = dto.entries
            .filter { it.md5.isNotBlank() && it.size > 0L && it.fileId.isNotBlank() && it.email.isNotBlank() }
            .map { it.toDomain() }
        return MasterIndexCatalog(
            version = dto.version,
            updatedAt = dto.updatedAt,
            entries = validEntries,
        )
    }

    /**
     * Merges a [remote] Master Index catalog into [local] without losing distinct receipts.
     *
     * Conflict key: `(md5.lowercase(), size)`:
     * - Entries present in only one side are preserved.
     * - When both sides have the same content key, the entry with the newer timestamp (`ts`)
     *   wins; if the winning side lacks `uri` (e.g. restored from another device), the local
     *   non-blank `uri` is preserved so "Free Up Space" still recognizes the file on this phone.
     * - On equal timestamps, the entry with a non-blank `fileId` / `uri` wins (remote tie-breaks).
     */
    fun merge(
        local: List<MasterIndexEntry>,
        remote: List<MasterIndexEntry>,
    ): List<MasterIndexEntry> {
        val merged = LinkedHashMap<Pair<String, Long>, MasterIndexEntry>()

        for (entry in local) {
            if (!isValid(entry)) continue
            val key = entry.md5.lowercase() to entry.size
            merged[key] = resolveConflict(merged[key], entry)
        }
        for (entry in remote) {
            if (!isValid(entry)) continue
            val key = entry.md5.lowercase() to entry.size
            merged[key] = resolveConflict(merged[key], entry)
        }
        return merged.values.sortedByDescending { it.ts }
    }

    private fun resolveConflict(
        existing: MasterIndexEntry?,
        incoming: MasterIndexEntry,
    ): MasterIndexEntry {
        if (existing == null) return incoming
        val winner = when {
            incoming.ts > existing.ts -> incoming
            incoming.ts < existing.ts -> existing
            incoming.uri.isNotBlank() && existing.uri.isBlank() -> incoming
            else -> existing
        }
        val fallbackUri = winner.uri.ifBlank {
            if (winner === incoming) existing.uri else incoming.uri
        }
        val fallbackFolder = winner.folder.ifBlank {
            if (winner === incoming) existing.folder else incoming.folder
        }
        return winner.copy(uri = fallbackUri, folder = fallbackFolder)
    }

    private fun isValid(entry: MasterIndexEntry): Boolean =
        entry.md5.isNotBlank() &&
            entry.size > 0L &&
            entry.fileId.isNotBlank() &&
            entry.email.isNotBlank()

    private fun MasterIndexEntry.toDto() = MasterIndexEntryDto(
        md5 = md5,
        size = size,
        name = name,
        folder = folder,
        email = email,
        fileId = fileId,
        ts = ts,
        mime = mime,
        uri = uri,
    )

    private fun MasterIndexEntryDto.toDomain() = MasterIndexEntry(
        md5 = md5,
        size = size,
        name = name,
        folder = folder,
        email = email,
        fileId = fileId,
        ts = ts,
        mime = mime,
        uri = uri,
    )
}

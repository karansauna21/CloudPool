package com.ksm.cloudpool.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ksm.cloudpool.domain.model.BackupFolderRule

@Entity(tableName = "backup_folder_rules")
data class BackupFolderRuleEntity(
    @PrimaryKey val folderKey: String,
    val displayName: String,
    val isIncluded: Boolean = true,
    val isCustomSaf: Boolean = false,
    val safTreeUri: String? = null,
) {
    fun toDomain(): BackupFolderRule = BackupFolderRule(
        folderKey = folderKey,
        displayName = displayName,
        isIncluded = isIncluded,
        isCustomSaf = isCustomSaf,
        safTreeUri = safTreeUri,
    )

    companion object {
        fun fromDomain(rule: BackupFolderRule): BackupFolderRuleEntity = BackupFolderRuleEntity(
            folderKey = rule.folderKey,
            displayName = rule.displayName,
            isIncluded = rule.isIncluded,
            isCustomSaf = rule.isCustomSaf,
            safTreeUri = rule.safTreeUri,
        )
    }
}

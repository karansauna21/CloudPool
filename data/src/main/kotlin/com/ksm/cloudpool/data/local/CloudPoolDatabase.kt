package com.ksm.cloudpool.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ksm.cloudpool.data.local.dao.BackupFolderRuleDao
import com.ksm.cloudpool.data.local.dao.BackupReceiptDao
import com.ksm.cloudpool.data.local.dao.DriveAccountDao
import com.ksm.cloudpool.data.local.dao.DriveFileDao
import com.ksm.cloudpool.data.local.dao.TransferDao
import com.ksm.cloudpool.data.local.dao.VaultItemDao
import com.ksm.cloudpool.data.local.entity.BackupFolderRuleEntity
import com.ksm.cloudpool.data.local.entity.BackupReceiptEntity
import com.ksm.cloudpool.data.local.entity.DriveAccountEntity
import com.ksm.cloudpool.data.local.entity.DriveFileEntity
import com.ksm.cloudpool.data.local.entity.TransferEntity
import com.ksm.cloudpool.data.local.entity.VaultItemEntity

@Database(
    entities = [
        DriveAccountEntity::class,
        DriveFileEntity::class,
        BackupReceiptEntity::class,
        TransferEntity::class,
        BackupFolderRuleEntity::class,
        VaultItemEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class CloudPoolDatabase : RoomDatabase() {
    abstract fun driveAccountDao(): DriveAccountDao
    abstract fun driveFileDao(): DriveFileDao
    abstract fun backupReceiptDao(): BackupReceiptDao
    abstract fun transferDao(): TransferDao
    abstract fun backupFolderRuleDao(): BackupFolderRuleDao
    abstract fun vaultItemDao(): VaultItemDao

    companion object {
        private const val DB_NAME = "cloudpool.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE drive_accounts ADD COLUMN isActive INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE drive_accounts ADD COLUMN rootFolderId TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE drive_accounts ADD COLUMN changesPageToken TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "UPDATE drive_accounts SET isActive = 1 " +
                        "WHERE email = (SELECT email FROM drive_accounts ORDER BY email ASC LIMIT 1)",
                )
                db.execSQL(
                    "ALTER TABLE drive_files ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_drive_files_accountEmail_parentId " +
                        "ON drive_files(accountEmail, parentId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_drive_files_isTrashed " +
                        "ON drive_files(isTrashed)",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS backup_receipts (
                        md5Hash TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        driveAccountEmail TEXT NOT NULL,
                        driveFileId TEXT NOT NULL,
                        folderName TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        localUri TEXT NOT NULL,
                        backedUpAt INTEGER NOT NULL,
                        verifiedOnDrive INTEGER NOT NULL DEFAULT 1,
                        PRIMARY KEY(md5Hash, sizeBytes)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_backup_receipts_driveAccountEmail " +
                        "ON backup_receipts(driveAccountEmail)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_backup_receipts_driveAccountEmail_driveFileId " +
                        "ON backup_receipts(driveAccountEmail, driveFileId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_backup_receipts_folderName " +
                        "ON backup_receipts(folderName)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_backup_receipts_backedUpAt " +
                        "ON backup_receipts(backedUpAt)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS transfer_queue (
                        id TEXT NOT NULL PRIMARY KEY,
                        direction TEXT NOT NULL,
                        status TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        accountEmail TEXT NOT NULL,
                        localUri TEXT NOT NULL,
                        driveFileId TEXT,
                        parentFolderId TEXT,
                        totalBytes INTEGER NOT NULL,
                        transferredBytes INTEGER NOT NULL,
                        errorMessage TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transfer_queue_status " +
                        "ON transfer_queue(status)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transfer_queue_updatedAt " +
                        "ON transfer_queue(updatedAt)",
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS backup_folder_rules (
                        folderKey TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        isIncluded INTEGER NOT NULL DEFAULT 1,
                        isCustomSaf INTEGER NOT NULL DEFAULT 0,
                        safTreeUri TEXT
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vault_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        obfuscatedName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        originalSizeBytes INTEGER NOT NULL,
                        encryptedSizeBytes INTEGER NOT NULL,
                        driveAccountEmail TEXT NOT NULL,
                        driveFileId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): CloudPoolDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CloudPoolDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
    }
}

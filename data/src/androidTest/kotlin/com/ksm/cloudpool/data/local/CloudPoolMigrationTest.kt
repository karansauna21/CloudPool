package com.ksm.cloudpool.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudPoolMigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        CloudPoolDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migrate1To4PreservesAccountsAndCreatesNewTables() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO drive_accounts
                (email, displayName, photoUrl, totalBytes, usedBytes, driveUsageBytes, trashBytes, lastSyncedAt, needsReauth)
                VALUES ('alice@gmail.com', 'Alice', NULL, 15000, 3000, 2500, 500, 12345, 0)
                """.trimIndent(),
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            6,
            true,
            CloudPoolDatabase.MIGRATION_1_2,
            CloudPoolDatabase.MIGRATION_2_3,
            CloudPoolDatabase.MIGRATION_3_4,
            CloudPoolDatabase.MIGRATION_4_5,
            CloudPoolDatabase.MIGRATION_5_6,
        )

        migrated.query("SELECT email, isActive FROM drive_accounts").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("alice@gmail.com", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
        }

        migrated.query("SELECT COUNT(*) FROM backup_receipts").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        migrated.query("SELECT COUNT(*) FROM transfer_queue").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        migrated.query("SELECT COUNT(*) FROM backup_folder_rules").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        migrated.query("SELECT COUNT(*) FROM vault_items").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        migrated.close()
    }

    companion object {
        private const val TEST_DB = "cloudpool-migration-test"
    }
}

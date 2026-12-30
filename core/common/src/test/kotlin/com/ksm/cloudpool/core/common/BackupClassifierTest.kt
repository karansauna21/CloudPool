package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupClassifierTest {

    @Test
    fun classifiesAllSupportedFolders() {
        assertEquals(
            BackupFolder.SCREENSHOTS,
            BackupClassifier.classify("image/png", "Screenshot_2026.png", "Pictures/Screenshots"),
        )
        assertEquals(
            BackupFolder.IMAGES,
            BackupClassifier.classify("image/jpeg", "IMG_001.jpg", "DCIM/Camera"),
        )
        assertEquals(
            BackupFolder.VIDEOS,
            BackupClassifier.classify("video/mp4", "VID_001.mp4", "DCIM/Camera"),
        )
        assertEquals(
            BackupFolder.MUSIC,
            BackupClassifier.classify("audio/mpeg", "track.mp3", "Music"),
        )
        assertEquals(
            BackupFolder.PDFS,
            BackupClassifier.classify("application/pdf", "invoice.pdf", "Download"),
        )
        assertEquals(
            BackupFolder.DOCS,
            BackupClassifier.classify("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "notes.docx", "Documents"),
        )
        assertEquals(
            BackupFolder.APPS,
            BackupClassifier.classify("application/vnd.android.package-archive", "app.apk", "Download"),
        )
        assertEquals(
            BackupFolder.ARCHIVES,
            BackupClassifier.classify("application/zip", "backup.zip", "Download"),
        )
    }

    @Test
    fun skipsHiddenCachesAndroidDataAndObb() {
        assertTrue(BackupClassifier.shouldSkip("DCIM/.thumbnails", "thumb.jpg"))
        assertTrue(BackupClassifier.shouldSkip("Pictures", ".nomedia"))
        assertTrue(BackupClassifier.shouldSkip("Download/.Trash", "old.jpg"))
        assertTrue(BackupClassifier.shouldSkip("App/cache/images", "cached.png"))
        assertTrue(BackupClassifier.shouldSkip("App/code_cache", "dex.bin"))
        assertTrue(BackupClassifier.shouldSkip("Download/tmp", "part.zip"))
        assertTrue(BackupClassifier.shouldSkip("Android/data/com.example.app/files", "photo.jpg"))
        assertTrue(BackupClassifier.shouldSkip("Android/obb/com.game", "assets.zip"))

        assertNull(BackupClassifier.classify("image/jpeg", "photo.jpg", "Android/data/com.whatsapp/files"))
        assertNull(BackupClassifier.classify("image/jpeg", "thumb.jpg", "DCIM/.thumbnails"))
        assertNull(BackupClassifier.classify("image/png", "cache.png", "Pictures/cache"))
    }

    @Test
    fun allowsNormalPaths() {
        assertFalse(BackupClassifier.shouldSkip("DCIM/Camera", "IMG_1234.jpg"))
        assertFalse(BackupClassifier.shouldSkip("Pictures/Screenshots", "Screenshot_1.png"))
        assertFalse(BackupClassifier.shouldSkip("Download", "report.pdf"))
    }
}

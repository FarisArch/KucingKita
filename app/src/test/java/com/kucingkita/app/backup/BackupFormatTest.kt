package com.kucingkita.app.backup

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {
    private val created = Instant.parse("2026-12-17T03:04:05Z").toEpochMilli()

    @Test fun manifestRoundTripsThroughJson() {
        val manifest = BackupManifest(
            appId = BACKUP_APP_ID,
            formatVersion = BACKUP_FORMAT_VERSION,
            dbVersion = SUPPORTED_DB_VERSION,
            createdAtMillis = created,
        )
        val json = BackupManifestCodec.encode(manifest)
        assertEquals(8, SUPPORTED_DB_VERSION)
        assertTrue(json.contains("\"appId\":\"com.kucingkita.app\""))
        assertTrue(json.contains("\"formatVersion\":1"))
        assertTrue(json.contains("\"dbVersion\":8"))
        assertEquals(manifest, BackupManifestCodec.decode(json))
        assertEquals(ManifestCheck.Ok(manifest), parseAndValidateManifest("  $json \n"))
    }

    @Test fun manifestValidationRejectsWrongAppAndFormat() {
        val ok = BackupManifest(createdAtMillis = created)
        assertEquals(ManifestCheck.Ok(ok), validateManifest(ok))
        assertEquals(
            ManifestCheck.Rejected(BackupRejection.WRONG_APP),
            validateManifest(ok.copy(appId = "com.lain.app")),
        )
        assertEquals(
            ManifestCheck.Rejected(BackupRejection.UNSUPPORTED_FORMAT),
            validateManifest(ok.copy(formatVersion = 2)),
        )
    }

    @Test fun manifestAcceptsCurrentAndPreviousDbVersionOnly() {
        val current = BackupManifest(dbVersion = SUPPORTED_DB_VERSION, createdAtMillis = created)
        val previous = current.copy(dbVersion = 7)
        assertEquals(ManifestCheck.Ok(current), validateManifest(current))
        assertEquals(ManifestCheck.Ok(previous), validateManifest(previous))
        assertEquals(ManifestCheck.Ok(previous), parseAndValidateManifest(BackupManifestCodec.encode(previous)))
        assertTrue(isSupportedBackupDbVersion(8))
        assertTrue(isSupportedBackupDbVersion(7))
        assertFalse(isSupportedBackupDbVersion(6))
        assertFalse(isSupportedBackupDbVersion(9))
        for (unsupported in listOf(6, 9)) {
            assertEquals(
                ManifestCheck.Rejected(BackupRejection.UNSUPPORTED_DB_VERSION),
                validateManifest(current.copy(dbVersion = unsupported)),
            )
            assertEquals(
                ManifestCheck.Rejected(BackupRejection.UNSUPPORTED_DB_VERSION),
                parseAndValidateManifest(BackupManifestCodec.encode(previous.copy(dbVersion = unsupported))),
            )
        }
    }

    @Test fun manifestDecodeRejectsMissingOrCorruptFields() {
        assertNull(BackupManifestCodec.decode(""))
        assertNull(BackupManifestCodec.decode("{}"))
        assertNull(BackupManifestCodec.decode("bukan json"))
        assertNull(BackupManifestCodec.decode("{\"appId\":\"com.kucingkita.app\"}"))
        assertNull(BackupManifestCodec.decode("{\"formatVersion\":1,\"dbVersion\":7,\"createdAtMillis\":1}"))
        assertNull(
            BackupManifestCodec.decode(
                "{\"appId\":\"com.kucingkita.app\",\"formatVersion\":\"satu\",\"dbVersion\":7,\"createdAtMillis\":1}"
            )
        )
        assertNull(
            BackupManifestCodec.decode(
                "{\"appId\":\"com.kucingkita.app\",\"formatVersion\":1,\"dbVersion\":7,\"createdAtMillis\":1} extra"
            )
        )
        assertEquals(
            ManifestCheck.Rejected(BackupRejection.BAD_MANIFEST),
            parseAndValidateManifest(null),
        )
        assertEquals(
            ManifestCheck.Rejected(BackupRejection.BAD_MANIFEST),
            parseAndValidateManifest("{\"appId\":\"com.kucingkita.app\",\"formatVersion\":1}"),
        )
    }

    @Test fun photoPathRemapsByFileNameToNewPhotosDir() {
        val old = "/data/user/0/com.kucingkita.app/files/photos/cat_111.jpg"
        val restored = setOf("cat_111.jpg", "cat_222.jpg")
        assertEquals(
            "/data/user/10/com.kucingkita.app/files/photos/cat_111.jpg",
            remapPhotoPath(old, restored, "/data/user/10/com.kucingkita.app/files/photos"),
        )
        assertEquals(
            "/new/photos/cat_111.jpg",
            remapPhotoPath("cat_111.jpg", restored, "/new/photos/"),
        )
        assertEquals("cat_222.jpg", photoFileNameFromPath("C:\\old\\photos\\cat_222.jpg"))
    }

    @Test fun photoPathReturnsNullForMissingOrUnsafePhoto() {
        val restored = setOf("cat_111.jpg")
        assertNull(remapPhotoPath(null, restored, "/new/photos"))
        assertNull(remapPhotoPath("", restored, "/new/photos"))
        assertNull(remapPhotoPath("/old/photos/cat_missing.jpg", restored, "/new/photos"))
        assertNull(remapPhotoPath("/old/photos/..", restored, "/new/photos"))
        assertNull(photoFileNameFromPath("/old/photos/"))
        assertEquals("/photos/cat_333.jpg", remapPhotoPath("/old/photos/cat_333.jpg", setOf("cat_333.jpg"), "/photos"))
    }

    @Test fun zipLayoutPutsManifestDatabaseThenSortedPhotos() {
        assertEquals(
            listOf(
                "manifest.json",
                "database/kucingkita.db",
                "photos/cat_1.jpg",
                "photos/cat_2.jpg",
            ),
            zipLayout(listOf("cat_2.jpg", "cat_1.jpg")),
        )
        assertEquals(listOf("manifest.json", "database/kucingkita.db"), zipLayout(emptyList()))
    }

    @Test fun photoEntryParsingRejectsTraversalAndUnrelatedEntries() {
        assertEquals("cat_1.jpg", photoFileNameFromEntry("photos/cat_1.jpg"))
        assertNull(photoFileNameFromEntry("photos/../evil.jpg"))
        assertNull(photoFileNameFromEntry("photos/sub/cat_1.jpg"))
        assertNull(photoFileNameFromEntry("photos/"))
        assertNull(photoFileNameFromEntry("manifest.json"))
        assertNull(photoFileNameFromEntry("database/kucingkita.db"))
        assertNull(photoFileNameFromEntry("photos\\cat_1.jpg"))
    }

    @Test fun suggestedBackupFileNameUsesLocalDate() {
        val zone = ZoneId.of("Asia/Kuala_Lumpur")
        val lateUtc = Instant.parse("2026-12-16T17:30:00Z").toEpochMilli()
        assertEquals("KucingKita-backup-2026-12-17.zip", suggestedBackupFileName(lateUtc, zone))
        assertEquals("KucingKita-backup-2026-12-16.zip", suggestedBackupFileName(lateUtc, ZoneId.of("UTC")))
    }
}

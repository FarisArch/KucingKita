package com.kucingkita.app.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import com.kucingkita.app.data.AppDb
import com.kucingkita.app.data.MIGRATION_7_8_SQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Semua kolum photoPath dalam DB yang perlu dipetakan semula selepas pulih. */
private val PHOTO_COLUMNS: List<Pair<String, List<String>>> = listOf(
    "cats" to listOf("photoPath"),
    "strays" to listOf("photoPath", "tnrPhotoPath"),
    "spots" to listOf("photoPath"),
    "sightings" to listOf("photoPath"),
    "feed_events" to listOf("photoPath"),
)

private const val MAX_MANIFEST_BYTES = 64 * 1024

data class StagedBackup(
    val dir: File,
    val manifest: BackupManifest,
    val dbFile: File,
    val photosDir: File,
    val photoNames: Set<String>,
)

sealed interface StageOutcome {
    data class Ready(val staged: StagedBackup) : StageOutcome
    data class Rejected(val reason: BackupRejection) : StageOutcome
}

sealed interface ExportOutcome {
    data class Success(val photoCount: Int, val missingPhotos: Int, val dbBytes: Long) : ExportOutcome
    data class Failure(val cause: Throwable) : ExportOutcome
}

sealed interface RestoreOutcome {
    /** Data dan gambar dari backup dah dipulihkan; Room dah dibuka semula. */
    data object Restored : RestoreOutcome

    /** Gagal sebelum data hidup disentuh; DB lama masih terbuka dan tak berubah. */
    data object FailedBeforeChange : RestoreOutcome

    /** Gagal pertengahan jalan; snapshot asal dah dikembalikan dan Room dah dibuka semula. */
    data object FailedRolledBack : RestoreOutcome

    /** Gagal dan rollback pun gagal; app perlu dibuka semula. */
    data object FailedRollbackBroken : RestoreOutcome
}

private class InvalidBackupException(val reason: BackupRejection) : Exception(reason.name)

/**
 * Eksport/pulih DB + folder gambar dalam satu zip.
 * Kerja fail dibuat di Dispatchers.IO; operasi backup disusun satu demi satu dengan mutex.
 * Tiada apa-apa dihantar ke server oleh app — hanya URI yang dipilih pengguna melalui SAF.
 */
object BackupManager {
    private val mutex = Mutex()

    suspend fun export(ctx: Context, uri: Uri): ExportOutcome = withContext(Dispatchers.IO) {
        mutex.withLock {
            val work = File(File(ctx.cacheDir, "backup"), "export-${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val db = AppDb.get(ctx)
                val snap = File(work, AppDb.DB_NAME)
                snapshotDatabase(db, snap)

                val photosDir = File(ctx.filesDir, "photos")
                val photoFiles = (photosDir.listFiles() ?: emptyArray())
                    .filter { it.isFile && isSafePhotoFileName(it.name) }
                    .sortedBy { it.name }
                val existingNames = photoFiles.map { it.name }.toSet()
                val missingRefs = allPhotoRefs(db)
                    .mapNotNull { photoFileNameFromPath(it) }
                    .filter { it !in existingNames }
                    .distinct()
                val manifest = BackupManifest(createdAtMillis = System.currentTimeMillis())

                val stream = openExportStream(ctx, uri)
                stream.use { os ->
                    ZipOutputStream(os).use { zip ->
                        val byName = photoFiles.associateBy { it.name }
                        for (entryName in zipLayout(byName.keys)) {
                            zip.putNextEntry(ZipEntry(entryName))
                            when (entryName) {
                                MANIFEST_ENTRY -> zip.write(BackupManifestCodec.encode(manifest).toByteArray(Charsets.UTF_8))
                                DATABASE_ENTRY -> snap.inputStream().use { it.copyTo(zip) }
                                else -> {
                                    val name = photoFileNameFromEntry(entryName)
                                        ?: throw IOException("entri gambar tak sah")
                                    byName.getValue(name).inputStream().use { it.copyTo(zip) }
                                }
                            }
                            zip.closeEntry()
                        }
                    }
                }
                ExportOutcome.Success(photoFiles.size, missingRefs.size, snap.length())
            } catch (t: Throwable) {
                ExportOutcome.Failure(t)
            } finally {
                work.deleteRecursively()
            }
        }
    }

    /** Baca zip yang dipilih, sahkan manifest + DB + gambar, dan sedia fail sementara tanpa sentuh data hidup. */
    suspend fun stageImport(ctx: Context, uri: Uri): StageOutcome = withContext(Dispatchers.IO) {
        mutex.withLock {
            val dir = File(File(ctx.cacheDir, "backup"), "stage-${System.currentTimeMillis()}").apply { mkdirs() }
            val zipFile = File(dir, "import.zip")
            try {
                val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("input tiada")
                input.use { i -> zipFile.outputStream().use { o -> i.copyTo(o) } }
                val staged = readStaged(dir, zipFile)
                StageOutcome.Ready(staged)
            } catch (e: InvalidBackupException) {
                dir.deleteRecursively()
                StageOutcome.Rejected(e.reason)
            } catch (e: ZipException) {
                dir.deleteRecursively()
                StageOutcome.Rejected(BackupRejection.BAD_ZIP)
            } catch (e: IOException) {
                dir.deleteRecursively()
                StageOutcome.Rejected(BackupRejection.IO_ERROR)
            } catch (e: Throwable) {
                dir.deleteRecursively()
                StageOutcome.Rejected(BackupRejection.IO_ERROR)
            } finally {
                zipFile.delete()
            }
        }
    }

    suspend fun discard(staged: StagedBackup) = withContext(Dispatchers.IO) {
        mutex.withLock { staged.dir.deleteRecursively() }
    }

    /**
     * Ganti DB + gambar hidup dengan backup yang dah disahkan.
     * Snapshot DB (VACUUM INTO) + gambar asal disimpan dulu; kalau apa-apa gagal selepas Room ditutup,
     * snapshot itu dikembalikan, Room dibuka semula dan outcome rollback dipulangkan.
     */
    suspend fun restore(ctx: Context, staged: StagedBackup): RestoreOutcome = withContext(Dispatchers.IO) {
        mutex.withLock {
            val backupRoot = File(ctx.cacheDir, "backup")
            val rollbackDir = File(backupRoot, "rollback-${System.currentTimeMillis()}").apply { mkdirs() }
            val rollbackDb = File(rollbackDir, AppDb.DB_NAME)
            val rollbackPhotos = File(rollbackDir, "photos").apply { mkdirs() }
            val livePhotos = File(ctx.filesDir, "photos")
            val liveDb = ctx.getDatabasePath(AppDb.DB_NAME)

            // 1. Semua kerja persediaan dibuat sebelum data hidup disentuh.
            val prepared = try {
                snapshotDatabase(AppDb.get(ctx), rollbackDb)
                copyPhotos(livePhotos, rollbackPhotos)
                rewritePhotoPaths(staged.dbFile, staged.photoNames, livePhotos.absolutePath)
                true
            } catch (_: Throwable) {
                false
            }
            if (!prepared) {
                rollbackDir.deleteRecursively()
                staged.dir.deleteRecursively()
                return@withLock RestoreOutcome.FailedBeforeChange
            }

            // 2. Tutup Room, tukar fail, buka semula dan sahkan.
            var failed = false
            try {
                AppDb.close()
                replacePhotos(staged.photosDir, livePhotos)
                swapDatabase(staged.dbFile, liveDb)
                verifyDatabase(AppDb.get(ctx))
            } catch (_: Throwable) {
                failed = true
            }
            if (!failed) {
                rollbackDir.deleteRecursively()
                staged.dir.deleteRecursively()
                return@withLock RestoreOutcome.Restored
            }

            // 3. Rollback ke snapshot asal.
            val rollbackOk = try {
                AppDb.close()
                swapDatabase(rollbackDb, liveDb)
                replacePhotos(rollbackPhotos, livePhotos)
                verifyDatabase(AppDb.get(ctx))
                true
            } catch (_: Throwable) {
                try {
                    AppDb.close()
                    AppDb.get(ctx)
                } catch (_: Throwable) {
                }
                false
            }
            rollbackDir.deleteRecursively()
            staged.dir.deleteRecursively()
            return@withLock if (rollbackOk) RestoreOutcome.FailedRolledBack else RestoreOutcome.FailedRollbackBroken
        }
    }

    private fun openExportStream(ctx: Context, uri: Uri) =
        try {
            ctx.contentResolver.openOutputStream(uri, "wt")
        } catch (_: Exception) {
            null
        } ?: ctx.contentResolver.openOutputStream(uri, "w") ?: throw IOException("output stream tiada")

    /** Salinan DB konsisten: VACUUM INTO pada API 29+, atau checkpoint penuh di API 26-28. */
    private fun snapshotDatabase(db: AppDb, dest: File) {
        dest.parentFile?.mkdirs()
        if (dest.exists() && !dest.delete()) throw IOException("tak dapat padam snapshot lama")
        val sdb = db.openHelper.writableDatabase
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            sdb.execSQL("VACUUM INTO '${dest.absolutePath.replace("'", "''")}'")
        } else {
            val cp = sdb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                if (!c.moveToFirst()) intArrayOf(-1, -1, -1) else intArrayOf(c.getInt(0), c.getInt(1), c.getInt(2))
            }
            if (cp[0] != 0 || cp[1] != cp[2]) throw IOException("checkpoint gagal")
            val live = File(sdb.path ?: throw IOException("path DB tiada"))
            live.inputStream().use { input -> dest.outputStream().use { input.copyTo(it) } }
            // Salinan masih bertanda mod WAL; tukar ke jurnal DELETE supaya fail tunggal boleh dibaca bila dipulihkan.
            val copy = SQLiteDatabase.openDatabase(dest.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
            try {
                copy.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }
            } finally {
                copy.close()
            }
            deleteSidecars(dest)
        }
        if (!dest.isFile || dest.length() == 0L) throw IOException("snapshot DB kosong")
    }

    private fun readStaged(dir: File, zipFile: File): StagedBackup {
        ZipFile(zipFile).use { zip ->
            val manifestEntry = zip.getEntry(MANIFEST_ENTRY)?.takeIf { !it.isDirectory }
                ?: throw InvalidBackupException(BackupRejection.MISSING_MANIFEST)
            val manifestText = zip.getInputStream(manifestEntry).use { readTextBounded(it, MAX_MANIFEST_BYTES) }
            val manifest = when (val check = parseAndValidateManifest(manifestText)) {
                is ManifestCheck.Ok -> check.manifest
                is ManifestCheck.Rejected -> throw InvalidBackupException(check.reason)
            }

            val dbEntry = zip.getEntry(DATABASE_ENTRY)?.takeIf { !it.isDirectory }
                ?: throw InvalidBackupException(BackupRejection.MISSING_DATABASE)
            val stagedDb = File(dir, AppDb.DB_NAME)
            zip.getInputStream(dbEntry).use { i -> stagedDb.outputStream().use { o -> i.copyTo(o) } }
            if (!validateStagedDb(stagedDb, manifest.dbVersion)) {
                throw InvalidBackupException(BackupRejection.INVALID_DATABASE)
            }

            val photosOut = File(dir, "photos").apply { mkdirs() }
            val names = mutableSetOf<String>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                if (entry.name == MANIFEST_ENTRY || entry.name == DATABASE_ENTRY) continue
                if (!entry.name.startsWith(PHOTOS_ENTRY_PREFIX)) continue
                val name = photoFileNameFromEntry(entry.name)
                    ?: throw InvalidBackupException(BackupRejection.BAD_ENTRY)
                if (!names.add(name)) throw InvalidBackupException(BackupRejection.BAD_ENTRY)
                val out = File(photosOut, name)
                if (out.parentFile?.canonicalFile != photosOut.canonicalFile) {
                    throw InvalidBackupException(BackupRejection.BAD_ENTRY)
                }
                zip.getInputStream(entry).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            }
            return StagedBackup(dir, manifest, stagedDb, photosOut, names.toSet())
        }
    }

    private fun readTextBounded(input: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw InvalidBackupException(BackupRejection.BAD_MANIFEST)
            out.write(buf, 0, n)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    /**
     * Sahkan fail DB yang diekstrak sebelum apa-apa data hidup disentuh.
     * Backup v7 dimigrasi pada salinan staging ini dahulu, kemudian disahkan sebagai v8.
     */
    private fun validateStagedDb(file: File, manifestDbVersion: Int): Boolean {
        if (!file.isFile || file.length() < 100) return false
        return try {
            val header = ByteArray(16)
            val n = file.inputStream().use { it.read(header) }
            if (n != 16 || String(header, Charsets.US_ASCII) != "SQLite format 3\u0000") return false
            var db: SQLiteDatabase? = null
            try {
                db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
                val actualVersion = db.version
                if (actualVersion != manifestDbVersion) return false
                if (!isSupportedBackupDbVersion(actualVersion)) return false
                if (actualVersion != SUPPORTED_DB_VERSION && !migrateStagedDb(db)) return false
                if (db.version != SUPPORTED_DB_VERSION) return false
                val quickOk = db.rawQuery("PRAGMA quick_check", null).use { c -> c.moveToFirst() && c.getString(0) == "ok" }
                val tablesOk = db.rawQuery(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN " +
                        "('cats','strays','spots','feed_events','feed_participants','health_notes','stray_vet_records')",
                    null
                ).use { c -> c.moveToFirst() && c.getInt(0) == 7 }
                quickOk && tablesOk
            } finally {
                try {
                    db?.close()
                } catch (_: Throwable) {
                }
                deleteSidecars(file)
            }
        } catch (_: Throwable) {
            false
        }
    }

    /** Jalankan migrasi 7 -> 8 pada fail staging; rollback kalau apa-apa gagal. */
    private fun migrateStagedDb(db: SQLiteDatabase): Boolean {
        if (db.version != UPGRADABLE_BACKUP_DB_VERSION) return false
        return try {
            db.setForeignKeyConstraintsEnabled(true)
            db.beginTransaction()
            try {
                MIGRATION_7_8_SQL.forEach { db.execSQL(it) }
                // Salinan v7 masih ada identity hash Room v7. Buang jadual hash pada staging
                // supaya Room mengesahkan skema v8 dan menulis identity hash baharu semasa buka.
                db.execSQL("DROP TABLE IF EXISTS room_master_table")
                db.version = SUPPORTED_DB_VERSION
                db.setTransactionSuccessful()
                true
            } finally {
                db.endTransaction()
            }
        } catch (_: Throwable) {
            false
        }
    }

    /** Tulis semula semua photoPath dalam DB backup ikut nama fail -> lokasi photos baru; tiada fail = NULL. */
    private fun rewritePhotoPaths(dbFile: File, photoNames: Set<String>, newPhotosDirPath: String) {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            db.beginTransaction()
            try {
                for ((table, cols) in PHOTO_COLUMNS) {
                    for (col in cols) {
                        val rows = ArrayList<Pair<Long, String?>>()
                        db.rawQuery("SELECT id, $col FROM $table WHERE $col IS NOT NULL", null).use { c ->
                            while (c.moveToNext()) rows.add(c.getLong(0) to c.getString(1))
                        }
                        for ((id, oldPath) in rows) {
                            val mapped = remapPhotoPath(oldPath, photoNames, newPhotosDirPath)
                            db.execSQL("UPDATE $table SET $col = ? WHERE id = ?", arrayOf<Any?>(mapped, id))
                        }
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            db.close()
        }
        deleteSidecars(dbFile)
    }

    private fun verifyDatabase(db: AppDb) {
        val sdb = db.openHelper.writableDatabase
        if (sdb.version != SUPPORTED_DB_VERSION) throw IOException("versi DB tak sepadan")
        val quickOk = sdb.query("PRAGMA quick_check").use { c -> c.moveToFirst() && c.getString(0) == "ok" }
        if (!quickOk) throw IOException("quick_check gagal")
        sdb.query("SELECT COUNT(*) FROM cats").use { c ->
            if (!c.moveToFirst()) throw IOException("query ujian gagal")
        }
        sdb.query("SELECT COUNT(*) FROM stray_vet_records").use { c ->
            if (!c.moveToFirst()) throw IOException("query ujian gagal")
        }
    }

    private fun allPhotoRefs(db: AppDb): List<String> {
        val out = mutableListOf<String>()
        val sdb = db.openHelper.readableDatabase
        for ((table, cols) in PHOTO_COLUMNS) {
            for (col in cols) {
                sdb.query("SELECT $col FROM $table WHERE $col IS NOT NULL AND TRIM($col) <> ''").use { c ->
                    while (c.moveToNext()) c.getString(0)?.let { out.add(it) }
                }
            }
        }
        return out
    }

    private fun swapDatabase(source: File, liveDb: File) {
        val dir = liveDb.parentFile ?: throw IOException("folder DB tiada")
        dir.mkdirs()
        val tmp = File(dir, "${liveDb.name}.swap.tmp")
        source.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        deleteSidecars(liveDb)
        if (!tmp.renameTo(liveDb)) {
            if (liveDb.exists() && !liveDb.delete()) throw IOException("tak dapat ganti DB lama")
            if (!tmp.renameTo(liveDb)) {
                tmp.copyTo(liveDb, overwrite = true)
                tmp.delete()
            }
        }
        deleteSidecars(liveDb)
        if (!liveDb.isFile || liveDb.length() == 0L) throw IOException("DB baharu tiada")
    }

    private fun deleteSidecars(dbFile: File) {
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
        File(dbFile.path + "-journal").delete()
    }

    private fun copyPhotos(sourceDir: File, destDir: File) {
        if (destDir.exists()) destDir.deleteRecursively()
        destDir.mkdirs()
        if (!sourceDir.exists()) return
        val files = sourceDir.listFiles()?.filter { it.isFile } ?: emptyList()
        for (f in files) {
            if (!isSafePhotoFileName(f.name)) throw IOException("nama gambar tak sah")
            f.copyTo(File(destDir, f.name), overwrite = true)
        }
    }

    private fun replacePhotos(sourceDir: File, destDir: File) = copyPhotos(sourceDir, destDir)
}

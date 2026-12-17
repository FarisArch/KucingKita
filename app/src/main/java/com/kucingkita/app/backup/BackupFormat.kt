package com.kucingkita.app.backup

import com.kucingkita.app.data.AppDb
import java.time.Instant
import java.time.ZoneId

/** Format fail backup KucingKita. Logik format tulen untuk ujian JVM; versi DB dikongsi dengan AppDb.DB_VERSION. */
const val BACKUP_APP_ID = "com.kucingkita.app"
const val BACKUP_FORMAT_VERSION = 1
const val SUPPORTED_DB_VERSION = AppDb.DB_VERSION
const val UPGRADABLE_BACKUP_DB_VERSION = SUPPORTED_DB_VERSION - 1

/** Backup versi semasa diterima terus; versi sebelumnya dimigrasi pada salinan staging dahulu. */
fun isSupportedBackupDbVersion(dbVersion: Int, currentDbVersion: Int = SUPPORTED_DB_VERSION): Boolean =
    dbVersion == currentDbVersion || dbVersion == currentDbVersion - 1

const val MANIFEST_ENTRY = "manifest.json"
const val DATABASE_ENTRY = "database/kucingkita.db"
const val PHOTOS_ENTRY_PREFIX = "photos/"

data class BackupManifest(
    val appId: String = BACKUP_APP_ID,
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val dbVersion: Int = SUPPORTED_DB_VERSION,
    val createdAtMillis: Long,
)

enum class BackupRejection {
    BAD_ZIP,
    MISSING_MANIFEST,
    BAD_MANIFEST,
    WRONG_APP,
    UNSUPPORTED_FORMAT,
    UNSUPPORTED_DB_VERSION,
    MISSING_DATABASE,
    INVALID_DATABASE,
    BAD_ENTRY,
    IO_ERROR,
}

sealed interface ManifestCheck {
    data class Ok(val manifest: BackupManifest) : ManifestCheck
    data class Rejected(val reason: BackupRejection) : ManifestCheck
}

/** Semak manifest yang sudah di-parse; app, format dan versi DB mesti sepadan atau versi sebelumnya. */
fun validateManifest(
    manifest: BackupManifest?,
    expectedAppId: String = BACKUP_APP_ID,
    expectedFormat: Int = BACKUP_FORMAT_VERSION,
    currentDbVersion: Int = SUPPORTED_DB_VERSION,
): ManifestCheck {
    if (manifest == null) return ManifestCheck.Rejected(BackupRejection.BAD_MANIFEST)
    if (manifest.appId != expectedAppId) return ManifestCheck.Rejected(BackupRejection.WRONG_APP)
    if (manifest.formatVersion != expectedFormat) return ManifestCheck.Rejected(BackupRejection.UNSUPPORTED_FORMAT)
    if (!isSupportedBackupDbVersion(manifest.dbVersion, currentDbVersion)) {
        return ManifestCheck.Rejected(BackupRejection.UNSUPPORTED_DB_VERSION)
    }
    return ManifestCheck.Ok(manifest)
}

/** Parse teks manifest JSON kemudian sahkan. Teks null/rosak ditolak sebagai BAD_MANIFEST. */
fun parseAndValidateManifest(text: String?): ManifestCheck {
    val manifest = text?.let { BackupManifestCodec.decode(it) }
        ?: return ManifestCheck.Rejected(BackupRejection.BAD_MANIFEST)
    return validateManifest(manifest)
}

object BackupManifestCodec {
    fun encode(manifest: BackupManifest): String =
        "{\"appId\":${jsonString(manifest.appId)}," +
            "\"formatVersion\":${manifest.formatVersion}," +
            "\"dbVersion\":${manifest.dbVersion}," +
            "\"createdAtMillis\":${manifest.createdAtMillis}}"

    fun decode(text: String): BackupManifest? = try {
        ManifestReader(text).read()
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder("\"")
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c < ' ') sb.append("\\u").append(c.code.toString(16).padStart(4, '0')) else sb.append(c)
            }
        }
        return sb.append('"').toString()
    }
}

/** Pembaca JSON kecil untuk manifest rata (string + integer) tanpa bergantung pada org.json. */
private class ManifestReader(private val s: String) {
    private var i = 0

    private fun ws() {
        while (i < s.length && s[i].isWhitespace()) i++
    }

    private fun expect(c: Char) {
        ws()
        if (i >= s.length || s[i] != c) fail()
        i++
    }

    private fun string(): String {
        ws()
        expect('"')
        val sb = StringBuilder()
        while (i < s.length) {
            val c = s[i++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (i >= s.length) fail()
                    when (val e = s[i++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (i + 4 > s.length) fail()
                            val code = s.substring(i, i + 4).toIntOrNull(16) ?: fail()
                            sb.append(code.toChar())
                            i += 4
                        }
                        else -> fail()
                    }
                }
                else -> {
                    if (c < ' ') fail()
                    sb.append(c)
                }
            }
        }
        fail()
    }

    private fun integer(): Long {
        ws()
        val start = i
        if (i < s.length && s[i] == '-') i++
        val digitsStart = i
        while (i < s.length && s[i].isDigit()) i++
        if (i == digitsStart) fail()
        val raw = s.substring(start, i)
        return raw.toLongOrNull() ?: fail()
    }

    fun read(): BackupManifest {
        expect('{')
        val values = mutableMapOf<String, Any>()
        ws()
        if (i < s.length && s[i] == '}') fail()
        while (true) {
            val key = string()
            expect(':')
            ws()
            if (i >= s.length) fail()
            val value: Any = if (s[i] == '"') string() else integer()
            if (values.put(key, value) != null) fail()
            ws()
            if (i < s.length && s[i] == ',') {
                i++
                continue
            }
            expect('}')
            break
        }
        ws()
        if (i != s.length) fail()
        val appId = values["appId"] as? String ?: fail()
        val formatVersion = (values["formatVersion"] as? Long)
            ?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt() ?: fail()
        val dbVersion = (values["dbVersion"] as? Long)
            ?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt() ?: fail()
        val createdAt = values["createdAtMillis"] as? Long ?: fail()
        return BackupManifest(appId, formatVersion, dbVersion, createdAt)
    }

    private fun fail(): Nothing = throw IllegalArgumentException("manifest tidak sah")
}

/** Nama fail gambar mesti nama rata yang selamat (tiada pemisah folder atau traversal). */
fun isSafePhotoFileName(name: String): Boolean =
    name.isNotBlank() && name != "." && name != ".." &&
        !name.contains('/') && !name.contains('\\') && !name.contains('\u0000')

fun photoEntryName(fileName: String): String = PHOTOS_ENTRY_PREFIX + fileName

/** Pulangkan nama fail gambar daripada entri zip `photos/<nama>`, atau null kalau bukan entri gambar sah. */
fun photoFileNameFromEntry(entry: String): String? {
    if (!entry.startsWith(PHOTOS_ENTRY_PREFIX)) return null
    val name = entry.removePrefix(PHOTOS_ENTRY_PREFIX)
    return name.takeIf { isSafePhotoFileName(it) }
}

/** Ambil nama fail (basename) daripada path lama yang disimpan dalam DB; null kalau kosong/tak selamat. */
fun photoFileNameFromPath(path: String?): String? {
    val p = path?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val name = p.substringAfterLast('/').substringAfterLast('\\')
    return name.takeIf { isSafePhotoFileName(it) }
}

/**
 * Peta semula photoPath lama ke lokasi photos baru dalam app (ikut nama fail).
 * Gambar yang tiada dalam backup dipulangkan null supaya UI tunjuk avatar kosong, bukan path rosak.
 */
fun remapPhotoPath(oldPath: String?, restoredPhotoNames: Set<String>, newPhotosDirPath: String): String? {
    val name = photoFileNameFromPath(oldPath) ?: return null
    if (name !in restoredPhotoNames) return null
    val dir = newPhotosDirPath.trimEnd('/', '\\')
    return "$dir/$name"
}

/** Susunan entri zip yang dijana app: manifest, DB, kemudian gambar mengikut nama (tersusun). */
fun zipLayout(photoNames: Collection<String>): List<String> =
    listOf(MANIFEST_ENTRY, DATABASE_ENTRY) + photoNames.sorted().map(::photoEntryName)

fun suggestedBackupFileName(createdAtMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val date = Instant.ofEpochMilli(createdAtMillis).atZone(zone).toLocalDate()
    return "KucingKita-backup-$date.zip"
}

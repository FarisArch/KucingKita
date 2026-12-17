package com.kucingkita.app.data

const val LEGACY_STRAY_VET_PREFIX = "[Vet]"
const val DEFAULT_STRAY_VET_TITLE = "Rekod vet"

/**
 * Tajuk untuk nota kesihatan lama yang disimpan sebagai rekod vet dengan awalan "[Vet] ".
 * Pulangkan null untuk nota kesihatan biasa. Awalan kosong atau ruang tambahan jatuh ke "Rekod vet".
 */
fun parseLegacyStrayVetTitle(note: String): String? {
    val body = when {
        note == LEGACY_STRAY_VET_PREFIX -> ""
        note.startsWith("$LEGACY_STRAY_VET_PREFIX ") -> note.removePrefix("$LEGACY_STRAY_VET_PREFIX ")
        else -> return null
    }
    return body.trim().ifEmpty { DEFAULT_STRAY_VET_TITLE }
}

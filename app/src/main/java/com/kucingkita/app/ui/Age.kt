package com.kucingkita.app.ui

/** Anggaran umur kucing jalanan. 0 tahun 0 bulan bermaksud "Tak pasti". */
data class EstimatedAge(val years: Int, val months: Int) {
    val isUnknown: Boolean get() = years == 0 && months == 0
}

private val yearsRegex = Regex("""(\d+)\s*tahun""", RegexOption.IGNORE_CASE)
private val monthsRegex = Regex("""(\d+)\s*bulan""", RegexOption.IGNORE_CASE)
private val rangeRegex = Regex("""\d+\s*[-–—]\s*\d+""")

/**
 * Baca teks paparan lama (cth. "4 tahun 10 bulan") ke dalam dua dropdown.
 * Teks kosong atau format yang tak boleh dibaca (cth. "2-3 tahun") jadi Tak pasti.
 */
fun parseEstimatedAge(text: String): EstimatedAge {
    if (text.isBlank() || rangeRegex.containsMatchIn(text)) return EstimatedAge(0, 0)
    val years = yearsRegex.find(text)?.groupValues?.get(1)?.toIntOrNull()
    val months = monthsRegex.find(text)?.groupValues?.get(1)?.toIntOrNull()
    if (years == null && months == null) return EstimatedAge(0, 0)
    return EstimatedAge(
        years = (years ?: 0).coerceIn(0, 20),
        months = (months ?: 0).coerceIn(0, 11),
    )
}

/** Simpan semula sebagai teks paparan; bahagian sifar dibuang, 0/0 jadi kosong (Tak pasti). */
fun estimatedAgeText(years: Int, months: Int): String = when {
    years > 0 && months > 0 -> "$years tahun $months bulan"
    years > 0 -> "$years tahun"
    months > 0 -> "$months bulan"
    else -> ""
}

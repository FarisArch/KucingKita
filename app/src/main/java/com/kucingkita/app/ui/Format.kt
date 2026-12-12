package com.kucingkita.app.ui

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

private val ms = Locale("ms", "MY")
private val dateFmt = SimpleDateFormat("d MMM yyyy", ms)
private val dateTimeFmt = SimpleDateFormat("d MMM yyyy, HH:mm", ms)
private val timeFmt = SimpleDateFormat("HH:mm", ms)
fun fmtDate(ms: Long): String = dateFmt.format(Date(ms))
fun fmtDateTime(ms: Long): String = dateTimeFmt.format(Date(ms))
fun fmtTime(ms: Long): String = timeFmt.format(Date(ms))

fun toLocalDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

/** DatePicker beri tengah malam UTC; tukar jadi permulaan hari di zon masa telefon supaya tarikh tak lari. */
fun pickedToLocal(utcMillis: Long): Long =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun ageText(birthMillis: Long): String {
    val b = toLocalDate(birthMillis)
    val now = LocalDate.now()
    if (b.isAfter(now)) return "Belum lahir lagi \uD83D\uDE04"
    val p = Period.between(b, now)
    return when {
        p.years > 0 && p.months > 0 -> "${p.years} tahun ${p.months} bulan"
        p.years > 0 -> "${p.years} tahun"
        p.months > 0 -> "${p.months} bulan"
        else -> "${ChronoUnit.DAYS.between(b, now)} hari"
    }
}

/** Tarikh DatePicker (tengah malam UTC) tidak boleh selepas hari ini di zon tempatan. */
fun isTodayOrPastUtcDate(utcDateMillis: Long): Boolean =
    !toLocalDate(pickedToLocal(utcDateMillis)).isAfter(LocalDate.now())

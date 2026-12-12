package com.kucingkita.app.ui

import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.SpotLog
import java.time.Instant
import java.time.ZoneId

/**
 * Padanan paparan sahaja: log lama tiada id jadual, jadi kita padankan jam dan minit tempatan.
 * Tiada perubahan skema; ini hanya teks bantuan pada baris sejarah.
 */
fun scheduleSourceText(timeMillis: Long, schedules: List<Pair<Int, Int>>): String? {
    val t = Instant.ofEpochMilli(timeMillis).atZone(ZoneId.systemDefault()).toLocalTime()
    return schedules.firstOrNull { it.first == t.hour && it.second == t.minute }
        ?.let { "dari jadual %02d:%02d".format(it.first, it.second) }
}

/** Log air/bersih yang dijana oleh satu log makan pada masa yang sama. */
fun spotLogSourceText(log: SpotLog, feeds: List<FeedEvent>): String? =
    feeds.firstOrNull {
        it.timeMillis == log.timeMillis &&
            ((log.type == "water" && it.water) || (log.type == "clean" && it.cleaned))
    }?.let { "dari log makan ${fmtTime(it.timeMillis)}" }

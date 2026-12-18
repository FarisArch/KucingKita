package com.kucingkita.app.ui

import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.FeedSession
import com.kucingkita.app.data.StrayCat
import com.kucingkita.app.data.isSpotReminderPlaceholder
import java.time.Instant
import java.time.ZoneId

data class LocalDay(val start: Long, val endExclusive: Long, val now: Long) {
    operator fun contains(time: Long): Boolean = time >= start && time < endExclusive && time <= now
}

fun localDayAt(now: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDay {
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return LocalDay(
        date.atStartOfDay(zone).toInstant().toEpochMilli(),
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        now,
    )
}

data class DailyFeeding(
    val eatingCount: Int = 0,
    val unknownCount: Long = 0,
    val bySpot: Map<Long, FeedEvent> = emptyMap(),
    /** Kucing yang benar-benar makan (eating=true) di setiap spot pada hari itu. */
    val fedBySpot: Map<Long, Set<Long>> = emptyMap(),
)

fun dailyFeeding(sessions: List<FeedSession>, day: LocalDay): DailyFeeding {
    val eating = mutableSetOf<Long>()
    val bySpot = mutableMapOf<Long, FeedEvent>()
    val fedBySpot = mutableMapOf<Long, MutableSet<Long>>()
    var unknown = 0L
    for ((event, participants) in sessions) {
        if (event.timeMillis !in day) continue
        val fed = participants.filter { it.eating }
        eating.addAll(fed.map { it.strayId })
        unknown += event.unknownCats
        val spot = event.spotId
        if (spot != null) {
            if (fed.isNotEmpty()) fedBySpot.getOrPut(spot) { mutableSetOf() }.addAll(fed.map { it.strayId })
            if (fed.isNotEmpty() || event.unknownCats > 0) {
                val previous = bySpot[spot]
                if (previous == null || event.timeMillis > previous.timeMillis) bySpot[spot] = event
            }
        }
    }
    return DailyFeeding(eating.size, unknown, bySpot, fedBySpot.mapValues { it.value.toSet() })
}

/** Kucing yang dah makan di satu spot pada [day]; "Hadir" sahaja tidak dikira. */
fun fedCatIdsAtSpot(sessions: List<FeedSession>, spotId: Long, day: LocalDay): Set<Long> =
    dailyFeeding(sessions, day).fedBySpot[spotId].orEmpty()

/**
 * Sesi terkini untuk satu spot pada hari kalendar sebelum [today].
 * Pulangkan null kalau tiada log makan di spot itu pada hari semalam.
 */
fun yesterdaySpotSession(
    sessions: List<FeedSession>,
    spotId: Long,
    today: LocalDay,
    zone: ZoneId = ZoneId.systemDefault(),
): FeedSession? {
    val yesterday = Instant.ofEpochMilli(today.start).atZone(zone).toLocalDate().minusDays(1)
    val start = yesterday.atStartOfDay(zone).toInstant().toEpochMilli()
    val endExclusive = today.start
    return sessions
        .filter {
            it.event.spotId == spotId && it.event.timeMillis >= start && it.event.timeMillis < endExclusive &&
                !isSpotReminderPlaceholder(it.event)
        }
        .maxWithOrNull(compareBy<FeedSession> { it.event.timeMillis }.thenBy { it.event.id })
}

/** Semua susulan TNR, termasuk yang dah lewat. Yang lewat kekal kelihatan sampai ditanda selesai. */
fun tnrFollowUps(strays: List<StrayCat>, day: LocalDay): List<StrayCat> =
    strays.filter { it.tnrFollowUpMillis != null }
        .sortedBy { it.tnrFollowUpMillis }

/** Susulan yang tarikhnya sebelum hari ini. */
fun tnrFollowUpOverdue(stray: StrayCat, day: LocalDay): Boolean =
    (stray.tnrFollowUpMillis ?: Long.MAX_VALUE) < day.start

/** Teks susulan yang jujur: lewat berapa hari, atau tarikh akan datang. */
fun tnrFollowUpText(stray: StrayCat, day: LocalDay): String {
    val due = stray.tnrFollowUpMillis ?: return "Tiada susulan"
    val late = java.time.temporal.ChronoUnit.DAYS.between(toLocalDate(day.start), toLocalDate(due))
    return if (late < 0) "Lewat ${-late} hari" else "Susulan: ${fmtDate(due)}"
}

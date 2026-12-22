package com.kucingkita.app.ui

import com.kucingkita.app.data.Spot
import com.kucingkita.app.data.SpotLog
import com.kucingkita.app.data.SpotSchedule
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

const val DEFAULT_WATER_STALE_DAYS = 3
val WATER_STALE_DAY_OPTIONS = listOf(1, 3, 5, 7)

const val REASON_NOT_FED_TODAY = "Belum ada kucing makan di sini hari ni"
const val REASON_NEVER_WATERED = "Air belum pernah dicatat di sini"

data class SpotAttention(
    val spot: Spot,
    val reasons: List<String>,
)

/**
 * Sebab spot aktif perlu perhatian, daripada data sedia ada sahaja.
 * Susunan: belum makan hari ni, air basi/tak pernah dicatat, jadual lepas.
 * Spot arkib sentiasa pulangkan senarai kosong.
 */
fun spotAttentionReasons(
    spot: Spot,
    day: LocalDay,
    dailyFeeding: DailyFeeding,
    logs: List<SpotLog>,
    schedules: List<SpotSchedule>,
    waterStaleDays: Int = DEFAULT_WATER_STALE_DAYS,
    zone: ZoneId = ZoneId.systemDefault(),
): List<String> {
    if (spot.archived) return emptyList()
    val reasons = mutableListOf<String>()
    val fedToday = spot.id in dailyFeeding.bySpot
    val today = Instant.ofEpochMilli(day.now).atZone(zone).toLocalDate()

    if (!fedToday) reasons += REASON_NOT_FED_TODAY

    val lastWater = logs
        .filter { it.spotId == spot.id && it.type == "water" }
        .maxWithOrNull(compareBy<SpotLog> { it.timeMillis }.thenBy { it.id })
    if (lastWater == null) {
        reasons += REASON_NEVER_WATERED
    } else {
        val daysSinceWater = ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(lastWater.timeMillis).atZone(zone).toLocalDate(),
            today,
        )
        if (daysSinceWater >= waterStaleDays.coerceAtLeast(1)) {
            reasons += "Air tak dicatat sejak $daysSinceWater hari lalu"
        }
    }

    if (!fedToday) {
        schedules
            .filter { it.spotId == spot.id && it.enabled && it.hour in 0..23 && it.minute in 0..59 }
            .mapNotNull { schedule ->
                val scheduledAt = today.atTime(schedule.hour, schedule.minute)
                    .atZone(zone).toInstant().toEpochMilli()
                if (scheduledAt <= day.now) schedule to scheduledAt else null
            }
            .sortedWith(compareBy<Pair<SpotSchedule, Long>> { it.second }.thenBy { it.first.label }.thenBy { it.first.id })
            .forEach { (schedule, _) ->
                val time = String.format(Locale.ROOT, "%02d:%02d", schedule.hour, schedule.minute)
                reasons += "Jadual $time (${schedule.label}) dah lepas"
            }
    }
    return reasons
}

fun spotNeedsAttention(
    spot: Spot,
    day: LocalDay,
    dailyFeeding: DailyFeeding,
    logs: List<SpotLog>,
    schedules: List<SpotSchedule>,
    waterStaleDays: Int = DEFAULT_WATER_STALE_DAYS,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean = spotAttentionReasons(spot, day, dailyFeeding, logs, schedules, waterStaleDays, zone).isNotEmpty()

/** Senarai spot aktif yang perlu perhatian berserta sebabnya. */
fun spotsWithAttention(
    spots: List<Spot>,
    day: LocalDay,
    dailyFeeding: DailyFeeding,
    logs: List<SpotLog>,
    schedules: List<SpotSchedule>,
    waterStaleDays: Int = DEFAULT_WATER_STALE_DAYS,
    zone: ZoneId = ZoneId.systemDefault(),
): List<SpotAttention> = spots.mapNotNull { spot ->
    val reasons = spotAttentionReasons(spot, day, dailyFeeding, logs, schedules, waterStaleDays, zone)
    if (reasons.isEmpty()) null else SpotAttention(spot, reasons)
}

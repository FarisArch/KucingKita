package com.kucingkita.app.ui

import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.FeedParticipant
import com.kucingkita.app.data.FeedSession
import com.kucingkita.app.data.Spot
import com.kucingkita.app.data.SpotLog
import com.kucingkita.app.data.SpotSchedule
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotAttentionTest {
    private val malaysia = ZoneId.of("Asia/Kuala_Lumpur")
    private val dayMs = 86_400_000L
    private val now = Instant.parse("2026-12-18T02:00:00Z").toEpochMilli() // 18 Dec 10:00 MYT
    private val day = localDayAt(now, malaysia)
    private val spot = Spot(id = 1, name = "Kafe")

    private fun fedToday(today: LocalDay = day, eating: Boolean = true): DailyFeeding {
        val at = minOf(today.start + 3_600_000L, today.now)
        val event = FeedEvent(id = 1, timeMillis = at, spotId = spot.id)
        val session = FeedSession(event, listOf(FeedParticipant(feedId = 1, strayId = 9, eating = eating)))
        return dailyFeeding(listOf(session), today)
    }

    private fun water(timeMillis: Long, id: Long = 1, spotId: Long = spot.id) =
        SpotLog(id = id, spotId = spotId, timeMillis = timeMillis, type = "water")

    private fun schedule(hour: Int, minute: Int, label: String, enabled: Boolean = true, id: Long = 1) =
        SpotSchedule(id = id, spotId = spot.id, hour = hour, minute = minute, label = label, enabled = enabled)

    @Test fun fedTodayWithFreshWaterHasNoReasonsAndNoFlag() {
        val logs = listOf(water(now - 60_000))
        val schedules = listOf(schedule(9, 0, "Makan pagi"))
        val reasons = spotAttentionReasons(spot, day, fedToday(), logs, schedules, waterStaleDays = 3, zone = malaysia)
        assertTrue(reasons.isEmpty())
        assertFalse(spotNeedsAttention(spot, day, fedToday(), logs, schedules, waterStaleDays = 3, zone = malaysia))
        assertTrue(spotsWithAttention(listOf(spot), day, fedToday(), logs, schedules, waterStaleDays = 3, zone = malaysia).isEmpty())
    }

    @Test fun fedTodayWithStaleWaterReturnsWaterReasonOnly() {
        val logs = listOf(water(now - 3 * dayMs))
        val schedules = listOf(schedule(9, 0, "Makan pagi"))
        val reasons = spotAttentionReasons(spot, day, fedToday(), logs, schedules, waterStaleDays = 3, zone = malaysia)
        assertEquals(listOf("Air tak dicatat sejak 3 hari lalu"), reasons)
        assertTrue(spotNeedsAttention(spot, day, fedToday(), logs, schedules, waterStaleDays = 3, zone = malaysia))
    }

    @Test fun notFedTodayWithPassedScheduleReturnsFeedingThenScheduleReasons() {
        val logs = listOf(water(now - 60_000))
        val schedules = listOf(schedule(9, 0, "Makan pagi"))
        val reasons = spotAttentionReasons(spot, day, DailyFeeding(), logs, schedules, waterStaleDays = 3, zone = malaysia)
        assertEquals(
            listOf(
                REASON_NOT_FED_TODAY,
                "Jadual 09:00 (Makan pagi) dah lepas",
            ),
            reasons,
        )
        assertTrue(spotNeedsAttention(spot, day, DailyFeeding(), logs, schedules, waterStaleDays = 3, zone = malaysia))
    }

    @Test fun futureOrDisabledScheduleTodayDoesNotCreateScheduleReason() {
        val logs = listOf(water(now - 60_000))
        val schedules = listOf(
            schedule(11, 0, "Makan tengah hari", id = 1),
            schedule(8, 0, "Lama", enabled = false, id = 2),
        )
        val reasons = spotAttentionReasons(spot, day, DailyFeeding(), logs, schedules, waterStaleDays = 3, zone = malaysia)
        assertEquals(listOf(REASON_NOT_FED_TODAY), reasons)
    }

    @Test fun neverWateredSpotReportsNeverRecordedEvenWhenFedToday() {
        val logs = listOf(SpotLog(id = 1, spotId = spot.id, timeMillis = now, type = "clean"))
        val reasons = spotAttentionReasons(spot, day, fedToday(), logs, emptyList(), waterStaleDays = 3, zone = malaysia)
        assertEquals(listOf(REASON_NEVER_WATERED), reasons)

        val notFedReasons = spotAttentionReasons(spot, day, DailyFeeding(), emptyList(), emptyList(), waterStaleDays = 3, zone = malaysia)
        assertEquals(listOf(REASON_NOT_FED_TODAY, REASON_NEVER_WATERED), notFedReasons)
    }

    @Test fun waterThresholdUsesLocalCalendarDaysAndExactBoundary() {
        val twoDaysAgo = listOf(water(now - 2 * dayMs))
        val threeDaysAgo = listOf(water(now - 3 * dayMs))
        assertTrue(spotAttentionReasons(spot, day, fedToday(), twoDaysAgo, emptyList(), 3, malaysia).isEmpty())
        assertEquals(
            listOf("Air tak dicatat sejak 3 hari lalu"),
            spotAttentionReasons(spot, day, fedToday(), threeDaysAgo, emptyList(), 3, malaysia),
        )

        val justAfterMidnight = Instant.parse("2026-12-17T16:01:00Z").toEpochMilli() // 18 Dec 00:01 MYT
        val lateYesterday = Instant.parse("2026-12-17T15:59:00Z").toEpochMilli() // 17 Dec 23:59 MYT
        val newDay = localDayAt(justAfterMidnight, malaysia)
        assertEquals(
            listOf("Air tak dicatat sejak 1 hari lalu"),
            spotAttentionReasons(spot, newDay, fedToday(newDay), listOf(water(lateYesterday)), emptyList(), 1, malaysia),
        )
    }

    @Test fun thresholdSettingControlsStaleWaterImmediately() {
        assertEquals(3, DEFAULT_WATER_STALE_DAYS)
        assertEquals(listOf(1, 3, 5, 7), WATER_STALE_DAY_OPTIONS)
        val logs = listOf(water(now - 2 * dayMs))
        assertTrue(spotAttentionReasons(spot, day, fedToday(), logs, emptyList(), 3, malaysia).isEmpty())
        assertEquals(
            listOf("Air tak dicatat sejak 2 hari lalu"),
            spotAttentionReasons(spot, day, fedToday(), logs, emptyList(), 1, malaysia),
        )
    }

    @Test fun reasonOrderIsFeedingWaterThenPassedSchedulesSortedByTime() {
        val logs = listOf(water(now - 3 * dayMs))
        val schedules = listOf(
            schedule(9, 30, "Makan pagi", id = 2),
            schedule(11, 0, "Tengah hari", id = 3),
            schedule(7, 0, "Lama", enabled = false, id = 4),
            schedule(8, 0, "Sarapan", id = 1),
        )
        val reasons = spotAttentionReasons(spot, day, DailyFeeding(), logs, schedules, waterStaleDays = 3, zone = malaysia)
        assertEquals(
            listOf(
                REASON_NOT_FED_TODAY,
                "Air tak dicatat sejak 3 hari lalu",
                "Jadual 08:00 (Sarapan) dah lepas",
                "Jadual 09:30 (Makan pagi) dah lepas",
            ),
            reasons,
        )
    }

    @Test fun archivedSpotIsNeverFlaggedEvenWithMissedScheduleAndStaleWater() {
        val archived = spot.copy(archived = true)
        val logs = listOf(water(now - 30 * dayMs))
        val schedules = listOf(schedule(8, 0, "Sarapan"))
        assertTrue(spotAttentionReasons(archived, day, DailyFeeding(), logs, schedules, 3, malaysia).isEmpty())
        assertFalse(spotNeedsAttention(archived, day, DailyFeeding(), logs, schedules, 3, malaysia))
        assertTrue(spotsWithAttention(listOf(archived), day, DailyFeeding(), logs, schedules, 3, malaysia).isEmpty())
    }

    @Test fun hadirOnlySessionDoesNotCountAsFedToday() {
        val hadirOnly = fedToday(eating = false)
        assertTrue(hadirOnly.bySpot.isEmpty())
        val reasons = spotAttentionReasons(
            spot, day, hadirOnly, listOf(water(now - 60_000)),
            listOf(schedule(9, 0, "Makan pagi")), 3, malaysia,
        )
        assertEquals(listOf(REASON_NOT_FED_TODAY, "Jadual 09:00 (Makan pagi) dah lepas"), reasons)
    }
}

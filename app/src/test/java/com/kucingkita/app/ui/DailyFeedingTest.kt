package com.kucingkita.app.ui

import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.FeedParticipant
import com.kucingkita.app.data.FeedSession
import com.kucingkita.app.data.StrayCat
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyFeedingTest {
    private val malaysia = ZoneId.of("Asia/Kuala_Lumpur")
    private val midnight = Instant.parse("2026-11-27T16:00:00Z").toEpochMilli()

    @Test fun midnightStartsNewLocalDay() {
        val yesterday = localDayAt(midnight - 1, malaysia)
        val today = localDayAt(midnight, malaysia)
        assertEquals(midnight, yesterday.endExclusive)
        assertEquals(midnight, today.start)
        assertFalse(midnight in yesterday)
        assertFalse((midnight - 1) in today)
        assertTrue(midnight in today)
        assertFalse((midnight + 1) in today)
        val meal = session(1, midnight - 1, 1, 0, 1L to true)
        assertEquals(1, dailyFeeding(listOf(meal), yesterday).eatingCount)
        assertEquals(0, dailyFeeding(listOf(meal), today).eatingCount)
    }

    @Test fun localCalendarDayMayBeShorterThan24Hours() {
        val zone = ZoneId.of("America/New_York")
        val day = localDayAt(Instant.parse("2026-03-08T12:00:00Z").toEpochMilli(), zone)
        assertEquals(23 * 3_600_000L, day.endExclusive - day.start)
    }

    @Test fun countsUniqueEatersExcludesFutureAndPresentOnly() {
        val day = localDayAt(midnight + 20, malaysia)
        val first = session(1, midnight, 1, 2, 1L to true, 2L to false)
        val repeat = session(2, midnight + 1, 1, 0, 1L to true)
        val present = session(3, midnight + 2, 2, 0, 3L to false)
        val unknown = session(4, midnight + 3, 3, 1)
        val future = session(5, midnight + 21, 4, 5, 4L to true)
        val result = dailyFeeding(listOf(repeat, first, present, unknown, future), day)
        assertEquals(1, result.eatingCount)
        assertEquals(3L, result.unknownCount)
        assertEquals(mapOf(1L to repeat.event, 3L to unknown.event), result.bySpot)
    }

    @Test fun tnrFollowUpsKeepOverdueVisibleAndSorted() {
        val day = localDayAt(midnight + 20, malaysia)
        val dayMs = 86_400_000L
        val past = StrayCat(id = 1, name = "A", tnrFollowUpMillis = midnight - 3 * dayMs)
        val today = StrayCat(id = 2, name = "B", tnrFollowUpMillis = midnight + 1)
        val future = StrayCat(id = 3, name = "C", tnrFollowUpMillis = midnight + 5 * dayMs)
        val none = StrayCat(id = 4, name = "D")
        val list = tnrFollowUps(listOf(today, future, past, none), day)
        assertEquals(listOf(1L, 2L, 3L), list.map { it.id })
        assertTrue(tnrFollowUpOverdue(past, day))
        assertFalse(tnrFollowUpOverdue(today, day))
        assertEquals("Lewat 3 hari", tnrFollowUpText(past, day))
        assertEquals("Susulan: ${fmtDate(midnight + 5 * dayMs)}", tnrFollowUpText(future, day))
        assertEquals("Tiada susulan", tnrFollowUpText(none, day))
    }

    private fun session(
        id: Long, time: Long, spot: Long, unknown: Int, vararg cats: Pair<Long, Boolean>,
    ) = FeedSession(
        FeedEvent(id = id, timeMillis = time, spotId = spot, unknownCats = unknown),
        cats.map { (cat, ate) -> FeedParticipant(feedId = id, strayId = cat, eating = ate) },
    )
}

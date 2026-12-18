package com.kucingkita.app.ui

import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.FeedParticipant
import com.kucingkita.app.data.FeedSession
import com.kucingkita.app.data.SPOT_REMINDER_NO_FOOD_LABEL
import com.kucingkita.app.data.isSpotReminderPlaceholder
import com.kucingkita.app.data.spotFeedEventForReminder
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotFeedingTest {
    private val malaysia = ZoneId.of("Asia/Kuala_Lumpur")
    private val midnight = Instant.parse("2026-11-27T16:00:00Z").toEpochMilli()
    private val dayMs = 86_400_000L

    @Test fun fedCatsAtSpotCountOnlyEatingAtThatSpot() {
        val day = localDayAt(midnight + 1_000, malaysia)
        val spotOne = session(1, midnight + 10, 1, 2, 10L to true, 11L to false)
        val spotTwo = session(2, midnight + 20, 2, 0, 20L to true)
        val presentOnly = session(3, midnight + 30, 1, 5, 12L to false)
        val sessions = listOf(spotOne, spotTwo, presentOnly)

        assertEquals(setOf(10L), fedCatIdsAtSpot(sessions, 1, day))
        assertEquals(setOf(20L), fedCatIdsAtSpot(sessions, 2, day))
        assertEquals(emptySet<Long>(), fedCatIdsAtSpot(sessions, 3, day))
        assertEquals(mapOf(1L to setOf(10L), 2L to setOf(20L)), dailyFeeding(sessions, day).fedBySpot)
    }

    @Test fun fedCatsAtSpotRespectLocalMidnightAndIgnoreFuture() {
        val day = localDayAt(midnight + 10, malaysia)
        val justBeforeMidnight = session(1, midnight - 1, 1, 0, 10L to true)
        val atMidnight = session(2, midnight, 1, 0, 11L to true)
        val futureToday = session(3, midnight + 11, 1, 0, 12L to true)
        val sessions = listOf(justBeforeMidnight, atMidnight, futureToday)

        assertEquals(setOf(11L), fedCatIdsAtSpot(sessions, 1, day))
        assertEquals(setOf(11L), dailyFeeding(sessions, day).fedBySpot[1])

        val yesterday = localDayAt(midnight - 1, malaysia)
        assertEquals(setOf(10L), fedCatIdsAtSpot(sessions, 1, yesterday))
    }

    @Test fun fedCatsAtSpotStayFedAcrossLaterPresentOnlyEvent() {
        val day = localDayAt(midnight + 1_000, malaysia)
        val morning = session(1, midnight + 10, 1, 0, 1L to true, 2L to false)
        val evening = session(2, midnight + 20, 1, 0, 1L to false, 2L to false)

        assertEquals(setOf(1L), fedCatIdsAtSpot(listOf(morning, evening), 1, day))
        assertEquals(emptySet<Long>(), fedCatIdsAtSpot(listOf(evening), 1, day))
    }

    @Test fun yesterdaySpotSessionPicksLatestEventFromPreviousLocalDay() {
        val day = localDayAt(midnight + 20, malaysia)
        val yesterdayStart = midnight - dayMs
        val twoDaysAgo = session(1, yesterdayStart - 1, 1, 0, 10L to true)
        val yesterdayEarly = session(2, yesterdayStart, 1, 0, 11L to true)
        val yesterdayLate = session(3, midnight - 10, 1, 2, 12L to false)
        val otherSpot = session(4, midnight - 5, 2, 0, 20L to true)
        val today = session(5, midnight, 1, 0, 13L to true)

        val result = yesterdaySpotSession(
            listOf(twoDaysAgo, yesterdayEarly, yesterdayLate, otherSpot, today), 1, day, malaysia,
        )
        assertEquals(yesterdayLate.event, result?.event)
        assertEquals(listOf(12L to false), result?.participants?.map { it.strayId to it.eating })
    }

    @Test fun yesterdaySpotSessionTieBreaksByHigherEventIdAndReturnsNullWhenAbsent() {
        val day = localDayAt(midnight + 20, malaysia)
        val first = session(7, midnight - 20, 1, 0, 1L to true)
        val second = session(8, midnight - 20, 1, 0, 2L to true)

        assertEquals(second.event, yesterdaySpotSession(listOf(first, second), 1, day, malaysia)?.event)
        assertNull(yesterdaySpotSession(listOf(session(9, midnight, 1, 0, 1L to true)), 1, day, malaysia))
        assertNull(yesterdaySpotSession(listOf(first), 2, day, malaysia))
    }

    @Test fun yesterdaySpotSessionUsesPreviousCalendarDayAcrossDstChange() {
        val zone = ZoneId.of("America/New_York")
        val today = localDayAt(Instant.parse("2026-03-09T12:00:00Z").toEpochMilli(), zone)
        val beforeYesterday = session(1, Instant.parse("2026-03-08T04:59:59Z").toEpochMilli(), 1, 0, 1L to true)
        val yesterdayLate = session(2, Instant.parse("2026-03-09T03:59:59Z").toEpochMilli(), 1, 0, 2L to true)
        val todayStart = session(3, Instant.parse("2026-03-09T04:00:00Z").toEpochMilli(), 1, 0, 3L to true)

        val result = yesterdaySpotSession(listOf(beforeYesterday, yesterdayLate, todayStart), 1, today, zone)
        assertEquals(yesterdayLate.event, result?.event)
    }

    @Test fun placeholderSpotReminderDoesNotHideUsableYesterdayMealOrPrefillPlaceholders() {
        val day = localDayAt(midnight + 20, malaysia)
        val yesterdayStart = midnight - dayMs
        val detailed = FeedSession(
            FeedEvent(
                id = 1, timeMillis = yesterdayStart + 10, spotId = 1,
                foodType = "Makanan basah", quantity = "1", unit = "paket", unknownCats = 0,
            ),
            listOf(FeedParticipant(feedId = 1, strayId = 11, eating = true)),
        )
        val placeholder = FeedSession(
            spotFeedEventForReminder(1, yesterdayStart + 30).copy(id = 2),
            emptyList(),
        )
        val placeholderToday = FeedSession(
            spotFeedEventForReminder(1, midnight + 1).copy(id = 3),
            emptyList(),
        )
        assertTrue(isSpotReminderPlaceholder(placeholder.event))

        val result = yesterdaySpotSession(listOf(detailed, placeholder, placeholderToday), 1, day, malaysia)
        assertEquals(detailed, result)
        assertNotEquals(SPOT_REMINDER_NO_FOOD_LABEL, result?.event?.foodType)
        assertNull(yesterdaySpotSession(listOf(placeholder), 1, day, malaysia))
    }

    @Test fun placeholderSpotReminderDoesNotCountAsFedTodayOrInventDetails() {
        val day = localDayAt(midnight + 1_000, malaysia)
        val placeholder = FeedSession(
            spotFeedEventForReminder(1, midnight + 10).copy(id = 1),
            emptyList(),
        )
        val result = dailyFeeding(listOf(placeholder), day)
        assertEquals(0, result.eatingCount)
        assertEquals(0L, result.unknownCount)
        assertTrue(result.bySpot.isEmpty())
        assertTrue(result.fedBySpot.isEmpty())
        assertEquals(emptySet<Long>(), fedCatIdsAtSpot(listOf(placeholder), 1, day))
        assertEquals(SPOT_REMINDER_NO_FOOD_LABEL, placeholder.event.foodType)
        assertEquals("", placeholder.event.unit)
        assertEquals("", placeholder.event.quantity)
    }

    private fun session(
        id: Long, time: Long, spot: Long, unknown: Int, vararg cats: Pair<Long, Boolean>,
    ) = FeedSession(
        FeedEvent(id = id, timeMillis = time, spotId = spot, unknownCats = unknown),
        cats.map { (cat, ate) -> FeedParticipant(feedId = id, strayId = cat, eating = ate) },
    )
}

package com.kucingkita.app.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedActionLogicTest {
    private val malaysia = ZoneId.of("Asia/Kuala_Lumpur")
    private val day = 86_400_000L
    private val slot = Instant.parse("2026-12-17T00:00:00Z").toEpochMilli() // 08:00 MYT
    private val now = Instant.parse("2026-12-17T01:15:00Z").toEpochMilli() // 09:15 MYT

    private val ownedSchedule = FeedingSchedule(
        id = 1, catId = 2, hour = 8, minute = 0, label = "Sarapan", grams = 50, enabled = true,
    )
    private val cat = Cat(id = 2, name = "Comel")
    private val ownedAction = OwnedFeedAction(1, 2, 8, 0, "Sarapan", 50, slot)

    private val spotSchedule = SpotSchedule(id = 3, spotId = 4, hour = 8, minute = 0, label = "Makan pagi", enabled = true)
    private val spot = Spot(id = 4, name = "Kafe")
    private val spotAction = SpotFeedAction(3, 4, 8, 0, "Makan pagi", slot)

    @Test fun todayOccurrenceUsesLocalSlotAndTapWindow() {
        assertEquals(slot, scheduledOccurrenceForToday(8, 0, now, malaysia))
        assertTrue(isCurrentFeedOccurrence(8, 0, slot, now, malaysia))

        assertFalse(isCurrentFeedOccurrence(8, 0, slot - day, now, malaysia))
        val futureSlot = scheduledOccurrenceForToday(10, 0, now, malaysia)!!
        assertFalse(isCurrentFeedOccurrence(10, 0, futureSlot, now, malaysia))
        assertTrue(isCurrentFeedOccurrence(10, 0, futureSlot, futureSlot, malaysia))
        assertFalse(isCurrentFeedOccurrence(8, 0, slot, slot - 1, malaysia))
        assertFalse(isCurrentFeedOccurrence(8, 0, 0L, now, malaysia))

        assertNull(scheduledOccurrenceForToday(24, 0, now, malaysia))
        assertNull(scheduledOccurrenceForToday(8, 60, now, malaysia))
        assertNull(scheduledOccurrenceForToday(8, 0, 0L, malaysia))
        assertEquals(slot, scheduledOccurrenceAtOrBefore(8, 0, now, malaysia))
        val beforeNine = Instant.parse("2026-12-17T00:30:00Z").toEpochMilli() // 08:30 MYT
        assertEquals(
            Instant.parse("2026-12-16T01:00:00Z").toEpochMilli(), // yesterday 09:00 MYT
            scheduledOccurrenceAtOrBefore(9, 0, beforeNine, malaysia),
        )
    }

    @Test fun delayedAlarmCrossingMidnightKeepsOldOccurrenceAndIsStale() {
        val lateFire = Instant.parse("2026-12-17T16:01:00Z").toEpochMilli() // 18 Dec 00:01 MYT
        val previousSlot = Instant.parse("2026-12-17T15:59:00Z").toEpochMilli() // 17 Dec 23:59 MYT
        val nextSlot = Instant.parse("2026-12-18T15:59:00Z").toEpochMilli() // 18 Dec 23:59 MYT

        assertEquals(previousSlot, scheduledOccurrenceAtOrBefore(23, 59, lateFire, malaysia))
        assertEquals(previousSlot, feedOccurrenceForNotification(23, 59, null, lateFire, malaysia))
        assertEquals(previousSlot, feedOccurrenceForNotification(23, 59, previousSlot, lateFire, malaysia))
        assertFalse(isCurrentFeedOccurrence(23, 59, previousSlot, lateFire, malaysia))
        assertFalse(isCurrentFeedOccurrence(23, 59, previousSlot, nextSlot, malaysia))
        assertEquals(nextSlot, scheduledOccurrenceAtOrBefore(23, 59, nextSlot, malaysia))
        assertTrue(isCurrentFeedOccurrence(23, 59, nextSlot, nextSlot, malaysia))
    }

    @Test fun ownedActionAcceptsCurrentEnabledUnchangedScheduleAndOwner() {
        assertNull(validateOwnedFeedAction(ownedAction, ownedSchedule, cat, now, malaysia))
    }

    @Test fun ownedActionRejectsInvalidPayloadMissingOwnerAndDisabledSchedule() {
        for (bad in listOf(
            ownedAction.copy(scheduleId = 0),
            ownedAction.copy(catId = 0),
            ownedAction.copy(hour = 24),
            ownedAction.copy(minute = 60),
            ownedAction.copy(label = "  "),
            ownedAction.copy(grams = -1),
            ownedAction.copy(occurrenceMillis = 0),
        )) {
            assertEquals(FeedActionRejection.INVALID, validateOwnedFeedAction(bad, ownedSchedule, cat, now, malaysia))
        }
        assertEquals(FeedActionRejection.INVALID, validateOwnedFeedAction(ownedAction, ownedSchedule, cat, 0, malaysia))
        assertEquals(FeedActionRejection.NOT_FOUND, validateOwnedFeedAction(ownedAction, null, cat, now, malaysia))
        assertEquals(FeedActionRejection.NOT_FOUND, validateOwnedFeedAction(ownedAction, ownedSchedule, null, now, malaysia))
        assertEquals(
            FeedActionRejection.NOT_FOUND,
            validateOwnedFeedAction(ownedAction, ownedSchedule.copy(id = 99), cat, now, malaysia),
        )
        assertEquals(
            FeedActionRejection.NOT_FOUND,
            validateOwnedFeedAction(ownedAction, ownedSchedule, cat.copy(id = 99), now, malaysia),
        )
        assertEquals(
            FeedActionRejection.DISABLED,
            validateOwnedFeedAction(ownedAction, ownedSchedule.copy(enabled = false), cat, now, malaysia),
        )
    }

    @Test fun ownedActionRejectsChangedScheduleStaleOccurrenceAndReplay() {
        for (changed in listOf(
            ownedSchedule.copy(catId = 9),
            ownedSchedule.copy(hour = 9),
            ownedSchedule.copy(minute = 1),
            ownedSchedule.copy(label = "Makan malam"),
            ownedSchedule.copy(grams = 75),
            ownedSchedule.copy(grams = null),
        )) {
            val currentCat = if (changed.catId == cat.id) cat else cat.copy(id = changed.catId)
            assertEquals(
                FeedActionRejection.CHANGED,
                validateOwnedFeedAction(ownedAction, changed, currentCat, now, malaysia),
            )
        }
        assertEquals(
            FeedActionRejection.STALE,
            validateOwnedFeedAction(ownedAction.copy(occurrenceMillis = slot - day), ownedSchedule, cat, now, malaysia),
        )
        assertEquals(
            FeedActionRejection.STALE,
            validateOwnedFeedAction(ownedAction, ownedSchedule, cat, slot - 1, malaysia),
        )
        assertEquals(
            FeedActionRejection.REPLAYED,
            validateOwnedFeedAction(ownedAction, ownedSchedule, cat, now, malaysia, lastConsumedOccurrence = slot),
        )
        assertEquals(
            FeedActionRejection.REPLAYED,
            validateOwnedFeedAction(ownedAction, ownedSchedule, cat, now, malaysia, lastConsumedOccurrence = slot + 1),
        )
        assertNull(validateOwnedFeedAction(ownedAction, ownedSchedule, cat, now, malaysia, lastConsumedOccurrence = slot - 1))
    }

    @Test fun ownedLogUsesScheduleLabelAndGramsAtTapTime() {
        val current = ownedSchedule.copy(label = "Makan malam", grams = null)
        assertEquals(
            FeedingLog(catId = current.catId, timeMillis = now, food = "Makan malam", amountGrams = null),
            ownedFeedingLogForReminder(current, now),
        )
        assertEquals(
            FeedingLog(catId = current.catId, timeMillis = now, food = "Makan malam", amountGrams = 80),
            ownedFeedingLogForReminder(current.copy(grams = 80), now),
        )
    }

    @Test fun spotActionAcceptsCurrentEnabledActiveUnchangedSchedule() {
        assertNull(validateSpotFeedAction(spotAction, spotSchedule, spot, now, malaysia))
    }

    @Test fun spotActionRejectsInvalidMissingDisabledChangedArchivedStaleAndReplay() {
        for (bad in listOf(
            spotAction.copy(scheduleId = 0),
            spotAction.copy(spotId = 0),
            spotAction.copy(hour = 24),
            spotAction.copy(minute = 60),
            spotAction.copy(label = " "),
            spotAction.copy(occurrenceMillis = 0),
        )) {
            assertEquals(FeedActionRejection.INVALID, validateSpotFeedAction(bad, spotSchedule, spot, now, malaysia))
        }
        assertEquals(FeedActionRejection.INVALID, validateSpotFeedAction(spotAction, spotSchedule, spot, 0, malaysia))
        assertEquals(FeedActionRejection.NOT_FOUND, validateSpotFeedAction(spotAction, null, spot, now, malaysia))
        assertEquals(FeedActionRejection.NOT_FOUND, validateSpotFeedAction(spotAction, spotSchedule, null, now, malaysia))
        assertEquals(
            FeedActionRejection.NOT_FOUND,
            validateSpotFeedAction(spotAction, spotSchedule.copy(id = 99), spot, now, malaysia),
        )
        assertEquals(
            FeedActionRejection.NOT_FOUND,
            validateSpotFeedAction(spotAction, spotSchedule, spot.copy(id = 99), now, malaysia),
        )
        assertEquals(
            FeedActionRejection.DISABLED,
            validateSpotFeedAction(spotAction, spotSchedule.copy(enabled = false), spot, now, malaysia),
        )
        for (changed in listOf(
            spotSchedule.copy(spotId = 9),
            spotSchedule.copy(hour = 9),
            spotSchedule.copy(minute = 1),
            spotSchedule.copy(label = "Makan malam"),
        )) {
            val currentSpot = if (changed.spotId == spot.id) spot else spot.copy(id = changed.spotId)
            assertEquals(
                FeedActionRejection.CHANGED,
                validateSpotFeedAction(spotAction, changed, currentSpot, now, malaysia),
            )
        }
        assertEquals(
            FeedActionRejection.ARCHIVED,
            validateSpotFeedAction(spotAction, spotSchedule, spot.copy(archived = true), now, malaysia),
        )
        assertEquals(
            FeedActionRejection.STALE,
            validateSpotFeedAction(spotAction.copy(occurrenceMillis = slot - day), spotSchedule, spot, now, malaysia),
        )
        assertEquals(
            FeedActionRejection.REPLAYED,
            validateSpotFeedAction(spotAction, spotSchedule, spot, now, malaysia, lastConsumedOccurrence = slot),
        )
    }

    @Test fun spotEventUsesNeutralNoFoodLabelWithEmptyAmountAndNoParticipantsOrCareLogs() {
        val event = spotFeedEventForReminder(spot.id, now)
        assertEquals(
            FeedEvent(
                timeMillis = now,
                spotId = spot.id,
                foodType = SPOT_REMINDER_NO_FOOD_LABEL,
                quantity = "",
                unit = "",
            ),
            event,
        )
        assertEquals(0L, event.id)
        assertEquals("Jenis makanan tak dicatat", event.foodType)
        assertEquals(SPOT_REMINDER_NO_FOOD_LABEL, event.foodType)
        assertEquals("", event.quantity)
        assertEquals("", event.unit)
        assertEquals(0, event.unknownCats)
        assertFalse(event.water)
        assertFalse(event.cleaned)
        assertNull(event.photoPath)
        assertEquals("", event.note)
        assertTrue(isSpotReminderPlaceholder(event))
        assertFalse(isSpotReminderPlaceholder(FeedEvent(timeMillis = now, spotId = spot.id)))
    }

    @Test fun actionIntentsNotificationIdsAndLedgerKeysAreDistinct() {
        assertEquals(1_000_005, ownedFeedNotificationId(5))
        assertEquals(2_000_005, spotFeedNotificationId(5))
        assertEquals(600_005, feedActionRequestCode(FeedActionKind.OWNED, 5))
        assertEquals(700_005, feedActionRequestCode(FeedActionKind.SPOT, 5))
        assertNotEquals(feedActionRequestCode(FeedActionKind.OWNED, 5), feedActionRequestCode(FeedActionKind.SPOT, 5))
        assertNotEquals(feedActionRequestCode(FeedActionKind.OWNED, 5), feedActionRequestCode(FeedActionKind.OWNED, 6))
        assertEquals("com.kucingkita.app.action.OWNED_FEED_DONE", feedActionIntentAction(FeedActionKind.OWNED))
        assertEquals("com.kucingkita.app.action.SPOT_FEED_DONE", feedActionIntentAction(FeedActionKind.SPOT))
        assertNotEquals(feedActionIntentAction(FeedActionKind.OWNED), feedActionIntentAction(FeedActionKind.SPOT))
        assertEquals("kucingkita://feed-action/owned/5/1000", feedActionTokenUri(FeedActionKind.OWNED, 5, 1000))
        assertEquals("kucingkita://feed-action/spot/5/1000", feedActionTokenUri(FeedActionKind.SPOT, 5, 1000))
        assertEquals(
            feedActionTokenUri(FeedActionKind.OWNED, 5, 1000),
            feedActionTokenUri(FeedActionKind.OWNED, 5, 1000),
        )
        assertNotEquals(
            feedActionTokenUri(FeedActionKind.OWNED, 5, 1000),
            feedActionTokenUri(FeedActionKind.OWNED, 5, 1001),
        )
        assertNotEquals(
            feedActionTokenUri(FeedActionKind.OWNED, 5, 1000),
            feedActionTokenUri(FeedActionKind.OWNED, 6, 1000),
        )
        assertNotEquals(
            feedActionTokenUri(FeedActionKind.OWNED, 5, 1000),
            feedActionTokenUri(FeedActionKind.SPOT, 5, 1000),
        )
        assertNotEquals(feedActionLedgerKey(ownedAction), feedActionLedgerKey(spotAction))
        assertNotEquals(feedActionLedgerKey(ownedAction), feedActionLedgerKey(ownedAction.copy(scheduleId = 9)))
        assertEquals("owned:1", feedActionLedgerKey(ownedAction))
        assertEquals("spot:3", feedActionLedgerKey(spotAction))
    }

    @Test fun replayGuardIsPerReminderAndAllowsNextOccurrence() {
        assertFalse(isFeedActionReplay(slot, null))
        assertFalse(isFeedActionReplay(slot, slot - 1))
        assertTrue(isFeedActionReplay(slot, slot))
        assertTrue(isFeedActionReplay(slot, slot + 1))
        assertFalse(isFeedActionReplay(slot + day, slot))
    }
}

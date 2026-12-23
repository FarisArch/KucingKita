package com.kucingkita.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedSightingsTest {
    private val feedTime = 1_798_000_000_000L

    @Test fun everyParticipantIncludingHadirAndMakanGetsOneSighting() {
        val event = FeedEvent(id = 5, timeMillis = feedTime, spotId = 3)
        val participants = listOf(
            FeedParticipant(feedId = 5, strayId = 11, eating = false),
            FeedParticipant(feedId = 5, strayId = 12, eating = true),
        )

        val rows = sightingsForFeed(event, participants, "Spot Mawar")

        assertEquals(participants.size, rows.size)
        assertEquals(listOf(11L, 12L), rows.map { it.strayId })
    }

    @Test fun spotModeCopiesTimeAndSpotNameWithoutGpsPhotoOrInferredDetails() {
        val event = FeedEvent(id = 5, timeMillis = feedTime, spotId = 3, photoPath = "/photos/feed.jpg")
        val participant = FeedParticipant(feedId = 5, strayId = 11, eating = false)

        val sighting = sightingsForFeed(event, listOf(participant), "Spot Mawar").single()

        assertEquals(0L, sighting.id)
        assertEquals(11L, sighting.strayId)
        assertEquals(feedTime, sighting.timeMillis)
        assertEquals(3L, sighting.spotId)
        assertEquals("Spot Mawar", sighting.place)
        assertEquals("Dari log bagi makan", sighting.note)
        assertEquals(FEED_SIGHTING_NOTE, sighting.note)
        assertNull(sighting.lat)
        assertNull(sighting.lon)
        assertNull(sighting.accuracy)
        assertNull(sighting.locationSource)
        assertNull(sighting.photoPath)
        assertEquals("", sighting.appetite)
        assertEquals("", sighting.behaviour)
        assertEquals("", sighting.health)
    }

    @Test fun missingSpotUsesBlankPlace() {
        val event = FeedEvent(timeMillis = feedTime, spotId = 8)

        val sighting = sightingsForFeed(
            event,
            listOf(FeedParticipant(feedId = 0, strayId = 1, eating = true)),
            null,
        ).single()

        assertEquals(8L, sighting.spotId)
        assertEquals("", sighting.place)
        assertEquals(feedTime, sighting.timeMillis)
    }

    @Test fun individualModeIgnoresSpotNameAndHasNullSpotId() {
        val event = FeedEvent(timeMillis = feedTime, spotId = null, photoPath = "/photos/feed.jpg")

        val sighting = sightingsForFeed(
            event,
            listOf(FeedParticipant(feedId = 0, strayId = 7, eating = true)),
            "Nama tak sepatutnya",
        ).single()

        assertNull(sighting.spotId)
        assertEquals("", sighting.place)
        assertNull(sighting.lat)
        assertNull(sighting.lon)
        assertNull(sighting.accuracy)
        assertNull(sighting.locationSource)
        assertNull(sighting.photoPath)
    }

    @Test fun noParticipantsProducesNoSightings() {
        val event = FeedEvent(timeMillis = feedTime, spotId = 3)

        assertTrue(sightingsForFeed(event, emptyList(), "Spot Mawar").isEmpty())
    }
}

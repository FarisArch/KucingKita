package com.kucingkita.app.data

/** Provenance note on sighting rows created from a feeding log. */
const val FEED_SIGHTING_NOTE = "Dari log bagi makan"

/**
 * One no-GPS sighting per feed participant, at the logged feed time.
 * Both Hadir (eating=false) and Makan (eating=true) mean the cat was seen.
 * [spotName] comes from the spot lookup in the same save transaction; individual logs use "".
 */
fun sightingsForFeed(
    event: FeedEvent,
    participants: List<FeedParticipant>,
    spotName: String?,
): List<Sighting> {
    val place = if (event.spotId != null) spotName.orEmpty() else ""
    return participants.map { participant ->
        Sighting(
            strayId = participant.strayId,
            timeMillis = event.timeMillis,
            place = place,
            note = FEED_SIGHTING_NOTE,
            lat = null,
            lon = null,
            accuracy = null,
            spotId = event.spotId,
            photoPath = null,
            appetite = "",
            behaviour = "",
            health = "",
            locationSource = null,
        )
    }
}

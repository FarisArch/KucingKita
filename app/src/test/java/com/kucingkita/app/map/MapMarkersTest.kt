package com.kucingkita.app.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapMarkersTest {

    @Test
    fun emptyPointsProduceEmptyFeatureCollection() {
        assertEquals("""{"type":"FeatureCollection","features":[]}""", markerFeatureCollectionJson(emptyList()))
    }

    @Test
    fun pointProducesGeoJsonFeatureWithLonLatOrderAndMarkerKey() {
        val point = KkPoint(3.13939, 101.68669, "Masjid Jamek", KkPoint.Kind.SPOT, 42)
        val json = markerFeatureCollectionJson(listOf(point))
        assertEquals(
            """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"markerKey":"kucingkita:SPOT:42"},"geometry":{"type":"Point","coordinates":[101.68669,3.13939]}}]}""",
            json,
        )
    }

    @Test
    fun multiplePointsProduceMultipleFeaturesInOrder() {
        val spot = KkPoint(3.1, 101.6, "Spot", KkPoint.Kind.SPOT, 1)
        val sighting = KkPoint(3.2, 101.7, "Sighting", KkPoint.Kind.SIGHTING, 2)
        val json = markerFeatureCollectionJson(listOf(spot, sighting))
        assertTrue(json.startsWith("""{"type":"FeatureCollection","features":["""))
        assertTrue(json.contains("""{"markerKey":"kucingkita:SPOT:1"}"""))
        assertTrue(json.contains("""{"markerKey":"kucingkita:SIGHTING:2"}"""))
        assertTrue(json.contains("""[101.6,3.1]"""))
        assertTrue(json.contains("""[101.7,3.2]"""))
        assertEquals(2, Regex("\"type\":\"Feature\"").findAll(json).count())
    }

    @Test
    fun tapMapsMarkerKeyBackToMatchingPointKindAndId() {
        val spot = KkPoint(3.1, 101.6, "Spot", KkPoint.Kind.SPOT, 7)
        val sightingSameId = KkPoint(3.2, 101.7, "Sighting", KkPoint.Kind.SIGHTING, 7)
        val points = listOf(spot, sightingSameId)

        assertEquals(spot, markerPointForTap(points, "kucingkita:SPOT:7"))
        assertEquals(sightingSameId, markerPointForTap(points, "kucingkita:SIGHTING:7"))
        assertNull(markerPointForTap(points, "kucingkita:SPOT:8"))
        assertNull(markerPointForTap(points, null))
        assertNull(markerPointForTap(points, ""))
        assertNull(markerPointForTap(emptyList(), "kucingkita:SPOT:7"))
    }

    @Test
    fun coldLoadBudgetIsThirtySeconds() {
        assertEquals(30_000L, MAP_LOAD_TIMEOUT_MS)
    }
}

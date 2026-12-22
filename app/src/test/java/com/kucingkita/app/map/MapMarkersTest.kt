package com.kucingkita.app.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Point

class MapMarkersTest {

    private val masjid = KkPoint(3.13903, 101.68687, "Masjid Jamek", KkPoint.Kind.SPOT, 1)
    private val pasar = KkPoint(3.14460, 101.69200, "Pasar Seni", KkPoint.Kind.SPOT, 2)

    @Test
    fun emptyPointsProduceEmptyFeatureCollection() {
        assertEquals("""{"type":"FeatureCollection","features":[]}""", markerFeatureCollectionJson(emptyList()))
        assertEquals(0, markerFeatureCollection(emptyList()).features()?.size ?: 0)
    }

    @Test
    fun pointProducesGeoJsonFeatureWithExplicitIdLonLatOrderAndMarkerKey() {
        val point = KkPoint(3.13939, 101.68669, "Masjid Jamek", KkPoint.Kind.SPOT, 42)
        val json = markerFeatureCollectionJson(listOf(point))
        assertEquals(
            """{"type":"FeatureCollection","features":[{"type":"Feature","id":"kucingkita:SPOT:42","properties":{"markerKey":"kucingkita:SPOT:42"},"geometry":{"type":"Point","coordinates":[101.68669,3.13939]}}]}""",
            json,
        )
    }

    @Test
    fun allPointsAreEmittedWithUniqueIdsAndCorrectCoordinateOrder() {
        // Three points including two at identical coordinates: ids must stay unique and all features present.
        val duplicateAtSameCoords = KkPoint(3.13903, 101.68687, "Duplicate coords other spot", KkPoint.Kind.SPOT, 3)
        val points = listOf(masjid, pasar, duplicateAtSameCoords)
        val json = markerFeatureCollectionJson(points)

        assertTrue(json.startsWith("""{"type":"FeatureCollection","features":["""))
        assertEquals(3, Regex("\"type\":\"Feature\"").findAll(json).count())

        val ids = Regex("\"id\":\"([^\"]+)\"").findAll(json).map { it.groupValues[1] }.toList()
        assertEquals(listOf("kucingkita:SPOT:1", "kucingkita:SPOT:2", "kucingkita:SPOT:3"), ids)
        assertEquals(3, ids.toSet().size)

        assertTrue(json.contains("\"id\":\"kucingkita:SPOT:1\",\"properties\":{\"markerKey\":\"kucingkita:SPOT:1\"},\"geometry\":{\"type\":\"Point\",\"coordinates\":[101.68687,3.13903]}"))
        assertTrue(json.contains("\"id\":\"kucingkita:SPOT:2\",\"properties\":{\"markerKey\":\"kucingkita:SPOT:2\"},\"geometry\":{\"type\":\"Point\",\"coordinates\":[101.692,3.1446]}"))
        assertTrue(json.contains("\"id\":\"kucingkita:SPOT:3\",\"properties\":{\"markerKey\":\"kucingkita:SPOT:3\"},\"geometry\":{\"type\":\"Point\",\"coordinates\":[101.68687,3.13903]}"))

        val collection = markerFeatureCollection(points)
        val features = collection.features()!!
        assertEquals(3, features.size)
        assertEquals(ids, features.map { it.id() })
        assertEquals(ids, features.map { it.getStringProperty(MARKER_PROP_KEY) })
        val pointsOut = features.map { it.geometry() as Point }
        assertEquals(listOf(101.68687, 101.692, 101.68687), pointsOut.map { it.longitude() })
        assertEquals(listOf(3.13903, 3.1446, 3.13903), pointsOut.map { it.latitude() })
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

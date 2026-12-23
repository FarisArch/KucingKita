package com.kucingkita.app.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapConfigTest {

    @Test
    fun defaultProviderIsOpenFreeMapWithRequiredAttributionAndStyle() {
        val provider = MapConfig.provider
        assertEquals("OpenFreeMap", provider.name)
        assertEquals("https://tiles.openfreemap.org/styles/liberty", provider.styleUrl)
        assertEquals("OpenFreeMap © OpenMapTiles Data from OpenStreetMap", provider.attribution)
        assertTrue(provider.attribution.contains("OpenFreeMap"))
        assertTrue(provider.attribution.contains("OpenMapTiles"))
        assertTrue(provider.attribution.contains("OpenStreetMap"))
        assertFalse(provider.styleUrl.contains("tile.openstreetmap.org"))
    }

    @Test
    fun providerCanBeSwappedForSelfHostedStyleAndRestored() {
        val original = MapConfig.provider
        val selfHosted = object : MapTileProvider {
            override val name = "Self-hosted"
            override val attribution = "© OpenStreetMap contributors"
            override val styleUrl = "https://maps.example.test/styles/liberty"
        }
        try {
            MapConfig.provider = selfHosted
            assertEquals("https://maps.example.test/styles/liberty", MapConfig.provider.styleUrl)
            assertEquals("Self-hosted", MapConfig.provider.name)
            assertEquals("© OpenStreetMap contributors", MapConfig.provider.attribution)
        } finally {
            MapConfig.provider = original
        }
        assertEquals(OpenFreeMapTiles, MapConfig.provider)
    }

    @Test
    fun markerKeysAreStableAndDistinguishKindsWithSameId() {
        val spot = KkPoint(3.1, 101.6, "Spot", KkPoint.Kind.SPOT, 7)
        val sighting = KkPoint(3.1, 101.6, "Sighting", KkPoint.Kind.SIGHTING, 7)
        val otherSpot = spot.copy(id = 8)

        assertEquals("kucingkita:SPOT:7", spot.markerKey())
        assertEquals(spot.markerKey(), spot.copy(title = "renamed").markerKey())
        assertNotEquals(spot.markerKey(), sighting.markerKey())
        assertNotEquals(spot.markerKey(), otherSpot.markerKey())
    }

    @Test
    fun manualSelectionStartsOnlyAfterMovingPastThreshold() {
        // No previous selection: the initial camera anchor is not itself selected.
        assertFalse(shouldSelectManualCenter(null, null, 3.1390, 101.6869, 3.1390, 101.6869))
        assertFalse(shouldSelectManualCenter(null, null, 3.1390, 101.6869, 3.13901, 101.68691))
        assertTrue(shouldSelectManualCenter(null, null, 3.1390, 101.6869, 3.1391, 101.6869))
        assertTrue(shouldSelectManualCenter(null, null, 3.1390, 101.6869, 3.1390, 101.6871))

        // Existing selection takes priority over the anchor for later drags.
        assertFalse(shouldSelectManualCenter(3.1391, 101.6870, 3.1390, 101.6869, 3.1391, 101.6870))
        assertTrue(shouldSelectManualCenter(3.1391, 101.6870, 3.1390, 101.6869, 3.1392, 101.6870))
    }

    @Test
    fun defaultMapCenterIsKualaLumpurAndNotUsedAsSelection() {
        val (lat, lon) = MapConfig.defaultCenter()
        assertEquals(3.1390, lat, 0.0)
        assertEquals(101.6869, lon, 0.0)
    }

    @Test
    fun geoDirectionsUriPreservesCoordinateOrderAndEncodedLabelShape() {
        assertEquals(
            "geo:3.13903,101.68687?q=3.13903,101.68687(Masjid%20Jamek)",
            geoDirectionsUri(3.13903, 101.68687, "Masjid%20Jamek"),
        )
        assertEquals(
            "geo:-6.2,106.816666?q=-6.2,106.816666()",
            geoDirectionsUri(-6.2, 106.816666, ""),
        )
    }

    @Test
    fun osmDirectionsUriUsesToCoordinatePair() {
        assertEquals(
            "https://www.openstreetmap.org/directions?to=3.13903,101.68687",
            osmDirectionsUri(3.13903, 101.68687),
        )
        assertEquals(
            "https://www.openstreetmap.org/directions?to=-6.2,106.816666",
            osmDirectionsUri(-6.2, 106.816666),
        )
    }
}

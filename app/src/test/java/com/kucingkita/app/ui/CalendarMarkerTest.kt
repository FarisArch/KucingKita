package com.kucingkita.app.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarMarkerTest {
    @Test fun vetIsFilledOrangeDot() {
        val marker = markerFor(EvType.VET)
        assertEquals(MarkerShape.FILLED_DOT, marker.shape)
        assertEquals(ActionOrange, marker.color)
    }

    @Test fun makanIsFilledTealSquare() {
        val marker = markerFor(EvType.MAKAN)
        assertEquals(MarkerShape.FILLED_SQUARE, marker.shape)
        assertEquals(ActionTeal, marker.color)
    }

    @Test fun vetAndMakanDifferByShapeNotOnlyColour() {
        assertEquals(MarkerShape.FILLED_DOT, markerFor(EvType.VET).shape)
        assertEquals(MarkerShape.FILLED_SQUARE, markerFor(EvType.MAKAN).shape)
        assertNotEquals(markerFor(EvType.VET).shape, markerFor(EvType.MAKAN).shape)
    }

    @Test fun beratIsHollowBrownRing() {
        val marker = markerFor(EvType.BERAT)
        assertEquals(MarkerShape.HOLLOW_RING, marker.shape)
        assertEquals(Brown, marker.color)
    }

    @Test fun birthdayIsBrownDiamond() {
        val marker = markerFor(EvType.BDAY)
        assertEquals(MarkerShape.DIAMOND, marker.shape)
        assertEquals(Color(0xFF8C4A1E), marker.color)
    }

    @Test fun beratAndBirthdayNoLongerShareOneDot() {
        assertNotEquals(markerFor(EvType.BERAT).shape, markerFor(EvType.BDAY).shape)
        assertNotEquals(markerFor(EvType.BERAT).color, markerFor(EvType.VET).color)
        assertEquals(ActionTeal, markerFor(EvType.MAKAN).color)
    }

    @Test fun selectedDayOutlinesFilledDotsOnly() {
        assertEquals(Brown, markerOutline(EvType.VET, selected = true))
        assertEquals(Brown, markerOutline(EvType.MAKAN, selected = true))
        assertNull(markerOutline(EvType.VET, selected = false))
        assertNull(markerOutline(EvType.MAKAN, selected = false))
        assertNull(markerOutline(EvType.BERAT, selected = true))
        assertNull(markerOutline(EvType.BDAY, selected = true))
    }
}

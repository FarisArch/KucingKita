package com.kucingkita.app.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarMarkerTest {
    private val light = KkPalette.Light
    private val dark = KkPalette.Dark

    @Test fun vetIsFilledOrangeDot() {
        val marker = markerFor(EvType.VET)
        assertEquals(MarkerShape.FILLED_DOT, marker.shape)
        assertEquals(light.actionOrange, marker.color)
    }

    @Test fun makanIsFilledTealSquare() {
        val marker = markerFor(EvType.MAKAN)
        assertEquals(MarkerShape.FILLED_SQUARE, marker.shape)
        assertEquals(light.actionTeal, marker.color)
    }

    @Test fun vetAndMakanDifferByShapeNotOnlyColour() {
        assertEquals(MarkerShape.FILLED_DOT, markerFor(EvType.VET).shape)
        assertEquals(MarkerShape.FILLED_SQUARE, markerFor(EvType.MAKAN).shape)
        assertNotEquals(markerFor(EvType.VET).shape, markerFor(EvType.MAKAN).shape)
    }

    @Test fun beratIsHollowBrownRing() {
        val marker = markerFor(EvType.BERAT)
        assertEquals(MarkerShape.HOLLOW_RING, marker.shape)
        assertEquals(light.brown, marker.color)
    }

    @Test fun birthdayIsBrownDiamond() {
        val marker = markerFor(EvType.BDAY)
        assertEquals(MarkerShape.DIAMOND, marker.shape)
        assertEquals(Color(0xFF8C4A1E), marker.color)
    }

    @Test fun beratAndBirthdayNoLongerShareOneDot() {
        assertNotEquals(markerFor(EvType.BERAT).shape, markerFor(EvType.BDAY).shape)
        assertNotEquals(markerFor(EvType.BERAT).color, markerFor(EvType.VET).color)
        assertEquals(light.actionTeal, markerFor(EvType.MAKAN).color)
    }

    @Test fun selectedDayOutlinesFilledDotsOnly() {
        assertEquals(light.calendarOutline, markerOutline(EvType.VET, selected = true))
        assertEquals(light.calendarOutline, markerOutline(EvType.MAKAN, selected = true))
        assertNull(markerOutline(EvType.VET, selected = false))
        assertNull(markerOutline(EvType.MAKAN, selected = false))
        assertNull(markerOutline(EvType.BERAT, selected = true))
        assertNull(markerOutline(EvType.BDAY, selected = true))
    }

    @Test fun darkMarkersKeepShapesAndUseLiftedFills() {
        assertEquals(MarkerShape.FILLED_DOT, markerFor(EvType.VET, dark).shape)
        assertEquals(MarkerShape.FILLED_SQUARE, markerFor(EvType.MAKAN, dark).shape)
        assertEquals(MarkerShape.HOLLOW_RING, markerFor(EvType.BERAT, dark).shape)
        assertEquals(MarkerShape.DIAMOND, markerFor(EvType.BDAY, dark).shape)
        assertEquals(Color(0xFFFFB067), markerFor(EvType.VET, dark).color)
        assertEquals(Color(0xFF7CE7D6), markerFor(EvType.MAKAN, dark).color)
        assertEquals(Color(0xFFF4D8BC), markerFor(EvType.BERAT, dark).color)
        assertEquals(Color(0xFFFFC58E), markerFor(EvType.BDAY, dark).color)
    }

    @Test fun darkSelectedOutlineUsesEspressoHaloColour() {
        assertEquals(Color(0xFF1A0F0A), dark.calendarHalo)
        assertEquals(Color(0xFF1A0F0A), markerOutline(EvType.VET, selected = true, dark))
        assertEquals(Color(0xFF1A0F0A), markerOutline(EvType.MAKAN, selected = true, dark))
        assertNull(markerOutline(EvType.VET, selected = false, dark))
        assertNull(markerOutline(EvType.BERAT, selected = true, dark))
        assertNull(markerOutline(EvType.BDAY, selected = true, dark))
    }
}

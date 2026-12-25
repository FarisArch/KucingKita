package com.kucingkita.app.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class DarkPaletteTest {
    private val light = KkPalette.Light
    private val dark = KkPalette.Dark

    private fun channel(c: Float): Double {
        val d = c.toDouble()
        return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(c: Color): Double =
        0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

    private fun ratio(fg: Color, bg: Color): Double {
        val a = luminance(fg); val b = luminance(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun assertAtLeast(name: String, fg: Color, bg: Color, min: Double) {
        val r = ratio(fg, bg)
        assertTrue("$name expected >= $min but was $r", r >= min)
    }

    @Test fun darkBodyTextPairsMeet4_5() {
        val textPairs = listOf(
            "text on background" to (dark.brown to dark.cream),
            "text on card" to (dark.brown to dark.cardCream),
            "muted on background" to (dark.textMuted to dark.cream),
            "muted on card" to (dark.textMuted to dark.cardCream),
            "muted on peach" to (dark.textMuted to dark.peach),
            "muted on tealLight" to (dark.textMuted to dark.tealLight),
            "onPrimary on actionOrange" to (dark.onPrimary to dark.actionOrange),
            "onSecondary on actionTeal" to (dark.onSecondary to dark.actionTeal),
            "textOrange on card" to (dark.textOrange to dark.cardCream),
            "textOrange on peach" to (dark.textOrange to dark.peach),
            "textTeal on card" to (dark.textTeal to dark.cardCream),
            "textTeal on tealLight" to (dark.textTeal to dark.tealLight),
            "lateText on lateBg" to (dark.lateText to dark.lateBg),
            "recoveryText on recoveryBg" to (dark.recoveryText to dark.recoveryBg),
            "neutral badge text on bg" to (dark.neutralBadgeText to dark.neutralBadgeBg),
            "selected calendar text on cell" to (dark.calendarSelectedText to dark.calendarSelectedCell),
            "error on card" to (dark.error to dark.cardCream),
            "onError on error" to (dark.onError to dark.error),
            "onErrorContainer on errorContainer" to (dark.onErrorContainer to dark.errorContainer),
            "inverseOnSurface on inverseSurface" to (dark.inverseOnSurface to dark.inverseSurface),
            "inversePrimary on inverseSurface" to (dark.inversePrimary to dark.inverseSurface),
            "orange accent on card" to (dark.orange to dark.cardCream),
            "teal accent on card" to (dark.teal to dark.cardCream),
            "actionOrange boundary on background" to (dark.actionOrange to dark.cream),
            "actionTeal boundary on background" to (dark.actionTeal to dark.cream),
        )
        textPairs.forEach { (name, pair) -> assertAtLeast(name, pair.first, pair.second, 4.5) }
    }

    @Test fun darkIconsMarkersAndBoundariesMeet3() {
        val pairs = listOf(
            "outline on background" to (dark.outline to dark.cream),
            "outline on card" to (dark.outline to dark.cardCream),
            "outline on peach" to (dark.outline to dark.peach),
            "outline on tealLight" to (dark.outline to dark.tealLight),
            "paw fed glyph" to (dark.pawFedGlyph to dark.pawFedFill),
            "paw fed fill on card" to (dark.pawFedFill to dark.cardCream),
            "paw unfed glyph" to (dark.pawUnfedGlyph to dark.pawUnfedBg),
            "paw unfed outline" to (dark.pawUnfedOutline to dark.pawUnfedBg),
            "selected cell on card" to (dark.calendarSelectedCell to dark.cardCream),
            "vet marker on card" to (dark.markerVet to dark.cardCream),
            "makan marker on card" to (dark.markerMakan to dark.cardCream),
            "berat marker on card" to (dark.markerBerat to dark.cardCream),
            "bday marker on card" to (dark.markerBday to dark.cardCream),
            "vet marker on selected cell" to (dark.markerVet to dark.calendarSelectedCell),
            "makan marker on selected cell" to (dark.markerMakan to dark.calendarSelectedCell),
            "berat marker on selected cell" to (dark.markerBerat to dark.calendarSelectedCell),
            "bday marker on selected cell" to (dark.markerBday to dark.calendarSelectedCell),
            "calendar halo on selected cell" to (dark.calendarHalo to dark.calendarSelectedCell),
            "calendar outline on vet fill" to (dark.calendarOutline to dark.markerVet),
            "calendar outline on makan fill" to (dark.calendarOutline to dark.markerMakan),
            "map pin glyph on fill" to (dark.mapPinGlyph to dark.mapPinFill),
            "map pin fill on card" to (dark.mapPinFill to dark.cardCream),
            "map pin outline on light tile" to (dark.mapPinOutline to Color.White),
        )
        pairs.forEach { (name, pair) -> assertAtLeast(name, pair.first, pair.second, 3.0) }
    }

    @Test fun lightPaletteValuesUnchangedFromShippedTokens() {
        val expected: Map<String, Pair<Color, Long>> = mapOf(
            "orange" to (light.orange to 0xFFE8761E),
            "cream" to (light.cream to 0xFFFFF8EE),
            "peach" to (light.peach to 0xFFFCE8D0),
            "teal" to (light.teal to 0xFF2E9E8F),
            "tealLight" to (light.tealLight to 0xFFD6F0EA),
            "brown" to (light.brown to 0xFF4A1F0A),
            "actionOrange" to (light.actionOrange to 0xFFB74B05),
            "actionTeal" to (light.actionTeal to 0xFF08796D),
            "cardCream" to (light.cardCream to 0xFFFFFCF7),
            "textOrange" to (light.textOrange to 0xFFA34300),
            "textTeal" to (light.textTeal to 0xFF067064),
            "textMuted" to (light.textMuted to 0xFF6B5A4C),
            "lateText" to (light.lateText to 0xFFA32A1E),
            "lateBg" to (light.lateBg to 0xFFFBE0DC),
            "recoveryText" to (light.recoveryText to 0xFF7A5A00),
            "recoveryBg" to (light.recoveryBg to 0xFFFDF3D5),
            "hairline" to (light.hairline to 0x144A1F0A),
            "outline" to (light.outline to 0xFF97735A),
            "outlineVariant" to (light.outlineVariant to 0xFFE7CDB1),
            "neutralBadgeBg" to (light.neutralBadgeBg to 0xFFEFE6DC),
            "calendarSelectedCell" to (light.calendarSelectedCell to 0xFFB74B05),
            "calendarSelectedText" to (light.calendarSelectedText to 0xFFFFFFFF),
            "calendarHalo" to (light.calendarHalo to 0xFFFFFFFF),
            "calendarOutline" to (light.calendarOutline to 0xFF4A1F0A),
            "markerVet" to (light.markerVet to 0xFFB74B05),
            "markerMakan" to (light.markerMakan to 0xFF08796D),
            "markerBerat" to (light.markerBerat to 0xFF4A1F0A),
            "markerBday" to (light.markerBday to 0xFF8C4A1E),
            "mapPinFill" to (light.mapPinFill to 0xFFE8761E),
            "mapPinGlyph" to (light.mapPinGlyph to 0xFFFFFFFF),
            "mapPinOutline" to (light.mapPinOutline to 0xFFFFFFFF),
            "mapControlBorder" to (light.mapControlBorder to 0xFFE6D8C4),
        )
        expected.forEach { (name, pair) ->
            assertEquals("$name changed in light", Color(pair.second), pair.first)
        }
    }

    @Test fun darkSelectedCellAndHaloAreDesignedNotInverted() {
        assertEquals(Color(0xFFA84D0E), dark.calendarSelectedCell)
        assertEquals(Color(0xFFFFF8EE), dark.calendarSelectedText)
        assertEquals(Color(0xFF1A0F0A), dark.calendarHalo)
        assertEquals(Color(0xFFFFAE63), dark.actionOrange)
        assertEquals(Color(0xFF55D6C5), dark.actionTeal)
        assertEquals(Color(0xFF171210), dark.cream)
        assertEquals(Color(0xFF211A16), dark.cardCream)
    }
}

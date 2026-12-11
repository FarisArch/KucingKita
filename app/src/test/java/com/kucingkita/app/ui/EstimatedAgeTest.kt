package com.kucingkita.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class EstimatedAgeTest {
    @Test fun readsExistingDisplayValues() {
        assertEquals(EstimatedAge(4, 10), parseEstimatedAge("4 tahun 10 bulan"))
        assertEquals(EstimatedAge(2, 0), parseEstimatedAge("2 tahun"))
        assertEquals(EstimatedAge(0, 10), parseEstimatedAge("10 bulan"))
        assertEquals(EstimatedAge(1, 1), parseEstimatedAge("1 tahun 1 bulan"))
    }

    @Test fun writesDisplayTextAndDropsZeroParts() {
        assertEquals("2 tahun 3 bulan", estimatedAgeText(2, 3))
        assertEquals("2 tahun", estimatedAgeText(2, 0))
        assertEquals("3 bulan", estimatedAgeText(0, 3))
        assertEquals("", estimatedAgeText(0, 0))
    }

    @Test fun roundTripsKnownFormats() {
        listOf("4 tahun 10 bulan", "2 tahun", "10 bulan").forEach { text ->
            val age = parseEstimatedAge(text)
            assertEquals(text, estimatedAgeText(age.years, age.months))
        }
    }

    @Test fun unknownOrUnreadableValuesFallBackToTakPasti() {
        assertEquals(EstimatedAge(0, 0), parseEstimatedAge(""))
        assertEquals(EstimatedAge(0, 0), parseEstimatedAge("   "))
        assertEquals(EstimatedAge(0, 0), parseEstimatedAge("2-3 tahun"))
        assertEquals(EstimatedAge(0, 0), parseEstimatedAge("tak tahu"))
    }

    @Test fun clampsToDropdownRanges() {
        assertEquals(EstimatedAge(20, 11), parseEstimatedAge("25 tahun 18 bulan"))
    }
}

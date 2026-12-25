package com.kucingkita.app.ui

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UnslopP1Test {
    @Test fun feedAmountTextOmitsUnitWhenAmountEmpty() {
        assertEquals("Makanan kering", feedAmountText("Makanan kering", "", "g"))
        assertEquals("Makanan kering", feedAmountText("Makanan kering", "  ", "g"))
        assertEquals("Makanan kering 50 g", feedAmountText("Makanan kering", "50", "g"))
    }

    @Test fun ownedFeedAmountTextOmitsUnitWhenAmountMissing() {
        assertEquals("Makanan kering", ownedFeedAmountText("Makanan kering", null))
        assertEquals("Makanan kering 50 g", ownedFeedAmountText("Makanan kering", 50))
    }

    @Test fun markerLabelsNameTypeAndShape() {
        assertEquals("Vet bulatan", markerA11yLabel(EvType.VET))
        assertEquals("Makan petak", markerA11yLabel(EvType.MAKAN))
        assertEquals("Berat bulatan berongga", markerA11yLabel(EvType.BERAT))
        assertEquals("Hari jadi berlian", markerA11yLabel(EvType.BDAY))
    }

    @Test fun strayRowSeenTextSaysDilihatHariNiToday() {
        val today = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 60_000
        assertEquals("Dilihat hari ni", straySeenText(today))
        assertEquals("Belum jumpa lagi", straySeenText(null))
        val longAgo = today - 40L * 86_400_000L
        assertEquals(fmtDate(longAgo), straySeenText(longAgo))
    }

    @Test fun bulkAllEatOnlyFillsUnmarkedCats() {
        val marks = mapOf(1L to 2, 2L to 1)
        assertEquals(mapOf(1L to 2, 2L to 1, 3L to 2), bulkAllEat(marks, listOf(1L, 2L, 3L)))
    }
}

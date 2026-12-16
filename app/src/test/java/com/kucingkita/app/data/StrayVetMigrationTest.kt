package com.kucingkita.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StrayVetMigrationTest {
    @Test fun parsesNormalVetNoteTitle() {
        assertEquals(
            "Vaksin FVRCP di Klinik X, RM60",
            parseLegacyStrayVetTitle("[Vet] Vaksin FVRCP di Klinik X, RM60"),
        )
    }

    @Test fun barePrefixFallsBackToDefaultTitle() {
        assertEquals("Rekod vet", parseLegacyStrayVetTitle("[Vet]"))
        assertEquals("Rekod vet", parseLegacyStrayVetTitle("[Vet]   "))
    }

    @Test fun trimsExtraSpacesAroundTitle() {
        assertEquals("Ubat cacing", parseLegacyStrayVetTitle("[Vet]    Ubat cacing   "))
    }

    @Test fun nonVetTextReturnsNull() {
        assertNull(parseLegacyStrayVetTitle("Kucing kurang makan"))
        assertNull(parseLegacyStrayVetTitle(""))
        assertNull(parseLegacyStrayVetTitle("[Vet]Tanpa ruang"))
    }
}

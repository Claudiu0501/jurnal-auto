package dk.jurnalauto.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun uiLanguageKeepsDanishAndFallsBackToRomanian() {
        assertEquals("ro", AppLanguage.ui("ro"))
        assertEquals("da", AppLanguage.ui("da"))
        assertEquals("ro", AppLanguage.ui("en"))
        assertEquals("ro", AppLanguage.ui(null))
    }

    @Test
    fun exportLanguageKeepsRomanianAndDanishAndFallsBackToDanish() {
        assertEquals("da", AppLanguage.export("da"))
        assertEquals("ro", AppLanguage.export("ro"))
        assertEquals("da", AppLanguage.export("en"))
        assertEquals("da", AppLanguage.export(null))
    }
}

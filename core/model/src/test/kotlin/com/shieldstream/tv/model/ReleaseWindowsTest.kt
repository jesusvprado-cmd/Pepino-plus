package com.shieldstream.tv.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseWindowsTest {
    private val today = LocalDate.of(2026, 12, 13)
    private fun d(type: Int, date: String) = ReleaseDateEntry(type, LocalDate.parse(date))

    @Test
    fun `a film already out digitally is available`() {
        assertEquals(ReleaseWindow.AVAILABLE, ReleaseWindows.classify(listOf(d(3, "2026-10-01"), d(4, "2026-11-20")), today))
    }

    @Test
    fun `a film only in cinemas is marked`() {
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(listOf(d(3, "2026-11-28"), d(4, "2027-02-01")), today))
    }

    @Test
    fun `an old film without digital dates counts as available`() {
        assertEquals(ReleaseWindow.AVAILABLE, ReleaseWindows.classify(listOf(d(3, "1999-05-01")), today))
    }

    @Test
    fun `a film not released yet is upcoming and no data means available`() {
        assertEquals(ReleaseWindow.UPCOMING, ReleaseWindows.classify(listOf(d(3, "2027-01-10")), today))
        assertEquals(ReleaseWindow.AVAILABLE, ReleaseWindows.classify(emptyList(), today))
    }

    @Test
    fun `without an IMDb page there are no sources whatever the dates say`() {
        // «El chico al borde del mundo»: digital solo en un festival, Polonia hace más de seis meses y España ahora.
        val dates = listOf(
            ReleaseDateEntry(4, LocalDate.parse("2025-10-09"), festival = true),
            d(3, "2026-06-10"),
            d(3, "2026-12-11"),
        )
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(dates, today, hasImdb = false))
        assertEquals(ReleaseWindow.NO_SOURCES, ReleaseWindows.classify(listOf(d(4, "2024-01-10")), today, hasImdb = false))
        assertEquals(ReleaseWindow.NO_SOURCES, ReleaseWindows.classify(emptyList(), today, hasImdb = false))
        assertEquals(ReleaseWindow.UPCOMING, ReleaseWindows.classify(listOf(d(3, "2027-01-10")), today, hasImdb = false))
    }

    @Test
    fun `a recent film is only sure to have sources if it came out at home here or in English`() {
        val pixie = listOf(d(3, "2025-09-19"), d(4, "2025-12-25").copy(country = "PL"), d(3, "2026-12-11").copy(country = "ES"))
        assertEquals(ReleaseWindow.AVAILABLE, ReleaseWindows.classify(pixie, today))
        assertTrue(ReleaseWindows.isGuess(pixie, today))
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.withoutSources(pixie, today))

        val hlasLesa = listOf(d(3, "2025-05-29"), ReleaseDateEntry(3, LocalDate.parse("2026-12-08"), festival = true, country = "ES"))
        assertTrue(ReleaseWindows.isGuess(hlasLesa, today))
        assertEquals(ReleaseWindow.NO_SOURCES, ReleaseWindows.withoutSources(hlasLesa, today))

        assertFalse(ReleaseWindows.isGuess(listOf(d(3, "2025-09-19"), d(4, "2026-11-01").copy(country = "US")), today))
        assertFalse(ReleaseWindows.isGuess(listOf(d(3, "1999-05-01")), today))
        assertFalse(ReleaseWindows.isGuess(listOf(d(3, "2026-12-01")), today))
    }

    @Test
    fun `whatever is now in Spanish cinemas is always checked, even an old film`() {
        // «Emiliana Gat-alana»: de 2023, y ahora en un festival de Barcelona.
        val emiliana = listOf(
            d(3, "2023-11-07").copy(country = "ES"),
            ReleaseDateEntry(3, LocalDate.parse("2026-12-05"), festival = true, country = "ES"),
        )
        assertTrue(ReleaseWindows.isGuess(emiliana, today))
        assertEquals(ReleaseWindow.NO_SOURCES, ReleaseWindows.withoutSources(emiliana, today))
        assertTrue(ReleaseWindows.isGuess(listOf(d(4, "2025-01-01").copy(country = "US"), d(3, "2026-12-05").copy(country = "ES")), today))
        assertFalse(ReleaseWindows.isGuess(listOf(d(3, "2023-11-07").copy(country = "ES")), today))
    }

    @Test
    fun `an online festival screening is not a digital release`() {
        val online = ReleaseDateEntry(4, LocalDate.parse("2026-10-09"), festival = true)
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(listOf(online, d(3, "2026-12-01")), today))
    }

    @Test
    fun `a festival-only film is never taken as released`() {
        val festival = ReleaseDateEntry(3, LocalDate.parse("2025-03-05"), festival = true)
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(listOf(festival), today))
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(listOf(d(1, "2024-01-10")), today))
    }
}

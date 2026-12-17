package com.shieldstream.tv.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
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
    fun `a festival-only film is never taken as released`() {
        val festival = ReleaseDateEntry(3, LocalDate.parse("2025-03-05"), festival = true)
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(listOf(festival), today))
        assertEquals(ReleaseWindow.IN_CINEMAS, ReleaseWindows.classify(listOf(d(1, "2024-01-10")), today))
    }
}

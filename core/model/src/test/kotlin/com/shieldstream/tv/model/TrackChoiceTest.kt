package com.shieldstream.tv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackChoiceTest {
    @Test
    fun `embedded and external choices survive encode and decode`() {
        val embedded = TrackChoice.Embedded("es-ES", "Castellano", forced = true, mimeType = "audio/ac3", channels = 6)
        assertEquals(embedded, TrackChoice.decode(embedded.encode()))
        val external = TrackChoice.External(ExternalSubtitle("opensubtitles", "42", "Film.2024.1080p", "es", false, "https://x/42"))
        assertEquals(external, TrackChoice.decode(external.encode()))
        assertEquals(TrackChoice.Off, TrackChoice.decode("off"))
    }

    @Test
    fun `old values with only the language still work`() {
        assertEquals(TrackChoice.Embedded("es"), TrackChoice.decode("es"))
        assertNull(TrackChoice.decode(null))
    }

    @Test
    fun `castellano is kept over latino when both are spanish`() {
        val chosen = TrackChoice.Embedded("es", "Castellano")
        val tracks = listOf(
            TrackCandidate("es", "Latino"),
            TrackCandidate("en", "English"),
            TrackCandidate("spa", "Castellano"),
        )
        assertEquals(2, chosen.bestMatch(tracks))
    }

    @Test
    fun `forced subtitles are kept forced and full ones full`() {
        val tracks = listOf(TrackCandidate("es", forced = false), TrackCandidate("es", forced = true))
        assertEquals(1, TrackChoice.Embedded("es", forced = true).bestMatch(tracks))
        assertEquals(0, TrackChoice.Embedded("es", forced = false).bestMatch(tracks))
    }

    @Test
    fun `the second of two identical spanish subtitles stays the second`() {
        val tracks = listOf(TrackCandidate("es"), TrackCandidate("en"), TrackCandidate("es")).withOrdinals()
        assertEquals(2, TrackChoice.Embedded("es", ordinal = 1).bestMatch(tracks))
        assertEquals(0, TrackChoice.Embedded("es", ordinal = 0).bestMatch(tracks))
    }

    @Test
    fun `another language never matches`() {
        assertNull(TrackChoice.Embedded("es").bestMatch(listOf(TrackCandidate("en"), TrackCandidate("fr"))))
    }
}

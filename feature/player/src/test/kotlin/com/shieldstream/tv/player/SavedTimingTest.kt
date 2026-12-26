package com.shieldstream.tv.player

import com.shieldstream.tv.model.ExternalSubtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedTimingTest {
    private val sub = ExternalSubtitle("OpenSubtitles", "4179", "Rocky.es.srt", "es", false, "https://x")

    @Test
    fun `se guarda y se lee igual`() {
        val saved = SavedTiming(SubtitleTiming(-1_500, 0.95904), "OpenSubtitles:4179", "Rocky|1080p.mkv")
        val back = SavedTiming.decode(saved.encode())
        assertEquals(saved, back)
        assertTrue(back!!.matches(sub, "Rocky|1080p.mkv"))
    }

    @Test
    fun `con otro archivo u otro subtitulo no vale`() {
        val saved = SavedTiming(SubtitleTiming(800), "OpenSubtitles:4179", "Rocky.1080p.mkv")
        assertFalse(saved.matches(sub, "Rocky.2160p.mkv"))
        assertFalse(saved.matches(sub.copy(id = "9"), "Rocky.1080p.mkv"))
    }

    @Test
    fun `texto roto no se lee`() {
        assertNull(SavedTiming.decode(null))
        assertNull(SavedTiming.decode("abc|1.0|x:y|f"))
        assertNull(SavedTiming.decode("100|1.0"))
    }
}

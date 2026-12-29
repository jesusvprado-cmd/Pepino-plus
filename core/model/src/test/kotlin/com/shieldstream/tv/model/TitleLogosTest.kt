package com.shieldstream.tv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleLogosTest {
    @Test
    fun `el título acompaña solo a los logos marcados`() {
        val marked = TitleLogos.markOriginal("https://image.tmdb.org/t/p/w500/ko.png")
        assertEquals("Signal", TitleLogos.titleBeside(marked, "Signal"))
        assertNull(TitleLogos.titleBeside("https://image.tmdb.org/t/p/w500/en.png", "Signal"))
        assertNull(TitleLogos.titleBeside(null, "Signal"))
    }

    @Test
    fun `un título sin traducir no se escribe`() {
        assertNull(TitleLogos.titleBeside(TitleLogos.markOriginal("https://x/ko.png"), "시그널"))
    }
}

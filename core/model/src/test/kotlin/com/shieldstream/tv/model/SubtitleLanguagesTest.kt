package com.shieldstream.tv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleLanguagesTest {
    @Test
    fun `spanish and english are offered with their variants`() {
        listOf("es", "es-ES", "es-419", "spa", "en", "en-US", "eng", "EN").forEach {
            assertTrue(it, SubtitleLanguages.isWanted(it))
        }
    }

    @Test
    fun `tracks without a language are kept`() {
        listOf(null, "", "und", "mul").forEach { assertTrue("$it", SubtitleLanguages.isWanted(it)) }
    }

    @Test
    fun `other languages are hidden`() {
        listOf("fr", "fre", "de", "ger", "it", "pt-BR", "ca", "ja").forEach {
            assertFalse(it, SubtitleLanguages.isWanted(it))
        }
    }

    @Test
    fun `external search offers only spanish and english`() {
        assertEquals(listOf("es", "en"), SubtitleLanguages.all)
    }
}

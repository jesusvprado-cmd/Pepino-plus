package com.shieldstream.tv.home

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceSearchTest {
    @Test
    fun `the first understood text is used without the punctuation dictation adds`() {
        assertEquals("Los juegos del hambre", spokenQuery(listOf(" ", " Los juegos del hambre. ", "otro")))
        assertEquals("Quién mató a Sara", spokenQuery(listOf("¿Quién mató a Sara?")))
    }

    @Test
    fun `nothing understood searches nothing`() {
        assertNull(spokenQuery(null))
        assertNull(spokenQuery(listOf("", " . ")))
    }

    @Test
    fun `silence is not told as a broken service`() {
        assertEquals(VoiceProblem.NOT_HEARD, problemFor(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(VoiceProblem.NO_PERMISSION, problemFor(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(VoiceProblem.UNAVAILABLE, problemFor(SpeechRecognizer.ERROR_NETWORK))
    }
}

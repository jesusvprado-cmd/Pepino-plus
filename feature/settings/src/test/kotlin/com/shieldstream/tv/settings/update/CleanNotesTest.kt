package com.shieldstream.tv.settings.update

import org.junit.Assert.assertEquals
import org.junit.Test

class CleanNotesTest {

    @Test
    fun `authorship trailers and markdown headings are not shown on the TV`() {
        val raw = """
            ## Pepino+ 62
            Ajustes pide el PIN si algún perfil tiene uno.

            - **Medidor** de fluidez en `Sistema`.

            Co-Authored-By: Someone <noreply@example.com>
            Claude-Session: https://claude.ai/code/session_x
            https://claude.ai/code/session_x
        """.trimIndent()

        assertEquals(
            "Ajustes pide el PIN si algún perfil tiene uno.\n- Medidor de fluidez en Sistema.",
            cleanNotes(raw),
        )
    }

    @Test
    fun `everything after the install section is dropped`() {
        assertEquals("Novedad", cleanNotes("Novedad\n### Instalar\nDescarga el APK"))
    }
}

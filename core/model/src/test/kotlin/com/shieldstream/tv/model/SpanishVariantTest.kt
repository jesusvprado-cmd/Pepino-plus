package com.shieldstream.tv.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SpanishVariantTest {
    @Test
    fun `castellano por vosotros y verbos en ais`() {
        val text = """
            1
            00:00:01,000 --> 00:00:02,000
            ¿Qué hacéis aquí? Os dije que no vinierais.

            2
            00:00:03,000 --> 00:00:04,000
            <i>Vosotros sabéis que tenéis que iros.</i>
        """.trimIndent()
        assertEquals(SpanishVariant.CASTILIAN, SpanishVariant.detect(text))
    }

    @Test
    fun `latino por ustedes y palabras propias`() {
        val text = "¿Qué hacen ustedes aquí? Ustedes saben que deben irse. Toma el carro, ahorita vuelvo. " +
            "Pásame el celular. Ustedes no entienden."
        assertEquals(SpanishVariant.LATIN, SpanishVariant.detect(text))
    }

    @Test
    fun `sin marcas no decide`() {
        assertEquals(SpanishVariant.UNKNOWN, SpanishVariant.detect("Hola. ¿Cómo estás? Bien, gracias. País, seis."))
    }

    @Test
    fun `un ustedes suelto no hace latino a un castellano`() {
        val text = "Ustedes, señores, pasen. Vosotros quedaos. ¿Dónde vais? Os espero. Sabéis que sí. Ustedes no."
        assertEquals(SpanishVariant.CASTILIAN, SpanishVariant.detect(text))
    }
}

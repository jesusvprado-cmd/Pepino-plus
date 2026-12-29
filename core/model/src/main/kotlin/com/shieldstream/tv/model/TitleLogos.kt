package com.shieldstream.tv.model

/**
 * Logos en un idioma que no es ni el de la app ni inglés (coreano, japonés…). Se marcan al final de la dirección (lo que
 * va tras «#» no se envía al servidor), así la marca llega con el logo a la portada, la ficha y las filas, también desde
 * lo guardado en disco.
 */
object TitleLogos {
    private const val ORIGINAL_MARK = "#original"

    fun markOriginal(url: String): String = url + ORIGINAL_MARK

    /**
     * El título para escribirlo en la línea de datos, bajo un logo que no lo dice en un idioma conocido. Null si no hace
     * falta, o si TMDB solo lo tiene en el alfabeto original (no aclararía nada).
     */
    fun titleBeside(logoUrl: String?, title: String): String? =
        title.takeIf { logoUrl?.endsWith(ORIGINAL_MARK) == true && it.any(::isLatinLetter) }

    private fun isLatinLetter(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.LATIN
}

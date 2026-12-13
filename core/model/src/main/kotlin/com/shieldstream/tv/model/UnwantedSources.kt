package com.shieldstream.tv.model

/**
 * Fuentes que nunca se ofrecen (lo pidió el dueño): grabaciones de cine (CAM, TS, telecine), que aunque digan 1080p
 * se ven mal, y las que solo traen español latino (sin castellano).
 */
object UnwantedSources {
    private const val L = """(?<![\p{L}\p{N}])"""
    private const val R = """(?![\p{L}\p{N}])"""

    /** Nombres claros de grabación de cine, en mayúsculas o minúsculas. */
    private val cinemaRipWords = Regex("""(?i)$L(hd[ ._-]?cam|cam[ ._-]?rip|hd[ ._-]?ts|ts[ ._-]?rip|telesync|hd[ ._-]?tc|telecine)$R""")

    /**
     * «CAM» y «TS» sueltos solo en mayúsculas: en minúsculas «.ts» es una extensión de vídeo y «Cam» puede ser parte
     * de un título.
     */
    private val cinemaRipCodes = Regex("""$L(CAM|TS)$R""")

    fun isCinemaRip(source: StreamSource): Boolean {
        val text = source.title + " " + source.fileName.orEmpty()
        return cinemaRipWords.containsMatchIn(text) || cinemaRipCodes.containsMatchIn(text)
    }

    /** Dice latino y nada de castellano (ni «Castellano», ni «CAST», ni la bandera de España). */
    fun isLatinoOnly(source: StreamSource): Boolean =
        SpanishAudio.isLatinoOnly(source.title + " " + source.fileName.orEmpty(), source.languages)

    fun isUnwanted(source: StreamSource): Boolean = isCinemaRip(source) || isLatinoOnly(source)
}

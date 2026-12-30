package com.shieldstream.tv.model

/**
 * Fuentes que nunca se ofrecen (lo pidió el dueño): grabaciones de cine (CAM, TS, telecine), que aunque digan 1080p
 * se ven mal, las que solo traen español latino (sin castellano) y las que vienen en otros idiomas (solo se quieren
 * las que traen español o inglés, o ambos).
 */
object UnwantedSources {
    private const val L = """(?<![\p{L}\p{N}])"""
    private const val R = """(?![\p{L}\p{N}])"""

    /** Nombres claros de grabación de cine, en mayúsculas o minúsculas. */
    // Con «rip» detrás o sin él: «HDCAMRip» se colaba (ni «HDCAM» ni «CAMRip» encajaban como palabra suelta).
    private val cinemaRipWords = Regex(
        """(?i)$L((hd|hq|new)[ ._-]?(cam|ts|tc)([ ._-]?rip)?|(cam|ts|tc)[ ._-]?rip|tele[ ._-]?sync|tele[ ._-]?cine)$R""",
    )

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

    /** Palabras de otros idiomas en el nombre (en mayúsculas los códigos cortos, para no confundirlos con palabras). */
    private val otherLanguageWords = Regex(
        """(?i)$L(french|truefrench|vff|vfq|vf2|vostfr|italian|italiano|german|deutsch|russian|hindi|tamil|telugu|""" +
            """portugu[eê]s\w*|dublado|legendado|japanese|korean|chinese|mandarin|cantonese|turkish|polish|dutch|""" +
            """arabic|thai|vietnamese|ukrainian|czech|hungarian|swedish|danish|norwegian|finnish)$R""",
    )
    private val otherLanguageCodes = Regex("""$L(ITA|GER|RUS|FRE|FRA|POR|JAP|JPN|KOR|CHI|HIN|TUR|POL|UKR)$R""")
    private val englishWords = Regex("""(?i)$L(eng|english|ingl[eé]s)$R""")

    /**
     * Viene en otro idioma y no trae ni español ni inglés. Con banderas (idiomas que da el addon): alguna tiene que ser
     * España o inglés. Sin banderas, solo se quita si el nombre dice otro idioma y nada de español ni de inglés (las
     * releases sin idioma suelen ser en inglés y se quedan).
     */
    fun isOtherLanguage(source: StreamSource): Boolean {
        val langs = source.languages.map { it.uppercase() }
        if (langs.isNotEmpty()) return langs.none { it == "ES" || it == "EN" || it == "MULTI" }
        val text = source.title + " " + source.fileName.orEmpty()
        val foreign = otherLanguageWords.containsMatchIn(text) || otherLanguageCodes.containsMatchIn(text)
        return foreign && SpanishAudio.score(text) == 0 && !englishWords.containsMatchIn(text)
    }

    /** No dice en qué idioma viene: ni banderas, ni palabras de español o inglés, ni «dual» o «multi». */
    fun saysNoLanguage(source: StreamSource): Boolean {
        val text = source.title + " " + source.fileName.orEmpty()
        return source.languages.isEmpty() && SpanishAudio.score(text) == 0 && !englishWords.containsMatchIn(text) &&
            !severalLanguages.containsMatchIn(text)
    }

    private val severalLanguages = Regex("""(?i)$L(multi|dual)""")

    /**
     * Nadie la comparte (0 semillas) y el debrid no la tiene: no llegaría a bajarse. Si ya está en el debrid («al
     * instante») se queda, porque se reproduce igual aunque no tenga semillas. Sin dato de semillas, también se queda.
     */
    fun isDead(source: StreamSource): Boolean =
        source.seeders == 0 && !source.isCached && source.directUrl == null && source.resolveUrl == null

    /** Dice de dónde sale: plataforma (WEB-DL, WEBRip, AMZN, DSNP…), disco (BluRay, BDRip, REMUX, DVDRip) o tele (HDTV). */
    private val homeReleaseWords = Regex(
        """(?i)$L(web[ ._-]?dl|web[ ._-]?rip|web|blu[ ._-]?ray|bd[ ._-]?rip|br[ ._-]?rip|remux|dvd[ ._-]?rip|hdtv|amzn|dsnp|atvp|hmax)$R""",
    )

    fun saysHomeRelease(source: StreamSource): Boolean =
        homeReleaseWords.containsMatchIn(source.title + " " + source.fileName.orEmpty())

    private val yearInName = Regex("""(?<![\p{L}\p{N}])(?:19|20)\d{2}(?![\p{L}\p{N}])""")

    /**
     * Es otra película: su nombre dice un año que no es el de esta ([movieYear], con uno de margen por los estrenos
     * entre dos años). Para «Amanecer en la cosecha» (2026) se ofrecía la primera «Sinsajo Parte 2 (2015)».
     * Manda el nombre del archivo; si no trae año, el del torrent. Los números que son parte del título ([titles]:
     * «1917», «Blade Runner 2049») no cuentan como año, y un pack «2012-2026» vale para lo que cae dentro.
     */
    fun isOtherYear(source: StreamSource, movieYear: Int, titles: List<String>): Boolean {
        val inTitle = titles.flatMap(::yearsIn).toSet()
        val years = (yearsIn(source.fileName.orEmpty()) - inTitle).ifEmpty { yearsIn(source.title) - inTitle }
        if (years.isEmpty()) return false
        return movieYear !in (years.min() - 1)..(years.max() + 1)
    }

    private fun yearsIn(text: String): Set<Int> = yearInName.findAll(text).map { it.value.toInt() }.toSet()

    fun isUnwanted(source: StreamSource): Boolean =
        isCinemaRip(source) || isLatinoOnly(source) || isOtherLanguage(source) || isDead(source)
}

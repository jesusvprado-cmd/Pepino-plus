package com.shieldstream.tv.data.repository

import java.text.Normalizer

/**
 * Las webs españolas (MejorTorrent, Wolfmax4k, DonTorrent…) se buscan por título y los addons mezclan series parecidas:
 * para "Dragon Ball" salen también Dragon Ball Z, GT y Super; para "Juego de tronos", "El juego de la pirámide";
 * para Spider-Man (1994), el "Marvel's Spider-Man" de 2017; para Friends, "Smiling Friends"… Se reproducía
 * OTRA serie. Aquí se saca el nombre de la serie de cada release (lo que va antes de "- Temporada", "[", "S01",
 * "1x01"…) y se compara con los nombres de TMDB (español, inglés, original).
 *
 * Prudente: si no se puede sacar un nombre claro (p. ej. series que se llaman como un año, "1923"), se deja pasar.
 * Probado contra lo que devolvía Peerflix el 27-oct-2026 para Dragon Ball, Friends, Dexter, Rick y Morty, Juego de
 * tronos, Los Simpson, La casa de papel, Lupin, Stranger Things y Spider-Man.
 */
internal object ShowNameFilter {

    /** Artículos que se ignoran al principio ("Los Simpsons" = "The Simpsons" = "Simpsons"). */
    private val ARTICLES = setOf("the", "a", "an", "el", "la", "los", "las", "un", "una", "les", "le", "il", "lo", "gli")

    /** Dónde acaba el nombre de la serie en una release. */
    private val SEPARATOR = Regex(
        // "01. The One…" (archivo de un pack que empieza por el número de episodio): sin nombre de serie.
        "^\\d{1,4}(?=[\\s._-])|" +
            "\\s+-\\s+|\\(|\\[|(?<![a-z0-9])(?:s\\d{1,2}(?:e\\d{0,3})?|t\\d{1,2}e\\d{1,3}|e\\d{2,4}|\\d{1,2}x\\d{1,3}(?:x\\d{1,3})*|" +
            "epis[oó]d(?:e|io)|ep|temporada|season|temp|" +
            "cap(?:itulo)?|complet[ao]|parte|primera|segunda|tercera|cuarta|quinta|(?:19|20)\\d{2}|\\d{3,4}p|hdtv|web|webrip|" +
            "bluray|bdrip|dvdrip|microhd)(?![a-z0-9])",
        RegexOption.IGNORE_CASE,
    )
    /** "La Casa De Papel AKA Money Heist": vale cualquiera de los dos nombres. */
    private val AKA = Regex("(?i)(?<![a-z])a\\.?k\\.?a\\.?(?![a-z])")
    private val LEADING_TAGS = Regex("^(\\[[^\\]]*\\]\\s*)+")
    /** «www.UIndex.org    -    Lost S01E01»: la web que lo subió no es el nombre de la serie. */
    private val LEADING_SITE = Regex("^[^\\p{L}\\p{N}\\[]*www\\.\\S+\\s*-\\s*", RegexOption.IGNORE_CASE)
    private val YEAR_IN_PARENS = Regex("\\(\\d{4}\\)")

    /**
     * true = la release es de este título (o no se puede saber). [titles]: sus nombres en TMDB.
     * [movie]: en películas el nombre puede quedar cortado en un número que es parte del título
     * ("Blade Runner 2049" → "Blade Runner"), así que también vale si el título empieza por lo que se ha sacado.
     */
    fun matches(release: String, titles: List<String>, movie: Boolean = false): Boolean {
        val keys = titleKeys(titles)
        return showPart(release).split(AKA).any { part ->
            val releaseKey = key(words(part))
            // Sin nombre claro: muy corto, o solo números (archivos de un pack: "101 - The One Where….mkv").
            releaseKey.length < 3 || releaseKey.none { it.isLetter() } || releaseKey in keys ||
                (movie && keys.any { it.startsWith(releaseKey) })
        }
    }

    /**
     * Para buscadores que aciertan con nombres largos pero con los cortos se conforman con algo parecido (Comet daba
     * «Cider Vinegar» para «C.I.D.»): solo se mira cuando alguno de los nombres es corto. [names]: nombre del torrent y
     * del archivo; basta con que en uno salga el título como palabras enteras. No se pide el nombre exacto, como en
     * [matches]: «House MD», «Dr House» o «Доктор Хаус / House M.D.» son buenas y se perdían (90 de 155 en House).
     */
    fun matchesShortName(names: List<String>, titles: List<String>, movie: Boolean = false): Boolean {
        val keys = titleKeys(titles).filter { it.isNotEmpty() }
        if (names.isEmpty() || keys.none { it.length <= SHORT_NAME }) return true
        return names.any { name -> matches(name, titles, movie) || keys.any { hasWholeWords(words(name), it) } }
    }

    /** [key] sale en [words] como una o varias palabras seguidas enteras («c», «i», «d» o «cid», pero no «cider»). */
    private fun hasWholeWords(words: List<String>, key: String): Boolean = words.indices.any { start ->
        var rest = key
        var i = start
        while (rest.isNotEmpty() && i < words.size && rest.startsWith(words[i])) rest = rest.removePrefix(words[i++])
        rest.isEmpty()
    }

    /**
     * La release lleva solo el título original ([original]) y ninguno de los que tiene en español o inglés ([local]):
     * «Skrzat.Nowy.poczatek.2025.P.WEB-DLRip» es la copia polaca de «Pixie» aunque no diga el idioma.
     */
    fun hasOnlyOriginalTitle(release: String, original: String, local: List<String>): Boolean {
        val originalKey = key(words(original))
        val releaseKey = key(words(showPart(release)))
        // Un título que no usa el alfabeto latino se queda sin letras: no se puede comparar.
        if (originalKey.length < 3 || releaseKey != originalKey) return false
        return titleKeys(local).none { it.startsWith(releaseKey) }
    }

    private const val SHORT_NAME = 5

    internal fun showPart(release: String): String {
        val s = release.trim().replace(LEADING_SITE, "").replace(LEADING_TAGS, "")
        val m = SEPARATOR.find(s) ?: return s
        return s.substring(0, m.range.first)
    }

    /** "Spider-Man: La serie animada" vale como tal y también como "Spider-Man". */
    private fun titleKeys(titles: List<String>): Set<String> = buildSet {
        titles.forEach { t ->
            val base = t.replace(YEAR_IN_PARENS, "")
            add(key(words(base)))
            if (':' in base) add(key(words(base.substringBefore(':'))))
        }
    }

    private fun words(s: String): List<String> =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }

    private fun key(words: List<String>): String {
        var i = 0
        while (i < words.size - 1 && words[i] in ARTICLES) i++
        return words.drop(i).joinToString("")
    }
}

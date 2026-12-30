package com.shieldstream.tv.data.repository

import com.shieldstream.tv.network.dto.TmdbContentRatingsDto
import com.shieldstream.tv.network.dto.TmdbReleaseDatesDto
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.Texts
import java.util.Locale

/**
 * Edad recomendada según TMDB: la de España y, si no la tiene, la de Estados Unidos y luego la de países con edades
 * parecidas. 0 es «todos los públicos»; null, que nadie la ha clasificado (no se inventa).
 */
internal object AgeRatings {
    private val SPANISH_ORDER = listOf("ES", "US", "DE", "FR", "GB", "PT")
    private val ENGLISH_ORDER = listOf("US", "GB", "ES", "DE", "FR", "PT")

    fun movie(dates: TmdbReleaseDatesDto?, english: Boolean): Int? = firstOf(english) { country ->
        dates?.results.orEmpty().filter { it.iso_3166_1 == country }.flatMap { c -> c.release_dates.map { it.certification } }
    }

    fun tv(ratings: TmdbContentRatingsDto?, english: Boolean): Int? = firstOf(english) { country ->
        ratings?.results.orEmpty().filter { it.iso_3166_1 == country }.map { it.rating }
    }

    private fun firstOf(english: Boolean, codes: (String) -> List<String>): Int? =
        (if (english) ENGLISH_ORDER else SPANISH_ORDER).firstNotNullOfOrNull { country -> codes(country).firstNotNullOfOrNull(::parse) }

    /** «16», «7/i» (España, infantil), «M/12» (Portugal), «12A» (Reino Unido), «PG-13»… Lo que no se conoce, null. */
    fun parse(raw: String): Int? {
        val code = raw.trim().uppercase(Locale.ROOT).removeSuffix("/I").trim()
        return when (code) {
            "A", "TP", "APTA", "ALL", "G", "TV-G", "TV-Y", "U", "PÚBLICOS", "PUBLICOS" -> 0
            "PG", "TV-Y7", "TV-PG" -> 7
            "PG-13", "TV-14" -> 13
            "R" -> 16
            "NC-17", "TV-MA", "R18", "X" -> 18
            else -> NUMBER.matchEntire(code)?.groupValues?.get(1)?.toInt()?.takeIf { it <= 18 }
        }
    }

    private val NUMBER = Regex("(?:M/|-)?(\\d{1,2})(?:A|AP|\\+)?")
}

/** Como se enseña: «TP» o «16+». */
internal fun Texts.ageRating(age: Int?): String? = when (age) {
    null -> null
    0 -> get(StringsR.string.data_all)
    else -> "$age+"
}

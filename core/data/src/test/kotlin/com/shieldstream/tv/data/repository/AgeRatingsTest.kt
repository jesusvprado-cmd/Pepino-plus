package com.shieldstream.tv.data.repository

import com.shieldstream.tv.network.dto.TmdbContentRatingDto
import com.shieldstream.tv.network.dto.TmdbContentRatingsDto
import com.shieldstream.tv.network.dto.TmdbReleaseCountryDto
import com.shieldstream.tv.network.dto.TmdbReleaseDateDto
import com.shieldstream.tv.network.dto.TmdbReleaseDatesDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgeRatingsTest {
    private fun movie(vararg countries: Pair<String, List<String>>) = TmdbReleaseDatesDto(
        countries.map { (country, codes) -> TmdbReleaseCountryDto(country, codes.map { TmdbReleaseDateDto(certification = it) }) },
    )

    @Test
    fun `entiende los codigos de cada pais`() {
        mapOf(
            "A" to 0, "A/i" to 0, "TP" to 0, "7" to 7, "7/i" to 7, "12" to 12, "16" to 16, "18" to 18, "X" to 18,
            "G" to 0, "PG" to 7, "PG-13" to 13, "R" to 16, "NC-17" to 18, "TV-Y7" to 7, "TV-14" to 13, "TV-MA" to 18,
            "0" to 0, "6" to 6, "U" to 0, "12A" to 12, "15" to 15, "R18" to 18, "M/12" to 12, "Públicos" to 0, " 16 " to 16,
        ).forEach { (code, age) -> assertEquals(code, age, AgeRatings.parse(code)) }
        listOf("", "NR", "Not Rated", "SC", "99", "M/").forEach { assertNull(it, AgeRatings.parse(it)) }
    }

    @Test
    fun `manda España y si falta se mira en los demas por orden`() {
        assertEquals(7, AgeRatings.movie(movie("US" to listOf("R"), "ES" to listOf("", "7/i")), english = false))
        assertEquals(16, AgeRatings.movie(movie("DE" to listOf("12"), "US" to listOf("R"), "ES" to listOf("")), english = false))
        assertEquals(12, AgeRatings.movie(movie("US" to listOf("NR"), "DE" to listOf("12"), "FR" to listOf("U")), english = false))
        assertEquals(16, AgeRatings.movie(movie("ES" to listOf("12"), "US" to listOf("R")), english = true))
    }

    @Test
    fun `sin clasificar no se inventa`() {
        assertNull(AgeRatings.movie(null, english = false))
        assertNull(AgeRatings.movie(movie("KR" to listOf("15"), "ES" to listOf("")), english = false))
        assertNull(AgeRatings.tv(TmdbContentRatingsDto(listOf(TmdbContentRatingDto("US", "NR"))), english = false))
        assertEquals(16, AgeRatings.tv(TmdbContentRatingsDto(listOf(TmdbContentRatingDto("ES", "16"))), english = false))
    }
}

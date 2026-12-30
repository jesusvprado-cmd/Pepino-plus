package com.shieldstream.tv.data.repository

import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.network.dto.TmdbImageDto
import com.shieldstream.tv.network.dto.TmdbImagesDto
import com.shieldstream.tv.network.dto.TmdbMovieDto
import com.shieldstream.tv.network.dto.TmdbSearchResultDto
import com.shieldstream.tv.network.dto.TmdbTvDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbMappersTest {

    @Test
    fun `movie and TV mappings share image URL and date rules`() {
        val movie = TmdbMovieDto(
            id = 1,
            title = "Movie",
            overview = "Overview",
            poster_path = "/poster.jpg",
            backdrop_path = "/backdrop.jpg",
            release_date = "2026-02-03",
            vote_average = 8.5,
        ).toCatalogItem()
        val tv = TmdbTvDto(
            id = 2,
            name = "Show",
            first_air_date = "2025-01-01",
        ).toCatalogItem()

        assertEquals(MediaType.MOVIE, movie.type)
        assertEquals("https://image.tmdb.org/t/p/w342/poster.jpg", movie.posterUrl)
        assertEquals("https://image.tmdb.org/t/p/w1280/backdrop.jpg", movie.backdropUrl)
        assertEquals(2026, movie.year)
        assertEquals(8.5f, movie.rating)
        assertEquals(MediaType.TV, tv.type)
        assertEquals(2025, tv.year)
        assertNull(tv.posterUrl)
    }

    @Test
    fun `search mapping rejects people and falls back to TV metadata`() {
        val show = TmdbSearchResultDto(
            id = 3,
            media_type = "tv",
            name = "Show",
            first_air_date = "2024-01-01",
        ).toCatalogItemOrNull()

        assertEquals(MediaType.TV, show?.type)
        assertEquals("Show", show?.title)
        assertEquals(2024, show?.year)
        assertNull(TmdbSearchResultDto(media_type = "person").toCatalogItemOrNull())
    }

    @Test
    fun `logo selection prefers the UI language and ignores SVG files`() {
        val images = TmdbImagesDto(
            logos = listOf(
                TmdbImageDto("/english.svg", "en", 100.0),
                TmdbImageDto("/english.png", "en", 10.0),
                TmdbImageDto("/spanish-low.png", "es", 2.0),
                TmdbImageDto("/spanish-high.png", "es", 8.0),
                TmdbImageDto("/none.png", null, 100.0),
            ),
        )

        assertEquals("https://image.tmdb.org/t/p/w500/spanish-high.png", TmdbImages.logo(images, "es"))
    }

    @Test
    fun `logo de España antes que el de México, y si no hay, el original`() {
        val homeAlone = TmdbImagesDto(
            logos = listOf(
                TmdbImageDto("/us.png", "en", 10.0, "US"),
                TmdbImageDto("/mx.png", "es", 3.3, "MX"),
                TmdbImageDto("/es.png", "es", 2.2, "ES"),
            ),
        )
        assertEquals("https://image.tmdb.org/t/p/w500/es.png", TmdbImages.logo(homeAlone, "es", "en"))

        val noSpain = TmdbImagesDto(
            logos = listOf(
                TmdbImageDto("/mx.png", "es", 9.0, "MX"),
                TmdbImageDto("/en.png", "en", 1.0, "US"),
                TmdbImageDto("/ja.png", "ja", 5.0, "JP"),
            ),
        )
        assertEquals("https://image.tmdb.org/t/p/w500/en.png", TmdbImages.logo(noSpain, "es", "en"))
    }

    @Test
    fun `con el original en otro alfabeto, antes el logo inglés, y sin él, el original`() {
        val anime = TmdbImagesDto(
            logos = listOf(
                TmdbImageDto("/ja.png", "ja", 9.0, "JP"),
                TmdbImageDto("/none.png", null, 9.0),
                TmdbImageDto("/en.png", "en", 1.0, "US"),
            ),
        )
        assertEquals("https://image.tmdb.org/t/p/w500/en.png", TmdbImages.logo(anime, "es", "ja"))
        val korean = TmdbImagesDto(logos = listOf(TmdbImageDto("/ko.png", "ko", 9.0, "KR"), TmdbImageDto("/none.png", null, 9.0)))
        assertEquals("https://image.tmdb.org/t/p/w500/ko.png#original", TmdbImages.logo(korean, "es", "ko"))
        val french = TmdbImagesDto(logos = listOf(TmdbImageDto("/fr.png", "fr", 1.0, "FR"), TmdbImageDto("/en.png", "en", 9.0, "US")))
        assertEquals("https://image.tmdb.org/t/p/w500/fr.png#original", TmdbImages.logo(french, "es", "fr"))
        // «Lupin» se llama igual en los dos idiomas: no hace falta escribirlo.
        assertEquals("https://image.tmdb.org/t/p/w500/fr.png", TmdbImages.logo(french, "es", "fr", sameTitle = true))
    }

    @Test
    fun `turkish titles are recognised by language or country`() {
        org.junit.Assert.assertTrue(TmdbTvDto(original_language = "tr").isUnwantedOrigin)
        org.junit.Assert.assertTrue(TmdbSearchResultDto(origin_country = listOf("TR")).isUnwantedOrigin)
        org.junit.Assert.assertTrue(TmdbMovieDto(original_language = "tr").isUnwantedOrigin)
        org.junit.Assert.assertFalse(TmdbTvDto(original_language = "es", origin_country = listOf("ES")).isUnwantedOrigin)
    }

    @Test
    fun `los títulos indios se reconocen por idioma o país, no las coproducciones en inglés`() {
        org.junit.Assert.assertTrue(TmdbTvDto(original_language = "hi", origin_country = listOf("IN")).isUnwantedOrigin)
        org.junit.Assert.assertTrue(TmdbMovieDto(original_language = "te").isUnwantedOrigin)
        org.junit.Assert.assertTrue(TmdbMovieDto(original_language = "ne").isUnwantedOrigin)
        org.junit.Assert.assertFalse(TmdbMovieDto(original_language = "en", origin_country = emptyList()).isUnwantedOrigin)
        org.junit.Assert.assertTrue(TmdbSearchResultDto(original_language = "en", origin_country = listOf("IN")).isUnwantedOrigin)
        org.junit.Assert.assertFalse(TmdbMovieDto(original_language = "en", origin_country = listOf("GB", "IN")).isUnwantedOrigin)
    }
}

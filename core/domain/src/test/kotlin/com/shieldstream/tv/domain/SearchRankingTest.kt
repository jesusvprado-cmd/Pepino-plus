package com.shieldstream.tv.domain

import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRankingTest {

    @Test
    fun `titles starting with the query go first, then word matches, then the rest`() {
        val items = listOf(
            item("1", "Spider-Man: Lejos de casa"),
            item("2", "Far Cry"),
            item("3", "Un puente lejano"),
            item("4", "The Far Pavilions"),
            item("5", "Fargo", MediaType.TV),
        )

        val ranked = SearchRanking.rank("far", items)

        assertEquals(listOf("Far Cry", "Fargo", "The Far Pavilions", "Spider-Man: Lejos de casa", "Un puente lejano"), ranked.map { it.title })
    }

    @Test
    fun `known titles go first within the same group`() {
        val fargo = item("5", "Fargo", MediaType.TV)
        val items = listOf(item("2", "Far Cry"), fargo)

        val ranked = SearchRanking.rank("far", items, knownKeys = setOf(fargo.key))

        assertEquals(listOf("Fargo", "Far Cry"), ranked.map { it.title })
    }

    @Test
    fun `case and accents do not matter`() {
        val items = listOf(item("1", "Otra cosa"), item("2", "Pelé"))

        assertEquals("Pelé", SearchRanking.rank("PELE", items).first().title)
    }

    @Test
    fun `blank query keeps the original order`() {
        val items = listOf(item("1", "B"), item("2", "A"))

        assertEquals(items, SearchRanking.rank("  ", items))
    }

    private fun item(id: String, title: String, type: MediaType = MediaType.MOVIE) = CatalogItem(
        id = id,
        imdbId = null,
        type = type,
        title = title,
        overview = "",
        posterUrl = "p",
        backdropUrl = null,
        year = null,
        rating = null,
    )
}

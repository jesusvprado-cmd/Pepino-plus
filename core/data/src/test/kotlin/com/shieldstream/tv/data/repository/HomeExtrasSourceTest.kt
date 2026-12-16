package com.shieldstream.tv.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.data.security.TokenStore
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.network.api.TmdbApi
import com.shieldstream.tv.network.dto.TmdbMovieDto
import com.shieldstream.tv.network.dto.TmdbPaginated
import com.shieldstream.tv.strings.Texts
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HomeExtrasSourceTest {

    @Test
    fun `classic category has one row per era with highly rated movie filters`() = runTest {
        val tmdb = mockk<TmdbApi>()
        val store = mockk<TokenStore>()
        val queries = mutableListOf<Map<String, String>>()
        every { store.tmdbKey } returns "tmdb-key"
        coEvery { tmdb.discoverMovieQuery("tmdb-key", capture(queries)) } returns TmdbPaginated(
            results = listOf(TmdbMovieDto(id = 1, poster_path = "/poster.jpg")),
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = HomeExtrasSource(tmdb, context, store, mockk<Texts>(relaxed = true))

        val rows = source.categoryRows(Category.CLASSICS, HomeFilter.MOVIES)

        assertEquals(3, rows.size)
        // Edad de oro, años 60 y 70, años 80 y 90: cada película en una sola época.
        assertEquals(
            listOf(null to "1959-12-31", "1960-01-01" to "1979-12-31", "1980-01-01" to "1999-12-31"),
            queries.map { it["primary_release_date.gte"] to it.getValue("primary_release_date.lte") }
                .sortedBy { it.second },
        )
        queries.forEach { query ->
            assertEquals("false", query["include_adult"])
            assertEquals("1", query["page"])
            assertEquals("popularity.desc", query["sort_by"])
            assertEquals("7.5", query["vote_average.gte"])
            assertEquals("300", query["vote_count.gte"])
        }
        coVerify(exactly = 0) { tmdb.discoverTvQuery(any(), any()) }
    }
}

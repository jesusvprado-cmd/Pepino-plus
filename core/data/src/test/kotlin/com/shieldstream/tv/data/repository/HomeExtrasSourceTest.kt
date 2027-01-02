package com.shieldstream.tv.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.data.security.TokenStore
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.domain.ReleaseWindowRepository
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.ReleaseWindow
import com.shieldstream.tv.network.api.TmdbApi
import com.shieldstream.tv.network.dto.TmdbMovieDto
import com.shieldstream.tv.network.dto.TmdbMovieDetailDto
import com.shieldstream.tv.network.dto.TmdbPaginated
import com.shieldstream.tv.network.dto.TmdbSearchResultDto
import com.shieldstream.tv.network.dto.TmdbTvDetailDto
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

    @Test
    fun `releases keep a category for this year and another for last year`() = runTest {
        val thisYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        listOf(Category.NEW_RELEASES to thisYear, Category.LAST_YEAR_RELEASES to thisYear - 1).forEach { (category, year) ->
            val tmdb = mockk<TmdbApi>()
            val store = mockk<TokenStore>()
            val queries = mutableListOf<Map<String, String>>()
            every { store.tmdbKey } returns "tmdb-key"
            coEvery { tmdb.discoverMovieQuery("tmdb-key", capture(queries)) } returns TmdbPaginated(
                results = listOf(TmdbMovieDto(id = 1, poster_path = "/poster.jpg")),
            )
            val source = HomeExtrasSource(tmdb, ApplicationProvider.getApplicationContext(), store, mockk<Texts>(relaxed = true))

            assertEquals(4, source.categoryRows(category, HomeFilter.MOVIES).size)
            assertEquals(setOf(year.toString()), queries.map { it["primary_release_year"] }.toSet())
            assertEquals(0, source.categoryRows(category, HomeFilter.TV).size)
        }
    }

    @Test
    fun `home billboard shows new home releases and leaves out cinema only movies`() = runTest {
        val today = java.time.LocalDate.now().toString()
        fun trending(id: Int, type: String) =
            TmdbSearchResultDto(id = id, media_type = type, poster_path = "/p.jpg", backdrop_path = "/b.jpg", release_date = today, vote_count = 500)
        val tmdb = mockk<TmdbApi>()
        val store = mockk<TokenStore>()
        every { store.tmdbKey } returns "tmdb-key"
        coEvery { tmdb.trendingAllWeek(any(), any()) } returns TmdbPaginated(
            results = listOf(trending(CINEMA_ONLY, "movie"), trending(2, "movie"), trending(3, "tv")),
        )
        coEvery { tmdb.discoverMovieQuery(any(), any()) } returns TmdbPaginated(
            results = listOf(10, 11).map { TmdbMovieDto(id = it, poster_path = "/p.jpg", backdrop_path = "/b.jpg") },
        )
        coEvery { tmdb.movieDetails(any(), any(), any()) } answers { TmdbMovieDetailDto(id = firstArg(), title = "Movie", backdrop_path = "/b.jpg") }
        coEvery { tmdb.tvDetails(any(), any(), any()) } answers { TmdbTvDetailDto(id = firstArg(), name = "Show", backdrop_path = "/b.jpg") }
        val windows = mockk<ReleaseWindowRepository>()
        coEvery { windows.window(any()) } returns ReleaseWindow.AVAILABLE
        coEvery { windows.window(CINEMA_ONLY.toString()) } returns ReleaseWindow.IN_CINEMAS
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = HomeExtrasSource(tmdb, context, store, mockk<Texts>(relaxed = true), windows)

        val ids = source.featured(HomeFilter.ALL).map { it.item.id }

        assertEquals(listOf("10", "2", "3", "11"), ids)
        // El mismo día no cambian; lo que el perfil empieza a ver desaparece.
        assertEquals(ids, source.featured(HomeFilter.ALL).map { it.item.id })
        assertEquals(listOf("10", "2", "11"), source.featured(HomeFilter.ALL, isMine = { _, id -> id == 3 }).map { it.item.id })
    }

    @Test
    fun `after updating Home starts with the billboards it had, without checking links`() = runTest {
        val tmdb = mockk<TmdbApi>()
        val store = mockk<TokenStore>()
        every { store.tmdbKey } returns "tmdb-key"
        coEvery { tmdb.movieDetails(any(), any(), any()) } answers { TmdbMovieDetailDto(id = firstArg(), title = "Movie", backdrop_path = "/b.jpg") }
        coEvery { tmdb.tvDetails(any(), any(), any()) } answers { TmdbTvDetailDto(id = firstArg(), name = "Show", backdrop_path = "/b.jpg") }
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("featured", Context.MODE_PRIVATE).edit()
            .putString("week5_ALL", "2026-W53|MOVIE:1:NEW|TV:2:POPULAR|MOVIE:3:ACCLAIMED").commit()
        var checked = 0
        val source = HomeExtrasSource(tmdb, context, store, mockk<Texts>(relaxed = true))

        val ids = source.featured(HomeFilter.ALL) { _, _ -> checked++; true }.map { it.item.id }

        assertEquals(listOf("1", "2", "3"), ids.sorted())
        assertEquals(0, checked)
    }

    @Test
    fun `movies billboard goes by real links, even against TMDB`() = runTest {
        val today = java.time.LocalDate.now().toString()
        fun trending(id: Int) =
            TmdbSearchResultDto(id = id, media_type = "movie", poster_path = "/p.jpg", backdrop_path = "/b.jpg", release_date = today, vote_count = 500)
        val tmdb = mockk<TmdbApi>()
        val store = mockk<TokenStore>()
        every { store.tmdbKey } returns "tmdb-key"
        coEvery { tmdb.trendingAllWeek(any(), any()) } returns TmdbPaginated(results = listOf(1, 2, 3).map(::trending))
        coEvery { tmdb.movieDetails(any(), any(), any()) } answers { TmdbMovieDetailDto(id = firstArg(), title = "Movie", backdrop_path = "/b.jpg") }
        val windows = mockk<ReleaseWindowRepository>()
        coEvery { windows.window(any()) } returns ReleaseWindow.AVAILABLE
        coEvery { windows.window("1") } returns ReleaseWindow.IN_CINEMAS
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = HomeExtrasSource(tmdb, context, store, mockk<Texts>(relaxed = true), windows)
        // 1: TMDB dice cines y se estrenó hoy → fuera aunque digan que hay enlaces. 2: sin enlaces buenos → fuera. 3: no se pudo mirar → TMDB.
        val links = mapOf(1 to true, 2 to false, 3 to null)

        val ids = source.featured(HomeFilter.MOVIES) { id, _ -> links[id] }.map { it.item.id }

        // 1 se estrenó hoy en cines: ni se miran sus enlaces (los «1080p» de estos días son grabaciones de cine).
        assertEquals(listOf("3"), ids.sorted())
    }

    @Test
    fun `only recent movies are checked and unknown ones stay`() = runTest {
        val today = java.time.LocalDate.parse("2026-12-23")
        val windows = mockk<ReleaseWindowRepository>()
        coEvery { windows.window("1") } returns ReleaseWindow.IN_CINEMAS
        coEvery { windows.window("2") } returns null
        coEvery { windows.window("3") } returns ReleaseWindow.UPCOMING
        val movies = listOf(1 to "2026-12-01", 2 to "2026-12-01", 3 to null, 4 to "1999-05-01")

        val kept = windows.withoutCinemaOnly(movies, today, releaseDate = { it.second }, id = { it.first })

        assertEquals(listOf(2, 4), kept.map { it.first })
        coVerify(exactly = 0) { windows.window("4") }
    }

    private companion object {
        const val CINEMA_ONLY = 1
    }
}

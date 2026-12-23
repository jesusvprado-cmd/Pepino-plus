package com.shieldstream.tv.data.repository

import com.shieldstream.tv.domain.ReleaseWindowRepository
import com.shieldstream.tv.model.ReleaseWindow
import java.time.LocalDate
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Las películas que han salido en casa en los últimos meses llevan como mucho este tiempo estrenadas. */
private const val NEW_MOVIE_DAYS = 90L

/** Más atrás no se pregunta: una película de hace más de un año ya no está solo en cines. */
private const val CHECK_DAYS = 365L

/** Consulta de TMDB: películas que ya se pueden ver en casa (estreno digital o en disco) en los últimos meses. */
internal fun newMoviesQuery(page: Int = 1, today: LocalDate = LocalDate.now()): Map<String, String> = mapOf(
    "with_release_type" to "4|5",
    "release_date.gte" to today.minusDays(NEW_MOVIE_DAYS).toString(),
    // Sin esto se colaban reediciones de películas antiguas («The Holiday», de 2006).
    "primary_release_date.gte" to today.minusYears(1).toString(),
    "release_date.lte" to today.toString(),
    "sort_by" to "popularity.desc",
    "vote_count.gte" to "10",
    "page" to page.toString(),
)

/**
 * Quita las que siguen solo en cines o sin estrenar: aún no tienen enlaces. Solo se pregunta por las recientes; si no
 * se puede saber (sin red), se dejan.
 */
internal suspend fun <T> ReleaseWindowRepository?.withoutCinemaOnly(
    movies: List<T>,
    today: LocalDate = LocalDate.now(),
    releaseDate: (T) -> String?,
    id: (T) -> Int,
): List<T> {
    val windows = this ?: return movies
    val limit = today.minusDays(CHECK_DAYS).toString()
    return coroutineScope {
        movies.map { movie ->
            async {
                val date = releaseDate(movie).orEmpty()
                val old = date.isNotEmpty() && date < limit
                movie.takeIf { old || (windows.window(id(movie).toString()) ?: ReleaseWindow.AVAILABLE) == ReleaseWindow.AVAILABLE }
            }
        }.awaitAll().filterNotNull()
    }
}

package com.shieldstream.tv.model

data class WatchProgress(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val sourceId: String? = null,
) {
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val isWatched: Boolean
        get() = durationMs > 0 && fraction >= WATCHED_FRACTION

    val isResumable: Boolean
        get() = !isWatched && positionMs >= MIN_RESUME_MS

    /**
     * Se ha visto de verdad (terminado o al menos [MIN_RESUME_MS]). Unos segundos sueltos (abrir un episodio por error,
     * una fuente que falla) no cuentan para decidir por dónde va una serie.
     */
    val isMeaningful: Boolean
        get() = isWatched || positionMs >= MIN_RESUME_MS

    val remainingMs: Long
        get() = (durationMs - positionMs).coerceAtLeast(0L)

    companion object {
        const val WATCHED_FRACTION = 0.93f
        const val MIN_RESUME_MS = 30_000L

        fun movieKey(movieId: String) = "movie:$movieId"

        fun episodeKey(showId: String, season: Int, episode: Int) = "tv:$showId:$season:$episode"

        fun showPrefix(showId: String) = "tv:$showId:"
    }
}

/** Películas y series empezadas o vistas de verdad ([WatchProgress.isMeaningful]), por tipo e id de TMDB. */
fun Map<String, WatchProgress>.startedTitles(): Set<Pair<MediaType, String>> = entries
    .filter { it.value.isMeaningful }
    .mapNotNullTo(HashSet()) { (key, _) ->
        val parts = key.split(':')
        when {
            parts.size < 2 -> null
            parts[0] == "movie" -> MediaType.MOVIE to parts[1]
            parts[0] == "tv" -> MediaType.TV to parts[1]
            else -> null
        }
    }

package com.shieldstream.tv.domain

import com.shieldstream.tv.model.Episode
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.WatchProgress
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object NewEpisodes {
    const val MAX_CANDIDATES = 15
    // 60 días (antes 30, a petición del dueño: con 30 casi nunca salía más de una serie).
    const val RECENT_DAYS = 60
    const val UPCOMING_DAYS = 30

    fun candidateIds(
        progress: Map<String, WatchProgress>,
        myList: List<MyListEntry>,
        filter: HomeFilter,
        followedShowIds: Set<String> = emptySet(),
        maxItems: Int = MAX_CANDIDATES,
        hiddenShowIds: Set<String> = emptySet(),
    ): List<String> {
        if (filter == HomeFilter.MOVIES) return emptyList()
        // Solo series que se han visto de verdad: unos segundos (un vídeo de error del addon, una prueba) no cuentan.
        val watchedShows = progress.entries
            .filter { (key, value) -> key.startsWith("tv:") && value.isMeaningful }
            .sortedByDescending { it.value.updatedAt }
            .mapNotNull { (key, _) -> key.split(':').getOrNull(1) }
        val listedShows = myList.filter { it.type == MediaType.TV }.map { it.id }
        return (watchedShows + followedShowIds + listedShows).distinct().filter { it !in hiddenShowIds }.take(maxItems)
    }

    fun dateWindow(now: Long): Pair<String, String> {
        val calendar = Calendar.getInstance().apply { timeInMillis = now }
        val today = isoDate(calendar.time)
        calendar.add(Calendar.DAY_OF_YEAR, -RECENT_DAYS)
        return isoDate(calendar.time) to today
    }

    fun futureDate(now: Long, days: Int = UPCOMING_DAYS): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = now }
        calendar.add(Calendar.DAY_OF_YEAR, days)
        return isoDate(calendar.time)
    }

    fun isNew(
        showId: String,
        episode: Episode,
        watchedKeys: Set<String>,
        cutoffDate: String,
        today: String,
        dismissedKeys: Set<String> = emptySet(),
    ): Boolean {
        val airDate = episode.airDate?.takeIf { ISO_DATE.matches(it) } ?: return false
        if (episode.season <= 0 || episode.number <= 0 || airDate !in cutoffDate..today) return false
        val key = WatchProgress.episodeKey(showId, episode.season, episode.number)
        return key !in watchedKeys && key !in dismissedKeys
    }

    fun isUpcoming(episode: Episode, today: String, endDate: String): Boolean {
        val airDate = episode.airDate?.takeIf { ISO_DATE.matches(it) } ?: return false
        return episode.season > 0 && episode.number > 0 && airDate > today && airDate <= endDate
    }

    /**
     * Si un episodio ya se ha estrenado, sabiendo solo el último emitido y el próximo anunciado de la serie. Sin datos
     * se da por estrenado: es mejor ofrecerlo que cortar una serie completa.
     */
    fun isReleased(season: Int, number: Int, latest: Episode?, upcoming: Episode?, today: String): Boolean {
        val next = upcoming?.takeIf { it.season > 0 }
        val nextDate = next?.airDate?.takeIf { ISO_DATE.matches(it) }
        if (next != null && nextDate != null) {
            return if (nextDate > today) isBefore(season, number, next) else !isBefore(next.season, next.number, season, number)
        }
        val last = latest?.takeIf { it.season > 0 } ?: return true
        // Una temporada posterior a la del último emitido está anunciada, pero sin fecha.
        return season <= last.season
    }

    private fun isBefore(season: Int, number: Int, other: Episode) = isBefore(season, number, other.season, other.number)

    private fun isBefore(season: Int, number: Int, otherSeason: Int, otherNumber: Int): Boolean =
        season < otherSeason || (season == otherSeason && number < otherNumber)

    private fun isoDate(date: Date): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    private val ISO_DATE = Regex("\\d{4}-\\d{2}-\\d{2}")
}

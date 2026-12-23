package com.shieldstream.tv.data.repository

import android.content.Context
import android.util.Log
import com.shieldstream.tv.data.security.TokenStore
import com.shieldstream.tv.domain.ReleaseWindowRepository
import com.shieldstream.tv.model.ReleaseDateEntry
import com.shieldstream.tv.model.ReleaseWindow
import com.shieldstream.tv.model.ReleaseWindows
import com.shieldstream.tv.network.api.TmdbApi
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Guarda en disco si cada película ya salió en casa. «Disponible» no cambia y no se vuelve a preguntar; «solo en
 * cines» o «sin estrenar» se vuelve a comprobar pasadas [RECHECK_MS]. Como mucho [CONCURRENCY] consultas a la vez.
 */
@Singleton
class ReleaseWindowRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    private val tmdb: TmdbApi,
    private val store: TokenStore,
) : ReleaseWindowRepository {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val permits = Semaphore(CONCURRENCY)
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val checkedAt = ConcurrentHashMap<String, Long>()
    private val _windows = MutableStateFlow<Map<String, ReleaseWindow>>(emptyMap())
    override val windows: StateFlow<Map<String, ReleaseWindow>> = _windows.asStateFlow()

    init {
        scope.launch {
            val loaded = HashMap<String, ReleaseWindow>()
            for ((id, raw) in prefs.all) {
                val parts = (raw as? String)?.split("|") ?: continue
                val window = runCatching { ReleaseWindow.valueOf(parts[0]) }.getOrNull() ?: continue
                loaded[id] = window
                parts.getOrNull(1)?.toLongOrNull()?.let { checkedAt[id] = it }
            }
            _windows.update { loaded + it }
        }
    }

    override fun request(movieId: String) {
        if (saved(movieId) != null || !inFlight.add(movieId)) return
        scope.launch {
            try {
                load(movieId)
            } finally {
                inFlight.remove(movieId)
            }
        }
    }

    override suspend fun window(movieId: String): ReleaseWindow? = saved(movieId) ?: load(movieId)

    /** Lo que ya se sabe, si no hay que volver a preguntarlo. */
    private fun saved(movieId: String): ReleaseWindow? = _windows.value[movieId]?.takeIf {
        it == ReleaseWindow.AVAILABLE || System.currentTimeMillis() - (checkedAt[movieId] ?: 0L) < RECHECK_MS
    }

    private suspend fun load(movieId: String): ReleaseWindow? {
        // Series: «tv_<id>» (otra tabla de ids en TMDB). Sin estrenar = ningún capítulo emitido todavía.
        val isTv = movieId.startsWith(TV_PREFIX)
        val id = movieId.removePrefix(TV_PREFIX).toIntOrNull() ?: return null
        return try {
            permits.withPermit {
                val key = store.tmdbKey ?: return@withPermit null
                val window = if (isTv) {
                    val show = tmdb.tvDetails(id, key, append = "")
                    val today = LocalDate.now()
                    val first = show.first_air_date?.let(::parseDate)
                    val aired = show.last_episode_to_air != null || (first != null && !first.isAfter(today))
                    if (aired) ReleaseWindow.AVAILABLE else ReleaseWindow.UPCOMING
                } else {
                    val dto = tmdb.movieReleaseDates(id, key)
                    val dates = dto.results.flatMap { country ->
                        country.release_dates.map {
                            ReleaseDateEntry(it.type, parseDate(it.release_date), festival = it.note.contains("fest", ignoreCase = true))
                        }
                    }
                    ReleaseWindows.classify(dates, LocalDate.now())
                }
                val now = System.currentTimeMillis()
                checkedAt[movieId] = now
                prefs.edit().putString(movieId, if (window == ReleaseWindow.AVAILABLE) window.name else "${window.name}|$now").apply()
                _windows.update { it + (movieId to window) }
                window
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ReleaseWindow", "Fechas de estreno de $movieId: ${e.message}")
            null
        }
    }

    private fun parseDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()

    private companion object {
        // v2: los festivales ya no cuentan como cines; lo guardado antes como «disponible» se vuelve a mirar.
        const val PREFS = "release_windows_v2"
        const val TV_PREFIX = "tv_"
        const val CONCURRENCY = 3
        const val RECHECK_MS = 12L * 60 * 60 * 1000
    }
}

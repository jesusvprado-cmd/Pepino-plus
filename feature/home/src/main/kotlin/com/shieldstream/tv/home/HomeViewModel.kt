package com.shieldstream.tv.home

import kotlinx.coroutines.flow.map
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.Texts
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shieldstream.tv.domain.CatalogRepository
import com.shieldstream.tv.domain.EpisodeReleaseRepository
import com.shieldstream.tv.domain.EpisodeTrackingRepository
import com.shieldstream.tv.domain.SettingsRepository
import com.shieldstream.tv.domain.MyListRepository
import com.shieldstream.tv.domain.ProfileRepository
import com.shieldstream.tv.domain.TraktRepository
import com.shieldstream.tv.domain.NewEpisodes
import com.shieldstream.tv.domain.UpNext
import com.shieldstream.tv.domain.UpNextCandidate
import com.shieldstream.tv.domain.ContinueEntry
import com.shieldstream.tv.domain.ContinueWatching
import com.shieldstream.tv.domain.WatchProgressRepository
import com.shieldstream.tv.domain.mapConcurrent
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.CatalogRow
import com.shieldstream.tv.model.ContinueInfo
import com.shieldstream.tv.model.Episode
import com.shieldstream.tv.model.FeaturedItem
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.ReleaseWindow
import com.shieldstream.tv.model.RowStyle
import com.shieldstream.tv.model.UpNextInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Error(val message: String) : HomeUiState
    data class Content(val rows: List<CatalogRow>, val featured: List<FeaturedItem> = emptyList()) : HomeUiState
}

private data class HomeRowQuery(
    val filter: HomeFilter,
    val maxItems: Int,
)

private data class NewEpisodeQuery(
    val showIds: List<String>,
    val watchedKeys: Set<String>,
    val dismissedKeys: Set<String>,
    val maxItems: Int,
)

private data class UpNextQuery(
    val candidates: List<UpNextCandidate>,
    val watchedKeys: Set<String>,
    val dismissedKeys: Set<String>,
    val maxItems: Int,
)

private data class RecommendationQuery(
    val filter: HomeFilter,
    val profileId: String,
    val traktUser: String?,
    val kids: Boolean,
    val maxItems: Int,
)

/** La portada de lo último a medias; [ready] es false hasta saber si hay (para que no aparezca de golpe). */
private data class ResumeSlide(val ready: Boolean, val item: FeaturedItem? = null)

private data class RecommendationResult(
    val query: RecommendationQuery,
    val rows: List<CatalogRow>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val watchProgress: WatchProgressRepository,
    private val episodeReleases: EpisodeReleaseRepository,
    private val tracking: EpisodeTrackingRepository,
    settings: SettingsRepository,
    private val myList: MyListRepository,
    profiles: ProfileRepository,
    private val trakt: TraktRepository,
    private val texts: Texts,
    private val preloader: HomePreloader,
    private val releaseWindows: com.shieldstream.tv.domain.ReleaseWindowRepository,
) : ViewModel() {

    val kidsProfile: Boolean = profiles.active.value.kids

    val hiddenCategories: StateFlow<Set<String>> = settings.hiddenCategories
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)

    private val continueRows = MutableStateFlow<List<CatalogRow>?>(null)
    private val filterFlow = MutableStateFlow<HomeFilter?>(null)
    private val homeRowQuery = combine(filterFlow.filterNotNull(), settings.homeRowItemLimit) { filter, maxItems ->
        HomeRowQuery(filter, maxItems)
    }

    private val newEpisodeRows = MutableStateFlow<List<CatalogRow>?>(null)

    private val myListRows = MutableStateFlow<List<CatalogRow>?>(null)

    private val upNextRows = MutableStateFlow<List<CatalogRow>>(emptyList())

    private val recommendationRows = MutableStateFlow<List<CatalogRow>>(emptyList())

    private val resumeSlide = MutableStateFlow(ResumeSlide(ready = false))

    /** Solo en el Inicio: Películas y Series empiezan con sus portadas. */
    private val homeResumeSlide = combine(resumeSlide, filterFlow) { slide, filter ->
        if (filter == HomeFilter.ALL) slide else ResumeSlide(ready = true)
    }

    private val trailingRows = combine(myListRows, recommendationRows) { listRow, recommendationRow ->
        listRow?.plus(recommendationRow)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        _uiState,
        continueRows,
        newEpisodeRows,
        upNextRows,
        trailingRows,
    ) { catalog, continueRow, newRow, upNextRow, trailingRow ->
        when {
            catalog !is HomeUiState.Content -> catalog
            continueRow == null || newRow == null || trailingRow == null -> HomeUiState.Loading
            else -> {
                val releases = newRow.flatMap { it.newEpisodes.entries }.associate { it.key to it.value }
                val counts = newRow.flatMap { it.newEpisodeCounts.entries }.associate { it.key to it.value }
                val rows = continueRow + upNextRow + newRow + trailingRow + catalog.rows
                catalog.copy(
                    rows = rows.map { row ->
                        if (row.style == RowStyle.NEW_EPISODES || row.style == RowStyle.UP_NEXT || releases.isEmpty()) return@map row
                        row.copy(
                            newEpisodes = row.items.mapNotNull { item ->
                                releases[item.key]?.let { episode -> item.key to episode }
                            }.toMap(),
                            newEpisodeCounts = row.items.mapNotNull { item ->
                                counts[item.key]?.let { count -> item.key to count }
                            }.toMap(),
                        )
                    },
                )
            }
        }
    }.combine(settings.homeRowItemLimit) { state, maxItems ->
        if (state !is HomeUiState.Content) return@combine state
        state.copy(
            rows = state.rows.map { row ->
                if (row.style == RowStyle.CONTINUE) row else row.withItemLimit(maxItems)
            },
        )
    }.combine(homeResumeSlide) { state, slide ->
        when {
            state !is HomeUiState.Content -> state
            !slide.ready -> HomeUiState.Loading
            else -> state.copy(featured = withResumeFirst(slide.item, state.featured))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState.Loading)

    private var loadedFilter: HomeFilter? = null
    /** Máximo de títulos por fila (Ajustes): decide cuántas páginas se piden a TMDB. */
    private val rowItemLimit = settings.homeRowItemLimit
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsRepository.DEFAULT_HOME_ROW_ITEM_LIMIT)
    private var loadedLimit: Int? = null
    private var prefetchJob: Job? = null

    init {
        // Tras mucho rato fuera, la intro recarga el Inicio: se cambia sin pasar por la pantalla de carga.
        viewModelScope.launch {
            preloader.refreshed.collect { version ->
                val filter = loadedFilter
                if (version > 0 && filter != null) load(filter, force = true, silent = true)
            }
        }
        // Al cambiar "Elementos por fila de Inicio" se vuelven a pedir las filas con el nuevo tamaño.
        viewModelScope.launch {
            rowItemLimit.collect { limit ->
                val filter = loadedFilter
                if (filter != null && loadedLimit != null && limit != loadedLimit) load(filter, force = true)
            }
        }
        viewModelScope.launch {
            combine(filterFlow.filterNotNull(), watchProgress.progress) { filter, all ->
                ContinueWatching.entries(all, filter)
            }
                .distinctUntilChanged()
                .mapLatest { entries -> listOfNotNull(buildContinueRow(entries)) }
                .collect { continueRows.value = it }
        }
        viewModelScope.launch {
            watchProgress.progress.map { ContinueWatching.entries(it, HomeFilter.ALL).firstOrNull() }
                .distinctUntilChanged()
                .mapLatest { entry -> ResumeSlide(ready = true, item = entry?.let { buildResumeSlide(it) }) }
                .collect { resumeSlide.value = it }
        }
        viewModelScope.launch {
            combine(
                homeRowQuery,
                watchProgress.progress,
                myList.entries,
                tracking.followedShowIds.combine(tracking.hiddenShowIds) { followed, hidden -> followed to hidden },
                tracking.dismissedEpisodeKeys,
            ) { rowQuery, progress, list, (followed, hidden), dismissed ->
                NewEpisodeQuery(
                    showIds = NewEpisodes.candidateIds(
                        progress,
                        list,
                        rowQuery.filter,
                        followed,
                        maxItems = rowQuery.maxItems,
                        hiddenShowIds = hidden,
                    ),
                    watchedKeys = progress.filterValues { it.isWatched }.keys,
                    dismissedKeys = dismissed,
                    maxItems = rowQuery.maxItems,
                )
            }
                .distinctUntilChanged()
                .mapLatest { query -> listOfNotNull(buildNewEpisodesRow(query)) }
                .collect { newEpisodeRows.value = it }
        }
        viewModelScope.launch {
            combine(homeRowQuery, myList.entries) { rowQuery, entries ->
                entries.filter {
                    when (rowQuery.filter) {
                        HomeFilter.ALL -> true
                        HomeFilter.MOVIES -> it.type == MediaType.MOVIE
                        HomeFilter.TV -> it.type == MediaType.TV
                    }
                }.take(rowQuery.maxItems)
            }
                .distinctUntilChanged()
                .mapLatest { entries -> listOfNotNull(buildMyListRow(entries)) }
                .collect { myListRows.value = it }
        }
        viewModelScope.launch {
            combine(
                homeRowQuery,
                watchProgress.progress,
                tracking.dismissedEpisodeKeys,
            ) { rowQuery, progress, dismissed ->
                UpNextQuery(
                    candidates = UpNext.candidates(progress, rowQuery.filter, maxItems = rowQuery.maxItems),
                    watchedKeys = progress.filterValues { it.isWatched }.keys,
                    dismissedKeys = dismissed,
                    maxItems = rowQuery.maxItems,
                )
            }
                .distinctUntilChangedBy { query ->
                    // Position saves change updatedAt without changing the target inputs.
                    query.copy(candidates = query.candidates.map { it.copy(updatedAt = 0L) })
                }
                .mapLatest { query -> listOfNotNull(buildUpNextRow(query)) }
                .collect { upNextRows.value = it }
        }
        viewModelScope.launch {
            combine(homeRowQuery, profiles.active) { rowQuery, profile ->
                RecommendationQuery(
                    rowQuery.filter,
                    profile.id,
                    profile.traktUser,
                    profile.kids,
                    rowQuery.maxItems,
                )
            }
                .distinctUntilChanged()
                .onEach { recommendationRows.value = emptyList() }
                .mapLatest { query -> RecommendationResult(query, listOfNotNull(buildRecommendationsRow(query))) }
                .collect { result ->
                    val profile = profiles.active.value
                    val query = result.query
                    if (
                        filterFlow.value == query.filter &&
                        profile.id == query.profileId &&
                        profile.traktUser == query.traktUser &&
                        profile.kids == query.kids
                    ) {
                        recommendationRows.value = result.rows
                    } else {
                        Log.d(TAG, "Ignoring stale recommendations for ${query.filter}")
                    }
                }
        }
    }

    fun removeFromContinue(item: CatalogItem) {
        ContinueWatching.keysToRemove(watchProgress.progress.value, item.type, item.id)
            .forEach(watchProgress::clear)
    }

    fun removeFromMyList(item: CatalogItem) = myList.remove(item.type, item.id)

    fun markUpNextWatched(item: CatalogItem, episode: Episode) {
        val key = com.shieldstream.tv.model.WatchProgress.episodeKey(item.id, episode.season, episode.number)
        trakt.setWatched(listOf(key), watched = true)
        val duration = watchProgress.get(key)?.durationMs?.takeIf { it > 1 }
            ?: episode.runtimeMinutes?.toLong()?.times(60_000L)
            ?: 1L
        watchProgress.save(key, duration, duration)
    }

    fun removeUpNext(item: CatalogItem, episode: Episode) {
        tracking.dismissEpisodes(
            listOf(com.shieldstream.tv.model.WatchProgress.episodeKey(item.id, episode.season, episode.number)),
        )
    }

    /** Los datos de la portada no cambian mientras se ve: solo se piden al cambiar de título. */
    private var resumeSource: FeaturedItem? = null

    private suspend fun buildResumeSlide(entry: ContinueEntry): FeaturedItem? {
        val base = resumeSource?.takeIf { it.item.type == entry.type && it.item.id == entry.id }
            ?: withTimeoutOrNull(RESUME_SLIDE_TIMEOUT_MS) {
                try {
                    catalogRepository.getFeaturedItem(entry.type, entry.id)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.d(TAG, "Resume slide failed: ${e.logSummary()}")
                    null
                }
            }
            ?: return null
        resumeSource = base
        val remaining = texts.get(StringsR.string.details_remaining, formatRemaining(entry.progress.remainingMs))
        return base.copy(
            resume = ContinueInfo(
                fraction = entry.progress.fraction,
                label = if (entry.type == MediaType.TV) {
                    texts.get(StringsR.string.home_continue_episode_remaining, entry.season.toString(), entry.episode.toString(), remaining)
                } else {
                    remaining
                },
                season = entry.season,
                episode = entry.episode,
            ),
        )
    }

    private suspend fun buildContinueRow(entries: List<ContinueEntry>): CatalogRow? {
        if (entries.isEmpty()) return null
        val loaded = entries.mapConcurrent(concurrency = 4) { entry ->
            val item = withTimeoutOrNull(5_000) {
                runCatching { catalogRepository.getItem(entry.type, entry.id) }.getOrNull()
            }
            item?.let { entry to it }
        }.filterNotNull()
        if (loaded.isEmpty()) return null
        return CatalogRow(
            id = CONTINUE_ROW_ID,
            title = texts.get(StringsR.string.home_continue_watching),
            items = loaded.map { it.second },
            style = RowStyle.CONTINUE,
            progress = loaded.associate { (entry, item) ->
                item.key to ContinueInfo(
                    fraction = entry.progress.fraction,
                    label = labelFor(entry),
                    season = entry.season,
                    episode = entry.episode,
                )
            },
        )
    }

    private suspend fun buildUpNextRow(query: UpNextQuery): CatalogRow? {
        if (query.candidates.isEmpty()) return null
        val today = NewEpisodes.dateWindow(System.currentTimeMillis()).second
        val loaded = query.candidates.mapConcurrent(concurrency = 4) { candidate ->
            withTimeoutOrNull(8_000) {
                runCatching {
                    val airing = catalogRepository.getShowAiring(candidate.showId) ?: return@runCatching null
                    val seasons = UpNext.seasonsToLoad(candidate, airing.seasons)
                    if (seasons.isEmpty()) return@runCatching null
                    val currentSeason = seasons.first()
                    val currentSeasonEpisodes = catalogRepository.getEpisodes(airing.item, currentSeason.number)
                    if (!UpNext.hasCompleteEpisodeList(currentSeason, currentSeasonEpisodes)) {
                        return@runCatching null
                    }
                    val currentEpisodes = mapOf(currentSeason.number to currentSeasonEpisodes)
                    var episode = UpNext.nextEpisode(
                        candidate,
                        currentEpisodes,
                        query.watchedKeys,
                        query.dismissedKeys,
                        today,
                    )
                    if (
                        episode == null &&
                        !UpNext.hasNextUnwatched(candidate, currentEpisodes, query.watchedKeys) &&
                        seasons.size > 1
                    ) {
                        val nextSeason = seasons[1]
                        val nextSeasonEpisodes = catalogRepository.getEpisodes(airing.item, nextSeason.number)
                        if (!UpNext.hasCompleteEpisodeList(nextSeason, nextSeasonEpisodes)) {
                            return@runCatching null
                        }
                        episode = UpNext.nextEpisode(
                            candidate,
                            mapOf(nextSeason.number to nextSeasonEpisodes),
                            query.watchedKeys,
                            query.dismissedKeys,
                            today,
                        )
                    }
                    if (episode == null) return@runCatching null
                    val lastWatchedDate = NewEpisodes.dateWindow(candidate.updatedAt).second
                    val info = UpNextInfo(
                        episode = episode,
                        lastWatched = candidate.updatedAt,
                        isNewEpisode = episode.airDate?.let { it > lastWatchedDate } == true,
                        isNewSeason = episode.season != candidate.season,
                    )
                    Triple(airing.item, info, candidate.updatedAt)
                }.getOrNull()
            }
        }.filterNotNull()
        if (loaded.isEmpty()) return null
        val entries = loaded.sortedByDescending { it.third }.take(query.maxItems)
        return CatalogRow(
            id = UP_NEXT_ROW_ID,
            title = texts.get(StringsR.string.home_up_next),
            items = entries.map { it.first },
            style = RowStyle.UP_NEXT,
            upNext = entries.associate { (item, info, _) -> item.key to info },
        )
    }

    private suspend fun buildNewEpisodesRow(query: NewEpisodeQuery): CatalogRow? {
        if (query.showIds.isEmpty()) return null
        val loaded = query.showIds.mapConcurrent(concurrency = 4) { showId ->
            withTimeoutOrNull(8_000) {
                runCatching { episodeReleases.status(showId) }.getOrNull()
            }?.let { status ->
                val episode = status.availableEpisodes.firstOrNull() ?: return@let null
                if (status.item.posterUrl == null) null else Triple(status.item, episode, status.availableEpisodes.size)
            }
        }.filterNotNull()
        if (loaded.isEmpty()) return null
        val entries = loaded.sortedByDescending { it.second.airDate }.take(query.maxItems)
        return CatalogRow(
            id = NEW_EPISODES_ROW_ID,
            title = texts.get(StringsR.string.home_new_episodes),
            items = entries.map { it.first },
            style = RowStyle.NEW_EPISODES,
            newEpisodes = entries.associate { (item, episode, _) -> item.key to episode },
            newEpisodeCounts = entries.associate { (item, _, count) -> item.key to count },
        )
    }

    private suspend fun buildMyListRow(entries: List<com.shieldstream.tv.domain.MyListEntry>): CatalogRow? {
        if (entries.isEmpty()) return null
        val items = entries.mapConcurrent(concurrency = 4) { e ->
            withTimeoutOrNull(5_000) { runCatching { catalogRepository.getItem(e.type, e.id) }.getOrNull() }
        }.filterNotNull()
        if (items.isEmpty()) return null
        return CatalogRow(
            id = MY_LIST_ROW_ID,
            title = texts.get(StringsR.string.home_my_list_f0348a),
            items = items,
            style = RowStyle.MY_LIST,
        )
    }

    private suspend fun buildRecommendationsRow(query: RecommendationQuery): CatalogRow? {
        Log.d(
            TAG,
            "Recommendations requested: filter=${query.filter}, connected=${query.traktUser != null}, kids=${query.kids}",
        )
        if (query.kids || query.traktUser == null) {
            Log.d(TAG, "Recommendations hidden: profile is not eligible")
            return null
        }
        val startedAt = System.currentTimeMillis()
        val entries = recommendationEntries(query).take(query.maxItems)
        if (entries.isEmpty()) {
            Log.w(TAG, "Recommendations hidden: Trakt returned no usable ids for ${query.filter}")
            return null
        }
        val items = entries.mapConcurrent(concurrency = 4) { (type, id) ->
            withTimeoutOrNull(5_000) {
                runCatching { catalogRepository.getItem(type, id) }
                    .onFailure { error ->
                        Log.d(TAG, "Recommendation hydration failed for $type/$id: ${error.logSummary()}")
                    }
                    .getOrNull()
                    ?.takeUnless { type == MediaType.MOVIE && isCinemaOnly(id) }
            }
        }.filterNotNull()
        if (items.isEmpty()) {
            Log.w(TAG, "Recommendations hidden: none of ${entries.size} TMDB items hydrated")
            return null
        }
        Log.d(
            TAG,
            "Recommendations ready: ${items.size}/${entries.size} items in ${System.currentTimeMillis() - startedAt} ms",
        )
        return CatalogRow(
            id = RECOMMENDATIONS_ROW_ID,
            title = texts.get(StringsR.string.home_recommended_for_you),
            items = items,
        )
    }

    /** Sigue solo en cines o sin estrenar: no tiene enlaces, así que no sale en el Inicio. */
    private suspend fun isCinemaOnly(movieId: String): Boolean =
        (releaseWindows.window(movieId) ?: ReleaseWindow.AVAILABLE) != ReleaseWindow.AVAILABLE

    private suspend fun recommendationEntries(query: RecommendationQuery): List<Pair<MediaType, String>> = coroutineScope {
        suspend fun load(type: MediaType): List<String> {
            val result = withTimeoutOrNull(5_000) {
                runCatching { trakt.recommendations(query.profileId, type, query.maxItems) }
            }
            return result?.fold(
                onSuccess = { ids ->
                    Log.d(TAG, "Trakt recommendations for $type: ${ids.size} ids")
                    ids
                },
                onFailure = { error ->
                    Log.w(TAG, "Trakt recommendations for $type failed: ${error.logSummary()}")
                    emptyList()
                },
            ) ?: run {
                Log.w(TAG, "Trakt recommendations for $type timed out")
                emptyList()
            }
        }

        when (query.filter) {
            HomeFilter.MOVIES -> load(MediaType.MOVIE).map { MediaType.MOVIE to it }
            HomeFilter.TV -> load(MediaType.TV).map { MediaType.TV to it }
            HomeFilter.ALL -> {
                val movies = async { load(MediaType.MOVIE).map { MediaType.MOVIE to it } }
                val shows = async { load(MediaType.TV).map { MediaType.TV to it } }
                val movieEntries = movies.await()
                val showEntries = shows.await()
                buildList {
                    for (index in 0 until maxOf(movieEntries.size, showEntries.size)) {
                        movieEntries.getOrNull(index)?.let { add(it) }
                        showEntries.getOrNull(index)?.let { add(it) }
                    }
                }
            }
        }
    }

    private fun labelFor(entry: ContinueEntry): String {
        val remaining = formatRemaining(entry.progress.remainingMs)
        return if (entry.type == MediaType.TV) {
            texts.get(StringsR.string.home_continue_episode_remaining, entry.season.toString(), entry.episode.toString(), remaining)
        } else {
            // Solo el tiempo, como en los episodios: «Quedan 1 h 21 min» no cabía en una línea y tapaba el título.
            remaining
        }
    }

    private fun formatRemaining(ms: Long): String {
        val totalMin = ((ms + 59_999) / 60_000).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    private fun Throwable.logSummary() = "${javaClass.simpleName}: ${message ?: "no message"}"

    internal companion object {
        private const val TAG = "HomeRows"
        private const val RESUME_SLIDE_TIMEOUT_MS = 3_000L
        const val CONTINUE_ROW_ID = "continue_watching"
        const val NEW_EPISODES_ROW_ID = "new_episodes"
        const val UP_NEXT_ROW_ID = "up_next"
        const val MY_LIST_ROW_ID = "my_list"
        const val RECOMMENDATIONS_ROW_ID = "recommended_for_you"
    }

    fun cancelBackgroundPrefetch() {
        prefetchJob?.cancel()
        prefetchJob = null
    }

    private fun prefetchOtherTabs() {
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            delay(1_500)
            for (other in listOf(HomeFilter.TV, HomeFilter.MOVIES)) {
                runCatching { catalogRepository.getFeatured(other) }
                // runCatching también se traga la cancelación: sin esto, al cancelar se seguía con la otra pestaña.
                ensureActive()
            }
        }
    }

    fun load(filter: HomeFilter, force: Boolean = false, silent: Boolean = false) {
        filterFlow.value = filter
        val limit = rowItemLimit.value
        if (!force && loadedFilter == filter && loadedLimit == limit && _uiState.value is HomeUiState.Content) return
        prefetchJob?.cancel()
        loadedFilter = filter
        loadedLimit = limit
        viewModelScope.launch {
            // En silencio se mantiene lo que hay en pantalla hasta que llega lo nuevo.
            if (!(silent && _uiState.value is HomeUiState.Content)) _uiState.value = HomeUiState.Loading
            val featured = async { runCatching { catalogRepository.getFeatured(filter) }.getOrDefault(emptyList()) }
            runCatching { catalogRepository.getHome(filter, limit) }
                .onSuccess { rows ->
                    // Solo el Inicio (sin perfil infantil) trae filas de TMDB: Películas y Series ya no tienen piso de abajo.
                    _uiState.value = if (rows.isEmpty() && filter == HomeFilter.ALL && !kidsProfile) {
                        HomeUiState.Error(texts.get(StringsR.string.home_couldn_t_load_the_catalog_check_your))
                    } else {
                        HomeUiState.Content(rows, featured.await())
                    }
                    if (filter == HomeFilter.ALL) prefetchOtherTabs()
                }
                .onFailure { e ->
                    // Una recarga en silencio que falla deja lo que ya se veía.
                    if (!(silent && _uiState.value is HomeUiState.Content)) {
                        _uiState.value = HomeUiState.Error(e.message ?: texts.get(StringsR.string.home_error_loading_the_catalog))
                    }
                }
        }
    }
}

/** Lo último a medias, la primera portada; si ya estaba entre las de la semana, no se repite. */
internal fun withResumeFirst(resume: FeaturedItem?, featured: List<FeaturedItem>): List<FeaturedItem> =
    if (resume == null) featured else listOf(resume) + featured.filter { it.item.key != resume.item.key }

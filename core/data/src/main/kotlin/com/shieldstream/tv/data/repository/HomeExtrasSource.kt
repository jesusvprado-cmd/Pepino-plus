package com.shieldstream.tv.data.repository

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.Texts
import com.shieldstream.tv.model.Lang
import android.content.Context
import android.util.Log
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.CatalogRow
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.FeaturedBadge
import com.shieldstream.tv.model.FeaturedItem
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.network.api.TmdbApi
import com.shieldstream.tv.data.security.TokenStore
import com.shieldstream.tv.network.dto.TmdbContentRatingsDto
import com.shieldstream.tv.network.dto.TmdbImagesDto
import com.shieldstream.tv.network.dto.TmdbReleaseDatesDto
import com.shieldstream.tv.network.dto.TmdbSearchResultDto
import dagger.hilt.android.qualifiers.ApplicationContext
import com.shieldstream.tv.domain.mapConcurrent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeExtrasSource @Inject constructor(
    private val tmdb: TmdbApi,
    @ApplicationContext context: Context,
    private val store: TokenStore,
    private val texts: Texts,
    private val releaseWindows: com.shieldstream.tv.domain.ReleaseWindowRepository? = null,
    /** Fichas de la reserva de portadas (null en tests). */
    private val diskCache: HomeDiskCache? = null,
) {
    private val key: String get() = store.tmdbKey.orEmpty()
    private val prefs = context.getSharedPreferences("featured", Context.MODE_PRIVATE)
    private val keywordIds = ConcurrentHashMap<String, Int>()

    // =====================================================================================
    // Portada grande
    // =====================================================================================

    private val billboardMutex = Mutex()
    private val prepareMutex = Mutex()
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val preparing: MutableSet<String> = Collections.synchronizedSet(HashSet())
    /** Fichas ya cargadas de cada reserva, por título. */
    private val billboardItems = ConcurrentHashMap<String, Map<String, FeaturedItem>>()

    /**
     * Las portadas de hoy. Cada semana se prepara una reserva de unos [POOL_SIZE] títulos y cada día salen 5 distintos
     * ([chooseBillboards]); lo de hoy no cambia hasta mañana. [isMine]: lo que el perfil tiene a medias o visto, que no
     * sale. Series y Películas no repiten lo que hoy está en el Inicio.
     */
    suspend fun featured(
        filter: HomeFilter,
        kids: Boolean = false,
        isMine: (MediaType, Int) -> Boolean = { _, _ -> false },
        hasGoodLinks: suspend (Int, Boolean) -> Boolean? = { _, _ -> null },
    ): List<FeaturedItem> = withContext(Dispatchers.IO) {
        val name = poolName(filter, kids)
        val picks = billboardMutex.withLock {
            if (readPool(name) == null) {
                // Primera vez: una reserva corta para no hacer esperar; la completa se prepara por detrás. En el Inicio, si
                // la app viene de una versión anterior, las que ya tenía: mirar los enlaces retrasaba la entrada.
                val previous = if (filter == HomeFilter.ALL && !kids) decodePicks(prefs.getString("week5_ALL", null))?.second else null
                (previous ?: buildPool(filter, kids, full = false, hasGoodLinks)).takeIf { it.isNotEmpty() }?.let { savePool(name, "", it) }
            }
            todayPicks(filter, kids, isMine)
        }
        val items = billboardItems(name, picks)
        prepareInBackground(filter, kids, hasGoodLinks)
        // Sin red y sin las fichas de hoy: mejor alguna de las guardadas que ninguna.
        items.ifEmpty { cachedItems(name).values.filterNot { isMine(it.item.type, it.item.id.toInt()) }.take(BILLBOARDS_PER_DAY) }
    }

    private fun poolName(filter: HomeFilter, kids: Boolean) = if (kids) "kids_${filter.name}" else filter.name

    private fun readPool(name: String) = decodePicks(prefs.getString("pool1_$name", null))

    private fun savePool(name: String, week: String, picks: List<BillboardPick>) =
        prefs.edit().putString("pool1_$name", encodePicks(week, picks)).apply()

    /** Lo elegido para hoy es común a todos los perfiles; lo que uno tiene a medias o visto se le cambia por otra. */
    private fun todayPicks(filter: HomeFilter, kids: Boolean, isMine: (MediaType, Int) -> Boolean): List<BillboardPick> {
        val name = poolName(filter, kids)
        val pool = readPool(name)?.second ?: return emptyList()
        val today = isoDate(Date())
        val shown = readShown()
        val before = shown.filterValues { it < today }
        val inHome = if (filter == HomeFilter.ALL) emptySet() else todayPicks(HomeFilter.ALL, kids, isMine).mapTo(HashSet()) { it.key }
        val saved = decodePicks(prefs.getString("day1_$name", null))?.takeIf { it.first == today }?.second
        val chosen = saved ?: chooseBillboards(pool, filter, before, inHome).also {
            if (it.isNotEmpty()) prefs.edit().putString("day1_$name", encodePicks(today, it)).apply()
        }
        val blocked = (chosen + pool).filter { isMine(it.type, it.id) }.mapTo(HashSet(inHome)) { it.key }
        val picks = replaceBlocked(chosen, pool, before, blocked)
        if (picks.any { shown[it.key] != today }) saveShown(shown + picks.associate { it.key to today })
        return picks
    }

    private fun readShown(): Map<String, String> = prefs.getString("shown1", null).orEmpty().split('|')
        .mapNotNull { entry -> entry.split('=').takeIf { it.size == 2 }?.let { it[0] to it[1] } }
        .toMap()

    private fun saveShown(shown: Map<String, String>) {
        val limit = isoDate(Date(System.currentTimeMillis() - SHOWN_DAYS * 24 * 3600 * 1000))
        val kept = shown.filterValues { it >= limit }.entries.joinToString("|") { "${it.key}=${it.value}" }
        prefs.edit().putString("shown1", kept).apply()
    }

    private fun itemsKey(name: String) = "billboards1_${name}_${Lang.current.name}"

    private fun cachedItems(name: String): Map<String, FeaturedItem> = billboardItems.getOrPut(itemsKey(name)) {
        diskCache?.readFeatured(itemsKey(name))?.value.orEmpty().associateBy { "${it.item.type.name}:${it.item.id}" }
    }

    private suspend fun billboardItems(name: String, picks: List<BillboardPick>, reload: Boolean = false): List<FeaturedItem> {
        val cached = cachedItems(name)
        val loaded = picks.filter { reload || it.key !in cached }
            .mapConcurrent(if (reload) 2 else BILLBOARDS_PER_DAY) { pick -> pick.key to runCatching { loadFeatured(pick) }.getOrNull() }
            .mapNotNull { (key, item) -> item?.let { key to it } }
            .toMap()
        if (loaded.isNotEmpty()) {
            synchronized(billboardItems) {
                // Se queda solo lo que sigue en la reserva o se acaba de pedir.
                val keep = (readPool(name)?.second.orEmpty() + picks).mapTo(HashSet()) { it.key }
                val all = (cachedItems(name) + loaded).filterKeys { it in keep }
                billboardItems[itemsKey(name)] = all
                diskCache?.writeFeatured(itemsKey(name), all.values.toList())
            }
        }
        return picks.mapNotNull { loaded[it.key] ?: cached[it.key] }
    }

    /**
     * Sin prisa y cuando ya se ha entrado: la reserva de la semana (se estrena mañana, lo de hoy no cambia) y las fichas
     * de toda la reserva, para que cada día las portadas nuevas salgan al instante.
     */
    private fun prepareInBackground(filter: HomeFilter, kids: Boolean, hasGoodLinks: suspend (Int, Boolean) -> Boolean?) {
        val name = poolName(filter, kids)
        val (savedWeek, savedPool) = readPool(name) ?: return
        val week = weekKey()
        if (savedWeek == week && cachedItems(name).keys.containsAll(savedPool.map { it.key })) return
        if (!preparing.add(name)) return
        background.launch {
            try {
                delay(PREPARE_DELAY_MS)
                // Una reserva detrás de otra: comparten películas y así cada una se mira una sola vez.
                prepareMutex.withLock {
                    var pool = savedPool
                    val renew = savedWeek != week
                    if (renew) {
                        val fresh = buildPool(filter, kids, full = true, hasGoodLinks)
                        // Con media reserva por un fallo de red se sigue con la que había y se prueba otra vez.
                        if (fresh.size < MIN_POOL) return@withLock
                        savePool(name, week, fresh)
                        pool = fresh
                    }
                    val missing = if (renew) pool else pool.filter { it.key !in cachedItems(name) }
                    billboardItems(name, missing, reload = true)
                    Log.i("Billboards", "Reserva de $name: ${pool.size} títulos")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Billboards", "No se pudo preparar la reserva de $name: ${e.message}")
            } finally {
                preparing.remove(name)
            }
        }
    }

    private suspend fun buildPool(
        filter: HomeFilter,
        kids: Boolean,
        full: Boolean,
        hasGoodLinks: suspend (Int, Boolean) -> Boolean?,
    ): List<BillboardPick> = (if (kids) kidsPool(filter) else weeklyPool(filter, full, hasGoodLinks)).distinctBy { it.key }.take(POOL_SIZE)

    /** Perfil infantil: lo más popular para niños y las películas mejor valoradas. */
    private suspend fun kidsPool(filter: HomeFilter): List<BillboardPick> = coroutineScope {
        val movieParams = mapOf(
            "with_genres" to "16|10751",
            "certification_country" to "US",
            "certification.lte" to "PG",
            "include_adult" to "false",
        )
        val tvParams = mapOf("with_genres" to "10762", "include_adult" to "false", "sort_by" to "popularity.desc")
        val popular = mapOf("sort_by" to "popularity.desc")
        val best = mapOf("sort_by" to "vote_average.desc", "vote_count.gte" to "300")
        suspend fun movies(params: Map<String, String>, badge: FeaturedBadge) = if (filter == HomeFilter.TV) emptyList() else {
            runCatching { tmdb.discoverMovieQuery(key, movieParams + params).results }.getOrDefault(emptyList())
                .filter { !it.isUnwantedOrigin && it.backdrop_path != null }
                .map { BillboardPick(MediaType.MOVIE, it.id, badge) }
        }
        val popularMovies = async { movies(popular, FeaturedBadge.POPULAR) }
        val bestMovies = async { movies(best, FeaturedBadge.ACCLAIMED) }
        val shows = async {
            if (filter == HomeFilter.MOVIES) emptyList() else {
                runCatching { tmdb.discoverTvQuery(key, tvParams).results }.getOrDefault(emptyList())
                    .filter { !it.isUnwantedOrigin && it.backdrop_path != null }
                    .map { BillboardPick(MediaType.TV, it.id, FeaturedBadge.POPULAR) }
            }
        }
        interleave(popularMovies.await(), shows.await(), bestMovies.await())
    }

    /** Una de cada lista por turnos, para que al recortar la reserva quede de todo. */
    private fun <T> interleave(vararg lists: List<T>): List<T> =
        (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }

    /** [full]: la reserva entera; si no, lo justo para el primer día. */
    private suspend fun weeklyPool(filter: HomeFilter, full: Boolean, hasGoodLinks: suspend (Int, Boolean) -> Boolean?): List<BillboardPick> {
        val pages = if (full) 5 else 2
        val trending = (1..pages).toList()
            .mapConcurrent(2) { page ->
                if (page == 1) tmdb.trendingAllWeek(key, 1).results
                else runCatching { tmdb.trendingAllWeek(key, page).results }.getOrDefault(emptyList())
            }
            // Más allá de lo primero de la lista, con pocos votos salen títulos raros y sin traducir.
            .flatMapIndexed { i, page -> if (i < 2) page else page.filter { it.vote_count >= 50 } }
            .filter { it.media_type == "movie" || it.media_type == "tv" }
            .filterNot { it.isUnwantedOrigin }
            .filter { it.backdrop_path != null && it.poster_path != null }
            .filter {
                when (filter) {
                    HomeFilter.ALL -> true
                    HomeFilter.MOVIES -> it.media_type == "movie"
                    HomeFilter.TV -> it.media_type == "tv"
                }
            }
            .distinctBy { it.media_type + it.id }
            .let { if (filter != HomeFilter.TV) watchableMovies(it, hasGoodLinks, limit = if (full) 24 else 8) else it }
        // Novedades que ya se pueden ver en casa, no estrenos de cine (a petición del dueño).
        val newMovies = if (filter == HomeFilter.TV) {
            emptyList()
        } else {
            runCatching { tmdb.discoverMovieQuery(key, newMoviesQuery()).results }.getOrDefault(emptyList())
                .filter { !it.isUnwantedOrigin && it.backdrop_path != null && it.poster_path != null }
                .take(if (full) 12 else 6)
                // Novedades ya en casa según TMDB; además, que tengan algún enlace bueno.
                .mapConcurrent(if (full) 2 else 6) { m -> m.takeIf { hasGoodLinks(m.id, false) != false } }
                .filterNotNull()
        }
        val acclaimed = trending.filter { it.vote_count >= 300 }.sortedByDescending { it.vote_average }.take(6).toSet()
        return newMovies.map { BillboardPick(MediaType.MOVIE, it.id, FeaturedBadge.NEW) } + trending.map {
            BillboardPick(
                type = if (it.media_type == "tv") MediaType.TV else MediaType.MOVIE,
                id = it.id,
                badge = if (it in acclaimed) FeaturedBadge.ACCLAIMED else FeaturedBadge.POPULAR,
            )
        }
    }

    /**
     * Fuera de la portada las películas sin enlaces buenos (solo en cines o en grabación de cine), a petición del
     * dueño. Las recientes (último año) se deciden por sus enlaces: si los hay, aunque sea en inglés, valen, diga lo
     * que diga TMDB. Si no se pueden mirar, manda lo que dice TMDB de los estrenos. Las antiguas se dan por buenas.
     * Se miran solo las primeras de la lista, una vez por semana, al preparar la reserva de portadas.
     */
    private suspend fun watchableMovies(
        titles: List<TmdbSearchResultDto>,
        hasGoodLinks: suspend (Int, Boolean) -> Boolean?,
        limit: Int,
    ): List<TmdbSearchResultDto> {
        val yearAgo = isoDate(Date(System.currentTimeMillis() - 365L * 24 * 3600 * 1000))
        val movies = titles.filter { it.media_type == "movie" }
        val byTmdb = releaseWindows.withoutCinemaOnly(movies, releaseDate = { it.release_date }, id = { it.id }).toSet()
        val recent = movies.filter { it.release_date.isNullOrBlank() || it.release_date!! >= yearAgo }.take(limit)
        // Recién estrenada en cines (menos de 45 días) y TMDB sin salida en casa: no hay copias buenas, aunque digan
        // «1080p» (son grabaciones de cine con otra etiqueta). Ni se miran los enlaces.
        val freshLimit = isoDate(Date(System.currentTimeMillis() - 45L * 24 * 3600 * 1000))
        val verdict = recent.mapConcurrent(if (limit > 8) 2 else 8) { m ->
            val cinema = m !in byTmdb
            m.id to when {
                cinema && !m.release_date.isNullOrBlank() && m.release_date!! >= freshLimit -> false
                else -> hasGoodLinks(m.id, cinema)
            }
        }.toMap()
        return titles.filter { t ->
            when {
                t.media_type != "movie" -> true
                t.id in verdict -> verdict[t.id] ?: (t in byTmdb)
                // Recientes que no se llegaron a mirar: fuera, para no arriesgar.
                t.release_date.isNullOrBlank() || t.release_date!! >= yearAgo -> false
                else -> t in byTmdb
            }
        }
    }

    private suspend fun loadFeatured(pick: BillboardPick): FeaturedItem? {
        return if (pick.type == MediaType.MOVIE) loadFeaturedMovie(pick) else loadFeaturedSeries(pick)
    }

    private suspend fun loadFeaturedMovie(pick: BillboardPick): FeaturedItem? {
        val d = tmdb.movieDetails(pick.id, key, append = "images,release_dates")
        return FeaturedItem(
            item = CatalogItem(
                id = pick.id.toString(),
                imdbId = d.imdb_id,
                type = MediaType.MOVIE,
                title = d.title,
                overview = d.overview,
                posterUrl = d.poster_path?.let(TmdbImages::poster),
                backdropUrl = d.backdrop_path?.let(TmdbImages::backdrop) ?: return null,
                year = d.release_date?.take(4)?.toIntOrNull(),
                rating = d.vote_average.toFloat(),
                genres = d.genres.map { texts.tmdbGenre(it.id, it.name) },
            ),
            badge = pick.badge,
            logoUrl = pickLogo(d.images, d.original_language, d.title, d.original_title),
            genre = d.genres.firstOrNull()?.let { texts.tmdbGenre(it.id, it.name) },
            durationText = d.runtime?.takeIf { it > 0 }?.let { formatRuntime(it) },
            certification = movieCertification(d.release_dates),
        )
    }

    private suspend fun loadFeaturedSeries(pick: BillboardPick): FeaturedItem? {
        val d = tmdb.tvDetails(pick.id, key, append = "images,content_ratings,external_ids")
        val seasons = d.seasons.count { it.season_number > 0 }.takeIf { it > 0 } ?: d.number_of_seasons
        return FeaturedItem(
            item = CatalogItem(
                id = pick.id.toString(),
                imdbId = d.external_ids?.imdb_id,
                type = MediaType.TV,
                title = d.name,
                overview = d.overview,
                posterUrl = d.poster_path?.let(TmdbImages::poster),
                backdropUrl = d.backdrop_path?.let(TmdbImages::backdrop) ?: return null,
                year = d.first_air_date?.take(4)?.toIntOrNull(),
                rating = d.vote_average.toFloat(),
                genres = d.genres.map { texts.tmdbGenre(it.id, it.name) },
            ),
            badge = pick.badge,
            logoUrl = pickLogo(d.images, d.original_language, d.name, d.original_name),
            genre = d.genres.firstOrNull()?.let { texts.tmdbGenre(it.id, it.name) },
            durationText = seasons.takeIf { it > 0 }?.let { if (it == 1) texts.get(StringsR.string.data_1_season) else texts.get(StringsR.string.data_season_count, it) },
            certification = tvCertification(d.content_ratings),
        )
    }

    private fun weekKey(): String {
        val c = Calendar.getInstance(Locale("es", "ES"))
        c.firstDayOfWeek = Calendar.MONDAY
        c.minimalDaysInFirstWeek = 4
        return "${c.get(Calendar.YEAR)}-W${c.get(Calendar.WEEK_OF_YEAR)}"
    }

    // =====================================================================================
    // =====================================================================================

    private data class Query(
        val genres: String? = null,
        val keyword: String? = null,
        val language: String? = null,
        val country: String? = null,
    )

    private data class Spec(val movie: Query?, val tv: Query?)

    private fun spec(category: Category): Spec = when (category) {
        Category.ACCLAIMED -> Spec(Query(), Query())
        Category.CLASSICS -> Spec(Query(), null)
        Category.DRAMAS -> Spec(Query("18"), Query("18"))
        Category.THRILLERS -> Spec(Query("53"), Query("9648"))
        Category.CRIME -> Spec(Query("80"), Query("80"))
        Category.ACTION -> Spec(Query("28"), Query("10759"))
        Category.BOOKS -> Spec(Query(keyword = "based on novel or book"), Query(keyword = "based on novel or book"))
        Category.COMEDY -> Spec(Query("35"), Query("35"))
        Category.HALLOWEEN -> Spec(Query(keyword = "halloween"), Query(keyword = "halloween"))
        Category.REALITY -> Spec(null, Query("10764"))
        Category.FANTASY -> Spec(Query("14"), Query("10765"))
        Category.SCIFI -> Spec(Query("878"), Query("10765"))
        Category.ANIMATION -> Spec(Query("16"), Query("16"))
        Category.ROMANCE -> Spec(Query("10749"), Query(keyword = "romance"))
        Category.FAMILY -> Spec(Query("10751"), Query("10751"))
        Category.ANIME -> Spec(Query("16", language = "ja"), Query("16", language = "ja"))
        Category.DOCUMENTARY -> Spec(Query("99"), Query("99"))
        Category.ASTROLOGY -> Spec(Query(keyword = "astrology"), Query(keyword = "astrology"))
        Category.STANDUP -> Spec(Query(keyword = "stand-up comedy"), Query(keyword = "stand-up comedy"))
        Category.MOODS -> Spec(null, null)
        Category.PLATFORMS -> Spec(null, null)
        Category.IN_THEATERS -> Spec(null, null)
        Category.HORROR -> Spec(Query("27"), Query(keyword = "horror"))
        Category.SPANISH -> Spec(Query(country = "ES"), Query(country = "ES"))
        Category.NEW_RELEASES -> Spec(Query(), null)
        Category.ADVENTURE -> Spec(Query("12"), Query("10759"))
        Category.MYSTERY -> Spec(Query("9648"), Query("9648"))
        Category.KIDS -> Spec(Query("16,10751"), Query("10762"))
        Category.KOREAN -> Spec(Query(country = "KR"), Query(country = "KR"))
        Category.TRUE_CRIME -> Spec(Query("99,80"), Query("99,80"))
        Category.WAR_HISTORY -> Spec(Query("10752|36"), Query("10768"))
        Category.WESTERN -> Spec(Query("37"), Query("37"))
        Category.MUSIC -> Spec(Query("10402"), null)
    }

    /**
     * Filas de una categoría con hasta [maxItems] títulos cada una (Ajustes → Elementos por fila). TMDB da 20 por
     * página: cada fila pide las que hagan falta. Las filas que comparten la misma consulta se reparten las páginas
     * (paso [Pages]): «Lo más popular» lleva la 1, 4, 7…, «Películas» la 2, 5, 8… y así no se repiten títulos.
     */
    suspend fun categoryRows(category: Category, filter: HomeFilter, maxItems: Int = PAGE_SIZE): List<CatalogRow> = coroutineScope {
        val n = Pages(
            single = ((maxItems + PAGE_SIZE - 1) / PAGE_SIZE).coerceIn(1, MAX_CATEGORY_PAGES),
            half = ((maxItems + 2 * PAGE_SIZE - 1) / (2 * PAGE_SIZE)).coerceIn(1, MAX_CATEGORY_PAGES),
        )
        val loaders: List<Pair<String, suspend () -> List<CatalogItem>>> = when (category) {
            Category.MOODS -> moodRows(filter, n)
            Category.ACCLAIMED -> acclaimedRows(filter, n)
            Category.CLASSICS -> classicRows(filter, n)
            Category.NEW_RELEASES -> newReleaseRows(filter, n)
            Category.PLATFORMS -> platformRows(filter, n)
            Category.IN_THEATERS -> inTheatersRows(filter, n)
            else -> standardRows(category, filter, n)
        }
        loaders.mapIndexed { index, (title, load) ->
            async {
                runCatching {
                    val loaded = load().filter { it.posterUrl != null }.distinctBy { it.key }
                    // «En cines» es justo para estas: ahí no se quitan.
                    val items = (if (category == Category.IN_THEATERS) loaded else withoutCinemaOnlyItems(loaded)).take(maxItems)
                    CatalogRow(id = "cat_${category.name}_$index", title = title, items = items)
                }.getOrNull()
            }
        }.awaitAll().filterNotNull().filter { it.items.isNotEmpty() }
    }

    /**
     * Las películas que siguen solo en cines no salen en las categorías de Películas (a petición del dueño): solo en
     * la sección «En cines» del Inicio, en gris. Solo se pregunta por las de este año o el anterior.
     */
    private suspend fun withoutCinemaOnlyItems(items: List<CatalogItem>): List<CatalogItem> {
        val movies = items.filter { it.type == MediaType.MOVIE }
        if (movies.isEmpty()) return items
        val kept = releaseWindows.withoutCinemaOnly(
            movies,
            releaseDate = { m -> m.year?.let { "$it-12-31" } },
            id = { m -> m.id.toIntOrNull() ?: 0 },
        ).toSet()
        return items.filter { it.type != MediaType.MOVIE || it in kept }
    }

    /** Páginas por fila: [single] si la fila es solo de películas o de series, [half] por lado si las mezcla. */
    private class Pages(val single: Int, val half: Int)

    /**
     * «Plataformas»: una fila por plataforma con lo más popular incluido en su suscripción en España (no alquiler ni
     * compra). Varios id por plataforma porque TMDB tiene más de uno (Netflix con anuncios, HBO Max y Max…).
     */
    private fun platformRows(filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> {
        // Cada título sale en una sola plataforma, la primera de la lista donde está (antes «El mentalista» o «Ley y
        // orden» salían en Netflix, Prime Video y Max y parecía el mismo catálogo). Las de abajo piden una página más
        // por cada plataforma de arriba, para llenar los huecos de lo que se quita.
        val rows = ArrayList<SharedRow>()
        PLATFORMS.forEachIndexed { index, (_, ids) ->
            val extra = POPULAR + mapOf(
                "with_watch_providers" to ids,
                "watch_region" to "ES",
                "with_watch_monetization_types" to "flatrate",
            )
            val above = rows.toList()
            rows += SharedRow {
                val own = when (filter) {
                    HomeFilter.MOVIES -> movies(Query(), extra, 1, 1, n.single + index)
                    HomeFilter.TV -> series(Query(), extra, 1, 1, n.single + index)
                    HomeFilter.ALL -> mix(movies(Query(), extra, 1, 1, n.half + index), series(Query(), extra, 1, 1, n.half + index))
                }
                val shown = above.flatMap { it.get() }.map { it.key }.toSet()
                own.filter { it.key !in shown }
            }
        }
        return PLATFORMS.mapIndexed { index, (name, _) -> name to suspend { rows[index].get() } }
    }

    private fun acclaimedRows(filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> = when (filter) {
        HomeFilter.ALL -> listOf(
            texts.get(StringsR.string.data_top_rated) to suspend {
                mix(movies(Query(), acclaimed(500), 1, 3, n.half), series(Query(), acclaimed(150), 1, 3, n.half))
            },
            texts.get(StringsR.string.data_movies) to suspend { movies(Query(), acclaimed(500), 2, 3, n.single) },
            texts.get(StringsR.string.data_tv_shows) to suspend { series(Query(), acclaimed(150), 2, 3, n.single) },
            texts.get(StringsR.string.data_more_gems_to_discover) to suspend {
                mix(movies(Query(), acclaimed(500), 3, 3, n.half), series(Query(), acclaimed(150), 3, 3, n.half))
            },
        )
        // Películas y Series: tres filas que de verdad son distintas (antes eran la misma lista partida en tres, «Series
        // aclamadas», «Más series aclamadas»…): lo mejor de siempre, lo mejor de los últimos 5 años y joyas con pocos
        // votos. Cada fila quita lo que ya salió en las de arriba.
        HomeFilter.MOVIES -> acclaimedTriple(n) { extra, pages -> movies(Query(), extra, 1, 1, pages) }
            .withRecent("primary_release_date", allTimeVotes = 3000, recentVotes = 300, gemVotes = 200..1500)
        HomeFilter.TV -> acclaimedTriple(n) { extra, pages -> series(Query(), extra, 1, 1, pages) }
            .withRecent("first_air_date", allTimeVotes = 1000, recentVotes = 100, gemVotes = 60..400)
    }

    private class AcclaimedTriple(val n: Pages, val load: suspend (Map<String, String>, Int) -> List<CatalogItem>)

    private fun acclaimedTriple(n: Pages, load: suspend (Map<String, String>, Int) -> List<CatalogItem>) = AcclaimedTriple(n, load)

    private fun AcclaimedTriple.withRecent(
        dateField: String,
        allTimeVotes: Int,
        recentVotes: Int,
        gemVotes: IntRange,
    ): List<Pair<String, suspend () -> List<CatalogItem>>> {
        val since = Calendar.getInstance().apply { add(Calendar.YEAR, -5) }.let { isoDate(it.time) }
        val today = isoDate(Date())
        // Solo las que tienen más de 5 años: las recientes van en «De los últimos años». Sin esto se colaban estrenos
        // de este año con muchos votos de golpe («Super Mario Galaxy», «Obsession»).
        val allTime = SharedRow { load(acclaimed(allTimeVotes) + mapOf("$dateField.lte" to since), n.single) }
        val recent = SharedRow {
            val shown = allTime.get().map { it.key }.toSet()
            // Una página más: se quitan las que ya están en «De todos los tiempos».
            load(acclaimed(recentVotes) + mapOf("$dateField.gte" to since, "$dateField.lte" to today), n.single + 1)
                .filter { it.key !in shown }
        }
        val gems = suspend {
            val shown = (allTime.get() + recent.get()).map { it.key }.toSet()
            load(acclaimed(gemVotes.first) + ("vote_count.lte" to gemVotes.last.toString()), n.single + 1)
                .filter { it.key !in shown }
        }
        return listOf(
            texts.get(StringsR.string.data_acclaimed_all_time) to suspend { allTime.get() },
            texts.get(StringsR.string.data_acclaimed_recent) to suspend { recent.get() },
            texts.get(StringsR.string.data_gems_to_discover) to gems,
        )
    }

    /** Una fila que otras necesitan para no repetir títulos: se pide una sola vez aunque la lean varias. */
    private class SharedRow(private val load: suspend () -> List<CatalogItem>) {
        private val mutex = kotlinx.coroutines.sync.Mutex()
        private var value: List<CatalogItem>? = null
        suspend fun get(): List<CatalogItem> = mutex.withLock { value ?: runCatching { load() }.getOrDefault(emptyList()).also { value = it } }
    }

    private fun classicRows(filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> {
        if (filter == HomeFilter.TV) return emptyList()
        // Por épocas (antes la misma lista partida en tres, con nombres que sonaban igual): cada película está en una
        // sola fila.
        fun era(from: String?, to: String) = CLASSIC_MOVIES + listOfNotNull(
            from?.let { "primary_release_date.gte" to it },
            "primary_release_date.lte" to to,
        )
        return listOf(
            texts.get(StringsR.string.data_classics_golden_age) to suspend { movies(Query(), era(null, "1959-12-31"), 1, 1, n.single) },
            texts.get(StringsR.string.data_classics_60s_70s) to suspend { movies(Query(), era("1960-01-01", "1979-12-31"), 1, 1, n.single) },
            texts.get(StringsR.string.data_classics_80s_90s) to suspend { movies(Query(), era("1980-01-01", "1999-12-31"), 1, 1, n.single) },
        )
    }

    /** Estrenos del año en curso: lo más visto, lo mejor valorado y lo último en salir (solo ya estrenadas). */
    /** «En cines» en Películas: lo que está en cartelera en España y lo que llega pronto, como la sección del Inicio. */
    private fun inTheatersRows(filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> {
        if (filter == HomeFilter.TV) return emptyList()
        val tomorrow = isoDate(Date(System.currentTimeMillis() + 24L * 3600 * 1000))
        return listOf(
            texts.get(StringsR.string.category_in_theaters_now) to suspend {
                pagesOf(1, 1, n.single) { p ->
                    tmdb.nowPlayingMovies(key, page = p).results.filterNot { it.isUnwantedOrigin }.map { it.toCatalogItem() }
                }
            },
            texts.get(StringsR.string.category_in_theaters_soon) to suspend {
                movies(
                    Query(),
                    mapOf(
                        "region" to "ES",
                        "with_release_type" to "2|3",
                        "release_date.gte" to tomorrow,
                        "sort_by" to "popularity.desc",
                    ),
                    1, 1, n.single,
                )
            },
        )
    }

    private fun newReleaseRows(filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> {
        if (filter == HomeFilter.TV) return emptyList()
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()
        val today = isoDate(Date())
        val base = mapOf("primary_release_year" to year, "primary_release_date.lte" to today)
        val en = com.shieldstream.tv.model.Lang.isEnglish
        // Sin repetir «Estrenos 2026» en cada fila: ese nombre ya va delante («Estrenos 2026 · Más vistos»).
        return listOf(
            (if (en) "Most watched" else "Más vistos") to suspend {
                movies(Query(), base + mapOf("sort_by" to "popularity.desc", "vote_count.gte" to "20"), 1, 2, n.single)
            },
            (if (en) "Best rated" else "Mejor valorados") to suspend {
                movies(Query(), base + mapOf("sort_by" to "vote_average.desc", "vote_count.gte" to "100"), 1, 1, n.single)
            },
            (if (en) "Just released" else "Recién estrenados") to suspend {
                movies(Query(), base + mapOf("sort_by" to "primary_release_date.desc", "vote_count.gte" to "10"), 1, 1, n.single)
            },
            texts.get(StringsR.string.data_more_to_discover) to suspend {
                movies(Query(), base + mapOf("sort_by" to "popularity.desc", "vote_count.gte" to "20"), 2, 2, n.single)
            },
        )
    }

    private fun standardRows(category: Category, filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> {
        val s = spec(category)
        val movie = s.movie.takeIf { filter != HomeFilter.TV }
        val tv = s.tv.takeIf { filter != HomeFilter.MOVIES }
        val rows = ArrayList<Pair<String, suspend () -> List<CatalogItem>>>()
        val today = isoDate(Date())
        if (movie != null && tv != null) {
            rows += texts.get(StringsR.string.data_most_popular) to suspend { mix(movies(movie, POPULAR, 1, 3, n.half), series(tv, POPULAR, 1, 3, n.half)) }
            rows += texts.get(StringsR.string.data_movies) to suspend { movies(movie, POPULAR, 2, 3, n.single) }
            rows += texts.get(StringsR.string.data_tv_shows) to suspend { series(tv, POPULAR, 2, 3, n.single) }
            rows += texts.get(StringsR.string.data_top_rated) to suspend { mix(movies(movie, topRated(500), 1, 1, n.half), series(tv, topRated(150), 1, 1, n.half)) }
            rows += texts.get(StringsR.string.data_new_releases) to suspend { mix(movies(movie, newest(today, movie = true), 1, 1, n.half), series(tv, newest(today, movie = false), 1, 1, n.half)) }
            rows += texts.get(StringsR.string.data_more_to_discover) to suspend { mix(movies(movie, POPULAR, 3, 3, n.half), series(tv, POPULAR, 3, 3, n.half)) }
        } else if (movie != null) {
            rows += texts.get(StringsR.string.data_most_popular) to suspend { movies(movie, POPULAR, 1, 3, n.single) }
            rows += texts.get(StringsR.string.data_top_rated) to suspend { movies(movie, topRated(500), 1, 1, n.single) }
            rows += texts.get(StringsR.string.data_new_releases) to suspend { movies(movie, newest(today, movie = true), 1, 1, n.single) }
            rows += texts.get(StringsR.string.data_most_popular_60061e) to suspend { movies(movie, POPULAR, 2, 3, n.single) }
            rows += texts.get(StringsR.string.data_more_to_discover) to suspend { movies(movie, POPULAR, 3, 3, n.single) }
        } else if (tv != null) {
            rows += texts.get(StringsR.string.data_most_popular) to suspend { series(tv, POPULAR, 1, 3, n.single) }
            rows += texts.get(StringsR.string.data_top_rated) to suspend { series(tv, topRated(150), 1, 1, n.single) }
            rows += texts.get(StringsR.string.data_new_releases) to suspend { series(tv, newest(today, movie = false), 1, 1, n.single) }
            rows += texts.get(StringsR.string.data_most_popular_60061e) to suspend { series(tv, POPULAR, 2, 3, n.single) }
            rows += texts.get(StringsR.string.data_more_to_discover) to suspend { series(tv, POPULAR, 3, 3, n.single) }
        }
        return rows
    }

    private fun moodRows(filter: HomeFilter, n: Pages): List<Pair<String, suspend () -> List<CatalogItem>>> {
        val moods = listOf(
            Triple(texts.get(StringsR.string.data_for_a_laugh), Query("35"), Query("35")),
            Triple(texts.get(StringsR.string.data_feel_the_emotion), Query("18,10749"), Query("18")),
            Triple(texts.get(StringsR.string.data_on_the_edge_of_your_seat), Query("53"), Query("9648|80")),
            Triple(texts.get(StringsR.string.data_for_a_scare), Query("27"), Query("9648,10765")),
            Triple(texts.get(StringsR.string.data_to_unwind), Query("16|10751"), Query("16|10751")),
            Triple(texts.get(StringsR.string.data_to_daydream), Query("14|12"), Query("10765")),
            Triple(texts.get(StringsR.string.data_food_for_thought), Query("99|36"), Query("99")),
        )
        return moods.map { (title, movie, tv) ->
            title to suspend {
                when (filter) {
                    HomeFilter.MOVIES -> movies(movie, POPULAR, 1, 1, n.single)
                    HomeFilter.TV -> series(tv, POPULAR, 1, 1, n.single)
                    HomeFilter.ALL -> mix(movies(movie, POPULAR, 1, 1, n.half), series(tv, POPULAR, 1, 1, n.half))
                }
            }
        }
    }

    /**
     * [count] páginas de películas empezando por [page] y de [stride] en [stride]. La primera es obligatoria; si falla
     * una de las siguientes, la fila se queda con lo que haya. Como mucho dos peticiones a la vez por fila.
     */
    private suspend fun movies(q: Query, extra: Map<String, String>, page: Int = 1, stride: Int = 1, count: Int = 1): List<CatalogItem> =
        pagesOf(page, stride, count) { p ->
            val params = params(q, extra, p) ?: return@pagesOf emptyList()
            tmdb.discoverMovieQuery(key, params).results.filterNot { it.isUnwantedOrigin }.map { it.toCatalogItem() }
        }

    private suspend fun series(q: Query, extra: Map<String, String>, page: Int = 1, stride: Int = 1, count: Int = 1): List<CatalogItem> =
        pagesOf(page, stride, count) { p ->
            val params = params(q, extra, p) ?: return@pagesOf emptyList()
            tmdb.discoverTvQuery(key, params).results.filterNot { it.isUnwantedOrigin }.map { it.toCatalogItem() }
        }

    private suspend fun pagesOf(page: Int, stride: Int, count: Int, load: suspend (Int) -> List<CatalogItem>): List<CatalogItem> {
        val first = load(page)
        if (count <= 1 || first.size < PAGE_SIZE) return first
        val rest = (1 until count).map { page + it * stride }
            .mapConcurrent(concurrency = 2) { p -> runCatching { load(p) }.getOrDefault(emptyList()) }
        return first + rest.flatten()
    }

    private suspend fun params(q: Query, extra: Map<String, String>, page: Int): Map<String, String>? {
        val p = HashMap<String, String>()
        p["include_adult"] = "false"
        p["page"] = page.toString()
        q.genres?.let { p["with_genres"] = it }
        q.language?.let { p["with_original_language"] = it }
        q.country?.let { p["with_origin_country"] = it }
        q.keyword?.let { p["with_keywords"] = (keywordId(it) ?: return null).toString() }
        p.putAll(extra)
        return p
    }

    private suspend fun keywordId(name: String): Int? {
        keywordIds[name]?.let { return it }
        val results = tmdb.searchKeyword(key, name).results
        val id = (results.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: results.firstOrNull())?.id ?: return null
        keywordIds[name] = id
        return id
    }

    private fun mix(a: List<CatalogItem>, b: List<CatalogItem>): List<CatalogItem> {
        val out = ArrayList<CatalogItem>(a.size + b.size)
        for (i in 0 until maxOf(a.size, b.size)) {
            a.getOrNull(i)?.let { out += it }
            b.getOrNull(i)?.let { out += it }
        }
        return out
    }

    private fun topRated(minVotes: Int) = mapOf("sort_by" to "vote_average.desc", "vote_count.gte" to minVotes.toString())

    private fun acclaimed(minVotes: Int) = topRated(minVotes) + ("vote_average.gte" to "7.5")

    private fun newest(today: String, movie: Boolean) = if (movie) {
        mapOf("sort_by" to "primary_release_date.desc", "primary_release_date.lte" to today, "vote_count.gte" to "20")
    } else {
        mapOf("sort_by" to "first_air_date.desc", "first_air_date.lte" to today, "vote_count.gte" to "10")
    }

    // =====================================================================================
    // Utilidades
    // =====================================================================================

    private fun pickLogo(images: TmdbImagesDto?, originalLanguage: String?, title: String, originalTitle: String?): String? =
        TmdbImages.logo(images, Lang.current.code, originalLanguage, sameTitle = title.equals(originalTitle, ignoreCase = true))

    private fun movieCertification(dates: TmdbReleaseDatesDto?): String? {
        fun of(country: String) = dates?.results?.firstOrNull { it.iso_3166_1 == country }
            ?.release_dates?.map { it.certification.trim() }?.firstOrNull { it.isNotEmpty() }
        return certificationCountries().firstNotNullOfOrNull { normalizeCertification(of(it)) }
    }

    private fun tvCertification(ratings: TmdbContentRatingsDto?): String? {
        fun of(country: String) = ratings?.results?.firstOrNull { it.iso_3166_1 == country }?.rating?.trim()
        return certificationCountries().firstNotNullOfOrNull { normalizeCertification(of(it)) }
    }

    private fun certificationCountries() = if (Lang.isEnglish) listOf("US", "ES") else listOf("ES", "US")

    private fun normalizeCertification(raw: String?): String? {
        val c = raw?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            c == "A" || c == "TP" || c == "APTA" || c == "G" || c == "TV-G" || c == "TV-Y" || c == "ALL" -> texts.get(StringsR.string.data_all)
            c.all { it.isDigit() } -> "$c+"
            c == "PG" || c == "TV-Y7" || c == "TV-PG" -> "7+"
            c == "PG-13" || c == "TV-14" -> "13+"
            c == "R" -> "16+"
            c == "NC-17" || c == "TV-MA" -> "18+"
            else -> null
        }
    }

    private fun formatRuntime(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    private fun isoDate(date: Date): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    private companion object {
        /** Reserva de portadas: unos 6 días sin repetir. */
        const val POOL_SIZE = 30
        const val MIN_POOL = 10
        /** Lo que se recuerda de cuándo salió cada título. */
        const val SHOWN_DAYS = 60L
        /** Preparar la reserva espera a que la intro y la entrada hayan terminado. */
        const val PREPARE_DELAY_MS = 20_000L
        const val PAGE_SIZE = 20
        /** 100 títulos por fila como mucho (Ajustes): 5 páginas de TMDB. */
        const val MAX_CATEGORY_PAGES = 5
        /** Plataformas y sus id de TMDB en España. Los nombres son marcas: van tal cual en los dos idiomas. */
        val PLATFORMS = listOf(
            "Netflix" to "8|1796",
            "Prime Video" to "119|9",
            "HBO Max" to "1899|384",
            "Disney+" to "337",
            "Apple TV+" to "350",
        )
        val POPULAR = mapOf("sort_by" to "popularity.desc", "vote_count.gte" to "30")
        val CLASSIC_MOVIES = mapOf(
            "sort_by" to "popularity.desc",
            "vote_average.gte" to "7.5",
            "vote_count.gte" to "300",
        )
    }
}

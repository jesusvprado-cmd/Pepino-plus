package com.shieldstream.tv.home

import com.shieldstream.tv.ui.component.keepHorizontalFocus
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.AppShapes
import com.shieldstream.tv.ui.theme.AppSpacing
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.model.Lang
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.Crossfade
import com.shieldstream.tv.ui.theme.DisplayFont
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shieldstream.tv.domain.EpisodeTarget
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.CatalogRow
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.ContinueInfo
import com.shieldstream.tv.model.FeaturedItem
import com.shieldstream.tv.model.Episode
import com.shieldstream.tv.strings.localizedCode
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.RowStyle
import com.shieldstream.tv.ui.component.clipToBoundsOnCanvas
import com.shieldstream.tv.ui.component.ActionMenuDialog
import com.shieldstream.tv.ui.component.ActionMenuItem
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.ContinueCard
import com.shieldstream.tv.ui.component.LineIcons
import com.shieldstream.tv.ui.component.NewEpisodeCard
import com.shieldstream.tv.ui.component.CatalogPosterCard
import com.shieldstream.tv.ui.component.PosterWidth
import com.shieldstream.tv.ui.component.ProvidePivotScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import com.shieldstream.tv.ui.component.PosterFocus
import com.shieldstream.tv.ui.component.LocalPosterFocus
import com.shieldstream.tv.ui.component.ProvideCenterScroll
import com.shieldstream.tv.ui.component.Top10Card
import com.shieldstream.tv.ui.component.TvButton
import com.shieldstream.tv.ui.component.LabeledPosterCard
import com.shieldstream.tv.ui.component.firstVirtualIndex
import com.shieldstream.tv.ui.component.formatEpisodeDate
import com.shieldstream.tv.ui.component.loopingItems
import com.shieldstream.tv.ui.component.onBackKey
import com.shieldstream.tv.ui.component.SoftBackdropImage
import com.shieldstream.tv.ui.component.rememberLoopingRowState
import com.shieldstream.tv.ui.component.requestFocusWithRetry
import com.shieldstream.tv.ui.component.shouldLoop
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import com.shieldstream.tv.ui.theme.LocalSoftBackdrops
import com.shieldstream.tv.ui.theme.LocalHighResBackdrops
import com.shieldstream.tv.model.BackdropUrls
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import java.util.Locale

private val ContentStart = AppSpacing.ScreenEdge
// Mismo fondo liso arriba (menú y portada) y abajo (filas): el de Pepino IPTV.
private val RowBackground = AppColors.Background

internal enum class UpNextBadge { UP_NEXT, NEW_EPISODE, NEW_SEASON }

internal fun upNextBadge(info: com.shieldstream.tv.model.UpNextInfo?): UpNextBadge = when {
    info?.isNewEpisode == true && info.isNewSeason -> UpNextBadge.NEW_SEASON
    info?.isNewEpisode == true -> UpNextBadge.NEW_EPISODE
    else -> UpNextBadge.UP_NEXT
}

@Composable
fun HomeScreen(
    filter: HomeFilter,
    onItemClick: (CatalogItem) -> Unit,
    onContinueClick: (CatalogItem, ContinueInfo) -> Unit,
    onNewEpisodeClick: (CatalogItem, Episode) -> Unit,
    onUpNextClick: (CatalogItem, Episode) -> Unit,
    onPlaySomething: (CatalogItem, EpisodeTarget?) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onContentReady: () -> Unit = {},
    topBar: @Composable (Modifier) -> Unit,
    topBarRequester: FocusRequester,
    focusTopBar: () -> Unit,
    preferTopBarFocus: Boolean,
    onTopBarFocusConsumed: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(key = "home_${filter.name}"),
) {
    LaunchedEffect(filter) { viewModel.load(filter) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hidden by viewModel.hiddenCategories.collectAsStateWithLifecycle()

    when (val s = state) {
        HomeUiState.Loading -> Column(Modifier.fillMaxSize().background(BillboardBackground)) {
            topBar(Modifier)
            LaunchedEffect(Unit) {
                if (preferTopBarFocus) {
                    withFrameNanos { }
                    focusTopBar()
                }
            }
            BillboardSkeleton()
        }
        is HomeUiState.Error -> Column(Modifier.fillMaxSize().background(BillboardBackground)) {
            topBar(Modifier)
            HomeError(
                s.message,
                onRetry = { viewModel.load(filter, force = true) },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
        is HomeUiState.Content -> {
            LaunchedEffect(Unit) { onContentReady() }
            HomeContent(
            rows = s.rows,
            featured = s.featured,
            categories = remember(filter, hidden) {
                when {
                    viewModel.kidsProfile -> Category.forFilter(filter).filter { it in Category.KIDS_SAFE }
                    else -> Category.forFilter(filter).filter { it.name !in hidden }.ifEmpty { Category.forFilter(filter) }
                }
            },
            onItemClick = { item ->
                viewModel.cancelBackgroundPrefetch()
                onItemClick(item)
            },
            onContinueClick = { item, info ->
                viewModel.cancelBackgroundPrefetch()
                onContinueClick(item, info)
            },
            onNewEpisodeClick = { item, episode ->
                viewModel.cancelBackgroundPrefetch()
                onNewEpisodeClick(item, episode)
            },
            onUpNextClick = { item, episode ->
                viewModel.cancelBackgroundPrefetch()
                onUpNextClick(item, episode)
            },
            onPlaySomething = { item, target ->
                viewModel.cancelBackgroundPrefetch()
                onPlaySomething(item, target)
            },
            onOpenCategory = onOpenCategory,
            onRemoveContinue = viewModel::removeFromContinue,
            onRemoveMyList = viewModel::removeFromMyList,
            onMarkUpNextWatched = viewModel::markUpNextWatched,
            onRemoveUpNext = viewModel::removeUpNext,
            topBar = topBar,
            topBarRequester = topBarRequester,
            focusTopBar = focusTopBar,
            preferTopBarFocus = preferTopBarFocus,
            onTopBarFocusConsumed = onTopBarFocusConsumed,
            )
        }
    }
}

private enum class TopFocus { HERO, CHIPS }
private data class ItemMenu(val row: CatalogRow, val virtual: Int, val item: CatalogItem)
private data class UpNextMenu(val row: CatalogRow, val virtual: Int, val item: CatalogItem, val episode: Episode)
private data class PendingFocus(val rowId: String, val itemKey: String?, val fallbackKey: String)

@Composable
private fun HomeContent(
    rows: List<CatalogRow>,
    featured: List<FeaturedItem>,
    categories: List<Category>,
    onItemClick: (CatalogItem) -> Unit,
    onContinueClick: (CatalogItem, ContinueInfo) -> Unit,
    onNewEpisodeClick: (CatalogItem, Episode) -> Unit,
    onUpNextClick: (CatalogItem, Episode) -> Unit,
    onPlaySomething: (CatalogItem, EpisodeTarget?) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onRemoveContinue: (CatalogItem) -> Unit,
    onRemoveMyList: (CatalogItem) -> Unit,
    onMarkUpNextWatched: (CatalogItem, Episode) -> Unit,
    onRemoveUpNext: (CatalogItem, Episode) -> Unit,
    topBar: @Composable (Modifier) -> Unit,
    topBarRequester: FocusRequester,
    focusTopBar: () -> Unit,
    preferTopBarFocus: Boolean,
    onTopBarFocusConsumed: () -> Unit,
) {
    // Como en Bambi: el Inicio arranca en la portada (destacados + categorías); ▼ baja a las filas.
    var inRows by rememberSaveable { mutableStateOf(false) }
    var topFocus by rememberSaveable { mutableStateOf(TopFocus.HERO) }
    val saveable = rememberSaveableStateHolder()
    // Swapping the rows view and the billboard disposes the focused item, and the new view only
    // requests focus a frame later. Park focus on this holder meanwhile; otherwise it falls to the
    // top bar and the screen jumps.
    var parkingFocus by remember { mutableStateOf(false) }
    val parkingRequester = remember { FocusRequester() }
    fun switchView(change: () -> Unit) {
        parkingFocus = true
        change()
    }
    LaunchedEffect(parkingFocus) {
        if (parkingFocus) runCatching { parkingRequester.requestFocus() }
    }
    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(parkingRequester)
            .onFocusChanged { if (it.hasFocus && !it.isFocused) parkingFocus = false }
            .focusProperties { canFocus = parkingFocus }
            .focusTarget(),
    ) {
        if (inRows && rows.isNotEmpty()) saveable.SaveableStateProvider("rows") {
            RowsBrowser(
                rows = rows,
                onItemClick = onItemClick,
                onContinueClick = onContinueClick,
                onNewEpisodeClick = onNewEpisodeClick,
                onUpNextClick = onUpNextClick,
                onRemoveContinue = onRemoveContinue,
                onRemoveMyList = onRemoveMyList,
                onMarkUpNextWatched = onMarkUpNextWatched,
                onRemoveUpNext = onRemoveUpNext,
                onExitTop = {
                    topFocus = TopFocus.CHIPS
                    switchView { inRows = false }
                },
                onBack = {
                    topFocus = if (featured.isNotEmpty()) TopFocus.HERO else TopFocus.CHIPS
                    switchView { inRows = false }
                },
            )
        } else saveable.SaveableStateProvider("billboard") {
            Billboard(
                featured = featured,
                categories = categories,
                initialFocus = topFocus,
                onFocusChange = { topFocus = it },
                onItemClick = onItemClick,
                onOpenCategory = onOpenCategory,
                onPlaySomething = {
                    when (val pick = playSomethingPick(rows, featured)) {
                        is PlaySomethingPick.UpNext -> onPlaySomething(
                            pick.item,
                            EpisodeTarget(pick.episode.season, pick.episode.number),
                        )
                        is PlaySomethingPick.NewEpisode -> onPlaySomething(
                            pick.item,
                            EpisodeTarget(pick.episode.season, pick.episode.number),
                        )
                        is PlaySomethingPick.Continue -> onPlaySomething(
                            pick.item,
                            pick.info.let { info ->
                                val season = info.season
                                val episode = info.episode
                                if (season != null && episode != null) EpisodeTarget(season, episode) else null
                            },
                        )
                        is PlaySomethingPick.Title -> onPlaySomething(pick.item, null)
                        null -> Unit
                    }
                },
                onEnterRows = { if (rows.isNotEmpty()) switchView { inRows = true } },
                peekRow = rows.firstOrNull(),
                topBar = topBar,
                topBarRequester = topBarRequester,
                focusTopBar = focusTopBar,
                preferTopBarFocus = preferTopBarFocus,
                onTopBarFocusConsumed = onTopBarFocusConsumed,
            )
        }
    }
}

/** Resultado de «Reproduce algo»: primero lo que toca seguir, después lo que has guardado. */
internal sealed interface PlaySomethingPick {
    data class UpNext(val item: CatalogItem, val episode: Episode) : PlaySomethingPick
    data class NewEpisode(val item: CatalogItem, val episode: Episode) : PlaySomethingPick
    data class Continue(val item: CatalogItem, val info: ContinueInfo) : PlaySomethingPick
    data class Title(val item: CatalogItem) : PlaySomethingPick
}

/**
 * «Reproduce algo»: elige al azar el siguiente episodio de una serie que sigues (`A continuación`), un
 * estreno reciente, algo de `Seguir viendo`, de `Mi lista` o, como último recurso, del propio Inicio.
 */
internal fun playSomethingPick(
    rows: List<CatalogRow>,
    featured: List<FeaturedItem>,
    random: kotlin.random.Random = kotlin.random.Random,
): PlaySomethingPick? {
    rows.firstOrNull { it.style == RowStyle.UP_NEXT }?.let { row ->
        row.items
            .mapNotNull { item -> row.upNext[item.key]?.let { item to it.episode } }
            .randomOrNull(random)
            ?.let { return PlaySomethingPick.UpNext(it.first, it.second) }
    }
    rows.firstOrNull { it.style == RowStyle.NEW_EPISODES }?.let { row ->
        row.items
            .mapNotNull { item -> row.newEpisodes[item.key]?.let { item to it } }
            .randomOrNull(random)
            ?.let { return PlaySomethingPick.NewEpisode(it.first, it.second) }
    }
    rows.firstOrNull { it.style == RowStyle.CONTINUE }?.let { row ->
        row.items
            .mapNotNull { item -> row.progress[item.key]?.let { item to it } }
            .randomOrNull(random)
            ?.let { return PlaySomethingPick.Continue(it.first, it.second) }
    }
    val pool = (
        rows.filter { it.style == RowStyle.MY_LIST }.flatMap { it.items } +
            rows.filter { it.style == RowStyle.POSTER || it.style == RowStyle.TOP10 }.flatMap { it.items } +
            featured.map { it.item }
        )
        .filter { it.posterUrl != null }
        .distinctBy { it.key }
    return pool.randomOrNull(random)?.let { PlaySomethingPick.Title(it) }
}

@Composable
private fun Billboard(
    featured: List<FeaturedItem>,
    categories: List<Category>,
    initialFocus: TopFocus,
    onFocusChange: (TopFocus) -> Unit,
    onItemClick: (CatalogItem) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onPlaySomething: () -> Unit,
    onEnterRows: () -> Unit,
    peekRow: CatalogRow?,
    topBar: @Composable (Modifier) -> Unit,
    topBarRequester: FocusRequester,
    focusTopBar: () -> Unit,
    preferTopBarFocus: Boolean,
    onTopBarFocusConsumed: () -> Unit,
) {
    val heroRequester = remember { FocusRequester() }
    val chipsRequester = remember { FocusRequester() }
    var topBarFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        when {
            preferTopBarFocus -> {
                focusTopBar()
                onTopBarFocusConsumed()
            }
            initialFocus == TopFocus.HERO && featured.isNotEmpty() -> heroRequester.requestFocusWithRetry()
            else -> chipsRequester.requestFocusWithRetry()
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(BillboardBackground)
            .onBackKey(enabled = !topBarFocused) { focusTopBar() },
    ) {
        topBar(Modifier.onFocusChanged { topBarFocused = it.hasFocus })
        if (featured.isNotEmpty()) {
            FeaturedCarousel(
                items = featured,
                onOpen = onItemClick,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(heroRequester)
                    // ▲ desde la portada → la pestaña activa del menú (no la más cercana).
                    // ▼ → el botón de categoría recordado, no el "más cercano" geométricamente.
                    .focusProperties {
                        up = topBarRequester
                        down = chipsRequester
                    }
                    .onFocusChanged { if (it.isFocused) onFocusChange(TopFocus.HERO) },
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        CategoryChips(
            categories = categories,
            onOpen = onOpenCategory,
            onPlaySomething = onPlaySomething,
            requester = chipsRequester,
            upRequester = if (featured.isNotEmpty()) heroRequester else topBarRequester,
            onFocused = { onFocusChange(TopFocus.CHIPS) },
            onDown = onEnterRows,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        peekRow?.let { RowsPeek(it) }
    }
}

/**
 * Asoma por debajo de las categorías la primera fila del piso de abajo («Seguir viendo» si hay algo a medias): su
 * título y la parte de arriba de las carátulas. Antes no se veía nada y no se sabía que al bajar había más filas.
 * No coge el foco: ▼ desde las categorías ya baja a las filas.
 */
@Composable
private fun RowsPeek(row: CatalogRow) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(PeekHeight)
            .clipToBoundsOnCanvas(),
    ) {
        Text(
            text = row.title + "  ▾",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(start = ContentStart, top = 2.dp, bottom = 10.dp),
        )
        // Las carátulas miden lo de siempre aunque solo se vea la parte de arriba: sin «unbounded» se encogían al hueco
        // y, como en algunas teles se pierde el recorte de capa, la imagen recortada se salía y tapaba el título.
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .padding(start = ContentStart)
                .wrapContentHeight(Alignment.Top, unbounded = true),
        ) {
            row.items.take(PEEK_ITEMS).forEach { item ->
                Box(
                    Modifier
                        .size(PosterWidth, PosterWidth * 1.5f)
                        .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
                        .clipToBoundsOnCanvas(),
                ) {
                    if (item.posterUrl != null) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

private val PeekHeight = 118.dp
private const val PEEK_ITEMS = 12

@Composable
internal fun RowsBrowser(
    rows: List<CatalogRow>,
    onItemClick: (CatalogItem) -> Unit,
    onRemoveContinue: (CatalogItem) -> Unit,
    onRemoveMyList: (CatalogItem) -> Unit,
    onExitTop: (() -> Unit)?,
    onNewEpisodeClick: ((CatalogItem, Episode) -> Unit)? = null,
    onContinueClick: ((CatalogItem, ContinueInfo) -> Unit)? = null,
    onUpNextClick: ((CatalogItem, Episode) -> Unit)? = null,
    onMarkUpNextWatched: ((CatalogItem, Episode) -> Unit)? = null,
    onRemoveUpNext: ((CatalogItem, Episode) -> Unit)? = null,
    onBack: () -> Unit,
    header: String? = null,
    /** Categorías: la carátula con el cursor va al centro de la fila, crece mucho más y sin marco verde. */
    centeredFocus: Boolean = false,
) {
    val savedFocus = rememberSaveable { mutableStateOf(firstKey(rows.first())) }
    fun validKey(key: String) = if (findByKey(rows, key) != null) key else firstKey(rows.first())
    var restoreKey by remember { mutableStateOf(Snapshot.withoutReadObservation { validKey(savedFocus.value) }) }
    var lastVerticalRepeat by remember { mutableStateOf(0L) }
    var pendingFocus by remember { mutableStateOf<PendingFocus?>(null) }
    var continueMenu by remember { mutableStateOf<ItemMenu?>(null) }
    var myListMenu by remember { mutableStateOf<ItemMenu?>(null) }
    var upNextMenu by remember { mutableStateOf<UpNextMenu?>(null) }

    var hero by remember { mutableStateOf(Snapshot.withoutReadObservation { findByKey(rows, restoreKey) ?: rows.first().items.first() }) }
    LaunchedEffect(rows) {
        snapshotFlow { savedFocus.value }.collectLatest { key ->
            delay(300)
            hero = findByKey(rows, validKey(key)) ?: rows.first().items.first()
        }
    }

    val restoreRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        restoreRequester.requestFocusWithRetry()
    }
    LaunchedEffect(rows) {
        val pending = pendingFocus ?: return@LaunchedEffect
        restoreKey = pending.itemKey
            ?.let { itemKey -> focusKeyForItem(rows, pending.rowId, itemKey) }
            ?: pending.fallbackKey
        savedFocus.value = restoreKey
        restoreRequester.requestFocusWithRetry()
        pendingFocus = null
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(RowBackground)
            .onBackKey(enabled = true) { onBack() }
            .onPreviewKeyEvent { e ->
                val vertical = e.key == Key.DirectionDown || e.key == Key.DirectionUp
                if (e.type != KeyEventType.KeyDown || !vertical || e.nativeKeyEvent.repeatCount == 0) return@onPreviewKeyEvent false
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastVerticalRepeat < com.shieldstream.tv.ui.component.VERTICAL_REPEAT_MS) true else { lastVerticalRepeat = now; false }
            },
    ) {
        if (!LocalLightweightUi.current) HeroBackdrop(hero)
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    // 212 dp: la fila enfocada cabe entera (título, carátulas y su texto) y por abajo asoma la siguiente,
                    // para que se note que hay más. El nombre de la categoría ya no va aquí, sino junto al de la fila.
                    .height(212.dp)
                    // 24 dp arriba: con 8 el título quedaba demasiado pegado al borde de la pantalla.
                    .padding(start = ContentStart, top = 24.dp, end = 320.dp, bottom = 12.dp),
                // Arriba, no abajo: el título queda siempre en el mismo sitio al pasar de una película a otra, tenga la
                // sinopsis una, dos o tres líneas (antes subía o bajaba con ella).
                verticalArrangement = Arrangement.Top,
            ) {
                HeroInfo(item = hero)
            }
            ProvidePivotScroll(leading = 51.dp) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 260.dp),
                ) {
                    itemsIndexed(rows, key = { _, row -> row.id }, contentType = { _, row -> row.style }) { rowIndex, row ->
                        CatalogRowView(
                            row = row,
                            header = header,
                            centeredFocus = centeredFocus,
                            focusKey = restoreKey,
                            restoreRequester = restoreRequester,
                            onFocused = { virtual -> savedFocus.value = keyOf(row, virtual) },
                            onItemClick = onItemClick,
                            onNewEpisodeClick = onNewEpisodeClick,
                            onContinueClick = onContinueClick,
                            onUpNextClick = onUpNextClick,
                            onContinueMenu = { virtual, item -> continueMenu = ItemMenu(row, virtual, item) },
                            onMyListMenu = { virtual, item -> myListMenu = ItemMenu(row, virtual, item) },
                            onUpNextMenu = { virtual, item, episode -> upNextMenu = UpNextMenu(row, virtual, item, episode) },
                            modifier = if (rowIndex == 0 && onExitTop != null) {
                                Modifier.onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                        onExitTop()
                                        true
                                    } else {
                                        false
                                    }
                                }
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }
        }
        continueMenu?.let { menu ->
            ContinueActions(
                item = menu.item,
                onDetails = {
                    continueMenu = null
                    onItemClick(menu.item)
                },
                onRemove = {
                    pendingFocus = PendingFocus(menu.row.id, itemKey = null, fallbackKey = neighbourKey(rows, menu.row, menu.virtual))
                    onRemoveContinue(menu.item)
                    continueMenu = null
                },
                onCancel = { continueMenu = null },
            )
        }
        myListMenu?.let { menu ->
            MyListActions(
                item = menu.item,
                onDetails = {
                    myListMenu = null
                    onItemClick(menu.item)
                },
                onRemove = {
                    pendingFocus = PendingFocus(menu.row.id, itemKey = null, fallbackKey = neighbourKey(rows, menu.row, menu.virtual))
                    onRemoveMyList(menu.item)
                    myListMenu = null
                },
                onCancel = { myListMenu = null },
            )
        }
        upNextMenu?.let { menu ->
            UpNextActions(
                item = menu.item,
                onDetails = {
                    upNextMenu = null
                    onItemClick(menu.item)
                },
                onMarkWatched = {
                    pendingFocus = PendingFocus(
                        menu.row.id,
                        itemKey = menu.item.key,
                        fallbackKey = neighbourKey(rows, menu.row, menu.virtual),
                    )
                    onMarkUpNextWatched?.invoke(menu.item, menu.episode)
                    upNextMenu = null
                },
                onRemove = {
                    pendingFocus = PendingFocus(menu.row.id, itemKey = null, fallbackKey = neighbourKey(rows, menu.row, menu.virtual))
                    onRemoveUpNext?.invoke(menu.item, menu.episode)
                    upNextMenu = null
                },
                onCancel = { upNextMenu = null },
            )
        }
    }
}

@Composable
private fun ContinueActions(
    item: CatalogItem,
    onDetails: () -> Unit,
    onRemove: () -> Unit,
    onCancel: () -> Unit,
) = ActionMenuDialog(
    title = item.title,
    onDismiss = onCancel,
    consumeOpeningKeyRelease = true,
    actions = listOf(
        ActionMenuItem(localizedStringResource(StringsR.string.home_cancel), LineIcons.Close, onCancel),
        ActionMenuItem(localizedStringResource(StringsR.string.home_view_details), AppIcons.List, onDetails),
        ActionMenuItem(localizedStringResource(StringsR.string.home_remove), LineIcons.Delete, onRemove),
    ),
)

@Composable
private fun UpNextActions(
    item: CatalogItem,
    onDetails: () -> Unit,
    onMarkWatched: () -> Unit,
    onRemove: () -> Unit,
    onCancel: () -> Unit,
) = ActionMenuDialog(
    title = item.title,
    onDismiss = onCancel,
    consumeOpeningKeyRelease = true,
    actions = listOf(
        ActionMenuItem(localizedStringResource(StringsR.string.home_cancel), LineIcons.Close, onCancel),
        ActionMenuItem(localizedStringResource(StringsR.string.home_view_details), AppIcons.List, onDetails),
        ActionMenuItem(localizedStringResource(StringsR.string.home_mark_watched), LineIcons.Eye, onMarkWatched),
        ActionMenuItem(localizedStringResource(StringsR.string.home_remove), LineIcons.Delete, onRemove),
    ),
)

@Composable
private fun CatalogRowView(
    row: CatalogRow,
    /** Categorías: su nombre va delante del de la fila («Españolas · Lo más popular»). */
    header: String?,
    centeredFocus: Boolean,
    focusKey: String?,
    restoreRequester: FocusRequester,
    onFocused: (Int) -> Unit,
    onItemClick: (CatalogItem) -> Unit,
    onNewEpisodeClick: ((CatalogItem, Episode) -> Unit)?,
    onContinueClick: ((CatalogItem, ContinueInfo) -> Unit)?,
    onUpNextClick: ((CatalogItem, Episode) -> Unit)?,
    onContinueMenu: (Int, CatalogItem) -> Unit,
    onMyListMenu: (Int, CatalogItem) -> Unit,
    onUpNextMenu: (Int, CatalogItem, Episode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(start = ContentStart, top = 4.dp),
        ) {
            Text(
                text = if (header != null) "$header · ${row.title}" else row.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            if (row.style == RowStyle.CONTINUE || row.style == RowStyle.UP_NEXT || row.style == RowStyle.MY_LIST) {
                Text(
                    text = "   " + localizedStringResource(StringsR.string.home_hold_ok_for_options),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextTertiary,
                )
            }
        }
        // Aire entre el título de la fila y las carátulas: la enfocada crece y no debe tocar el título.
        if (!centeredFocus) Spacer(Modifier.height(8.dp))
        key(shouldLoop(row.items.size)) {
            // Inicio: + 6 dp, lo que crece por cada lado el póster enfocado; así su borde sigue alineado con el título.
            // Categorías: el enfocado va al centro y crece más; más aire alrededor para que no tape a sus vecinos.
            RowScrollStyle(centeredFocus, leading = ContentStart + 6.dp) {
                LazyRow(
                    state = rememberLoopingRowState(row.items.size),
                    // ▶ en la última carátula de una fila corta no salta a otra fila.
                    modifier = Modifier.keepHorizontalFocus(),
                    contentPadding = PaddingValues(
                        start = ContentStart,
                        end = ContentStart,
                        top = if (centeredFocus) CenteredRowVerticalPadding else 14.dp,
                        // Abajo basta con menos: solo el texto de la carátula enfocada baja un poco.
                        bottom = if (centeredFocus) CenteredRowVerticalPadding else 6.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(
                        when {
                            centeredFocus -> CenteredRowSpacing
                            row.style == RowStyle.TOP10 -> 6.dp
                            else -> 12.dp
                        },
                    ),
                ) {
                    loopingItems(row.items) { virtual, index, item ->
                        val itemModifier = if (keyOf(row, virtual) == focusKey) Modifier.focusRequester(restoreRequester) else Modifier
                        when (row.style) {
                            RowStyle.POSTER -> CatalogPosterCard(
                                item = item,
                                onClick = { onItemClick(item) },
                                onFocused = { onFocused(virtual) },
                                newEpisodeCount = row.newEpisodeCounts[item.key] ?: 0,
                                modifier = itemModifier,
                            )
                            RowStyle.MY_LIST -> CatalogPosterCard(
                                item = item,
                                onClick = { onItemClick(item) },
                                onFocused = { onFocused(virtual) },
                                onLongClick = { onMyListMenu(virtual, item) },
                                newEpisodeCount = row.newEpisodeCounts[item.key] ?: 0,
                                modifier = itemModifier,
                            )
                            RowStyle.CONTINUE -> {
                                val info = row.progress[item.key]
                                ContinueCard(
                                    item = item,
                                    fraction = info?.fraction ?: 0f,
                                    label = info?.label.orEmpty(),
                                    onClick = {
                                        if (info == null || onContinueClick == null) onItemClick(item)
                                        else onContinueClick(item, info)
                                    },
                                    onLongClick = { onContinueMenu(virtual, item) },
                                    onFocused = { onFocused(virtual) },
                                    newEpisodeCount = row.newEpisodeCounts[item.key] ?: 0,
                                    modifier = itemModifier,
                                )
                            }
                            RowStyle.NEW_EPISODES -> {
                                val episode = row.newEpisodes[item.key]
                                val episodeCode = episode?.localizedCode()
                                val episodeLabel = remember(row.newEpisodes, item.key, episodeCode) {
                                    episode?.let {
                                        listOf(episodeCode.orEmpty(), formatEpisodeDate(it.airDate)).filter { part -> part.isNotEmpty() }.joinToString(" · ")
                                    }.orEmpty()
                                }
                                NewEpisodeCard(
                                    item = item,
                                    label = episodeLabel,
                                    count = row.newEpisodeCounts[item.key] ?: 1,
                                    onClick = {
                                        if (episode == null || onNewEpisodeClick == null) onItemClick(item)
                                        else onNewEpisodeClick(item, episode)
                                    },
                                    onFocused = { onFocused(virtual) },
                                    modifier = itemModifier,
                                )
                            }
                            RowStyle.UP_NEXT -> {
                                val info = row.upNext[item.key]
                                val episode = info?.episode
                                val episodeCode = episode?.localizedCode()
                                val episodeLabel = remember(row.upNext, item.key, episodeCode) {
                                    episode?.let {
                                        listOf(episodeCode.orEmpty(), it.title).filter { part -> part.isNotEmpty() }.joinToString(" · ")
                                    }.orEmpty()
                                }
                                val releaseLabel = remember(row.upNext, item.key) {
                                    formatEpisodeDate(episode?.airDate)
                                }
                                val badgeText = when (upNextBadge(info)) {
                                    UpNextBadge.NEW_SEASON -> localizedStringResource(StringsR.string.home_new_season)
                                    UpNextBadge.NEW_EPISODE -> localizedStringResource(StringsR.string.home_new_episode)
                                    UpNextBadge.UP_NEXT -> localizedStringResource(StringsR.string.home_up_next)
                                }
                                if (episode == null) {
                                    CatalogPosterCard(
                                        item = item,
                                        onClick = { onItemClick(item) },
                                        onFocused = { onFocused(virtual) },
                                        modifier = itemModifier,
                                    )
                                } else {
                                    // Bambi: póster con la etiqueta (A continuación / Nuevo episodio) y el capítulo abajo.
                                    LabeledPosterCard(
                                        item = item,
                                        badge = badgeText,
                                        badgeDot = upNextBadge(info) != UpNextBadge.UP_NEXT,
                                        label = listOf(episodeLabel, releaseLabel).filter { it.isNotEmpty() }.joinToString("\n"),
                                        onClick = {
                                            if (onUpNextClick == null) onItemClick(item)
                                            else onUpNextClick(item, episode)
                                        },
                                        onLongClick = { onUpNextMenu(virtual, item, episode) },
                                        onFocused = { onFocused(virtual) },
                                        modifier = itemModifier,
                                    )
                                }
                            }
                            RowStyle.TOP10 -> Top10Card(
                                rank = index + 1,
                                item = item,
                                onClick = { onItemClick(item) },
                                onFocused = { onFocused(virtual) },
                                newEpisodeCount = row.newEpisodeCounts[item.key] ?: 0,
                                modifier = itemModifier,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Backdrop del título enfocado, arriba a la derecha, fundido a negro por la izquierda y por abajo. */
@Composable
private fun HeroBackdrop(item: CatalogItem) {
    Box(Modifier.fillMaxSize()) {
        val area = Modifier.align(Alignment.TopEnd).fillMaxWidth(0.74f).fillMaxHeight(0.70f)
        val url = BackdropUrls.fullScreen(item.backdropUrl, lightweight = false, highRes = LocalHighResBackdrops.current)
        Crossfade(targetState = url, animationSpec = tween(450), label = "heroBackdrop", modifier = area.clipToBoundsOnCanvas()) { u ->
            if (u != null) {
                if (LocalSoftBackdrops.current) {
                    SoftBackdropImage(url = u, modifier = Modifier.fillMaxSize())
                } else {
                    AsyncImage(
                        model = u,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Box(
            area.background(
                Brush.horizontalGradient(
                    0f to AppColors.Background,
                    0.35f to AppColors.Background.copy(alpha = 0.7f),
                    0.72f to Color.Transparent,
                ),
            ),
        )
        Box(
            area.background(
                Brush.verticalGradient(
                    0.45f to Color.Transparent,
                    1f to AppColors.Background,
                ),
            ),
        )
    }
}

@Composable
private fun HeroInfo(item: CatalogItem) {
    // Con el título en dos líneas, la sinopsis se queda en dos para que todo quepa en la cabecera.
    var titleLines by remember(item.key) { mutableIntStateOf(1) }
    Column {
        Text(
            text = item.title,
            // Antes 44 sp (el de las portadas): al bajar por las filas o dentro de una categoría se veía demasiado
            // grande. 32 sp, como el título de la ficha.
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { titleLines = it.lineCount },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = metaLine(item),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            // El verde suave del acento: el verde vivo es solo para estados.
            color = AppColors.Accent,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.overview,
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.TextSecondary,
            maxLines = if (titleLines > 1) 2 else 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 520.dp),
        )
    }
}

@Composable
private fun metaLine(item: CatalogItem): String = buildList {
    add(if (item.type == MediaType.TV) localizedStringResource(StringsR.string.home_series) else localizedStringResource(StringsR.string.home_movie))
    item.year?.let { add(it.toString()) }
    item.rating?.takeIf { it > 0f }?.let { add("★ " + String.format(Lang.locale, "%.1f", it)) }
}.joinToString("  ·  ")

// Parte de arriba del Inicio (menú y portada): el mismo fondo liso que las filas. Antes era un degradado de gris
// verdoso a negro y el menú se veía más claro que el resto.
private val BillboardBackground: Brush = SolidColor(AppColors.Background)
private val SkeletonColor = AppColors.Placeholder

@Composable
private fun delayedSkeletonAlpha(): Float {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Antes esperaba 250 ms y aparecía en 300 ms: al entrar por primera vez en Series o Películas se veía medio
        // segundo largo solo el menú, como si no hubiera nada.
        delay(80)
        visible = true
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(150), label = "skeleton")
    return alpha
}

@Composable
private fun skeletonPulse(): Float {
    if (LocalLightweightUi.current) return 0.8f
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_100), RepeatMode.Reverse),
        label = "skeletonPulseAlpha",
    )
    return pulse
}

@Composable
private fun ColumnScope.BillboardSkeleton() {
    val alpha = delayedSkeletonAlpha() * skeletonPulse()
    Box(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha }
            .background(Brush.verticalGradient(listOf(AppColors.BackgroundRaised, AppColors.Background))),
    ) {
        Column(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, bottom = 40.dp)) {
            Box(Modifier.width(320.dp).height(42.dp).background(SkeletonColor, AppShapes.Badge))
            Spacer(Modifier.height(14.dp))
            Box(Modifier.width(340.dp).height(16.dp).background(SkeletonColor, AppShapes.Badge))
            Spacer(Modifier.height(18.dp))
            Box(Modifier.width(126.dp).height(36.dp).background(SkeletonColor, AppShapes.Pill))
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 48.dp, top = 10.dp, bottom = 16.dp)
            .graphicsLayer { this.alpha = alpha },
    ) {
        repeat(8) { index ->
            Box(
                Modifier
                    .width((104 + (index % 3) * 18).dp)
                    .height(40.dp)
                    .background(SkeletonColor, AppShapes.Pill),
            )
        }
    }
}

@Composable
internal fun HomeSkeleton() {
    val alpha = delayedSkeletonAlpha() * skeletonPulse()
    Column(
        Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .graphicsLayer { this.alpha = alpha }
            .padding(start = ContentStart, top = 140.dp),
    ) {
        repeat(2) {
            Box(
                Modifier
                    .width(180.dp)
                    .height(18.dp)
                    .background(SkeletonColor, AppShapes.Badge),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(7) {
                    Box(
                        Modifier
                            .width(PosterWidth)
                            .aspectRatio(2f / 3f)
                            .background(SkeletonColor, AppShapes.Control),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun HomeError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier.fillMaxSize()) {
    val retryRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { retryRequester.requestFocus() }
    }
    Column(
        modifier.background(AppColors.Background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        TvButton(text = localizedStringResource(StringsR.string.home_retry), onClick = onRetry, modifier = Modifier.focusRequester(retryRequester))
    }
}

private fun keyOf(row: CatalogRow, virtual: Int) = "${row.id}/$virtual"

private fun firstKey(row: CatalogRow) = keyOf(row, firstVirtualIndex(row.items.size))

private fun findByKey(rows: List<CatalogRow>, key: String?): CatalogItem? {
    if (key == null) return null
    val row = rows.firstOrNull { it.id == key.substringBeforeLast('/') } ?: return null
    if (row.items.isEmpty()) return null
    val virtual = key.substringAfterLast('/').toIntOrNull() ?: return null
    if (!shouldLoop(row.items.size) && virtual >= row.items.size) return null
    return row.items[virtual % row.items.size]
}

internal fun focusKeyForItem(rows: List<CatalogRow>, rowId: String, itemKey: String): String? {
    val row = rows.firstOrNull { it.id == rowId } ?: return null
    val index = row.items.indexOfFirst { it.key == itemKey }
    if (index < 0) return null
    return keyOf(row, firstVirtualIndex(row.items.size) + index)
}

private fun neighbourKey(rows: List<CatalogRow>, row: CatalogRow, virtual: Int): String {
    val newSize = row.items.size - 1
    if (newSize <= 0) {
        val below = rows.getOrNull(rows.indexOf(row) + 1) ?: rows.first()
        return firstKey(below)
    }
    val index = minOf(virtual % row.items.size, newSize - 1)
    return keyOf(row, firstVirtualIndex(newSize) + index)
}

/** Categorías: cuánto crece la carátula con el cursor (en el resto de filas, [FocusStyle.PosterScale]). */
private const val CenteredPosterScale = 1.22f

/** Aire entre carátulas y por encima y debajo de la fila, para que la enfocada (1,22×) no tape nada. */
private val CenteredRowSpacing = 28.dp
private val CenteredRowVerticalPadding = 26.dp

/** Filas del Inicio: la enfocada se queda a la izquierda. Categorías: al centro y más grande. */
@Composable
private fun RowScrollStyle(centered: Boolean, leading: Dp, content: @Composable () -> Unit) {
    if (centered) {
        ProvideCenterScroll {
            CompositionLocalProvider(LocalPosterFocus provides PosterFocus(scale = CenteredPosterScale), content = content)
        }
    } else {
        ProvidePivotScroll(leading = leading, content = content)
    }
}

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
import androidx.compose.runtime.DisposableEffect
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
import com.shieldstream.tv.ui.component.LocalTopBarDown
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
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
import com.shieldstream.tv.strings.localizedPluralResource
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
import com.shieldstream.tv.ui.component.releaseWindowOf
import com.shieldstream.tv.strings.tmdbGenreResource
import com.shieldstream.tv.ui.component.ProvideCenterScroll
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
import androidx.compose.foundation.layout.heightIn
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
            // Con error no hay portada que devuelva el cursor al menú: se hace aquí, para que el globo de la pestaña no
            // se quede puesto con el cursor en «Reintentar».
            LaunchedEffect(Unit) {
                if (preferTopBarFocus) {
                    withFrameNanos { }
                    focusTopBar()
                    onTopBarFocusConsumed()
                }
            }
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
            // El Inicio lleva sus apartados (Seguir viendo, En cines, Novedades…); los géneros, en Películas y Series.
            sections = remember(filter, s.rows) {
                if (filter == HomeFilter.ALL) HomeSection.available(s.rows) else emptyList()
            },
            categories = remember(filter, hidden) {
                when {
                    viewModel.kidsProfile -> Category.forFilter(filter).filter { it in Category.KIDS_SAFE }
                    filter == HomeFilter.ALL -> emptyList()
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

/** Alto de la barra de arriba (`TopBar`): la portada empieza justo debajo. */
private val TopBarHeight = 64.dp

/** Alto de la fila de categorías con su margen (76 + 6 dp): la imagen sigue por detrás, el texto queda encima. */
private val ChipsRowHeight = 82.dp
private data class ItemMenu(val row: CatalogRow, val virtual: Int, val item: CatalogItem)
private data class UpNextMenu(val row: CatalogRow, val virtual: Int, val item: CatalogItem, val episode: Episode)
/** Tras «Quitar» o «Marcar como visto» en [itemKey], que estaba en [virtual]: dónde cae el cursor cuando cambie la fila. */
private class PendingFocus(
    val rowId: String,
    val itemKey: String,
    val neighbourKey: String?,
    val virtual: Int,
    /** La fila de entonces, si el título puede seguir en ella (otro capítulo); null si seguro que desaparece. */
    val oldRow: CatalogRow? = null,
)

private data class Landing(val rowId: String, val virtual: Int) {
    val key: String get() = "$rowId/$virtual"
}

@Composable
private fun HomeContent(
    rows: List<CatalogRow>,
    featured: List<FeaturedItem>,
    sections: List<HomeSection>,
    categories: List<Category>,
    onItemClick: (CatalogItem) -> Unit,
    onContinueClick: (CatalogItem, ContinueInfo) -> Unit,
    onNewEpisodeClick: (CatalogItem, Episode) -> Unit,
    onUpNextClick: (CatalogItem, Episode) -> Unit,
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
    // Una sola planta: la portada y la ruleta. Un apartado de la ruleta (Seguir viendo, En cines…) abre aquí mismo
    // sus filas, como una categoría; Atrás vuelve a la ruleta. Ya no hay piso de abajo con todas las filas.
    var openSection by rememberSaveable { mutableStateOf<String?>(null) }
    val section = openSection?.let { name -> sections.firstOrNull { it.name == name } }
    val sectionRows = remember(section, rows) { section?.rows(rows).orEmpty() }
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
        if (section != null && sectionRows.isNotEmpty()) saveable.SaveableStateProvider("section_${section.name}") {
            RowsBrowser(
                rows = sectionRows,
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
                    switchView { openSection = null }
                },
                onBack = {
                    topFocus = TopFocus.CHIPS
                    switchView { openSection = null }
                },
                centeredFocus = section.centeredFocus,
            )
        } else saveable.SaveableStateProvider("billboard") {
            // Si el apartado abierto se queda vacío (quitaste lo último de Seguir viendo), se vuelve a la ruleta.
            if (openSection != null) LaunchedEffect(Unit) { openSection = null }
            Billboard(
                featured = featured,
                sections = sections,
                categories = categories,
                initialFocus = topFocus,
                onFocusChange = { topFocus = it },
                onItemClick = onItemClick,
                onOpenSection = { switchView { openSection = it.name } },
                onOpenCategory = onOpenCategory,
                topBar = topBar,
                topBarRequester = topBarRequester,
                focusTopBar = focusTopBar,
                preferTopBarFocus = preferTopBarFocus,
                onTopBarFocusConsumed = onTopBarFocusConsumed,
            )
        }
    }
}

@Composable
private fun Billboard(
    featured: List<FeaturedItem>,
    sections: List<HomeSection>,
    categories: List<Category>,
    initialFocus: TopFocus,
    onFocusChange: (TopFocus) -> Unit,
    onItemClick: (CatalogItem) -> Unit,
    onOpenSection: (HomeSection) -> Unit,
    onOpenCategory: (Category) -> Unit,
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
        // La portada empieza bajo el menú (detrás de las pestañas asomaban cabezas que distraían) y baja por detrás de
        // la fila de categorías, fundida a negro arriba y abajo. El texto y los puntos quedan por encima de las categorías.
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (featured.isNotEmpty()) {
                FeaturedCarousel(
                    items = featured,
                    onOpen = onItemClick,
                    bottomInset = ChipsRowHeight,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = TopBarHeight)
                        .focusRequester(heroRequester)
                        // ▲ desde la portada → la pestaña activa del menú (no la más cercana).
                        // ▼ → el botón de categoría recordado, no el "más cercano" geométricamente.
                        .focusProperties {
                            up = topBarRequester
                            down = chipsRequester
                        }
                        .onFocusChanged { if (it.isFocused) onFocusChange(TopFocus.HERO) },
                )
            }
            Column(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalTopBarDown provides if (featured.isNotEmpty()) heroRequester else chipsRequester) {
                    topBar(Modifier.onFocusChanged { topBarFocused = it.hasFocus })
                }
                Spacer(Modifier.weight(1f))
                CategoryChips(
                    sections = sections,
                    onOpenSection = onOpenSection,
                    categories = categories,
                    onOpen = onOpenCategory,
                    requester = chipsRequester,
                    upRequester = if (featured.isNotEmpty()) heroRequester else topBarRequester,
                    onFocused = { onFocusChange(TopFocus.CHIPS) },
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
    }
}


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
    // El cursor vuelve a su carátula (la de [restoreKey] desde que se abre el menú) ANTES de cerrarlo: si no, pasaba un
    // instante por la primera que se ve y la fila se movía.
    fun backToCard() {
        runCatching { restoreRequester.requestFocus() }
    }
    // En cuanto la fila llega sin el título, su vecina ocupa el mismo sitio de la pantalla, con el cursor.
    val landing = pendingFocus?.let { landingAfter(rows, it) }
    LaunchedEffect(landing) {
        if (landing == null) return@LaunchedEffect
        restoreKey = landing.key
        savedFocus.value = landing.key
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
                // En «Nuevos episodios», cuántos hay y el último van aquí, no escritos sobre la carátula.
                // Seguir viendo y Mi lista tampoco lo escriben sobre la carátula: el número sale aquí.
                val newRow = rows.firstOrNull { it.style == RowStyle.NEW_EPISODES && hero.key in it.newEpisodes }
                val newCount = newRow?.newEpisodeCounts?.get(hero.key)
                    ?: rows.firstNotNullOfOrNull { it.newEpisodeCounts[hero.key] } ?: 0
                HeroInfo(
                    item = hero,
                    newCount = newCount,
                    latest = newRow?.newEpisodes?.get(hero.key),
                )
            }
            // Sin texto bajo las carátulas: el de la enfocada ya está en grande arriba.
            CompositionLocalProvider(LocalPosterFocus provides LocalPosterFocus.current.copy(captions = false)) {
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
                            focusKey = landing?.key ?: restoreKey,
                            landOn = landing?.takeIf { it.rowId == row.id }?.virtual,
                            restoreRequester = restoreRequester,
                            onFocused = { virtual -> savedFocus.value = keyOf(row, virtual) },
                            onItemClick = onItemClick,
                            onNewEpisodeClick = onNewEpisodeClick,
                            onContinueClick = onContinueClick,
                            onUpNextClick = onUpNextClick,
                            onContinueMenu = { virtual, item ->
                                restoreKey = keyOf(row, virtual)
                                continueMenu = ItemMenu(row, virtual, item)
                            },
                            onMyListMenu = { virtual, item ->
                                restoreKey = keyOf(row, virtual)
                                myListMenu = ItemMenu(row, virtual, item)
                            },
                            onUpNextMenu = { virtual, item, episode ->
                                restoreKey = keyOf(row, virtual)
                                upNextMenu = UpNextMenu(row, virtual, item, episode)
                            },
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
        }
        continueMenu?.let { menu ->
            ContinueActions(
                item = menu.item,
                onDetails = {
                    continueMenu = null
                    onItemClick(menu.item)
                },
                onRemove = {
                    pendingFocus = PendingFocus(menu.row.id, menu.item.key, neighbourOf(menu.row, menu.virtual), menu.virtual)
                    onRemoveContinue(menu.item)
                    backToCard()
                    continueMenu = null
                },
                onCancel = {
                    backToCard()
                    continueMenu = null
                },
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
                    pendingFocus = PendingFocus(menu.row.id, menu.item.key, neighbourOf(menu.row, menu.virtual), menu.virtual)
                    onRemoveMyList(menu.item)
                    backToCard()
                    myListMenu = null
                },
                onCancel = {
                    backToCard()
                    myListMenu = null
                },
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
                    pendingFocus = PendingFocus(menu.row.id, menu.item.key, neighbourOf(menu.row, menu.virtual), menu.virtual, oldRow = menu.row)
                    onMarkUpNextWatched?.invoke(menu.item, menu.episode)
                    backToCard()
                    upNextMenu = null
                },
                onRemove = {
                    pendingFocus = PendingFocus(menu.row.id, menu.item.key, neighbourOf(menu.row, menu.virtual), menu.virtual, oldRow = menu.row)
                    onRemoveUpNext?.invoke(menu.item, menu.episode)
                    backToCard()
                    upNextMenu = null
                },
                onCancel = {
                    backToCard()
                    upNextMenu = null
                },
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
    scrimAlpha = PosterMenuScrim,
    showTitle = false,
    actions = listOf(
        ActionMenuItem(localizedStringResource(StringsR.string.home_view_details), AppIcons.List, onDetails),
        ActionMenuItem(localizedStringResource(StringsR.string.home_remove), LineIcons.Delete, onRemove),
        ActionMenuItem(localizedStringResource(StringsR.string.settings_close), LineIcons.Close, onCancel),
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
    scrimAlpha = PosterMenuScrim,
    showTitle = false,
    actions = listOf(
        ActionMenuItem(localizedStringResource(StringsR.string.home_view_details), AppIcons.List, onDetails),
        ActionMenuItem(localizedStringResource(StringsR.string.home_mark_watched), LineIcons.Eye, onMarkWatched),
        ActionMenuItem(localizedStringResource(StringsR.string.home_remove), LineIcons.Delete, onRemove),
        ActionMenuItem(localizedStringResource(StringsR.string.settings_close), LineIcons.Close, onCancel),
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
    /** Se acaba de quitar un título: esta posición va donde estaba él. */
    landOn: Int? = null,
) {
    // Dónde estaba en la fila la carátula cuyo menú se abrió.
    val menuOffset = remember { intArrayOf(0) }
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
            // Sin «Mantén OK para opciones» junto al título (a petición del dueño: ruido en cada fila).
        }
        // Aire entre el título de la fila y las carátulas: la enfocada crece y no debe tocar el título.
        if (!centeredFocus) Spacer(Modifier.height(8.dp))
        key(shouldLoop(row.items.size)) {
            // Inicio: + 6 dp, lo que crece por cada lado el póster enfocado; así su borde sigue alineado con el título.
            // Categorías: el enfocado va al centro y crece más; más aire alrededor para que no tape a sus vecinos.
            RowScrollStyle(centeredFocus, leading = ContentStart + 6.dp) {
                val rowState = rememberLoopingRowState(row.items.size)
                fun rememberPlace(virtual: Int) {
                    rowState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == virtual }?.let { menuOffset[0] = it.offset }
                }
                // Antes de volver a colocar la fila (no en una corrutina), para que no se vea ni un salto.
                DisposableEffect(landOn) {
                    if (landOn != null) rowState.requestScrollToItem(landOn, -menuOffset[0])
                    onDispose { }
                }
                LazyRow(
                    state = rowState,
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
                            else -> 12.dp
                        },
                    ),
                ) {
                    loopingItems(row.items) { virtual, index, item ->
                        val itemModifier = if (keyOf(row, virtual) == focusKey) Modifier.focusRequester(restoreRequester) else Modifier
                        when (row.style) {
                            // El Top 10 va como el resto, sin los números grandes (lo pidió el dueño); solo trae 10.
                            RowStyle.POSTER, RowStyle.TOP10 -> CatalogPosterCard(
                                item = item,
                                onClick = { onItemClick(item) },
                                onFocused = { onFocused(virtual) },
                                // Sin etiqueta «8 NUEVOS» sobre la carátula: cuántos hay sale en la cabecera.
                                modifier = itemModifier,
                            )
                            RowStyle.MY_LIST -> CatalogPosterCard(
                                item = item,
                                onClick = { onItemClick(item) },
                                onFocused = { onFocused(virtual) },
                                onLongClick = {
                                    rememberPlace(virtual)
                                    onMyListMenu(virtual, item)
                                },
                                // Sin etiqueta «3 NUEVOS» sobre la carátula: cuántos hay sale en la cabecera.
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
                                    onLongClick = {
                                        rememberPlace(virtual)
                                        onContinueMenu(virtual, item)
                                    },
                                    onFocused = { onFocused(virtual) },
                                    modifier = itemModifier,
                                )
                            }
                            RowStyle.NEW_EPISODES -> {
                                // Carátula limpia, sin etiqueta ni texto encima (a petición del dueño): cuántos episodios
                                // nuevos hay y el último salen en la cabecera.
                                val episode = row.newEpisodes[item.key]
                                CatalogPosterCard(
                                    item = item,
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
                                        onLongClick = {
                                            rememberPlace(virtual)
                                            onUpNextMenu(virtual, item, episode)
                                        },
                                        onFocused = { onFocused(virtual) },
                                        modifier = itemModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Backdrop del título enfocado, arriba a la derecha, fundido a negro por la izquierda y por abajo. */
@Composable
internal fun HeroBackdrop(item: CatalogItem) {
    Box(Modifier.fillMaxSize()) {
        // Toda la pantalla (a petición del dueño: antes ocupaba arriba a la derecha y el tercio de abajo quedaba negro
        // liso). 16:9 como la tele, así que no recorta más; detrás de las carátulas se oscurece casi del todo.
        val area = Modifier.fillMaxSize()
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
                    0.30f to AppColors.Background.copy(alpha = 0.82f),
                    // La sinopsis acaba aquí: con el degradado a cero no se leía sobre imágenes claras.
                    0.60f to AppColors.Background.copy(alpha = 0.55f),
                    0.85f to Color.Transparent,
                ),
            ),
        )
        Box(
            area.background(
                Brush.verticalGradient(
                    0.40f to Color.Transparent,
                    0.62f to AppColors.Background.copy(alpha = 0.65f),
                    1f to AppColors.Background.copy(alpha = 0.88f),
                ),
            ),
        )
    }
}

@Composable
private fun HeroInfo(item: CatalogItem, newCount: Int = 0, latest: Episode? = null) {
    // Con el título en dos líneas, la sinopsis se queda en dos para que todo quepa en la cabecera.
    var logoUrl by remember(item.key) { mutableStateOf<String?>(null) }
    Column {
        // El logo del título, como en la portada y la ficha; si no tiene o es demasiado oscuro, el título escrito.
        // Siempre en el mismo hueco de 76 dp (como Netflix o Prime Video): tenga logo alto, apaisado, título de una o
        // dos líneas, o se esté buscando aún, la cabecera mide lo mismo y las filas de abajo no se mueven.
        Box(Modifier.height(76.dp), contentAlignment = Alignment.BottomStart) {
        com.shieldstream.tv.ui.component.TitleLogoOr(
            item = item,
            modifier = Modifier.widthIn(max = 340.dp).heightIn(max = 76.dp),
            onLogo = { logoUrl = it },
        ) {
            Text(
                text = item.title,
                // Antes 44 sp (el de las portadas): al bajar por las filas o dentro de una categoría se veía demasiado
                // grande. 32 sp, como el título de la ficha.
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        }
        Spacer(Modifier.height(8.dp))
        val newLabel = if (newCount > 0) localizedPluralResource(StringsR.plurals.home_new_episodes_count, newCount, newCount) else null
        HeroMetaLine(
            item = item,
            // Con el logo en coreano, japonés…, el título va aquí, como un dato más.
            title = com.shieldstream.tv.model.TitleLogos.titleBeside(logoUrl, item.title),
            newLabel = newLabel,
        )
        val latestLabel = latest?.let { ep ->
            val code = ep.localizedCode()
            remember(ep, code) { listOf(code, formatEpisodeDate(ep.airDate)).filter { it.isNotEmpty() }.joinToString(" · ") }
        }
        if (!latestLabel.isNullOrEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = localizedStringResource(StringsR.string.home_latest_episode, latestLabel),
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.overview,
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.TextSecondary,
            // Con el título en dos líneas o la línea del último episodio, una línea menos de sinopsis para caber.
            // Siempre dos líneas (aunque sea corta): la cabecera mide lo mismo con cualquier título.
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 520.dp),
        )
    }
}

/**
 * «★ 7,3 · 2026 · Película · Comedia · Crimen», igual que en la ficha (a petición del dueño): en gris y sin negrita, con
 * solo la nota en verde; también los capítulos nuevos, al final, para que se vean. Antes iba toda en verde y seminegrita.
 */
@Composable
private fun HeroMetaLine(item: CatalogItem, title: String?, newLabel: String?) {
    val facts = metaFacts(item)
    val rating = item.rating?.takeIf { it > 0f }?.let { String.format(Lang.locale, "%.1f", it) }
    val accent = SpanStyle(color = AppColors.Accent)
    val text = buildAnnotatedString {
        fun dot() {
            if (length > 0) withStyle(SpanStyle(color = AppColors.TextTertiary)) { append("  ·  ") }
        }
        title?.let { append(it) }
        rating?.let {
            dot()
            appendInlineContent(META_STAR, "★")
            withStyle(accent) { append(" $it") }
        }
        facts.forEach {
            dot()
            append(it)
        }
        newLabel?.let {
            dot()
            withStyle(accent) { append(it) }
        }
    }
    Text(
        text = text,
        inlineContent = mapOf(
            META_STAR to InlineTextContent(Placeholder(15.sp, 15.sp, PlaceholderVerticalAlign.TextCenter)) {
                Icon(AppIcons.Star, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.fillMaxSize())
            },
        ),
        color = AppColors.TextSecondary,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val META_STAR = "star"

@Composable
private fun metaFacts(item: CatalogItem): List<String> {
    // Los géneros (dos como mucho) y si solo está en cines o aún no se ha estrenado suben aquí desde debajo de las
    // carátulas, que en las filas ya no llevan texto.
    val genreIds = remember(item.genres, item.genreIds) {
        if (item.genres.isEmpty()) item.genreIds.mapNotNull(::tmdbGenreResource).take(2) else emptyList()
    }
    val genres = item.genres.take(2).ifEmpty { genreIds.map { localizedStringResource(it) } }
    val note = when (releaseWindowOf(item)) {
        com.shieldstream.tv.model.ReleaseWindow.IN_CINEMAS -> localizedStringResource(StringsR.string.poster_in_cinemas_only)
        com.shieldstream.tv.model.ReleaseWindow.UPCOMING -> localizedStringResource(StringsR.string.poster_coming_soon)
        com.shieldstream.tv.model.ReleaseWindow.NO_SOURCES -> localizedStringResource(StringsR.string.poster_no_sources)
        else -> null
    }
    return buildList {
        item.year?.let { add(it.toString()) }
        add(if (item.type == MediaType.TV) localizedStringResource(StringsR.string.home_series) else localizedStringResource(StringsR.string.home_movie))
        addAll(genres)
        note?.let { add(it) }
    }
}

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

private fun landingAfter(rows: List<CatalogRow>, pending: PendingFocus): Landing? {
    val row = rows.firstOrNull { it.id == pending.rowId }
    // Era el último de su fila.
    if (row == null || row.items.isEmpty()) {
        val other = rows.firstOrNull { it.items.isNotEmpty() } ?: return null
        return Landing(other.id, firstVirtualIndex(other.items.size))
    }
    val stays = row.items.any { it.key == pending.itemKey }
    // Todavía no ha llegado la fila cambiada.
    if (if (pending.oldRow != null) row == pending.oldRow else stays) return null
    val index = row.items.indexOfFirst { it.key == if (stays) pending.itemKey else pending.neighbourKey }.coerceAtLeast(0)
    return Landing(row.id, nearestVirtual(index, pending.virtual, row.items.size))
}

/** La de la derecha; si era la última de una fila corta (que no da la vuelta), la de la izquierda. */
private fun neighbourOf(row: CatalogRow, virtual: Int): String? {
    val size = row.items.size
    val index = virtual % size
    return when {
        size < 2 -> null
        index < size - 1 -> row.items[index + 1].key
        shouldLoop(size) -> row.items[0].key
        else -> row.items[index - 1].key
    }
}

/**
 * La posición del título [index] más cercana a [virtual]: en una fila que da la vuelta cada título está en muchas, y la
 * del principio podía quedar tan lejos de lo que se ve que el cursor se perdía.
 */
internal fun nearestVirtual(index: Int, virtual: Int, size: Int): Int {
    if (!shouldLoop(size)) return index
    val ahead = Math.floorMod(index - virtual, size)
    return if (ahead > size / 2) virtual + ahead - size else virtual + ahead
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
            CompositionLocalProvider(LocalPosterFocus provides LocalPosterFocus.current.copy(scale = CenteredPosterScale), content = content)
        }
    } else {
        ProvidePivotScroll(leading = leading, content = content)
    }
}

package com.shieldstream.tv.home

import com.shieldstream.tv.ui.theme.LocalLightweightUi
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.FocusDirection
import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.ui.theme.AppColors

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.ui.component.ActionMenuDialog
import com.shieldstream.tv.ui.component.ActionMenuItem
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.LineIcons
import com.shieldstream.tv.ui.component.PosterCard
import com.shieldstream.tv.ui.component.tvClickable
import kotlinx.coroutines.delay

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun MyListScreen(
    onItemClick: (CatalogItem) -> Unit,
    viewModel: MyListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cardRequester = remember { FocusRequester() }
    val firstCardRequester = remember { FocusRequester() }
    val allRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var lastCardKey by rememberSaveable { mutableStateOf<String?>(null) }
    var cardToRestore by remember { mutableStateOf<String?>(null) }
    var menuItem by remember { mutableStateOf<CatalogItem?>(null) }
    LaunchedEffect(state is MyListUiState.Content) {
        if (state !is MyListUiState.Content || lastCardKey == null) return@LaunchedEffect
        withFrameNanos { }
        repeat(4) {
            if (runCatching { cardRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(60)
        }
    }
    LaunchedEffect(cardToRestore) {
        if (cardToRestore == null) return@LaunchedEffect
        withFrameNanos { }
        repeat(4) {
            if (runCatching { cardRequester.requestFocus() }.isSuccess) {
                cardToRestore = null
                return@LaunchedEffect
            }
            delay(60)
        }
        cardToRestore = null
    }

    val controls = showsMyListControls(state)
    Box(Modifier.fillMaxSize()) {
        (state as? MyListUiState.Content)?.items?.let { items ->
            MyListBackdrop(items.firstOrNull { it.key == lastCardKey } ?: items.first())
        }
        Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 36.dp, top = 24.dp)) {
        val currentSort = when (val s = state) {
            is MyListUiState.Content -> s.sort
            is MyListUiState.Empty -> s.sort
            MyListUiState.Loading -> MyListSort.RECENT
        }
        val hidingCompleted = when (val s = state) {
            is MyListUiState.Content -> s.hideCompleted
            is MyListUiState.Empty -> s.hideCompleted
            MyListUiState.Loading -> false
        }
        // Una sola fila (a petición del dueño: antes había título, dos filas con siete botones y un aviso): el tipo a la
        // izquierda y un botón de orden a la derecha, que con OK pasa al siguiente. Sin «Mi lista» (ya está en verde
        // arriba) ni «Mantén OK para opciones». Las series terminadas van al final en vez de un botón para ocultarlas.
        // Como las pestañas de arriba: el globo solo bajo el cursor. El filtro elegido va en verde sin globo cuando el
        // cursor está en las carátulas; con el cursor en esta fila, solo es verde donde está.
        var rowFocused by remember { mutableStateOf(false) }
        if (controls) Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .onFocusChanged { rowFocused = it.hasFocus }
                // ▼ va siempre a la primera carátula, también desde «Orden» (se vuelve arriba si la lista estaba bajada).
                .onPreviewKeyEvent { event ->
                    if (event.key != Key.DirectionDown || state !is MyListUiState.Content) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        scope.launch {
                            gridState.scrollToItem(0)
                            withFrameNanos { }
                            runCatching { firstCardRequester.requestFocus() }
                        }
                    }
                    true
                }
                // Tanto al bajar del menú como al subir de las carátulas, el cursor cae en «Todo» y no en lo que quede
                // más cerca (caía en «Orden» o en «Series»).
                .focusProperties { enter = { allRequester } }
                .focusGroup(),
        ) {
            val current = when (val s = state) {
                is MyListUiState.Content -> s.filter
                is MyListUiState.Empty -> s.filter
                MyListUiState.Loading -> MyListFilter.ALL
            }
            listOf(
                MyListFilter.ALL to localizedStringResource(StringsR.string.home_all),
                MyListFilter.TV to localizedStringResource(StringsR.string.home_tv_shows),
                MyListFilter.MOVIES to localizedStringResource(StringsR.string.home_movies),
            ).forEach { (f, label) ->
                FilterChip(label = label, selected = f == current && !rowFocused, onClick = { viewModel.setFilter(f) }, modifier = if (f == MyListFilter.ALL) Modifier.focusRequester(allRequester) else Modifier)
                Spacer(Modifier.width(8.dp))
            }
            Spacer(Modifier.weight(1f))
            val sortLabel = localizedStringResource(
                when (currentSort) {
                    MyListSort.NEW_FIRST -> StringsR.string.home_new_first
                    MyListSort.RECENT -> StringsR.string.home_recent
                    MyListSort.TITLE -> StringsR.string.home_a_z
                },
            )
            FilterChip(
                label = localizedStringResource(StringsR.string.home_sort_label, sortLabel),
                selected = false,
                onClick = viewModel::nextSort,
            )
        }
        Spacer(Modifier.height(12.dp))
        when (val s = state) {
            MyListUiState.Loading -> Text(localizedStringResource(StringsR.string.home_loading), color = AppColors.TextSecondary)
            is MyListUiState.Empty -> Text(
                if (s.filter == MyListFilter.ALL) {
                    localizedStringResource(StringsR.string.home_your_list_is_empty_add_movies_and)
                } else if (s.hideCompleted) {
                    localizedStringResource(StringsR.string.home_no_unfinished_shows_match_these_filters)
                } else {
                    localizedStringResource(StringsR.string.home_nothing_of_this_kind_in_your_list)
                },
                color = AppColors.TextSecondary,
                style = MaterialTheme.typography.titleMedium,
            )
            is MyListUiState.Content -> BoxWithConstraints(Modifier.fillMaxSize()) {
                // Mismas cuentas que GridCells.Adaptive: así se sabe qué carátula cierra cada fila.
                val columns = gridColumns(maxWidth - GridSidePadding * 2, PosterWidth, GridSpacing)
                LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(PosterWidth),
                contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp, start = GridSidePadding, end = GridSidePadding),
                horizontalArrangement = Arrangement.spacedBy(GridSpacing),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier
                    .fillMaxSize()
                    // Sin la fila de filtros, ▼ desde el menú va a la primera carátula y no a la que quede debajo de la pestaña.
                    .focusProperties { enter = { if (!controls && it == FocusDirection.Down) firstCardRequester else FocusRequester.Default } }
                    .focusGroup(),
            ) {
                itemsIndexed(s.items, key = { _, it -> it.key }) { index, item ->
                    val edge = gridEdge(index, s.items.size, columns)
                    PosterCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onFocused = { lastCardKey = item.key },
                        onLongClick = { menuItem = item },
                        // Sin la etiqueta «3 NUEVOS» encima (a petición del dueño): carátula limpia; los episodios
                        // nuevos se dicen debajo, en lugar de «año · género».
                        width = PosterWidth,
                        showCaption = true,
                        captionNewEpisodes = s.newEpisodeCounts[item.key] ?: 0,
                        modifier = Modifier
                            // ◀ ▶ en los bordes de una fila no deben saltar a los filtros de arriba.
                            .focusProperties {
                                if (edge.first) left = FocusRequester.Cancel
                                if (edge.last) right = FocusRequester.Cancel
                            }
                            .then(if (index == 0) Modifier.focusRequester(firstCardRequester) else Modifier)
                            .then(if (item.key == lastCardKey) Modifier.focusRequester(cardRequester) else Modifier),
                    )
                }
            }
            }
        }
        }
        menuItem?.let { item ->
            MyListActions(
                item = item,
                onDetails = {
                    menuItem = null
                    onItemClick(item)
                },
                onRemove = {
                    val neighbour = (state as? MyListUiState.Content)?.items?.let { items ->
                        val index = items.indexOfFirst { it.key == item.key }
                        if (index < 0) null else items.getOrNull(index + 1) ?: items.getOrNull(index - 1)
                    }
                    lastCardKey = neighbour?.key
                    cardToRestore = neighbour?.key
                    menuItem = null
                    viewModel.remove(item)
                },
                onCancel = { menuItem = null },
            )
        }
    }
}

/** De fondo, la imagen del título con el cursor, como en las filas; más oscura, porque aquí hay textos por toda la pantalla. */
@Composable
private fun MyListBackdrop(item: CatalogItem) {
    if (LocalLightweightUi.current) return
    var shown by remember { mutableStateOf(item) }
    LaunchedEffect(item.key) {
        delay(300)
        shown = item
    }
    Box(Modifier.fillMaxSize()) {
        HeroBackdrop(shown)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    // Arriba se funde con el menú, que no lleva imagen detrás.
                    0f to AppColors.Background,
                    0.18f to AppColors.Background.copy(alpha = 0.45f),
                    1f to AppColors.Background.copy(alpha = 0.45f),
                ),
            ),
        )
    }
}

@Composable
internal fun MyListActions(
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

/** Menús de una carátula: el fondo se oscurece menos para que se vea de qué título es (ya no lo repite el menú). */
internal const val PosterMenuScrim = 0.5f

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .background(if (focused) FocusStyle.Fill else Color.Transparent, RoundedCornerShape(50))
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            color = if (focused || selected) FocusStyle.Content else Color.White,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private val PosterWidth = 140.dp
private val GridSpacing = 18.dp
private val GridSidePadding = 4.dp

internal data class GridEdge(val first: Boolean, val last: Boolean)

/** Columnas que reparte `GridCells.Adaptive(minSize)` en [available] con [spacing] entre ellas. */
internal fun gridColumns(available: Dp, minSize: Dp, spacing: Dp): Int =
    ((available + spacing) / (minSize + spacing)).toInt().coerceAtLeast(1)

/** Si la carátula [index] abre o cierra su fila (la última de la lista siempre cierra la suya). */
internal fun gridEdge(index: Int, count: Int, columns: Int): GridEdge {
    val column = index % columns
    return GridEdge(first = column == 0, last = column == columns - 1 || index == count - 1)
}

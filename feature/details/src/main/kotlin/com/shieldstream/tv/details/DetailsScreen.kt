package com.shieldstream.tv.details

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import com.shieldstream.tv.ui.theme.LocalHighResBackdrops
import com.shieldstream.tv.model.BackdropUrls
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.rememberLazyListState
import com.shieldstream.tv.strings.localizedPluralResource
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.shieldstream.tv.ui.theme.FocusStyle

import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.AppShapes

import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.domain.SourceProvider
import com.shieldstream.tv.domain.TraktRatingTarget
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.shieldstream.tv.ui.component.TvButtonVariant
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.shieldstream.tv.domain.NewEpisodes
import com.shieldstream.tv.model.CatalogDetails
import com.shieldstream.tv.model.Episode
import androidx.compose.ui.unit.sp
import com.shieldstream.tv.ui.component.requestFocusWithRetry
import com.shieldstream.tv.ui.component.downloadIndicatorState
import com.shieldstream.tv.ui.component.busy
import com.shieldstream.tv.ui.component.DownloadIndicator
import com.shieldstream.tv.model.DownloadQuality
import com.shieldstream.tv.model.DownloadStatus
import com.shieldstream.tv.model.Download
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.strings.localizedCode
import com.shieldstream.tv.strings.sectionResource
import com.shieldstream.tv.model.HdrType
import com.shieldstream.tv.model.StreamSource
import com.shieldstream.tv.model.WatchProgress
import com.shieldstream.tv.ui.component.ActionMenuDialog
import com.shieldstream.tv.ui.component.ActionMenuItem
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.BottomActionDialog
import com.shieldstream.tv.ui.component.LineIcons
import com.shieldstream.tv.ui.component.SourceMediaBadges
import com.shieldstream.tv.ui.component.ProvideMinimalScroll
import com.shieldstream.tv.ui.component.ProvidePivotScroll
import com.shieldstream.tv.ui.component.TvButton
import com.shieldstream.tv.ui.component.formatEpisodeDate
import com.shieldstream.tv.ui.component.onBackKey
import com.shieldstream.tv.ui.component.tvClickable
import java.util.Locale

private val Grey = Color(0xFFB3B3B3)
private val WatchedCountColor = AppColors.TextSecondary

/** Cached bolt on a focused (white) row: a darker green keeps contrast. */
private val CachedFocused: Color get() = AppColors.AccentDark

internal enum class DetailsBackAction { DISMISS_ACTIONS, DISMISS_SOURCES, EXIT_DETAILS }

internal fun detailsBackAction(actionsOpen: Boolean, panelOpen: Boolean): DetailsBackAction = when {
    actionsOpen -> DetailsBackAction.DISMISS_ACTIONS
    panelOpen -> DetailsBackAction.DISMISS_SOURCES
    else -> DetailsBackAction.EXIT_DETAILS
}

internal fun detailsSourcesVisible(panelOpen: Boolean, actionsOpen: Boolean): Boolean = panelOpen && !actionsOpen

internal fun detailsMoreVisible(pendingPlay: Boolean): Boolean = !pendingPlay

/** Shows at most [max] language codes and summarises the rest, e.g. "EN/RU/IT +4". */
internal fun compactLanguages(languages: List<String>, max: Int = 3): String {
    if (languages.size <= max) return languages.joinToString("/")
    return languages.take(max).joinToString("/") + " +" + (languages.size - max)
}

/** «Los juegos del hambre - Colección» → «Los juegos del hambre»: con las carátulas debajo ya se entiende. */
internal fun collectionTitle(name: String): String =
    name.replace(Regex("[\\s\\-–:]+(colección|collection)\\s*$", RegexOption.IGNORE_CASE), "").ifBlank { name }

internal fun upcomingEpisodeDate(airDate: String?, today: String): String? =
    airDate?.takeIf { it.isNotBlank() && it > today }

@Composable
fun DetailsScreen(
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onOpenPerson: (Int) -> Unit = {},
    onOpenItem: (com.shieldstream.tv.model.CatalogItem) -> Unit = {},
    onOpenTrailer: (List<String>) -> Unit = {},
    viewModel: DetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    DetailsEvent.OpenPlayer -> onPlay()
                }
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onScreenHidden() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onScreenResumed() }

    // La misma imagen que ya enseña el Inicio (está descargada) y puesta desde el primer momento, también mientras llegan los
    // datos: así no hay un rato en negro. Antes era otra más pequeña y llegaba la última.
    val item = viewModel.openingItem ?: (state as? DetailsUiState.Content)?.details?.item
    val backdropUrl = item?.backdropUrl ?: (state as? DetailsUiState.Content)?.details?.item?.backdropUrl
    val backdrop = BackdropUrls.fullScreen(
        url = backdropUrl,
        lightweight = LocalLightweightUi.current,
        highRes = LocalHighResBackdrops.current,
    ) ?: item?.posterUrl
    var backdropReady by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
        AsyncImage(
            model = backdrop,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onSuccess = { backdropReady = true },
            onError = { backdropReady = true },
            modifier = Modifier.fillMaxSize(),
        )
        if (state !is DetailsUiState.Content) DetailsScrims()
        when (val s = state) {
            DetailsUiState.Loading -> {
                // La rueda solo si tarda: casi siempre los datos llegan antes y era un destello.
                var slow by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(SPINNER_DELAY_MS)
                    slow = true
                }
                if (slow) {
                    CircularProgressIndicator(color = AppColors.Accent, modifier = Modifier.align(Alignment.Center))
                }
            }
            is DetailsUiState.Error -> Text(
                text = s.message,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
            is DetailsUiState.Content -> DetailsContent(s, backdropReady || backdrop == null, viewModel, onBack, onOpenPerson, onOpenItem, onOpenTrailer)
        }
    }
}

/** Oscurecido de la imagen de fondo bajo los textos y los botones. */
@Composable
private fun DetailsScrims() {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to AppColors.Background,
                    0.40f to AppColors.Background.copy(alpha = 0.88f),
                    // La sinopsis llega hasta aquí: sobre una imagen clara no se leía el final de las líneas.
                    0.65f to AppColors.Background.copy(alpha = 0.55f),
                    0.85f to Color.Transparent,
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.40f to Color.Transparent, 1f to AppColors.Background),
            ),
        )
        // Más oscuro y hasta más a la derecha solo en la mitad de abajo, donde van los botones (a petición del dueño:
        // «Tráiler» y «Más» no se leían sobre una imagen clara). Arriba a la derecha la imagen se queda como estaba.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawRect(
                        Brush.horizontalGradient(
                            0f to AppColors.Background.copy(alpha = 0.7f),
                            0.5f to AppColors.Background.copy(alpha = 0.6f),
                            0.72f to AppColors.Background.copy(alpha = 0.45f),
                            0.95f to Color.Transparent,
                        ),
                    )
                    drawRect(
                        Brush.verticalGradient(0.25f to Color.Transparent, 0.45f to Color.Black),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
    }
}

/** Tras esto, la rueda de carga de la ficha (con 500 ms asomaba un instante en las series). */
private const val SPINNER_DELAY_MS = 1_200L

/** Lo más que espera la ficha, ya con sus datos, a la imagen, el logo, la saga y los episodios antes de enseñarse. */
private const val REVEAL_MAX_MS = 400L
private const val REVEAL_FADE_MS = 150

/** Ya está todo lo que se ve al abrir la ficha: puede enseñarse de una vez, sin que nada aparezca ni se mueva después. */
internal fun detailsReady(
    state: DetailsUiState.Content,
    showRest: Boolean,
    backdropReady: Boolean,
    logoReady: Boolean,
): Boolean = showRest && backdropReady &&
    (state.details.logoUrl == null || logoReady) &&
    (state.details.collection == null || state.collection != null) &&
    (!state.isSeries || state.details.seasons.isEmpty() || state.episodes !is EpisodesState.Loading)

@Composable
private fun DetailsContent(
    state: DetailsUiState.Content,
    backdropReady: Boolean,
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenItem: (com.shieldstream.tv.model.CatalogItem) -> Unit,
    onOpenTrailer: (List<String>) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val downloadList by viewModel.downloadList.collectAsStateWithLifecycle()
    val plannerProgress by viewModel.plannerProgress.collectAsStateWithLifecycle()
    // El episodio sobre el que se estaba (enfocado), no solo el último abierto: "Más" actúa sobre ese.
    var focusedEpisode by remember { mutableStateOf<Episode?>(null) }
    val menuState = remember(state, focusedEpisode) {
        val focused = focusedEpisode?.takeIf { f -> state.isSeries && f.season == state.selectedSeason }
        if (focused != null) state.copy(selectedEpisode = focused) else state
    }
    var panelOpen by remember { mutableStateOf(false) }
    // Al cerrar «Más» o «Fuentes» el cursor vuelve al botón que los abrió, no a «Reproducir».
    val sourcesRequester = remember { FocusRequester() }
    val moreRequester = remember { FocusRequester() }
    var returnRequester by remember { mutableStateOf<FocusRequester?>(null) }
    // La fuente elegida a mano falló (sin cambio automático): se vuelve con la lista abierta para elegir otra.
    val reopenSources by viewModel.reopenSources.collectAsStateWithLifecycle()
    LaunchedEffect(reopenSources) {
        if (reopenSources) {
            returnRequester = null
            panelOpen = true
            viewModel.sourcesReopened()
        }
    }
    var actionsOpen by remember { mutableStateOf(false) }
    // La sinopsis cortada se lee entera desde «Más» → «Sinopsis» (a petición del dueño: subir a ella no era intuitivo).
    var synopsisCut by remember { mutableStateOf(false) }
    var synopsisOpen by remember { mutableStateOf(false) }
    var ratingTarget by remember { mutableStateOf<TraktRatingTarget?>(null) }
    var episodeMenu by remember { mutableStateOf<Episode?>(null) }
    // Submenú abierto de «Más»: sigue abierto al volver de la valoración.
    var moreSubMenu by remember { mutableStateOf<MoreSubMenu?>(null) }
    // Opción de «Más» a la que vuelve el cursor al salir de lo que abrió (descargar, valorar, visto).
    var moreReturn by remember { mutableStateOf<MoreItem?>(null) }
    LaunchedEffect(actionsOpen) {
        if (!actionsOpen) {
            moreSubMenu = null
            moreReturn = null
        }
    }
    val menuOpen = panelOpen || actionsOpen
    // La ficha solo se desactiva cuando el menú ya tiene el cursor: si se desactivaba al abrirlo, el cursor caía un instante
    // en la colección o los episodios y la página daba un salto.
    var menuTookFocus by remember { mutableStateOf(false) }
    LaunchedEffect(menuOpen) { if (!menuOpen) menuTookFocus = false }
    val interactive = !(menuOpen && menuTookFocus) && episodeMenu == null
    BackHandler(enabled = actionsOpen || episodeMenu != null || !panelOpen) {
        when {
            ratingTarget != null -> ratingTarget = null
            episodeMenu != null -> episodeMenu = null
            else -> when (detailsBackAction(actionsOpen, panelOpen)) {
                DetailsBackAction.DISMISS_ACTIONS -> actionsOpen = false
                DetailsBackAction.DISMISS_SOURCES -> panelOpen = false
                DetailsBackAction.EXIT_DETAILS -> onBack()
            }
        }
    }

    val playRequester = remember { FocusRequester() }
    // Al volver de la página de una persona o de otra película de la saga, el cursor vuelve a su tarjeta.
    var openedCard by rememberSaveable { mutableStateOf<String?>(null) }
    val cardRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        val returning = openedCard != null
        withFrameNanos { }
        val returned = returning && runCatching { cardRequester.requestFocus() }.getOrDefault(false)
        openedCard = null
        if (!returned) runCatching { playRequester.requestFocus() }
    }
    LaunchedEffect(panelOpen, actionsOpen, episodeMenu) {
        if (openedCard == null && !panelOpen && !actionsOpen && episodeMenu == null) {
            withFrameNanos { }
            val returned = returnRequester?.let { target -> runCatching { target.requestFocus() }.getOrDefault(false) } ?: false
            if (!returned) runCatching { playRequester.requestFocus() }
        }
    }

    val item = state.details.item
    // La fuente que pondrá «Reproducir»: la primera de la lista y la de las etiquetas de la ficha.
    val autoPick = remember(state.sources, state.selectedEpisode, state.sourceExclusions, state.brokenSources, state.spanishOnly) {
        viewModel.autoPlaySource()
    }

    val pageScroll = rememberScrollState()
    // La saga y el reparto se montan un instante después de lo de arriba, para que la ficha no se abra de un tirón (no se
    // nota: la ficha sigue tapada, ver abajo). Al volver a ella (con el cursor en una tarjeta o la página bajada), todo a la
    // vez: si no, no se recuperaría el sitio.
    var showRest by remember { mutableStateOf(openedCard != null || pageScroll.value > 0) }
    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        showRest = true
    }
    // La ficha aparece entera y no por partes (a petición del dueño): sobre la imagen, que ya está, los textos, los botones y
    // el reparto esperan ocultos al logo, la saga y los episodios, o hasta que pasa REVEAL_MAX_MS, y salen juntos en 0,15 s.
    // Al volver a ella ya está todo a la vista.
    var logoReady by remember { mutableStateOf(false) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    val cover = remember { Animatable(if (revealed) 0f else 1f) }
    val ready by rememberUpdatedState(
        detailsReady(state, showRest = showRest, backdropReady = backdropReady, logoReady = logoReady),
    )
    LaunchedEffect(Unit) {
        if (revealed) return@LaunchedEffect
        withTimeoutOrNull(REVEAL_MAX_MS) { snapshotFlow { ready }.first { it } }
        withFrameNanos { }
        revealed = true
        cover.animateTo(0f, tween(REVEAL_FADE_MS))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onBackKey(enabled = panelOpen && !actionsOpen) { panelOpen = false },
    ) {
        if (menuOpen) {
            // Con «Más» o «Fuentes» abierto solo quedan la imagen y el logo; oscuro del todo detrás del menú.
            Box(Modifier.fillMaxSize().background(if (actionsOpen) MoreMenuScrim else SourcesMenuScrim))
        } else {
            DetailsScrims()
        }

        if (!menuOpen) {
            // Al bajar, los episodios y el reparto pasan por encima de la parte clara de la imagen: se oscurece entera.
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val down = (pageScroll.value / 120.dp.toPx()).coerceIn(0f, 1f)
                    if (down > 0f) drawRect(AppColors.Background, alpha = 0.6f * down)
                },
            )
        }
        val pageScope = rememberCoroutineScope()
        // En las series, logo, botones, temporadas y episodios (con su título y duración) caben juntos en pantalla: al
        // bajar a los episodios la página casi no sube y el logo no se corta (antes subía 64 dp y lo cortaba). Por eso
        // menos aire arriba y antes de las temporadas, y el margen justo para el texto bajo el episodio (56 dp).
        ProvideMinimalScroll(margin = 56.dp) {
        Column(
            Modifier
                .fillMaxSize()
                // Con un menú abierto el cursor no puede volver a la ficha.
                .focusProperties { onEnter = { if (panelOpen || actionsOpen) cancelFocusChange() } }
                .focusGroup()
                .graphicsLayer { alpha = 1f - cover.value }
                .verticalScroll(pageScroll)
                .padding(top = if (state.isSeries) 28.dp else 44.dp, bottom = 72.dp),
        ) {
            InfoBlock(
                details = state.details,
                state = state,
                autoPick = autoPick,
                interactive = interactive,
                menuOpen = menuOpen,
                playRequester = playRequester,
                sourcesRequester = sourcesRequester,
                moreRequester = moreRequester,
                onPlay = { viewModel.play() },
                onPlayFromStart = { viewModel.play(fromStart = true) },
                onOpenSources = {
                    viewModel.ensureSources()
                    returnRequester = sourcesRequester
                    panelOpen = true
                },
                onOpenActions = {
                    returnRequester = moreRequester
                    actionsOpen = true
                },
                onSynopsisCut = { synopsisCut = it },
                onLogoReady = { logoReady = true },
                onTrailer = state.details.trailerKey?.let { first -> { onOpenTrailer(state.details.trailerKeys.ifEmpty { listOf(first) }) } },
                // Al volver a los botones desde abajo, la página sube del todo: si no, la sinopsis quedaba cortada.
                modifier = Modifier
                    .padding(start = 56.dp, end = 56.dp)
                    .onFocusChanged { if (it.hasFocus && pageScroll.value > 0) pageScope.launch { pageScroll.scrollToTopFirmly() } },
            )

            Column(Modifier.hiddenWhile(menuOpen)) {
            if (state.isSeries) {
                // Sin aire extra: el hueco fijo del aviso de fuentes ya separa los botones de las temporadas.
                SeasonsAndEpisodes(
                    state = state,
                    interactive = interactive,
                    onSeason = { viewModel.selectSeason(it) },
                    onEpisode = { viewModel.playEpisode(it) },
                    // Sin menú al mantener OK (a petición del dueño: todo estaba ya en «Más»): reproduce, como OK.
                    onEpisodeLongPress = { viewModel.playEpisode(it) },
                    onEpisodeFocused = { focusedEpisode = it },
                )
            }

            // La colección enseña solo las otras películas de la saga: la que estás viendo ya está en la ficha (antes salía
            // también, marcada con una raya blanca debajo).
            val otherParts = if (showRest) state.collection?.parts.orEmpty().filter { it.id != item.id } else emptyList()
            state.collection?.takeIf { otherParts.isNotEmpty() }?.let { saga ->
                Spacer(Modifier.height(28.dp))
                SectionTitle(collectionTitle(saga.name))
                PosterStrip(
                    items = otherParts,
                    onItem = {
                        if (interactive) {
                            openedCard = it.key
                            onOpenItem(it)
                        }
                    },
                    returnKey = openedCard,
                    returnRequester = cardRequester,
                )
            }
            val people = if (showRest && state.showCast) state.details.directors + state.details.cast else emptyList()
            if (people.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                val shown = people.distinctBy { it.id }
                // Sin el número de personas al lado (a petición del dueño: no aporta nada).
                SectionTitle(localizedStringResource(StringsR.string.details_cast))
                PeopleRow(
                    people = shown,
                    enabled = interactive,
                    onPerson = {
                        openedCard = personKey(it)
                        onOpenPerson(it.id)
                    },
                    returnKey = openedCard,
                    returnRequester = cardRequester,
                    crewIds = state.details.directors.map { it.id }.toSet(),
                    crewLabel = localizedStringResource(
                        if (state.isSeries) StringsR.string.details_crew_creator else StringsR.string.details_crew_director,
                    ),
                )
            }
            }
        }
        }

        val indicator = downloadIndicatorState(
            downloadList,
            preparing = plannerProgress?.let { "${it.done + 1}/${it.total}" },
        )
        if (indicator != null && indicator.busy && !panelOpen && !actionsOpen) {
            DownloadIndicator(
                state = indicator,
                onClick = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 32.dp).zIndex(1f),
            )
        }

        AnimatedVisibility(
            visible = detailsSourcesVisible(panelOpen, actionsOpen),
            enter = fadeIn() + slideInHorizontally { it / 3 },
            // Se va al momento: la ficha reaparece a la vez y se cruzarían los textos.
            exit = ExitTransition.None,
            modifier = Modifier.zIndex(2f).onFocusChanged { if (it.hasFocus) menuTookFocus = true },
        ) {
            SourcesPanel(
                state = state,
                onPick = { source ->
                    panelOpen = false
                    viewModel.playSource(source)
                },
                isBlocked = viewModel::isBlocked,
                onToggleSpanishOnly = viewModel::toggleSpanishOnly,
                onMarkBroken = viewModel::markSourceBroken,
                autoPick = autoPick,
            )
        }
        if (actionsOpen) {
            val target = ratingTarget
            Box(Modifier.fillMaxSize().onFocusChanged { if (it.hasFocus) menuTookFocus = true }) {
            when {
                target != null -> RatingPickerDialog(
                    state = state,
                    target = target,
                    ratings = state.ratings,
                    // Al guardar se vuelve al menú «Más», que enseña la nota («Valorar · 8/10»).
                    onSave = {
                        viewModel.setRating(target, it)
                        ratingTarget = null
                    },
                    onRetry = viewModel::loadRatings,
                    onDismiss = { ratingTarget = null },
                )
                // Con la sinopsis abierta el menú espera debajo: al cerrarla se vuelve a él.
                synopsisOpen -> Unit
                // Lo que solo marca o desmarca deja el menú abierto: el ✓ aparece o se va al momento (a petición del dueño).
                else -> DetailsActions(
                    state = menuState,
                    subMenu = moreSubMenu,
                    onSubMenu = { moreSubMenu = it },
                    returnTo = moreReturn,
                    onLeaveFrom = { moreReturn = it },
                    onToggleSeasonWatched = { viewModel.toggleSeasonWatched() },
                    onToggleMovieWatched = { viewModel.toggleMovieWatched() },
                    onToggleEpisodeWatched = { episode -> viewModel.toggleEpisodeWatched(episode) },
                    onClearProgress = { key ->
                        viewModel.clearProgress(key)
                        actionsOpen = false
                    },
                    onToggleMyList = { viewModel.toggleMyList() },
                    onRate = {
                        ratingTarget = it
                        viewModel.loadRatings()
                    },
                    onRandomEpisode = {
                        actionsOpen = false
                        viewModel.playRandomEpisode()
                    },
                    downloads = downloadList,
                    onDownload = { episodes, quality -> viewModel.download(episodes, quality) },
                    onDownloadAction = { d ->
                        when {
                            d.isDone -> viewModel.deleteDownload(d.id)
                            d.isActive -> viewModel.pauseDownload(d.id)
                            else -> viewModel.resumeDownload(d.id)
                        }
                    },
                    onSynopsis = if (synopsisCut) {
                        { synopsisOpen = true }
                    } else {
                        null
                    },
                    onDismiss = { actionsOpen = false },
                )
            }
            }
        }
        if (synopsisOpen) {
            val info = state.details
            FullSynopsis(
                title = info.item.title,
                text = info.item.overview.ifBlank { info.tagline.orEmpty() },
                onDismiss = { synopsisOpen = false },
            )
        }

    }

    state.message?.let { msg ->
        LaunchedEffect(msg) {
            kotlinx.coroutines.delay(3500)
            viewModel.consumeMessage()
        }
    }
}

/** Deja su sitio pero no se dibuja: con un menú abierto solo se ven la imagen y el logo. */
private fun Modifier.hiddenWhile(hidden: Boolean): Modifier = drawWithContent { if (!hidden) drawContent() }

@Composable
private fun InfoBlock(
    details: CatalogDetails,
    state: DetailsUiState.Content,
    autoPick: StreamSource?,
    interactive: Boolean,
    menuOpen: Boolean,
    playRequester: FocusRequester,
    sourcesRequester: FocusRequester,
    moreRequester: FocusRequester,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenActions: () -> Unit,
    onSynopsisCut: (Boolean) -> Unit,
    onLogoReady: () -> Unit,
    onTrailer: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val item = details.item
    Column(modifier.widthIn(max = 600.dp)) {
        if (details.logoUrl != null) {
            AsyncImage(
                model = details.logoUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                onSuccess = { onLogoReady() },
                onError = { onLogoReady() },
                // Antes, hasta 110 × 420 dp y luego 80 dp de alto: 70 deja sitio a los episodios sin que la página suba.
                modifier = Modifier.heightIn(max = 70.dp).widthIn(max = 300.dp),
            )
        } else {
            Text(
                text = item.title,
                // Antes 44 sp (el de las portadas): en la ficha se veía demasiado grande.
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(Modifier.hiddenWhile(menuOpen)) {
        Spacer(Modifier.height(14.dp))

        MetaRow(details, state, autoPick)
        // Sin «Creada por» / «Dirigida por» (a petición del dueño): está en «Reparto y equipo».
        // Sin la línea «Próximamente: T2:E5 · …» (a petición del dueño): la fecha ya sale en la miniatura del episodio.
        Spacer(Modifier.height(12.dp))
        Synopsis(
            text = item.overview.ifBlank { details.tagline.orEmpty() },
            onCut = onSynopsisCut,
        )
        Spacer(Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
        ) {
            val progress = state.mainProgress
            val resumable = progress?.isResumable == true
            val episodeCode = state.selectedEpisode?.takeIf { state.isSeries }?.let { " ${it.localizedCode()}" }.orEmpty()
            val playLabel = when {
                state.pendingPlay -> localizedStringResource(StringsR.string.details_preparing)
                resumable -> localizedStringResource(StringsR.string.details_resume_episode, episodeCode)
                else -> localizedStringResource(StringsR.string.details_play_episode, episodeCode)
            }
            TvButton(
                text = playLabel,
                // Solo la acción principal lleva icono (▶); Fuentes y Tráiler, solo texto, como Desde el inicio y Más.
                icon = AppIcons.Play,
                onClick = onPlay,
                enabled = interactive,
                // Sin cursor, en blanco (no en gris): se leen sobre cualquier imagen.
                variant = TvButtonVariant.Primary,
                modifier = Modifier.focusRequester(playRequester),
            )
            if (resumable && !state.pendingPlay) {
                TvButton(
                    text = localizedStringResource(StringsR.string.details_from_the_beginning),
                    onClick = onPlayFromStart,
                    enabled = interactive,
                    variant = TvButtonVariant.Primary,
                )
            }
            TvButton(
                text = localizedStringResource(StringsR.string.details_sources),
                onClick = onOpenSources,
                enabled = interactive,
                variant = TvButtonVariant.Primary,
                modifier = Modifier.focusRequester(sourcesRequester),
            )
            if (onTrailer != null) {
                TvButton(
                    text = localizedStringResource(StringsR.string.details_trailer),
                    onClick = onTrailer,
                    enabled = interactive,
                    variant = TvButtonVariant.Primary,
                )
            }
            if (detailsMoreVisible(state.pendingPlay)) {
                TvButton(
                    text = localizedStringResource(StringsR.string.details_more),
                    onClick = onOpenActions,
                    enabled = interactive,
                    variant = TvButtonVariant.Primary,
                    modifier = Modifier.focusRequester(moreRequester),
                )
            }
        }
        val resumable = state.mainProgress?.isResumable == true
        state.mainProgress?.takeIf { it.isResumable }?.let { p ->
            // Aire de sobra entre los botones y la barra: con el globo del cursor en «Reanudar» parecía pegada.
            Spacer(Modifier.height(26.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WatchBar(fraction = p.fraction, modifier = Modifier.width(240.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    // Sin «T7:E2 ·» delante: el botón de encima ya dice «Reanudar T7:E2» (a petición del dueño).
                    text = buildString {
                        val left = formatRuntime(((p.remainingMs + 59_999) / 60_000).toInt())
                        append(localizedStringResource(StringsR.string.details_remaining, left))
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        // Hueco fijo para el aviso de fuentes («No hay fuentes en español…»), esté o no: así nada se mueve cuando
        // aparece o se va (antes «Buscando fuentes…» salía un segundo y al irse subía el reparto).
        Box(Modifier.height(if (resumable) 24.dp else 28.dp), contentAlignment = Alignment.BottomStart) {
            SourcesStatus(state)
        }
        }
    }
}

/**
 * Sinopsis de la ficha: como mucho [SYNOPSIS_LINES] líneas, acabadas en «…» si no cabe. No coge el cursor; entera se
 * lee en «Más» → «Sinopsis», que solo sale cuando está cortada ([onCut]).
 */
@Composable
private fun Synopsis(text: String, onCut: (Boolean) -> Unit) {
    Text(
        text = text,
        // 14 sp en gris (antes 16 en blanco): se lee sin cargar la pantalla.
        color = AppColors.TextSecondary,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = SYNOPSIS_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { onCut(it.hasVisualOverflow) },
    )
}

/** La sinopsis entera, en una ventana sobre la ficha oscurecida. ▼ ▲ la desplazan si no cabe; Atrás la cierra. */
@Composable
private fun FullSynopsis(title: String, text: String, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        val requester = remember { FocusRequester() }
        val step = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
        LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
        Box(
            Modifier.fillMaxSize().background(AppColors.Background.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 900.dp)
                    .heightIn(max = 760.dp)
                    .padding(horizontal = 56.dp)
                    .focusRequester(requester)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionDown -> { scope.launch { scroll.animateScrollBy(step) }; true }
                            Key.DirectionUp -> { scope.launch { scroll.animateScrollBy(-step) }; true }
                            Key.DirectionLeft, Key.DirectionRight -> true
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { onDismiss(); true }
                            else -> false
                        }
                    }
                    .focusable()
                    .verticalScroll(scroll),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = text,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 30.sp),
                )
            }
        }
    }
}

private const val SYNOPSIS_LINES = 3

@Composable
private fun DetailsActions(
    state: DetailsUiState.Content,
    onToggleSeasonWatched: () -> Unit,
    onToggleMovieWatched: () -> Unit,
    onToggleEpisodeWatched: (Episode) -> Unit,
    onClearProgress: (String) -> Unit,
    onToggleMyList: () -> Unit,
    onRate: (TraktRatingTarget) -> Unit,
    onRandomEpisode: () -> Unit,
    downloads: List<Download>,
    onDownload: (List<Episode>, DownloadQuality) -> Unit,
    onDownloadAction: (Download) -> Unit,
    onSynopsis: (() -> Unit)?,
    onDismiss: () -> Unit,
    subMenu: MoreSubMenu?,
    onSubMenu: (MoreSubMenu?) -> Unit,
    returnTo: MoreItem?,
    onLeaveFrom: (MoreItem) -> Unit,
) {
    var downloadMenu by remember { mutableStateOf(false) }
    // Submenús de series (a petición del dueño, el menú era muy largo): «Marcar como visto ›» y «Valorar ›» abren
    // episodio / temporada / serie aquí mismo; Atrás vuelve al menú.
    MoreSidePanel(
        onBack = { if (downloadMenu) downloadMenu = false else if (subMenu != null) onSubMenu(null) else onDismiss() },
    ) {
        if (downloadMenu) {
            // Al empezar una descarga se vuelve al menú, donde se ve que se descarga y se puede pausar.
            DownloadOptions(
                state = state,
                downloads = downloads,
                onDownload = { episodes, quality ->
                    onDownload(episodes, quality)
                    downloadMenu = false
                },
                onDownloadAction = onDownloadAction,
            )
            return@MoreSidePanel
        }
        subMenu?.let { menu ->
            MoreSubMenuOptions(menu, state, onToggleEpisodeWatched, onToggleSeasonWatched, onRate)
            return@MoreSidePanel
        }
        val requester = remember { FocusRequester() }
        LaunchedEffect(Unit) { requester.requestFocusWithRetry() }
        val item = state.details.item
        val ratings = state.ratings as? TraktRatingsState.Ready
        val episode = state.selectedEpisode?.takeIf { state.isSeries }
        val key = if (episode != null) WatchProgress.episodeKey(item.id, episode.season, episode.number) else WatchProgress.movieKey(item.id)
        val download = downloads.firstOrNull { it.id == key }
        var firstAssigned = false
        // El cursor empieza en la primera opción o, al volver de un submenú, en la que lo abrió.
        fun first(option: MoreItem? = null): Modifier =
            if (!firstAssigned && (returnTo == null || option == returnTo)) {
                firstAssigned = true
                Modifier.focusRequester(requester)
            } else {
                Modifier
            }
        // Solo si la sinopsis no cabe entera en la ficha.
        if (onSynopsis != null) {
            MoreRow(localizedStringResource(StringsR.string.details_synopsis), null, { onLeaveFrom(MoreItem.SYNOPSIS); onSynopsis() }, modifier = first(MoreItem.SYNOPSIS))
        }

        if (state.isSeries) {
            // Cinco opciones como mucho, sin títulos de sección: lo del episodio y lo de la serie van juntos en
            // submenús.
            if (episode != null || seasonWatchedLabel(state) != null) {
                MoreRow(localizedStringResource(StringsR.string.details_more_watched), null, { onLeaveFrom(MoreItem.WATCHED); onSubMenu(MoreSubMenu.WATCHED) }, modifier = first(MoreItem.WATCHED))
            }
            // A medias: se puede volver a empezar sin rastro (sale también de «Seguir viendo»).
            if (episode != null && state.progressOf(episode)?.isResumable == true) {
                MoreRow(localizedStringResource(StringsR.string.details_clear_progress), null, { onClearProgress(key) }, modifier = first())
            }
            MoreRow(localizedStringResource(StringsR.string.details_more_download), null, { onLeaveFrom(MoreItem.DOWNLOAD); downloadMenu = true }, modifier = first(MoreItem.DOWNLOAD))
            MoreRow(localizedStringResource(StringsR.string.details_more_rate), null, { onLeaveFrom(MoreItem.RATE); onSubMenu(MoreSubMenu.RATE) }, modifier = first(MoreItem.RATE))
            MoreRow(
                text = localizedStringResource(StringsR.string.details_my_list),
                icon = null,
                highlighted = state.inMyList,
                onClick = onToggleMyList,
                modifier = first(),
            )
        } else {
            val watched = state.mainProgress?.isWatched == true
            MoreRow(
                text = localizedStringResource(if (watched) StringsR.string.details_watched else StringsR.string.details_mark_watched),
                icon = if (watched) AppIcons.Check else LineIcons.Eye,
                highlighted = watched,
                onClick = onToggleMovieWatched,
                modifier = first(),
            )
            if (state.mainProgress?.isResumable == true) {
                MoreRow(localizedStringResource(StringsR.string.details_clear_progress), LineIcons.Close, { onClearProgress(key) })
            }
            // Mismo orden que en series: visto, descargar, valorar, Mi lista.
            DownloadMoreRow(
                download,
                onOpenOptions = { onLeaveFrom(MoreItem.DOWNLOAD); downloadMenu = true },
                onDownloadAction = onDownloadAction,
                modifier = first(MoreItem.DOWNLOAD),
            )
            val movie = TraktRatingTarget.Movie(item.id)
            MoreRow(localizedStringResource(StringsR.string.details_more_rate_plain) + ratingSuffix(ratings?.overallRating), null, { onLeaveFrom(MoreItem.RATE); onRate(movie) }, modifier = first(MoreItem.RATE))
            MoreRow(
                text = localizedStringResource(StringsR.string.details_my_list),
                icon = null,
                highlighted = state.inMyList,
                onClick = onToggleMyList,
            )
        }
    }
}

/** Fila de descarga del episodio/película: según el estado, descargar (con opciones), pausar, reanudar o borrar. */
@Composable
private fun DownloadMoreRow(
    download: Download?,
    onOpenOptions: () -> Unit,
    onDownloadAction: (Download) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        download == null || download.status == DownloadStatus.FAILED -> MoreRow(
            text = localizedStringResource(StringsR.string.details_more_download),
            icon = LineIcons.Download,
            detail = download?.error,
            onClick = onOpenOptions,
            modifier = modifier,
        )
        download.isDone -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_delete),
            icon = LineIcons.Delete,
            detail = localizedStringResource(StringsR.string.downloads_downloaded),
            onClick = { onDownloadAction(download) },
            modifier = modifier,
        )
        download.isActive -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_pause),
            icon = AppIcons.Pause,
            detail = localizedStringResource(StringsR.string.downloads_downloading, (download.progress * 100).toInt()),
            progress = download.progress,
            onClick = { onDownloadAction(download) },
            modifier = modifier,
        )
        else -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_resume),
            icon = LineIcons.Download,
            detail = localizedStringResource(StringsR.string.downloads_paused),
            progress = download.progress,
            onClick = { onDownloadAction(download) },
            modifier = modifier,
        )
    }
}

/**
 * Opciones de descarga: este episodio, los siguientes, la temporada entera o solo lo que no has visto; y la calidad
 * (lo mejor, o 1080p/720p para que ocupe menos).
 */
@Composable
private fun DownloadOptions(
    state: DetailsUiState.Content,
    downloads: List<Download>,
    onDownload: (List<Episode>, DownloadQuality) -> Unit,
    onDownloadAction: (Download) -> Unit,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { requester.requestFocusWithRetry() }
    var quality by remember { mutableStateOf(DownloadQuality.BEST) }
    val qualityLabel = localizedStringResource(
        when (quality) {
            DownloadQuality.BEST -> StringsR.string.downloads_quality_best
            DownloadQuality.FHD -> StringsR.string.downloads_quality_1080
            DownloadQuality.HD -> StringsR.string.downloads_quality_720
        },
    )
    var assigned = false
    fun first(): Modifier = if (!assigned) { assigned = true; Modifier.focusRequester(requester) } else Modifier
    if (!state.isSeries) {
        MoreRow(
            text = localizedStringResource(StringsR.string.downloads_download_movie),
            icon = LineIcons.Download,
            onClick = { onDownload(emptyList(), quality) },
            modifier = first(),
        )
    } else {
        val today = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) }
        val season = (state.episodes as? EpisodesState.Ready)?.episodes.orEmpty()
            .filter { it.airDate.isNullOrBlank() || it.airDate!! <= today }
        val downloadedKeys = downloads.filter { it.status != DownloadStatus.FAILED }.map { it.id }.toSet()
        fun key(e: Episode) = WatchProgress.episodeKey(state.details.item.id, e.season, e.number)
        val pending = season.filter { key(it) !in downloadedKeys }
        val current = state.selectedEpisode
        // Si este episodio ya se está descargando (o está descargado), aquí se pausa, reanuda o borra.
        downloads.firstOrNull { current != null && it.id == key(current) && it.status != DownloadStatus.FAILED }?.let { d ->
            DownloadMoreRow(d, onOpenOptions = {}, onDownloadAction = onDownloadAction, modifier = first())
        }
        if (current != null && key(current) !in downloadedKeys) {
            MoreRow(
                text = localizedStringResource(StringsR.string.downloads_option_episode, current.localizedCode()),
                icon = LineIcons.Download,
                detail = current.title,
                onClick = { onDownload(listOf(current), quality) },
                modifier = first(),
            )
        }
        if (current != null) {
            val next = season.dropWhile { it != current }.drop(1).filter { key(it) !in downloadedKeys }.take(NEXT_EPISODES)
            if (next.size > 1) {
                MoreRow(
                    text = localizedStringResource(StringsR.string.downloads_option_next, next.size),
                    icon = LineIcons.Download,
                    detail = "${next.first().localizedCode()} – ${next.last().localizedCode()}",
                    onClick = { onDownload(next, quality) },
                    modifier = first(),
                )
            }
        }
        state.selectedSeason?.let { number ->
            if (pending.isNotEmpty()) {
                MoreRow(
                    text = localizedStringResource(StringsR.string.downloads_option_season, number),
                    icon = LineIcons.Download,
                    detail = localizedStringResource(StringsR.string.downloads_option_count, pending.size),
                    onClick = { onDownload(pending, quality) },
                    modifier = first(),
                )
            }
            if (pending.isEmpty()) {
                Text(
                    localizedStringResource(StringsR.string.downloads_season_all_done, number),
                    color = Grey,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                )
            }
            val unwatched = pending.filter { state.progressOf(it)?.isWatched != true }
            if (unwatched.isNotEmpty() && unwatched.size != pending.size) {
                MoreRow(
                    text = localizedStringResource(StringsR.string.downloads_option_unwatched, number),
                    icon = LineIcons.Eye,
                    detail = localizedStringResource(StringsR.string.downloads_option_count, unwatched.size),
                    onClick = { onDownload(unwatched, quality) },
                )
            }
        }
    }
    MoreSectionHeader(localizedStringResource(StringsR.string.downloads_quality))
    MoreRow(
        text = "‹  $qualityLabel  ›",
        icon = AppIcons.Hdr,
        onClick = { quality = DownloadQuality.entries[(quality.ordinal + 1) % DownloadQuality.entries.size] },
        onShift = { d -> quality = DownloadQuality.entries[((quality.ordinal + d) % 3 + 3) % 3] },
        modifier = first(),
    )
}

private const val NEXT_EPISODES = 5

internal enum class MoreSubMenu { WATCHED, RATE }

/** Opciones de «Más» que abren otra cosa. */
private enum class MoreItem { SYNOPSIS, WATCHED, DOWNLOAD, RATE }

/** Submenú de «Más» en series: el episodio elegido o toda la temporada (visto), o el episodio o la serie (valorar). */
@Composable
private fun MoreSubMenuOptions(
    menu: MoreSubMenu,
    state: DetailsUiState.Content,
    onToggleEpisodeWatched: (Episode) -> Unit,
    onToggleSeasonWatched: () -> Unit,
    onRate: (TraktRatingTarget) -> Unit,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(menu) { requester.requestFocusWithRetry() }
    var assigned = false
    fun first(): Modifier = if (!assigned) { assigned = true; Modifier.focusRequester(requester) } else Modifier
    val item = state.details.item
    val episode = state.selectedEpisode
    when (menu) {
        MoreSubMenu.WATCHED -> {
            episode?.let { ep ->
                MoreRow(
                    text = localizedStringResource(StringsR.string.details_more_this_episode, ep.localizedCode()),
                    icon = null,
                    highlighted = state.progressOf(ep)?.isWatched == true,
                    onClick = { onToggleEpisodeWatched(ep) },
                    modifier = first(),
                )
            }
            val season = state.selectedSeason
            if (season != null && seasonWatchedLabel(state) != null) {
                MoreRow(
                    text = localizedStringResource(StringsR.string.details_more_whole_season, season),
                    icon = null,
                    highlighted = seasonAllWatched(state),
                    onClick = onToggleSeasonWatched,
                    modifier = first(),
                )
            }
        }
        MoreSubMenu.RATE -> {
            val ratings = state.ratings as? TraktRatingsState.Ready
            episode?.let { ep ->
                val target = TraktRatingTarget.Episode(item.id, ep.season, ep.number)
                MoreRow(
                    text = localizedStringResource(StringsR.string.details_more_this_episode, ep.localizedCode()) + ratingSuffix(ratings?.episodeRating),
                    icon = null,
                    onClick = { onRate(target) },
                    modifier = first(),
                )
            }
            MoreRow(
                text = localizedStringResource(StringsR.string.details_more_the_series) + ratingSuffix(ratings?.overallRating),
                icon = null,
                onClick = { onRate(TraktRatingTarget.Show(item.id)) },
                modifier = first(),
            )
        }
    }
}

/**
 * Panel lateral de la derecha, con el resto de la ficha atenuada detrás. Sin título (ya se ve a la izquierda), de un
 * tercio de pantalla (antes, media) y con las opciones centradas en vertical; si no caben, se desplaza.
 */
@Composable
private fun MoreSidePanel(
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            // Sin caja ni fondo propio: la oscuridad de detrás ([MoreMenuScrim]) la pone la ficha.
            .onBackKey(enabled = true, onBack = onBack),
    ) {
        // Empieza siempre en el mismo punto, donde ya está oscuro (a petición del dueño: pegado a la derecha quedaba
        // arrinconado, y al abrir un submenú las opciones se movían de sitio).
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(MORE_MENU_START))
            Box(Modifier.weight(1f - MORE_MENU_START).padding(end = 32.dp)) {
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 36.dp),
                ) {
                    content()
                }
            }
        }
    }
}

/** Parte del ancho de la pantalla en la que empiezan las opciones de «Más». */
private const val MORE_MENU_START = 0.64f

/** Detrás de «Más»: la imagen, algo oscurecida a la izquierda para que destaque el logo, y casi negro tras las opciones. */
private val MoreMenuScrim = Brush.horizontalGradient(
    0f to AppColors.Background.copy(alpha = 0.55f),
    0.3f to AppColors.Background.copy(alpha = 0.52f),
    0.42f to AppColors.Background.copy(alpha = 0.62f),
    0.52f to AppColors.Background.copy(alpha = 0.76f),
    0.62f to AppColors.Background.copy(alpha = 0.89f),
    0.72f to AppColors.Background.copy(alpha = 0.95f),
    1f to AppColors.Background.copy(alpha = 0.97f),
)

/** Detrás de «Fuentes»: igual, pero el panel ocupa la mitad derecha y la oscuridad empieza antes. */
private val SourcesMenuScrim = Brush.horizontalGradient(
    0f to AppColors.Background.copy(alpha = 0.55f),
    0.14f to AppColors.Background.copy(alpha = 0.53f),
    0.25f to AppColors.Background.copy(alpha = 0.62f),
    0.35f to AppColors.Background.copy(alpha = 0.76f),
    0.45f to AppColors.Background.copy(alpha = 0.89f),
    0.55f to AppColors.Background.copy(alpha = 0.95f),
    1f to AppColors.Background.copy(alpha = 0.97f),
)

@Composable
private fun MoreSectionHeader(text: String) {
    Text(
        text,
        color = AppColors.TextTertiary,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun MoreRow(
    text: String,
    @Suppress("UNUSED_PARAMETER") icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    highlighted: Boolean = false,
    progress: Float? = null,
    onShift: ((Int) -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val fg = if (focused) FocusStyle.Content else Color.White
    Row(
        verticalAlignment = Alignment.CenterVertically,
        // El globo, solo del ancho del texto (antes ocupaba todo el panel), como en los demás menús.
        modifier = modifier
            .width(IntrinsicSize.Max)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (onShift != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionLeft -> { onShift(-1); true }
                            Key.DirectionRight -> { onShift(1); true }
                            else -> false
                        }
                    }
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) FocusStyle.Fill else Color.Transparent)
            .tvClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        // Solo texto, sin iconos (a petición del dueño: parecían de plantilla). Lo ya hecho («En mi lista», «Visto»)
        // lleva el ✓ verde al final, como la opción elegida en el panel del reproductor.
        Column(Modifier.weight(1f)) {
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            detail?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = if (focused) FocusStyle.Content.copy(alpha = 0.8f) else Grey, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            progress?.let { p ->
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(fg.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(p).height(2.dp).background(if (focused) FocusStyle.Content else Color.White))
                }
            }
        }
        if (highlighted) {
            Spacer(Modifier.width(10.dp))
            Text("✓", color = AppColors.Accent, style = MaterialTheme.typography.titleSmall)
        }
    }
}


@Composable
private fun RatingPickerDialog(
    state: DetailsUiState.Content,
    target: TraktRatingTarget,
    ratings: TraktRatingsState,
    onSave: (Int?) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ready = ratings as? TraktRatingsState.Ready
    val currentRating = when (target) {
        is TraktRatingTarget.Episode -> ready?.episodeRating
        else -> ready?.overallRating
    }
    var selected by remember(target) { mutableIntStateOf(currentRating ?: 8) }
    LaunchedEffect(target, currentRating) { selected = currentRating ?: 8 }
    val requester = remember { FocusRequester() }
    LaunchedEffect(ratings) {
        withFrameNanos { }
        runCatching { requester.requestFocus() }
    }
    RatingsDialog(title = ratingTargetLabel(state, target), onDismiss = onDismiss) {
        when (ratings) {
            TraktRatingsState.Idle, TraktRatingsState.Loading -> {
                CircularProgressIndicator(
                    color = AppColors.Accent,
                    modifier = Modifier.align(Alignment.CenterHorizontally).size(36.dp),
                )
            }
            TraktRatingsState.NotConnected -> {
                Text(
                    text = localizedStringResource(StringsR.string.details_trakt_connect_to_rate),
                    color = Grey,
                    style = MaterialTheme.typography.bodyLarge,
                )
                TvButton(
                    text = localizedStringResource(StringsR.string.details_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(requester).align(Alignment.CenterHorizontally),
                )
            }
            is TraktRatingsState.Error -> {
                Text(ratings.message, color = AppColors.Error, style = MaterialTheme.typography.bodyLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    TvButton(
                        text = localizedStringResource(StringsR.string.details_retry),
                        onClick = onRetry,
                        modifier = Modifier.focusRequester(requester),
                    )
                    TvButton(text = localizedStringResource(StringsR.string.details_cancel), onClick = onDismiss)
                }
            }
            is TraktRatingsState.Ready -> {
                Text(
                    text = localizedStringResource(StringsR.string.details_rating_picker_help),
                    color = Grey,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                RatingStarsControl(
                    value = selected,
                    enabled = !ratings.saving,
                    onChange = { selected = it },
                    onSave = { onSave(selected) },
                    modifier = Modifier.align(Alignment.CenterHorizontally).focusRequester(requester),
                )
                ratings.error?.let { Text(it, color = AppColors.Error, style = MaterialTheme.typography.bodyMedium) }
                if (ratings.saving) {
                    Text(
                        text = localizedStringResource(StringsR.string.details_rating_saving),
                        color = Grey,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    if (currentRating != null) {
                        TvButton(
                            text = localizedStringResource(StringsR.string.details_remove_rating),
                            onClick = { onSave(null) },
                            enabled = !ratings.saving,
                        )
                    }
                    TvButton(
                        text = localizedStringResource(StringsR.string.details_cancel),
                        onClick = onDismiss,
                        enabled = !ratings.saving,
                    )
                }
            }
        }
    }
}

@Composable
private fun RatingsDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = BottomActionDialog(
    title = title,
    onDismiss = onDismiss,
    scrimAlpha = 0.94f,
    content = content,
)

@Composable
private fun RatingStarsControl(
    value: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onChange((value - 1).coerceAtLeast(1)); true }
                    Key.DirectionRight -> { onChange((value + 1).coerceAtMost(10)); true }
                    else -> false
                }
            }
            // Sin marco verde ni recuadro (a petición del dueño, como el resto): con el cursor, el globo suave.
            .background(if (focused) FocusStyle.Fill else Color.Transparent, AppShapes.Pill)
            .tvClickable(enabled = enabled, onClick = onSave)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (star in 1..10) {
                Icon(
                    imageVector = AppIcons.Star,
                    contentDescription = null,
                    tint = if (star <= value) AppColors.Accent else Color.White.copy(alpha = 0.20f),
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = localizedStringResource(StringsR.string.details_rating_value, value),
            color = if (focused) FocusStyle.Content else Grey,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun ratingTargetLabel(state: DetailsUiState.Content, target: TraktRatingTarget): String = when (target) {
    is TraktRatingTarget.Movie -> localizedStringResource(StringsR.string.details_rate_movie)
    is TraktRatingTarget.Show -> localizedStringResource(StringsR.string.details_rate_show)
    is TraktRatingTarget.Episode -> {
        val code = state.selectedEpisode
            ?.takeIf { it.season == target.season && it.number == target.episode }
            ?.localizedCode() ?: "S${target.season}E${target.episode}"
        localizedStringResource(StringsR.string.details_rate_episode, code)
    }
}

private fun ratingSuffix(rating: Int?): String = rating?.let { " · $it/10" }.orEmpty()

internal data class EpisodeWatchedAction(val episode: Episode, val watched: Boolean)

/**
 * The episode the dock can mark watched: the one currently selected. [EpisodeWatchedAction.watched] mirrors
 * [WatchProgress.isWatched] so the action reads "watched" or "mark watched" for that single episode.
 */
internal fun episodeWatchedAction(state: DetailsUiState.Content): EpisodeWatchedAction? {
    if (!state.isSeries) return null
    val episode = state.selectedEpisode ?: return null
    return EpisodeWatchedAction(episode, state.progressOf(episode)?.isWatched == true)
}

internal fun seasonAllWatched(state: DetailsUiState.Content): Boolean {
    val episodes = (state.episodes as? EpisodesState.Ready)?.episodes.orEmpty()
    return episodes.isNotEmpty() && episodes.all { state.progressOf(it)?.isWatched == true }
}

/** What the long-press modal's toggle will do: unwatched episodes get marked, watched ones unmarked. */
internal fun episodeMenuTogglesToWatched(state: DetailsUiState.Content, episode: Episode): Boolean =
    state.progressOf(episode)?.isWatched != true

@Composable
private fun episodeWatchedLabel(episode: Episode, watched: Boolean): String = localizedStringResource(
    if (watched) StringsR.string.details_episode_watched else StringsR.string.details_mark_episode_watched,
    episode.localizedCode(),
)

@Composable
private fun seasonWatchedLabel(state: DetailsUiState.Content): String? {
    val season = state.selectedSeason ?: return null
    val episodes = (state.episodes as? EpisodesState.Ready)?.episodes.orEmpty()
    if (episodes.isEmpty()) return null
    return if (seasonAllWatched(state)) {
        localizedStringResource(StringsR.string.details_season_watched, season)
    } else {
        localizedStringResource(StringsR.string.details_mark_season_watched, season)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRow(details: CatalogDetails, state: DetailsUiState.Content, autoPick: StreamSource?) {
    val item = details.item
    // Pepino+: una sola línea «★ nota · año · duración · género» (como en Pepino IPTV; antes los géneros iban en otra
    // línea) y, detrás, las mismas etiquetas que en la lista de fuentes para la mejor fuente (calidad, HDR, audio).
    // Dos géneros como mucho, para que la línea quepa con las etiquetas.
    val facts = buildList {
        item.year?.let { add(it.toString()) }
        val duration = when {
            state.isSeries && details.seasons.isNotEmpty() ->
                if (details.seasons.size == 1) localizedStringResource(StringsR.string.details_1_season) else localizedStringResource(StringsR.string.details_season_count, details.seasons.size)
            else -> details.runtimeMinutes?.let { formatRuntime(it) }
        }
        duration?.let { add(it) }
        addAll(details.genres.take(2))
    }
    // Si las etiquetas (4K, DV, Atmos…) no caben detrás de los datos, bajan juntas a la línea siguiente; antes la
    // última se estrechaba y partía la palabra («Atm / os»).
    FlowRow(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterVertically)) {
        // Con el logo en coreano, japonés…, el título va aquí, como un dato más (a petición del dueño).
        com.shieldstream.tv.model.TitleLogos.titleBeside(details.logoUrl, item.title)?.let {
            Text(
                it,
                color = AppColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            MetaDot()
        }
        item.rating?.takeIf { it > 0f }?.let {
            Icon(AppIcons.Star, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                // Nota con un decimal y coma («8,3»), como en el Inicio; antes, «83 % valoración».
                text = String.format(Lang.locale, "%.1f", it),
                color = AppColors.Accent,
                // 14 sp y sin negrita (antes 16 en negrita): pequeña y fina, como en Netflix; lo grande es el logo.
                style = MaterialTheme.typography.bodyMedium,
            )
            if (facts.isNotEmpty()) MetaDot()
        }
        facts.forEachIndexed { index, fact ->
            if (index > 0) MetaDot()
            Text(fact, color = AppColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        details.certification?.let {
            Spacer(Modifier.width(12.dp))
            com.shieldstream.tv.ui.component.AgeBadge(it)
        }
    }
        // Las de la fuente que pondrá «Reproducir», no las de la primera que llegó: esa podía estar rota o haber fallado.
        autoPick?.let { best ->
            Row(Modifier.align(Alignment.CenterVertically)) {
                Spacer(Modifier.width(16.dp))
                SourceMediaBadges(best)
            }
        }
    }
}

@Composable
private fun MetaDot() {
    Text("  ·  ", color = AppColors.TextTertiary, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun SourcesStatus(state: DetailsUiState.Content) {
    state.message?.let {
        Text(it, color = Grey, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    when (val s = state.sources) {
        SourcesState.Idle -> Unit
        // Sin «Buscando fuentes…» (a petición del dueño): duraba un segundo y movía la ficha; se puede pulsar ya.
        SourcesState.Loading -> Unit
        is SourcesState.Error -> Text(s.message, color = Grey, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        is SourcesState.Ready -> {
            val sources = state.sourceExclusions.filter(s.sources)
                .filter { !state.spanishOnly || it.advertisesSpanishAudio }
                .distinctBy { it.infoHash.lowercase() }
            val scope = state.selectedEpisode?.takeIf { state.isSeries }?.let { localizedStringResource(StringsR.string.details_for_episode, it.localizedCode()) }.orEmpty()
            when {
                sources.isEmpty() && s.pending.isNotEmpty() -> Unit
                sources.isEmpty() && state.spanishOnly -> Text(localizedStringResource(StringsR.string.details_no_spanish_sources_available_for_this_profile), color = Grey, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                sources.isEmpty() && s.sources.isNotEmpty() && !state.sourceExclusions.isEmpty ->
                    Text(localizedStringResource(StringsR.string.details_no_sources_match_exclusions), color = Grey, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                sources.isEmpty() -> Text(localizedStringResource(StringsR.string.details_no_sources_for, scope), color = Grey, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Con fuentes no se dice nada aquí (a petición del dueño): el recuento está en la sección Fuentes.
                else -> Unit
            }
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun SeasonsAndEpisodes(
    state: DetailsUiState.Content,
    interactive: Boolean,
    onSeason: (Int) -> Unit,
    onEpisode: (Episode) -> Unit,
    onEpisodeLongPress: (Episode) -> Unit,
    onEpisodeFocused: (Episode) -> Unit = {},
) {
    val seasons = state.details.seasons
    val loadedEpisodes = (state.episodes as? EpisodesState.Ready)?.episodes.orEmpty()
    val watched = loadedEpisodes.count { state.progressOf(it)?.isWatched == true }
    Column {
        if (seasons.size > 1) {
            // De borde a borde, como los episodios de debajo (a petición del dueño: con el margen a los lados las
            // temporadas se cortaban en seco); el margen va dentro de la lista y desplazan por debajo de los bordes.
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProvidePivotScroll(leading = 56.dp) {
                    var seasonsFocused by remember { mutableStateOf(false) }
                    // Al bajar a las temporadas, el cursor cae en la que estás viendo (no en la primera), y la fila
                    // empieza ya en ella si hay muchas.
                    val selectedSeasonIndex = seasons.indexOfFirst { it.number == state.selectedSeason }
                    val seasonListState = rememberLazyListState(initialFirstVisibleItemIndex = selectedSeasonIndex.coerceAtLeast(0))
                    val selectedSeasonRequester = remember { FocusRequester() }
                    LazyRow(
                        state = seasonListState,
                        contentPadding = PaddingValues(horizontal = 56.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { seasonsFocused = it.hasFocus }
                            .focusProperties {
                                enter = {
                                    val shown = selectedSeasonIndex >= 0 &&
                                        seasonListState.layoutInfo.visibleItemsInfo.any { it.index == selectedSeasonIndex }
                                    if (shown) selectedSeasonRequester else FocusRequester.Default
                                }
                            }
                            .focusGroup(),
                    ) {
                        items(seasons, key = { it.number }) { season ->
                            val isSelected = season.number == state.selectedSeason
                            SeasonChip(
                                label = localizedStringResource(StringsR.string.details_season_number, season.number),
                                selected = isSelected,
                                rowFocused = seasonsFocused,
                                enabled = interactive,
                                onClick = { onSeason(season.number) },
                                modifier = if (isSelected) Modifier.focusRequester(selectedSeasonRequester) else Modifier,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 56.dp, bottom = 10.dp),
            ) {
                Text(
                    text = localizedStringResource(StringsR.string.details_episodes),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                if (loadedEpisodes.isNotEmpty()) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = localizedStringResource(StringsR.string.details_watched_count_short, watched, loadedEpisodes.size),
                        color = WatchedCountColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    )
                }
            }
        }
        if (loadedEpisodes.isNotEmpty()) {
            // Con varias temporadas el recuento va aquí: al lado de las pestañas lo tapaban al desplazarlas.
            if (seasons.size > 1) {
                Text(
                    text = localizedStringResource(StringsR.string.details_watched_count_short, watched, loadedEpisodes.size),
                    color = WatchedCountColor,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    modifier = Modifier.padding(start = 56.dp, bottom = 2.dp),
                )
            }
        }
        when (val eps = state.episodes) {
            EpisodesState.Loading -> Text(localizedStringResource(StringsR.string.details_loading_episodes), color = Grey, modifier = Modifier.padding(start = 56.dp))
            is EpisodesState.Error -> Text(eps.message, color = Grey, modifier = Modifier.padding(start = 56.dp))
            is EpisodesState.Ready -> ProvidePivotScroll(leading = 56.dp) {
                // Al bajar a los episodios, el cursor cae en el elegido (el que se va a reanudar), no en el primero, y
                // la fila empieza ya en él.
                val selectedIndex = eps.episodes.indexOf(state.selectedEpisode)
                val listState = remember(eps.episodes.firstOrNull()?.season) {
                    LazyListState(firstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
                }
                val selectedRequester = remember { FocusRequester() }
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 56.dp, vertical = 12.dp),
                    // Aire de sobra para que la miniatura enfocada, al crecer, no se pegue a sus vecinas.
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    modifier = Modifier
                        .focusProperties {
                            enter = {
                                val shown = selectedIndex >= 0 &&
                                    listState.layoutInfo.visibleItemsInfo.any { it.index == selectedIndex }
                                if (shown) selectedRequester else FocusRequester.Default
                            }
                            // ◀ en el primer episodio y ▶ en el último no saltan a otra parte de la ficha.
                            exit = { direction ->
                                if (direction == FocusDirection.Left || direction == FocusDirection.Right) FocusRequester.Cancel
                                else FocusRequester.Default
                            }
                        }
                        .focusGroup(),
                ) {
                    items(eps.episodes, key = { "${it.season}_${it.number}" }) { ep ->
                        EpisodeCard(
                            modifier = if (ep == state.selectedEpisode) Modifier.focusRequester(selectedRequester) else Modifier,
                            episode = ep,
                            fallbackImage = state.details.item.backdropUrl,
                            progress = state.progressOf(ep),
                            selected = ep == state.selectedEpisode,
                            loading = ep == state.selectedEpisode && state.pendingPlay,
                            enabled = interactive,
                            onClick = { onEpisode(ep) },
                            onLongClick = { onEpisodeLongPress(ep) },
                            onFocused = { onEpisodeFocused(ep) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonChip(
    label: String,
    selected: Boolean,
    rowFocused: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    // Como las pestañas de arriba: la temporada elegida, solo texto verde (sin velo ni negrita) mientras el cursor está
    // en otra parte; con el cursor en las temporadas, solo la enfocada va en verde, sobre el velo. Antes la elegida
    // llevaba velo verde siempre y se veían dos verdes a la vez. Sin borde ni fondo, como los botones de encima
    // (Reanudar, Fuentes…): texto blanco y, con el cursor, el globo suave (a petición del dueño).
    val bg = if (focused) FocusStyle.Fill else Color.Transparent
    Text(
        text = label,
        color = when {
            focused -> FocusStyle.Content
            selected && !rowFocused -> FocusStyle.Content
            else -> AppColors.TextPrimary
        },
        // 14 sp (antes 16): las temporadas no compiten con los botones.
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .tvClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    )
}

@Composable
private fun EpisodeCard(
    episode: Episode,
    fallbackImage: String?,
    progress: WatchProgress?,
    selected: Boolean,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) { if (focused) onFocused() }
    val scale by animateFloatAsState(if (focused) FocusStyle.PosterScale else 1f, label = "episodeScale")
    val shape = RoundedCornerShape(6.dp)
    // 180 dp (antes 200): con todo un poco más pequeño, el episodio crece con el cursor sin empujar la página.
    Column(
        modifier
            .width(180.dp)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(AppColors.Placeholder)
                .onFocusChanged { focused = it.isFocused }
                .then(if (enabled) Modifier.tvClickable(onLongClick = onLongClick, onClick = onClick) else Modifier.tvClickable(enabled = false) {}),
        ) {
            if (episode.stillUrl != null) {
                AsyncImage(
                    model = episode.stillUrl,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (fallbackImage != null) {
                // Sin imagen en TMDB (episodios que aún no han salido): el fondo de la serie, oscurecido, en vez de un
                // recuadro vacío. Es la misma imagen que la ficha, así que ya está cargada.
                AsyncImage(
                    model = fallbackImage,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                        Color.Black.copy(alpha = 0.45f),
                        androidx.compose.ui.graphics.BlendMode.SrcAtop,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (progress?.isWatched == true) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(AppColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    // Visto: marca en el color del tema, bien visible sobre cualquier miniatura.
                    Icon(AppIcons.Check, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(20.dp))
                }
            } else if (progress != null && progress.fraction > 0.01f) {
                WatchBar(
                    fraction = progress.fraction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
            if (focused || loading) {
                Box(
                    Modifier.align(Alignment.Center).size(44.dp).clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading) {
                        CircularProgressIndicator(color = AppColors.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    } else {
                        Icon(AppIcons.Play, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${episode.number}. ${episode.title}",
            // Con el cursor, el título en verde (como las carátulas de Pepino IPTV).
            color = when {
                focused -> FocusStyle.Content
                selected -> Color.White
                else -> AppColors.TextSecondary
            },
            // Sin negrita (antes en negrita), como el resto de títulos bajo las imágenes.
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val today = remember { NewEpisodes.dateWindow(System.currentTimeMillis()).second }
        val releaseDate = remember(episode.airDate, today, Lang.current) {
            formatEpisodeDate(upcomingEpisodeDate(episode.airDate, today), includeYear = true)
        }
        // Siempre la duración, también a medias: «Quedan X min» ya sale junto a la barra de arriba y repetirlo aquí
        // sobraba (a petición del dueño); lo visto ya lo dice la barrita de la miniatura.
        val metadata = remember(episode.runtimeMinutes, releaseDate) {
            listOfNotNull(
                episode.runtimeMinutes?.let { "$it min" },
                releaseDate.ifBlank { null },
            ).joinToString(" · ")
        }
        if (metadata.isNotEmpty()) {
            Text(metadata, color = Grey, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp))
        }
    }
}

@Composable
private fun SourcesPanel(
    state: DetailsUiState.Content,
    onPick: (StreamSource) -> Unit,
    isBlocked: (StreamSource) -> Boolean,
    onToggleSpanishOnly: () -> Unit,
    onMarkBroken: (StreamSource) -> Unit,
    autoPick: StreamSource? = null,
) {
    val firstRequester = remember { FocusRequester() }
    val chipRequester = remember { FocusRequester() }
    val allSources = (state.sources as? SourcesState.Ready)?.sources.orEmpty().filter { !it.isMarkedBroken(state.brokenSources) }
    var brokenCandidate by remember { mutableStateOf<StreamSource?>(null) }
    var showAll by remember { mutableStateOf(false) }
    val sources = if (showAll) allSources else state.sourceExclusions.filter(allSources)
    val order = SourceProvider.entries.map { localizedStringResource(it.sectionResource) }.distinct()
    val pending = (state.sources as? SourcesState.Ready)?.pending.orEmpty()
    // El buscador de castellano reparte sus fuentes en las secciones de cada sitio: no tiene cabecera propia.
    val castellanoSection = localizedStringResource(SourceProvider.CASTELLANO.sectionResource)
    val unavailable = ((state.sources as? SourcesState.Ready)?.unavailable.orEmpty() +
        pending.associateWith { localizedStringResource(StringsR.string.details_searching) }) - castellanoSection
    val spanishFirst = state.spanishFirst
    val spanishOnly = state.spanishOnly
    val groups = remember(sources, unavailable, spanishFirst, spanishOnly) {
        val byProvider = sources.groupBy { it.provider }
        (byProvider.keys + unavailable.keys).distinct().sortedBy { order.indexOf(it) }.map { section ->
            section to tidySources(byProvider[section].orEmpty().filter { !spanishOnly || it.advertisesSpanishAudio }, isBlocked)
        }
    }
    // Todos los buscadores plegados al abrir (a petición del dueño: más orden); OK despliega cada uno.
    var open by remember { mutableStateOf(emptySet<String>()) }
    // Buscadores con «Ver las demás» pulsado; el cursor pasa a la primera de las que aparecen.
    var complete by remember { mutableStateOf(emptySet<String>()) }
    var firstOfRest by remember { mutableStateOf<String?>(null) }
    val restRequester = remember { FocusRequester() }
    LaunchedEffect(firstOfRest) { if (firstOfRest != null) restRequester.requestFocusWithRetry() }
    LaunchedEffect(sources.isNotEmpty()) {
        // Mientras se buscan (o si no hay ninguna) el cursor espera en «Solo en español»; nunca se queda en la ficha.
        if (sources.isNotEmpty()) firstRequester.requestFocusWithRetry() else chipRequester.requestFocusWithRetry()
    }

    // Sin caja (a petición del dueño, como «Más»): la imagen oscurecida ([SourcesMenuScrim]) y, a la derecha, solo las palabras;
    // el globo va por donde está el cursor. Sin «Mantén OK…» ni «59 visibles · 84 en total».
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                // 480 dp (antes 560): menos hueco entre la fuente y su rayo; el nombre del archivo aún se lee casi entero.
                .width(480.dp)
                .padding(top = 32.dp, end = 32.dp),
        ) {
            // Sin título «Elegir fuente» (ya se ha pulsado «Fuentes»); en series, a la izquierda, de qué episodio son.
            Row(verticalAlignment = Alignment.CenterVertically) {
                val ep = state.selectedEpisode?.takeIf { state.isSeries }
                Text(
                    text = ep?.let { "${it.localizedCode()} · ${it.title}" }.orEmpty(),
                    color = Grey,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 14.dp, end = 8.dp),
                )
                if (state.sources is SourcesState.Ready && !state.sourceExclusions.isEmpty) {
                    ShowAllChip(showAll = showAll, onClick = { showAll = !showAll })
                    Spacer(Modifier.width(4.dp))
                }
                SpanishOnlyChip(enabled = spanishOnly, onClick = onToggleSpanishOnly, modifier = Modifier.focusRequester(chipRequester))
            }
            Spacer(Modifier.height(16.dp))
            when (val s = state.sources) {
                SourcesState.Idle -> Text(localizedStringResource(StringsR.string.details_pick_an_episode_first), color = Grey)
                SourcesState.Loading -> Text(localizedStringResource(StringsR.string.details_finding_sources), color = Grey)
                is SourcesState.Error -> Text(s.message, color = Grey)
                is SourcesState.Ready -> if (groups.all { it.second.isEmpty() } && s.pending.isEmpty()) {
                    Text(
                        when {
                            spanishOnly -> localizedStringResource(StringsR.string.details_no_spanish_sources_available_for_this_profile)
                            !showAll && allSources.isNotEmpty() && sources.isEmpty() ->
                                localizedStringResource(StringsR.string.details_no_sources_match_exclusions)
                            else -> localizedStringResource(StringsR.string.details_no_sources)
                        },
                        color = Grey,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        val pick = autoPick?.takeIf { p -> sources.any { it.id == p.id } }
                        if (pick != null) {
                            item(key = "auto") {
                                // Arriba, la que suena con «Reproducir»; sin el rótulo «Se reproduce al pulsar reproducir»
                                // (a petición del dueño: sobraba).
                                Column {
                                    SourceRow(
                                        source = pick,
                                        blocked = isBlocked(pick),
                                        onClick = { onPick(pick) },
                                        onLongClick = { brokenCandidate = pick },
                                        modifier = Modifier.focusRequester(firstRequester),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                        groups.forEachIndexed { index, (name, list) ->
                            item(key = "h:$name") {
                                ProviderHeader(
                                    name = name,
                                    count = list.size,
                                    cached = list.count { it.isCached },
                                    expanded = name in open,
                                    note = unavailable[name].takeIf { list.isEmpty() }
                                        ?: localizedStringResource(StringsR.string.details_none_in_spanish).takeIf { list.isEmpty() && spanishOnly },
                                    onClick = {
                                        if (list.isNotEmpty()) open = if (name in open) open - name else open + name
                                        complete = complete - name
                                        firstOfRest = null
                                    },
                                    modifier = if (index == 0 && pick == null) Modifier.focusRequester(firstRequester) else Modifier,
                                )
                            }
                            if (name in open) {
                                val shown = shownSources(list.size, all = name in complete)
                                items(list.take(shown), key = { it.id }) { source ->
                                    SourceRow(
                                        source = source,
                                        blocked = isBlocked(source),
                                        onClick = { onPick(source) },
                                        onLongClick = { brokenCandidate = source },
                                        modifier = if (source.id == firstOfRest) Modifier.focusRequester(restRequester) else Modifier,
                                    )
                                }
                                if (shown < list.size) {
                                    item(key = "more:$name") {
                                        ShowRestRow(
                                            text = localizedStringResource(StringsR.string.details_show_rest, list.size - shown),
                                            onClick = {
                                                firstOfRest = list[shown].id
                                                complete = complete + name
                                            },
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
    brokenCandidate?.let { source ->
        ActionMenuDialog(
            title = source.title,
            onDismiss = { brokenCandidate = null },
            consumeOpeningKeyRelease = true,
            actions = listOf(
                ActionMenuItem(
                    localizedStringResource(StringsR.string.details_mark_source_broken),
                    LineIcons.Delete,
                ) {
                    onMarkBroken(source)
                    brokenCandidate = null
                },
                ActionMenuItem(localizedStringResource(StringsR.string.settings_close), LineIcons.Close) { brokenCandidate = null },
            ),
        )
    }
}

@Composable
private fun SpanishOnlyChip(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SourcePanelChip(
        text = localizedStringResource(StringsR.string.details_spanish_only),
        highlighted = enabled,
        toggle = true,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun ShowAllChip(showAll: Boolean, onClick: () -> Unit) {
    SourcePanelChip(
        text = localizedStringResource(
            if (showAll) StringsR.string.details_hide_excluded else StringsR.string.details_show_all,
        ),
        highlighted = showAll,
        onClick = onClick,
    )
}

@Composable
private fun SourcePanelChip(
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Se enciende y se apaga: verde encendido y gris apagado. Apagado, con el cursor va en blanco, no en verde. */
    toggle: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text = text,
        color = when {
            toggle && highlighted -> if (focused) FocusStyle.Content else AppColors.Success
            toggle -> if (focused) Color.White else AppColors.TextTertiary
            focused -> FocusStyle.Content
            else -> Color.White
        },
        // Sin globo ni negrita sin el cursor (antes siempre un globo gris): activado lo dice el color o el texto.
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
            .background(if (focused) FocusStyle.Fill else Color.Transparent, RoundedCornerShape(50))
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/** «Ver las demás»: tan ancha como las fuentes; siendo solo el texto, el cursor se la saltaba al subir y al bajar. */
@Composable
private fun ShowRestRow(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text = text,
        color = if (focused) FocusStyle.Content else Color.White,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) FocusStyle.Fill else Color.Transparent, RoundedCornerShape(6.dp))
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun ProviderHeader(name: String, count: Int, cached: Int, expanded: Boolean, note: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val color = if (focused) FocusStyle.Content else Color.White
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            // Sin franja gris, negrita, rayo ni flecha (a petición del dueño): fila limpia, globo solo con el cursor.
            .background(if (focused) FocusStyle.Fill else Color.Transparent, RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(name, color = color, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
        val secondary = if (focused) FocusStyle.Content.copy(alpha = 0.8f) else Grey
        Text(
            note ?: localizedPluralResource(StringsR.plurals.details_source_count, count, count),
            color = secondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (note == null && cached > 0) {
            // «22 fuentes · 12 ⚡»: el mismo rayo fino que las fuentes, en vez de «12 al instante».
            Text("  ·  $cached ", color = secondary, style = MaterialTheme.typography.bodyMedium)
            Icon(LineIcons.Bolt, contentDescription = null, tint = secondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SourceRow(
    source: StreamSource,
    blocked: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    // Al coger el cursor la fila crece (sale el nombre del archivo): si es la última de abajo, la lista sube para verla entera.
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) {
        if (focused) {
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) FocusStyle.Fill else Color.Transparent)
            .tvClickable(onLongClick = onLongClick, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = when {
            focused -> FocusStyle.Content
            blocked -> Color.White.copy(alpha = 0.4f)
            else -> Color.White
        }
        val sub = if (focused) FocusStyle.Content.copy(alpha = 0.8f) else Color.White.copy(alpha = if (blocked) 0.3f else 0.55f)
        Column(Modifier.weight(1f)) {
            // Todo lo que decide la elección en una línea: etiquetas, tamaño, idiomas, semillas y, si viene de un addon de
            // Stremio, su nombre (a petición del dueño: caben el doble y se comparan de un vistazo).
            // «0 semillas» con el rayo confundía: ya está en el debrid y se reproduce igual.
            val seeds = source.seeders?.takeIf { it > 0 || !source.isCached }?.let { localizedPluralResource(StringsR.plurals.details_seed_count, it, it) }
            val languages = compactLanguages(source.languages).replace("/", " · ")
            val blockedText = if (blocked) localizedStringResource(StringsR.string.details_blocked_by_real_debrid) else null
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceMediaBadges(source)
                Spacer(Modifier.width(10.dp))
                if (source.sizeBytes > 0) {
                    Text(
                        formatSize(source.sizeBytes),
                        color = fg,
                        // Mismo tamaño y peso que el idioma («ES», «EN · ES»), a petición del dueño.
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = listOfNotNull(languages.ifEmpty { null }, blockedText, seeds, source.addon).joinToString(" · "),
                    color = sub,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (source.isCached) {
                    Spacer(Modifier.width(8.dp))
                    CachedPill()
                }
            }
            // El nombre del archivo, solo debajo de la fuente con el cursor. Si no cabe se desplaza, sin la copia que asomaba
            // por la derecha y con los bordes suaves en vez de letras cortadas.
            if (focused) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = source.title,
                    color = sub,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    modifier = Modifier
                        .offset(x = -FileNameFade)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val edge = FileNameFade.toPx() / size.width
                            drawRect(
                                Brush.horizontalGradient(0f to Color.Transparent, edge to Color.Black, 1f - edge to Color.Black, 1f to Color.Transparent),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 700,
                            repeatDelayMillis = 1500,
                            spacing = MarqueeSpacing.fractionOfContainer(1f),
                        )
                        .padding(horizontal = FileNameFade),
                )
            }
        }
    }
}

private val FileNameFade = 8.dp

/** «Al instante»: la fuente está ya en el servicio debrid y empieza al momento. Solo texto en verde (es un estado). */
@Composable
private fun CachedPill() {
    // Rayo fino en vez de «Al instante» (a petición del dueño): sale al momento.
    Icon(
        LineIcons.Bolt,
        contentDescription = localizedStringResource(StringsR.string.player_source_instant),
        tint = AppColors.Accent,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun WatchBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.3f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                // Lo visto en blanco, como en el reproductor y las carátulas: el verde, solo para el cursor.
                .background(Color.White),
        )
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

internal fun formatSize(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) String.format(Locale.US, "%.1f GB", gb) else String.format(Locale.US, "%.0f MB", gb * 1024)
}

/**
 * Sube la página del todo. Con prioridad alta: el desplazamiento que hace el foco al llegar al botón ("traer a la
 * vista") tiene prioridad normal y, la segunda vez, cancelaba un animateScrollTo(0) normal a medio camino.
 */
private suspend fun androidx.compose.foundation.ScrollState.scrollToTopFirmly() {
    scroll(androidx.compose.foundation.MutatePriority.PreventUserInput) {
        var last = value.toFloat()
        androidx.compose.animation.core.animate(
            initialValue = last,
            targetValue = 0f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 260),
        ) { current, _ ->
            scrollBy(current - last)
            last = current
        }
    }
}

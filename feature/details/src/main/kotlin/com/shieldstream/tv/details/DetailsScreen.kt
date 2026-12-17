package com.shieldstream.tv.details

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
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
        when (val s = state) {
            DetailsUiState.Loading -> CircularProgressIndicator(
                color = AppColors.Accent,
                modifier = Modifier.align(Alignment.Center),
            )
            is DetailsUiState.Error -> Text(
                text = s.message,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
            is DetailsUiState.Content -> DetailsContent(s, viewModel, onBack, onOpenPerson, onOpenItem, onOpenTrailer)
        }
    }
}

@Composable
private fun DetailsContent(
    state: DetailsUiState.Content,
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
    // La fuente elegida a mano falló (sin cambio automático): se vuelve con la lista abierta para elegir otra.
    val reopenSources by viewModel.reopenSources.collectAsStateWithLifecycle()
    LaunchedEffect(reopenSources) {
        if (reopenSources) {
            panelOpen = true
            viewModel.sourcesReopened()
        }
    }
    var actionsOpen by remember { mutableStateOf(false) }
    var ratingTarget by remember { mutableStateOf<TraktRatingTarget?>(null) }
    var episodeMenu by remember { mutableStateOf<Episode?>(null) }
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
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { playRequester.requestFocus() }
    }
    LaunchedEffect(panelOpen, actionsOpen, episodeMenu) {
        if (!panelOpen && !actionsOpen && episodeMenu == null) {
            withFrameNanos { }
            runCatching { playRequester.requestFocus() }
        }
    }

    val item = state.details.item

    Box(Modifier.fillMaxSize().onBackKey(enabled = panelOpen && !actionsOpen) { panelOpen = false }) {
        AsyncImage(
            model = item.backdropUrl ?: item.posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to AppColors.Background,
                    0.40f to AppColors.Background.copy(alpha = 0.85f),
                    0.75f to Color.Transparent,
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

        val pageScroll = rememberScrollState()
        val pageScope = rememberCoroutineScope()
        ProvideMinimalScroll(margin = 72.dp) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(pageScroll)
                .padding(top = 44.dp, bottom = 72.dp),
        ) {
            InfoBlock(
                details = state.details,
                state = state,
                interactive = !panelOpen && !actionsOpen && episodeMenu == null,
                playRequester = playRequester,
                onPlay = { viewModel.play() },
                onPlayFromStart = { viewModel.play(fromStart = true) },
                onOpenSources = {
                    viewModel.ensureSources()
                    panelOpen = true
                },
                onOpenActions = { actionsOpen = true },
                onTrailer = state.details.trailerKey?.let { first -> { onOpenTrailer(state.details.trailerKeys.ifEmpty { listOf(first) }) } },
                // Al volver a los botones desde abajo, la página sube del todo: si no, la sinopsis quedaba cortada.
                modifier = Modifier
                    .padding(start = 56.dp, end = 56.dp)
                    .onFocusChanged { if (it.hasFocus && pageScroll.value > 0) pageScope.launch { pageScroll.scrollToTopFirmly() } },
            )

            if (state.isSeries) {
                Spacer(Modifier.height(28.dp))
                SeasonsAndEpisodes(
                    state = state,
                    interactive = !panelOpen && !actionsOpen && episodeMenu == null,
                    onSeason = { viewModel.selectSeason(it) },
                    onEpisode = { viewModel.playEpisode(it) },
                    onEpisodeLongPress = { episodeMenu = it },
                    onEpisodeFocused = { focusedEpisode = it },
                )
            }

            val interactive = !panelOpen && !actionsOpen && episodeMenu == null
            // La colección enseña solo las otras películas de la saga: la que estás viendo ya está en la ficha (antes salía
            // también, marcada con una raya blanca debajo).
            val otherParts = state.collection?.parts.orEmpty().filter { it.id != item.id }
            state.collection?.takeIf { otherParts.isNotEmpty() }?.let { saga ->
                Spacer(Modifier.height(28.dp))
                SectionTitle(localizedStringResource(StringsR.string.details_collection, saga.name))
                PosterStrip(
                    items = otherParts,
                    onItem = { if (interactive) onOpenItem(it) },
                )
            }
            val people = if (state.showCast) state.details.directors + state.details.cast else emptyList()
            if (people.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                val shown = people.distinctBy { it.id }
                // Sin el número de personas al lado (a petición del dueño: no aporta nada).
                SectionTitle(localizedStringResource(StringsR.string.details_cast))
                PeopleRow(
                    people = shown,
                    enabled = interactive,
                    onPerson = { onOpenPerson(it.id) },
                    crewIds = state.details.directors.map { it.id }.toSet(),
                    crewLabel = localizedStringResource(
                        if (state.isSeries) StringsR.string.details_crew_creator else StringsR.string.details_crew_director,
                    ),
                )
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
            exit = fadeOut() + slideOutHorizontally { it / 3 },
            modifier = Modifier.zIndex(2f),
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
                autoPick = remember(state.sources, state.selectedEpisode, state.sourceExclusions, state.brokenSources, state.spanishOnly) {
                    viewModel.autoPlaySource()
                },
            )
        }
        if (actionsOpen) {
            val target = ratingTarget
            when {
                target != null -> RatingPickerDialog(
                    state = state,
                    target = target,
                    ratings = state.ratings,
                    onSave = { viewModel.setRating(target, it) },
                    onRetry = viewModel::loadRatings,
                    onDismiss = { ratingTarget = null },
                )
                else -> DetailsActions(
                    state = menuState,
                    onToggleSeasonWatched = {
                        viewModel.toggleSeasonWatched()
                        actionsOpen = false
                    },
                    onToggleMovieWatched = {
                        viewModel.toggleMovieWatched()
                        actionsOpen = false
                    },
                    onToggleEpisodeWatched = { episode ->
                        viewModel.toggleEpisodeWatched(episode)
                        actionsOpen = false
                    },
                    onClearProgress = { key ->
                        viewModel.clearProgress(key)
                        actionsOpen = false
                    },
                    onToggleMyList = {
                        viewModel.toggleMyList()
                        actionsOpen = false
                    },
                    onToggleFollowing = {
                        viewModel.toggleFollowing()
                        actionsOpen = false
                    },
                    onRate = {
                        ratingTarget = it
                        viewModel.loadRatings()
                    },
                    onRandomEpisode = {
                        actionsOpen = false
                        viewModel.playRandomEpisode()
                    },
                    downloads = downloadList,
                    onDownload = { episodes, quality ->
                        actionsOpen = false
                        viewModel.download(episodes, quality)
                    },
                    onDownloadAction = { d ->
                        actionsOpen = false
                        when {
                            d.isDone -> viewModel.deleteDownload(d.id)
                            d.isActive -> viewModel.pauseDownload(d.id)
                            else -> viewModel.resumeDownload(d.id)
                        }
                    },
                    onDismiss = { actionsOpen = false },
                )
            }
        }

        episodeMenu?.let { episode ->
            val episodeDownload = downloadList.firstOrNull {
                it.id == WatchProgress.episodeKey(state.details.item.id, episode.season, episode.number)
            }
            EpisodeActions(
                state = state,
                episode = episode,
                download = episodeDownload,
                onDownload = {
                    episodeMenu = null
                    if (episodeDownload?.isDone == true) viewModel.deleteDownload(episodeDownload.id) else viewModel.download(listOf(episode))
                },
                onPlay = {
                    episodeMenu = null
                    viewModel.playEpisode(episode)
                },
                onToggleWatched = {
                    viewModel.toggleEpisodeWatched(episode)
                    episodeMenu = null
                },
                onDismiss = { episodeMenu = null },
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

@Composable
private fun InfoBlock(
    details: CatalogDetails,
    state: DetailsUiState.Content,
    interactive: Boolean,
    playRequester: FocusRequester,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenActions: () -> Unit,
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
                // Antes, hasta 110 × 420 dp: se veía demasiado grande.
                modifier = Modifier.heightIn(max = 80.dp).widthIn(max = 320.dp),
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
        Spacer(Modifier.height(14.dp))

        MetaRow(details, state)
        // Sin «Creada por» / «Dirigida por» (a petición del dueño): está en «Reparto y equipo».
        details.nextEpisode?.let { next ->
            val nextCode = next.localizedCode()
            val release = remember(next, nextCode) {
                listOf(nextCode, next.title, formatEpisodeDate(next.airDate, includeYear = true))
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = localizedStringResource(StringsR.string.details_coming_soon, release),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        Synopsis(
            title = item.title,
            text = item.overview.ifBlank { details.tagline.orEmpty() },
            enabled = interactive,
            buttonsRequester = playRequester,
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
                )
            }
        }
        state.mainProgress?.takeIf { it.isResumable }?.let { p ->
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WatchBar(fraction = p.fraction, modifier = Modifier.width(240.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = buildString {
                        state.selectedEpisode?.takeIf { state.isSeries }?.let { append(it.localizedCode()).append(" · ") }
                        val left = formatRuntime(((p.remainingMs + 59_999) / 60_000).toInt())
                        append(localizedStringResource(StringsR.string.details_remaining, left))
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SourcesStatus(state)
    }
}

/**
 * Sinopsis de la ficha: siempre [SYNOPSIS_LINES] líneas como mucho, así todas las fichas tienen la misma forma. Si no
 * cabe, acaba en «…» y coge el cursor (▲ desde los botones): con OK se abre entera en una ventana que baja con ▼ si es
 * muy larga (antes se desplegaba en su sitio y el final quedaba fuera de la pantalla, sin forma de verlo). ▼ o Atrás
 * vuelven a los botones. Si cabe, no coge el cursor y ▲ funciona como siempre.
 */
@Composable
private fun Synopsis(title: String, text: String, enabled: Boolean, buttonsRequester: FocusRequester) {
    var focused by remember { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    val veil = FocusStyle.Fill
    Text(
        text = text,
        color = if (focused) FocusStyle.Content else Color.White.copy(alpha = 0.9f),
        style = MaterialTheme.typography.bodyLarge,
        maxLines = SYNOPSIS_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { overflows = it.hasVisualOverflow },
        modifier = Modifier
            .drawBehind {
                if (focused) {
                    // Velo por fuera del texto, para que el texto no se mueva.
                    val left = 16.dp.toPx()
                    val vertical = 8.dp.toPx()
                    drawRoundRect(
                        veil,
                        topLeft = androidx.compose.ui.geometry.Offset(-left, -vertical),
                        size = androidx.compose.ui.geometry.Size(size.width + left + 12.dp.toPx(), size.height + 2 * vertical),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                    )
                }
            }
            .onBackKey(enabled = focused) { runCatching { buttonsRequester.requestFocus() } }
            .focusProperties {
                canFocus = overflows && enabled
                down = buttonsRequester
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable { open = true },
    )
    if (open) FullSynopsis(title = title, text = text, onDismiss = { open = false })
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
    onToggleFollowing: () -> Unit,
    onRate: (TraktRatingTarget) -> Unit,
    onRandomEpisode: () -> Unit,
    downloads: List<Download>,
    onDownload: (List<Episode>, DownloadQuality) -> Unit,
    onDownloadAction: (Download) -> Unit,
    onDismiss: () -> Unit,
) {
    var downloadMenu by remember { mutableStateOf(false) }
    MoreSidePanel(
        onBack = { if (downloadMenu) downloadMenu = false else onDismiss() },
    ) {
        if (downloadMenu) {
            DownloadOptions(state = state, downloads = downloads, onDownload = onDownload)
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
        fun first(): Modifier = if (!firstAssigned) { firstAssigned = true; Modifier.focusRequester(requester) } else Modifier

        if (state.isSeries) {
            if (episode != null) {
                MoreSectionHeader(localizedStringResource(StringsR.string.details_more_episode, episode.localizedCode()))
                val watched = state.progressOf(episode)?.isWatched == true
                MoreRow(
                    text = episodeWatchedLabel(episode, watched),
                    icon = if (watched) AppIcons.Check else LineIcons.Eye,
                    highlighted = watched,
                    onClick = { onToggleEpisodeWatched(episode) },
                    modifier = first(),
                )
                // A medias: se puede volver a empezar sin rastro (sale también de «Seguir viendo»).
                if (state.progressOf(episode)?.isResumable == true) {
                    MoreRow(localizedStringResource(StringsR.string.details_clear_progress), LineIcons.Close, { onClearProgress(key) })
                }
                // La descarga de ESTE episodio siempre va aquí: descargarlo, o pausar/borrar si ya está. Varios episodios
                // o la temporada van en la sección de la serie ("Descargar varios…").
                if (download == null || download.status == DownloadStatus.FAILED) {
                    MoreRow(
                        text = localizedStringResource(StringsR.string.downloads_download_episode),
                        icon = LineIcons.Download,
                        detail = download?.error,
                        onClick = { onDownload(listOf(episode), DownloadQuality.BEST) },
                    )
                } else {
                    DownloadMoreRow(download, onOpenOptions = { downloadMenu = true }, onDownloadAction = onDownloadAction)
                }
                val target = TraktRatingTarget.Episode(item.id, episode.season, episode.number)
                MoreRow(
                    text = ratingTargetLabel(state, target) + ratingSuffix(ratings?.episodeRating),
                    icon = LineIcons.Star,
                    onClick = { onRate(target) },
                )
            }
            MoreSectionHeader(localizedStringResource(StringsR.string.details_more_series))
            seasonWatchedLabel(state)?.let { label ->
                val all = seasonAllWatched(state)
                MoreRow(label, if (all) AppIcons.Check else LineIcons.Eye, onToggleSeasonWatched, highlighted = all, modifier = first())
            }
            MoreRow(
                text = if (state.inMyList) localizedStringResource(StringsR.string.details_in_my_list) else localizedStringResource(StringsR.string.details_my_list),
                icon = if (state.inMyList) AppIcons.Check else AppIcons.Add,
                highlighted = state.inMyList,
                onClick = onToggleMyList,
                modifier = first(),
            )
            MoreRow(
                text = if (state.following) localizedStringResource(StringsR.string.details_following) else localizedStringResource(StringsR.string.details_follow),
                icon = if (state.following) AppIcons.Check else LineIcons.Bookmark,
                highlighted = state.following,
                onClick = onToggleFollowing,
            )
            MoreRow(
                text = localizedStringResource(StringsR.string.downloads_download_several),
                icon = LineIcons.Download,
                detail = localizedStringResource(StringsR.string.downloads_options_hint),
                onClick = { downloadMenu = true },
            )
            val show = TraktRatingTarget.Show(item.id)
            MoreRow(ratingTargetLabel(state, show) + ratingSuffix(ratings?.overallRating), LineIcons.Star, { onRate(show) })
            if (state.details.seasons.isNotEmpty()) {
                MoreRow(localizedStringResource(StringsR.string.details_random_episode), AppIcons.Bolt, onRandomEpisode)
            }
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
            MoreRow(
                text = if (state.inMyList) localizedStringResource(StringsR.string.details_in_my_list) else localizedStringResource(StringsR.string.details_my_list),
                icon = if (state.inMyList) AppIcons.Check else AppIcons.Add,
                highlighted = state.inMyList,
                onClick = onToggleMyList,
            )
            DownloadMoreRow(download, onOpenOptions = { downloadMenu = true }, onDownloadAction = onDownloadAction)
            val movie = TraktRatingTarget.Movie(item.id)
            MoreRow(ratingTargetLabel(state, movie) + ratingSuffix(ratings?.overallRating), LineIcons.Star, { onRate(movie) })
        }
    }
}

/** Fila de descarga del episodio/película: según el estado, descargar (con opciones), pausar, reanudar o borrar. */
@Composable
private fun DownloadMoreRow(download: Download?, onOpenOptions: () -> Unit, onDownloadAction: (Download) -> Unit) {
    when {
        download == null || download.status == DownloadStatus.FAILED -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_download_options),
            icon = LineIcons.Download,
            detail = download?.error,
            onClick = onOpenOptions,
        )
        download.isDone -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_delete),
            icon = LineIcons.Delete,
            detail = localizedStringResource(StringsR.string.downloads_downloaded),
            onClick = { onDownloadAction(download) },
        )
        download.isActive -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_pause),
            icon = AppIcons.Pause,
            detail = localizedStringResource(StringsR.string.downloads_downloading, (download.progress * 100).toInt()),
            progress = download.progress,
            onClick = { onDownloadAction(download) },
        )
        else -> MoreRow(
            text = localizedStringResource(StringsR.string.downloads_resume),
            icon = LineIcons.Download,
            detail = localizedStringResource(StringsR.string.downloads_paused),
            progress = download.progress,
            onClick = { onDownloadAction(download) },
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
    MoreSectionHeader(localizedStringResource(StringsR.string.downloads_download_options))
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
        detail = localizedStringResource(StringsR.string.downloads_quality_hint),
        onClick = { quality = DownloadQuality.entries[(quality.ordinal + 1) % DownloadQuality.entries.size] },
        onShift = { d -> quality = DownloadQuality.entries[((quality.ordinal + d) % 3 + 3) % 3] },
        modifier = first(),
    )
}

private const val NEXT_EPISODES = 5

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
            .background(Color.Black.copy(alpha = 0.55f))
            .onBackKey(enabled = true, onBack = onBack),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(MorePanelWidth)
                .background(AppColors.BackgroundRaised.copy(alpha = 0.97f)),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 36.dp, horizontal = 20.dp),
            ) {
                content()
            }
        }
    }
}

private val MorePanelWidth = 320.dp

@Composable
private fun MoreSectionHeader(text: String) {
    Text(
        text.uppercase(java.util.Locale.getDefault()),
        color = AppColors.TextTertiary,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
        modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun MoreRow(
    text: String,
    icon: ImageVector?,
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
        modifier = modifier
            .fillMaxWidth()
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
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        focused -> FocusStyle.Fill
                        highlighted -> AppColors.Accent.copy(alpha = 0.25f)
                        else -> Color.White.copy(alpha = 0.08f)
                    },
                ),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = if (highlighted && !focused) Color.White else fg, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    }
}


/**
 * Long-press on an episode card opens this modal instead of silently toggling the watched flag: the
 * gesture had no feedback, so an accidental hold could mark or unmark an episode with no way to tell.
 */
@Composable
private fun EpisodeActions(
    state: DetailsUiState.Content,
    episode: Episode,
    download: Download?,
    onDownload: () -> Unit,
    onPlay: () -> Unit,
    onToggleWatched: () -> Unit,
    onDismiss: () -> Unit,
) {
    val watched = state.progressOf(episode)?.isWatched == true
    ActionMenuDialog(
        title = listOf(episode.localizedCode(), episode.title).filter { it.isNotBlank() }.joinToString(" · "),
        onDismiss = onDismiss,
        scrimAlpha = 0.88f,
        consumeOpeningKeyRelease = true,
        actions = listOf(
            ActionMenuItem(localizedStringResource(StringsR.string.details_episode_play), AppIcons.Play, onPlay),
            ActionMenuItem(
                localizedStringResource(
                    when {
                        download?.isDone == true -> StringsR.string.downloads_delete
                        download?.isActive == true -> StringsR.string.downloads_already_running
                        else -> StringsR.string.downloads_download_episode
                    },
                ),
                if (download?.isDone == true) LineIcons.Delete else LineIcons.Download,
                onDownload,
            ),
            ActionMenuItem(
                text = localizedStringResource(
                    if (episodeMenuTogglesToWatched(state, episode)) {
                        StringsR.string.details_episode_mark_watched
                    } else {
                        StringsR.string.details_episode_mark_unwatched
                    },
                ),
                icon = if (watched) AppIcons.Check else LineIcons.Eye,
                onClick = onToggleWatched,
            ),
            ActionMenuItem(localizedStringResource(StringsR.string.settings_close), LineIcons.Close, onDismiss),
        ),
    )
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
            .clip(AppShapes.Control)
            .background(if (focused) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .border(if (focused) FocusStyle.Border else 1.dp, if (focused) FocusStyle.Frame else Color.Transparent, AppShapes.Control)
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
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
private fun MetaRow(details: CatalogDetails, state: DetailsUiState.Content) {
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
        item.rating?.takeIf { it > 0f }?.let {
            Icon(AppIcons.Star, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                // Nota con un decimal y coma («8,3»), como en el Inicio; antes, «83 % valoración».
                text = String.format(Lang.locale, "%.1f", it),
                color = AppColors.Accent,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
            if (facts.isNotEmpty()) MetaDot()
        }
        facts.forEachIndexed { index, fact ->
            if (index > 0) MetaDot()
            Text(fact, color = AppColors.TextSecondary, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
        (state.sources as? SourcesState.Ready)?.sources?.firstOrNull {
            !state.sourceExclusions.excludes(it) && (!state.spanishOnly || it.advertisesSpanishAudio)
        }?.let { best ->
            Row(Modifier.align(Alignment.CenterVertically)) {
                Spacer(Modifier.width(16.dp))
                SourceMediaBadges(best)
            }
        }
    }
}

@Composable
private fun MetaDot() {
    Text("  ·  ", color = AppColors.TextTertiary, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun SourcesStatus(state: DetailsUiState.Content) {
    state.message?.let {
        Text(it, color = Grey, style = MaterialTheme.typography.bodyMedium)
        return
    }
    when (val s = state.sources) {
        SourcesState.Idle -> Unit
        SourcesState.Loading -> Text(localizedStringResource(StringsR.string.details_finding_sources), color = Grey, style = MaterialTheme.typography.bodyMedium)
        is SourcesState.Error -> Text(s.message, color = Grey, style = MaterialTheme.typography.bodyMedium)
        is SourcesState.Ready -> {
            val sources = state.sourceExclusions.filter(s.sources)
                .filter { !state.spanishOnly || it.advertisesSpanishAudio }
                .distinctBy { it.infoHash.lowercase() }
            val scope = state.selectedEpisode?.takeIf { state.isSeries }?.let { localizedStringResource(StringsR.string.details_for_episode, it.localizedCode()) }.orEmpty()
            when {
                sources.isEmpty() && s.pending.isNotEmpty() -> Text(localizedStringResource(StringsR.string.details_finding_sources), color = Grey, style = MaterialTheme.typography.bodyMedium)
                sources.isEmpty() && state.spanishOnly -> Text(localizedStringResource(StringsR.string.details_no_spanish_sources_available_for_this_profile), color = Grey, style = MaterialTheme.typography.bodyMedium)
                sources.isEmpty() && s.sources.isNotEmpty() && !state.sourceExclusions.isEmpty ->
                    Text(localizedStringResource(StringsR.string.details_no_sources_match_exclusions), color = Grey, style = MaterialTheme.typography.bodyMedium)
                sources.isEmpty() -> Text(localizedStringResource(StringsR.string.details_no_sources_for, scope), color = Grey, style = MaterialTheme.typography.bodyMedium)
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
                        style = MaterialTheme.typography.bodyMedium,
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
                    style = MaterialTheme.typography.bodyMedium,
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
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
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
    // llevaba velo verde siempre y se veían dos verdes a la vez.
    val bg = if (focused) FocusStyle.Fill else Color.White.copy(alpha = 0.08f)
    Text(
        text = label,
        color = when {
            focused -> FocusStyle.Content
            selected && !rowFocused -> FocusStyle.Content
            else -> AppColors.TextSecondary
        },
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .then(if (!focused) Modifier.border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(20.dp)) else Modifier)
            .tvClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    )
}

@Composable
private fun EpisodeCard(
    episode: Episode,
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
    Column(
        modifier
            .width(200.dp)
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
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val today = remember { NewEpisodes.dateWindow(System.currentTimeMillis()).second }
        val releaseDate = remember(episode.airDate, today, Lang.current) {
            formatEpisodeDate(upcomingEpisodeDate(episode.airDate, today), includeYear = true)
        }
        val remainingMinutes = progress?.takeIf { it.isResumable }?.let { ((it.remainingMs + 59_999) / 60_000).toInt() }
        val remainingLabel = remainingMinutes?.let {
            localizedStringResource(StringsR.string.details_remaining, formatRuntime(it))
        }
        val metadata = remember(remainingLabel, episode.runtimeMinutes, releaseDate) {
            listOfNotNull(
                remainingLabel ?: episode.runtimeMinutes?.let { "$it min" },
                releaseDate.ifBlank { null },
            ).joinToString(" · ")
        }
        if (metadata.isNotEmpty()) {
            Text(metadata, color = Grey, style = MaterialTheme.typography.bodySmall)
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
            // Mismo orden que "Reproducir" (el que ya trae la lista): nada de reordenar aquí.
            section to byProvider[section].orEmpty()
                .filter { !spanishOnly || it.advertisesSpanishAudio }
        }
    }
    var open by remember { mutableStateOf(emptySet<String>()) }
    var autoOpened by remember { mutableStateOf(false) }
    LaunchedEffect(groups) {
        if (!autoOpened) groups.firstOrNull { it.second.isNotEmpty() }?.let { open = setOf(it.first); autoOpened = true }
    }
    LaunchedEffect(sources.isNotEmpty()) {
        if (sources.isNotEmpty()) {
            withFrameNanos { }
            runCatching { firstRequester.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(520.dp)
                .background(AppColors.BackgroundRaised.copy(alpha = 0.95f))
                .padding(top = 32.dp, start = 24.dp, end = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = localizedStringResource(StringsR.string.details_choose_a_source),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                SpanishOnlyChip(enabled = spanishOnly, onClick = onToggleSpanishOnly)
            }
            state.selectedEpisode?.takeIf { state.isSeries }?.let {
                Text("${it.localizedCode()} · ${it.title}", color = Grey, style = MaterialTheme.typography.bodyMedium)
            }
            if (state.sources is SourcesState.Ready) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = localizedStringResource(StringsR.string.details_hold_ok_to_mark_source_broken),
                    color = Grey.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = localizedStringResource(
                            StringsR.string.details_sources_filtered_count,
                            sources.count { !spanishOnly || it.advertisesSpanishAudio },
                            allSources.size,
                        ),
                        color = Grey,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (!state.sourceExclusions.isEmpty) {
                        ShowAllChip(showAll = showAll, onClick = { showAll = !showAll })
                    }
                }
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
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        val pick = autoPick?.takeIf { p -> sources.any { it.id == p.id } }
                        if (pick != null) {
                            item(key = "auto") {
                                Column {
                                    Text(
                                        localizedStringResource(StringsR.string.details_plays_on_play),
                                        color = AppColors.Accent,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                                    )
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
                                    onClick = { if (list.isNotEmpty()) open = if (name in open) open - name else open + name },
                                    modifier = if (index == 0 && pick == null) Modifier.focusRequester(firstRequester) else Modifier,
                                )
                            }
                            if (name in open) {
                                items(list, key = { it.id }) { source ->
                                    SourceRow(
                                        source = source,
                                        blocked = isBlocked(source),
                                        onClick = { onPick(source) },
                                        onLongClick = { brokenCandidate = source },
                                    )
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
private fun SpanishOnlyChip(enabled: Boolean, onClick: () -> Unit) {
    SourcePanelChip(
        text = if (enabled) "✓ " + localizedStringResource(StringsR.string.details_spanish_only) else localizedStringResource(StringsR.string.details_spanish_only),
        highlighted = enabled,
        onClick = onClick,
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
private fun SourcePanelChip(text: String, highlighted: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text = text,
        color = if (focused) FocusStyle.Content else Color.White,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier
            .background(
                when {
                    focused -> FocusStyle.Fill
                    highlighted -> Color.White.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
                RoundedCornerShape(50),
            )
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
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
            .background(if (focused) FocusStyle.Fill else Color.White.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(name, color = color, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        val secondary = if (focused) FocusStyle.Content.copy(alpha = 0.8f) else Grey
        Text(
            note ?: localizedStringResource(StringsR.string.details_source_count, count),
            color = secondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (note == null && cached > 0) {
            // Same bolt icon and colour as the cached source rows, instead of a yellow emoji.
            Text("  ·  ", color = secondary, style = MaterialTheme.typography.bodyMedium)
            Icon(
                AppIcons.Bolt,
                contentDescription = localizedStringResource(StringsR.string.details_cached),
                tint = if (focused) CachedFocused else AppColors.Accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text(cached.toString(), color = secondary, style = MaterialTheme.typography.bodyMedium)
        }
        if (note == null) {
            Spacer(Modifier.width(10.dp))
            Icon(
                if (expanded) AppIcons.ExpandMore else AppIcons.ChevronRight,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp),
            )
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) FocusStyle.Fill else Color.White.copy(alpha = 0.06f))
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
            // Primera línea: lo que decide la elección. Etiquetas (calidad, HDR, códec, audio), tamaño e idiomas.
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceMediaBadges(source)
                Spacer(Modifier.width(10.dp))
                if (source.sizeBytes > 0) {
                    Text(
                        formatSize(source.sizeBytes),
                        color = fg,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = buildString {
                        if (source.languages.isNotEmpty()) append(compactLanguages(source.languages).replace("/", " · "))
                        if (blocked) {
                            if (isNotEmpty()) append("  ·  ")
                            append(localizedStringResource(StringsR.string.details_blocked_by_real_debrid))
                        }
                    },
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
            Spacer(Modifier.height(4.dp))
            // Segunda línea, misma altura siempre: semillas (o el proveedor); el nombre del archivo solo con foco,
            // desplazándose en vez de cortarse.
            val detail = when {
                focused -> source.seeders?.let { "$it seeds · ${source.title}" } ?: source.title
                source.seeders != null -> "${source.seeders} seeds"
                source.provider.isNotBlank() -> source.provider
                else -> source.title
            }
            Text(
                text = detail,
                color = sub,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = if (focused) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = if (focused) {
                    Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 700, repeatDelayMillis = 1500)
                } else {
                    Modifier
                },
            )
        }
    }
}

/** «En caché»: la fuente está ya en el servicio debrid y empieza al momento. Estado = color del tema. */
@Composable
private fun CachedPill() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(AppColors.Accent, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Icon(AppIcons.Bolt, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(
            localizedStringResource(StringsR.string.details_cached),
            color = AppColors.OnAccent,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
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

private fun formatSize(bytes: Long): String {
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

package com.shieldstream.tv.home

import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import com.shieldstream.tv.ui.theme.AppColors
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import com.shieldstream.tv.domain.EpisodeTarget
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.ContinueInfo
import com.shieldstream.tv.model.Episode
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.Profile
import androidx.hilt.navigation.compose.hiltViewModel
import com.shieldstream.tv.ui.component.TopBar
import com.shieldstream.tv.ui.component.TopTab
import com.shieldstream.tv.ui.component.downloadIndicatorState
import com.shieldstream.tv.ui.component.onBackKey

@Composable
fun MainScreen(
    onExit: () -> Unit,
    onOpenItem: (CatalogItem) -> Unit,
    onContinue: (CatalogItem, ContinueInfo) -> Unit,
    onResume: (CatalogItem, ContinueInfo) -> Unit,
    onOpenNewEpisode: (CatalogItem, Episode) -> Unit,
    onUpNext: (CatalogItem, Episode) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    profileInitial: String? = null,
    profileAvatar: Int = 0,
    profileImage: String? = null,
    onSwitchProfile: () -> Unit = {},
    /** Perfiles para el desplegable del perfil del menú de arriba. */
    profiles: List<Profile> = emptyList(),
    activeProfileId: String? = null,
    onPickProfile: (Profile) -> Unit = {},
    /** Ajustes en el desplegable del perfil (no en los perfiles infantiles). */
    showSettings: Boolean = true,
) {
    var tab by rememberSaveable { mutableStateOf(TopTab.HOME) }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    // Al entrar en la app (o con otro perfil), el cursor empieza en «Inicio», en el menú de arriba. Se guarda: al volver
    // de una película o serie no se repite y el cursor vuelve a donde estaba.
    var focusMenuAfterSwitch by rememberSaveable { mutableStateOf(true) }
    // Como en Pepino IPTV: con el cursor un momento sobre una pestaña, la pantalla cambia sola (sin OK) y el cursor
    // sigue en el menú. La pausa evita cargar Series o Películas al pasar de largo por ellas.
    var hoveredTab by remember { mutableStateOf<TopTab?>(null) }
    // Buscar abierto así no lleva el cursor al teclado; OK sobre «Buscar» sí.
    var searchOpenedByHover by remember { mutableStateOf(false) }
    var searchFocusTick by remember { mutableIntStateOf(0) }
    val topBarRequester = remember { FocusRequester() }
    // Al cambiar de pestaña con el cursor en el menú, la pantalla se rehace y la pestaña con el cursor desaparece un
    // momento: sin esto, el cursor caía en lo primero de arriba a la izquierda (se veía un destello) hasta volver a la
    // pestaña. Mientras tanto se queda «aparcado» en el fondo, que no se ve.
    var parkFocus by remember { mutableStateOf(false) }
    val parkRequester = remember { FocusRequester() }
    fun switchTabKeepingMenu(next: TopTab) {
        focusMenuAfterSwitch = true
        tab = next
        parkFocus = true
        runCatching { parkRequester.requestFocus() }
    }
    LaunchedEffect(parkFocus) {
        if (parkFocus) {
            // Por si la pantalla nueva no devuelve el cursor al menú (p. ej., un error al cargar).
            repeat(PARK_MAX_FRAMES) { withFrameNanos { } }
            if (parkFocus) {
                parkFocus = false
                runCatching { topBarRequester.requestFocus() }
            }
        }
    }
    LaunchedEffect(hoveredTab) {
        val hovered = hoveredTab ?: return@LaunchedEffect
        delay(TAB_HOVER_MS)
        if (hovered != tab) {
            searchOpenedByHover = hovered == TopTab.SEARCH
            switchTabKeepingMenu(hovered)
        }
    }
    var topBarFocused by remember { mutableStateOf(false) }
    var showExitConfirmation by remember { mutableStateOf(false) }
    val filter = when (tab) {
        TopTab.TV -> HomeFilter.TV
        TopTab.MOVIES -> HomeFilter.MOVIES
        else -> HomeFilter.ALL
    }
    val episodeCenter: EpisodeCenterViewModel = hiltViewModel()
    val downloadsViewModel: DownloadsViewModel = hiltViewModel()
    val downloadList by downloadsViewModel.downloads.collectAsState()
    val episodeState by episodeCenter.uiState.collectAsState()
    LaunchedEffect(tab) { if (tab == TopTab.EPISODES) episodeCenter.activate() }
    val focusTopBar: () -> Unit = { runCatching { topBarRequester.requestFocus() } }
    val topBar: @Composable (Modifier) -> Unit = { modifier ->
        TopBar(
            selected = tab,
            onSelect = { selected ->
                if (selected != tab) {
                    searchOpenedByHover = false
                    if (selected != TopTab.SEARCH && selected != TopTab.MY_LIST && selected != TopTab.EPISODES) {
                        switchTabKeepingMenu(selected)
                    } else {
                        focusMenuAfterSwitch = false
                        tab = selected
                    }
                } else if (selected == TopTab.SEARCH) {
                    // Buscar ya abierto (al pasar el cursor): OK lleva el cursor al teclado.
                    searchFocusTick++
                }
            },
            onFocusTab = { hoveredTab = it },
            // Al cambiar de pantalla desde el menú, la barra se rehace y el cursor tarda unas décimas en volver: el
            // globo se queda en la pestaña mientras tanto (antes desaparecía y volvía, un parpadeo).
            holdSelectedFocus = parkFocus || focusMenuAfterSwitch,
            onSettings = onOpenSettings,
            selectedRequester = topBarRequester,
            newEpisodeCount = (episodeState as? EpisodeCenterUiState.Content)?.newEpisodeCount ?: 0,
            modifier = modifier.onFocusChanged { topBarFocused = it.hasFocus },
            profileInitial = profileInitial,
            profileAvatar = profileAvatar,
            profileImage = profileImage,
            onProfile = onSwitchProfile,
            profiles = profiles,
            activeProfileId = activeProfileId,
            onPickProfile = onPickProfile,
            onExitApp = onExit,
            showSettings = showSettings,
            downloads = downloadIndicatorState(downloadList),
            onDownloads = onOpenDownloads,
        )
    }

    BackHandler(enabled = showExitConfirmation || shouldRequestExit(category != null, topBarFocused)) {
        // Desde Series, Películas, Mi lista o Buscar, Atrás vuelve primero a Inicio; solo allí pregunta si salir.
        if (backReturnsHome(tab, showExitConfirmation)) {
            searchOpenedByHover = false
            switchTabKeepingMenu(TopTab.HOME)
        } else {
            showExitConfirmation = !showExitConfirmation
        }
    }

    val saveable = rememberSaveableStateHolder()
    // Cada entrada en una pestaña reinicia su ruleta (Películas cae siempre en «Estrenos 2026»); volver de una
    // categoría, de un apartado o de la ficha no cuenta, porque la pestaña es la misma.
    var visitedTab by rememberSaveable { mutableStateOf(tab.name) }
    var tabVisit by rememberSaveable { mutableIntStateOf(0) }
    if (visitedTab != tab.name) {
        visitedTab = tab.name
        tabVisit++
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .focusRequester(parkRequester)
            .onFocusChanged { if (it.hasFocus && !it.isFocused) parkFocus = false }
            .focusProperties { canFocus = parkFocus }
            .focusTarget(),
    ) {
        val openCategory = category
        when {
            openCategory != null -> CategoryScreen(
                category = openCategory,
                filter = filter,
                onItemClick = onOpenItem,
                onBack = { category = null },
            )
            tab == TopTab.SEARCH || tab == TopTab.MY_LIST || tab == TopTab.EPISODES -> {
                Column(Modifier.fillMaxSize().onBackKey(enabled = !topBarFocused) { focusTopBar() }) {
                    topBar(Modifier)
                    // Abierta al pasar el cursor: el cursor vuelve a la pestaña (la barra se dibuja de nuevo).
                    LaunchedEffect(tab) {
                        if (focusMenuAfterSwitch) {
                            withFrameNanos { }
                            focusTopBar()
                            focusMenuAfterSwitch = false
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        when (tab) {
                            TopTab.SEARCH -> SearchScreen(
                                onItemClick = onOpenItem,
                                focusOnOpen = !searchOpenedByHover,
                                focusTick = searchFocusTick,
                            )
                            TopTab.EPISODES -> EpisodeCenterScreen(onOpenEpisode = onOpenNewEpisode, viewModel = episodeCenter)
                            else -> saveable.SaveableStateProvider("tab_${tab.name}") { MyListScreen(onItemClick = onOpenItem) }
                        }
                    }
                }
            }
            else -> saveable.SaveableStateProvider("tab_${tab.name}") {
                androidx.compose.runtime.CompositionLocalProvider(LocalTabVisit provides tabVisit) {
                HomeScreen(
                    filter = filter,
                    onItemClick = onOpenItem,
                    onContinueClick = onContinue,
                    onResume = onResume,
                    onNewEpisodeClick = onOpenNewEpisode,
                    onUpNextClick = onUpNext,
                    onOpenCategory = { category = it },
                    onContentReady = episodeCenter::activate,
                    topBar = topBar,
                    topBarRequester = topBarRequester,
                    focusTopBar = focusTopBar,
                    preferTopBarFocus = focusMenuAfterSwitch,
                    onTopBarFocusConsumed = { focusMenuAfterSwitch = false },
                )
                }
            }
        }
        if (showExitConfirmation) {
            ExitConfirmationDialog(
                onDismiss = { showExitConfirmation = false },
                onExit = onExit,
            )
        }
    }
}

/** Tiempo con el cursor sobre una pestaña del menú antes de que la pantalla cambie sola. */
private const val TAB_HOVER_MS = 450L

/** Fotogramas como mucho con el cursor aparcado al cambiar de pestaña antes de devolverlo al menú. */
private const val PARK_MAX_FRAMES = 6

internal fun shouldRequestExit(categoryOpen: Boolean, topBarFocused: Boolean): Boolean = !categoryOpen && topBarFocused

/** Atrás en el menú fuera de Inicio lleva a Inicio en vez de preguntar si salir. */
internal fun backReturnsHome(tab: TopTab, exitDialogShown: Boolean): Boolean = !exitDialogShown && tab != TopTab.HOME

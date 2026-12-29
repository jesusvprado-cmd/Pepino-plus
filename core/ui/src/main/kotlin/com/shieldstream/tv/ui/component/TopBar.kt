package com.shieldstream.tv.ui.component

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.AppShapes
import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import kotlinx.coroutines.flow.collectLatest
import com.shieldstream.tv.strings.R as StringsR

enum class TopTab {
    SEARCH,
    HOME,
    EPISODES,
    TV,
    MOVIES,
    MY_LIST,
}

@get:StringRes
private val TopTab.labelResource: Int
    get() = when (this) {
        TopTab.SEARCH -> StringsR.string.common_search
        TopTab.HOME -> StringsR.string.common_home
        TopTab.EPISODES -> StringsR.string.common_episodes
        TopTab.TV -> StringsR.string.common_tv_shows
        TopTab.MOVIES -> StringsR.string.common_movies
        TopTab.MY_LIST -> StringsR.string.common_my_list
    }

/**
 * Adónde va ▼ desde las pestañas. Hace falta cuando la pantalla sube por detrás del menú (la portada del Inicio): su
 * borde de arriba coincide con el del menú y la búsqueda por posición no la ve «debajo» (saltaba a las categorías).
 */
val LocalTopBarDown = staticCompositionLocalOf<FocusRequester?> { null }

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun TopBar(
    selected: TopTab,
    onSelect: (TopTab) -> Unit,
    onSettings: () -> Unit,
    selectedRequester: FocusRequester,
    modifier: Modifier = Modifier,
    profileInitial: String? = null,
    profileAvatar: Int = 0,
    profileImage: String? = null,
    /** Abre «¿Quién está viendo?». */
    onProfile: () -> Unit = {},
    newEpisodeCount: Int = 0,
    /** Indicador de descargas arriba a la derecha (solo si hay alguna en marcha); al pulsarlo abre Descargas. */
    downloads: DownloadIndicatorState? = null,
    onDownloads: () -> Unit = {},
    /** Pestaña que tiene el cursor (null si el cursor sale del menú): la pantalla cambia sola tras una pausa. */
    onFocusTab: (TopTab?) -> Unit = {},
    /**
     * El cursor va a volver a la pestaña abierta (se está cambiando de pantalla): mientras tanto lleva el globo, para que
     * no parpadee al rehacerse la barra.
     */
    holdSelectedFocus: Boolean = false,
    /** Perfiles de la app, para el desplegable del perfil. */
    profiles: List<Profile> = emptyList(),
    activeProfileId: String? = null,
    /** Cambiar directamente a otro perfil desde el desplegable (quien llama pide el PIN si lo tiene). */
    onPickProfile: (Profile) -> Unit = {},
    /** Con él, el perfil abre un desplegable como el de Netflix (perfiles, Ajustes y Salir); sin él, OK abre el selector. */
    onExitApp: (() -> Unit)? = null,
    /** «Ajustes» en el desplegable (no se ofrece en los perfiles infantiles). */
    showSettings: Boolean = true,
) {
    // El desplegable del perfil se abre con ◀ desde la primera pestaña (sin OK). El perfil en sí no coge el cursor:
    // al cambiar de pestaña, mientras se rehace la pantalla, el cursor caía un instante en él (arriba a la izquierda)
    // y el desplegable asomaba.
    val profileMenuEnabled = profileInitial != null && onExitApp != null
    var profileMenuOpen by remember { mutableStateOf(false) }
    val firstMenuEntry = remember { FocusRequester() }
    Box(
        modifier
            // Por encima de lo de debajo: el desplegable del perfil cae sobre la portada.
            .zIndex(1f)
            .fillMaxWidth()
            .height(64.dp),
    ) {
        // Arriba a la izquierda, el perfil que se está usando.
        if (profileInitial != null) {
            ProfileSection(
                initial = profileInitial,
                avatar = profileAvatar,
                image = profileImage,
                onProfile = onProfile,
                profiles = profiles,
                activeProfileId = activeProfileId,
                onPickProfile = onPickProfile,
                onSettings = onSettings,
                showSettings = showSettings,
                onExitApp = onExitApp,
                menuOpen = profileMenuOpen,
                firstEntry = firstMenuEntry,
                onMenuClosed = { profileMenuOpen = false },
                closeRequester = selectedRequester,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 32.dp),
            )
        }
        // Con el cursor en el menú, solo la pestaña con el cursor va en verde (como en Pepino IPTV); si estás abajo,
        // la pestaña abierta.
        var menuFocused by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                // Al subir desde la pantalla, el cursor cae en la pestaña abierta y no en la más cercana: desde los
                // filtros de Mi lista caía en «Inicio» y, al rato, la pantalla cambiaba sola.
                .focusProperties { enter = { if (selected in TopBarTabs) selectedRequester else FocusRequester.Default } }
                .focusGroup()
                .onFocusChanged {
                    menuFocused = it.hasFocus
                    if (!it.hasFocus) onFocusTab(null)
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pepino+: sin la pestaña «Episodios» (los nuevos episodios siguen en su fila del Inicio), y la lupa al
            // final: así, al ir hacia el perfil no se pasa por Buscar (se abría sola, con su teclado, al pasar).
            val tabsDown = LocalTopBarDown.current
            TopBarTabs.forEach { tab ->
                TopBarItem(
                    icon = if (tab == TopTab.SEARCH) AppIcons.Search else null,
                    label = if (tab == TopTab.SEARCH) null else localizedStringResource(tab.labelResource),
                    selected = tab == selected,
                    menuFocused = menuFocused,
                    holdFocus = holdSelectedFocus && tab == selected && !menuFocused,
                    badgeCount = if (tab == TopTab.EPISODES) newEpisodeCount else 0,
                    onClick = { onSelect(tab) },
                    modifier = (if (tab == selected) Modifier.focusRequester(selectedRequester) else Modifier)
                        .then(if (tabsDown != null) Modifier.focusProperties { down = tabsDown } else Modifier)
                        .then(
                            if (profileMenuEnabled && tab == TopBarTabs.first()) {
                                // ◀ desde la primera pestaña: abre el desplegable del perfil.
                                Modifier.onPreviewKeyEvent { event ->
                                    if (event.key != Key.DirectionLeft) return@onPreviewKeyEvent false
                                    if (event.type == KeyEventType.KeyDown) profileMenuOpen = true
                                    true
                                }
                            } else {
                                Modifier
                            },
                        )
                        .onFocusChanged { if (it.isFocused) onFocusTab(tab) },
                )
            }
        }
        // A la derecha, la hora (pequeña y en gris) y el logo; Ajustes está ahora en el desplegable del perfil.
        Row(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarClock()
            if (downloads != null) {
                DownloadIndicator(state = downloads, onClick = onDownloads)
            }
            BrandMark(size = 34.dp)
        }
    }
}

/**
 * El perfil en uso y su desplegable (como en Netflix), que abre ◀ desde la primera pestaña: el cursor baja solo a la
 * primera opción. ▲ ▼ recorren la lista; ▶ o Atrás la cierran y devuelven el cursor a la pestaña abierta.
 */
@Composable
private fun ProfileSection(
    initial: String,
    avatar: Int,
    image: String?,
    onProfile: () -> Unit,
    profiles: List<Profile>,
    activeProfileId: String?,
    onPickProfile: (Profile) -> Unit,
    onSettings: () -> Unit,
    showSettings: Boolean,
    onExitApp: (() -> Unit)?,
    menuOpen: Boolean,
    firstEntry: FocusRequester,
    onMenuClosed: () -> Unit,
    closeRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val menuEnabled = onExitApp != null
    var sectionFocused by remember { mutableStateOf(false) }
    LaunchedEffect(menuOpen) {
        if (!menuOpen) return@LaunchedEffect
        withFrameNanos { }
        runCatching { firstEntry.requestFocus() }
        // Se cierra cuando el cursor sale del desplegable (▶, Atrás...). Al pasar de una opción a otra, el cursor «sale»
        // un instante (se suelta una antes de coger la siguiente): por eso se espera un par de fotogramas antes de
        // cerrar; si vuelve a estar dentro, no se cierra. (En la versión 54 se cerraba en ese instante al bajar.)
        // Si el cursor no ha podido entrar, tampoco se queda abierto.
        snapshotFlow { sectionFocused }.collectLatest { focused ->
            if (!focused) {
                withFrameNanos { }
                withFrameNanos { }
                onMenuClosed()
            }
        }
    }
    Box(modifier.onFocusChanged { sectionFocused = it.hasFocus }) {
        ProfileButton(
            initial = initial,
            avatar = avatar,
            image = image,
            highlighted = menuOpen,
            // Con desplegable, el perfil no coge el cursor ni lleva marco: se ve que estás ahí porque se abre el menú.
            focusable = !menuEnabled,
            onClick = onProfile,
        )
        if (menuEnabled && menuOpen && onExitApp != null) {
            val active = profiles.firstOrNull { it.id == activeProfileId }
            ProfileMenu(
                active = active,
                activeInitial = initial,
                activeAvatar = avatar,
                activeImage = image,
                others = profiles.filter { it.id != activeProfileId },
                firstRequester = firstEntry,
                closeRequester = closeRequester,
                onSwitchProfile = onProfile,
                onPickProfile = onPickProfile,
                onSettings = onSettings,
                showSettings = showSettings,
                onExitApp = onExitApp,
                // Debajo del perfil y sin ocupar sitio en la barra (si no, el perfil se movería al abrirse).
                modifier = Modifier.layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints())
                    layout(0, 0) { placeable.place(0, (ProfileButtonSize + MenuGap).roundToPx()) }
                },
            )
        }
    }
}

@Composable
private fun ProfileButton(
    initial: String,
    avatar: Int,
    image: String?,
    highlighted: Boolean,
    focusable: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val active = focused || highlighted
    val scale = if (LocalLightweightUi.current) {
        if (active) FocusStyle.Scale else 1f
    } else {
        animateFloatAsState(if (active) FocusStyle.Scale else 1f, label = "profileScale").value
    }
    Box(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .border(
                width = 2.dp,
                // Marco verde solo si el perfil coge el cursor (sin desplegable).
                color = if (focused) FocusStyle.Frame else Color.Transparent,
                shape = CircleShape,
            )
            .padding(3.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusProperties { canFocus = focusable }
            .tvClickable(onClick = onClick),
    ) {
        ProfileAvatar(initial = initial, avatar = avatar, size = 36.dp, image = image)
    }
}

@Composable
private fun ProfileMenu(
    active: Profile?,
    activeInitial: String,
    activeAvatar: Int,
    activeImage: String?,
    others: List<Profile>,
    firstRequester: FocusRequester,
    closeRequester: FocusRequester,
    onSwitchProfile: () -> Unit,
    onPickProfile: (Profile) -> Unit,
    onSettings: () -> Unit,
    showSettings: Boolean,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val close: () -> Unit = { runCatching { closeRequester.requestFocus() } }
    Column(
        modifier
            .width(MenuWidth)
            // Sin caja ni borde, como la pantalla de salir (a petición del dueño: la caja quedaba cutre): un oscurecido
            // suave que nace en la esquina del avatar y se desvanece hacia la derecha y hacia abajo, sin bordes.
            .drawBehind {
                val r = size.minDimension
                scale(scaleX = size.width * 1.4f / r, scaleY = size.height * 1.4f / r, pivot = Offset.Zero) {
                    drawCircle(
                        Brush.radialGradient(
                            0f to MenuVeil.copy(alpha = 0.92f),
                            0.7f to MenuVeil.copy(alpha = 0.85f),
                            1f to Color.Transparent,
                            center = Offset.Zero,
                            radius = r,
                        ),
                        radius = r,
                        center = Offset.Zero,
                    )
                }
            }
            .padding(vertical = 6.dp)
            .onBackKey(enabled = true, onBack = close),
    ) {
        // Tu perfil ya no sale aquí (se ve arriba a la izquierda): primero los demás, para cambiar directamente, y
        // «¿Quién está viendo?» (añadir y administrar perfiles) pasa a la opción «Perfiles» de abajo.
        // Los demás perfiles: se cambia directamente (con PIN si lo tienen).
        others.forEachIndexed { index, profile ->
            MenuEntry(
                title = profile.name,
                locked = profile.locked,
                first = index == 0,
                last = false,
                closeRequester = closeRequester,
                onClick = { onPickProfile(profile) },
                modifier = if (index == 0) Modifier.focusRequester(firstRequester) else Modifier,
            ) {
                ProfileAvatar(
                    initial = profile.initial,
                    avatar = profile.avatar,
                    size = MenuIconSize,
                    image = profile.avatarImage,
                )
            }
        }
        // Un hueco en vez de la raya entre los perfiles y las opciones.
        if (others.isNotEmpty()) Spacer(Modifier.height(10.dp))
        MenuEntry(
            title = localizedStringResource(StringsR.string.topbar_profiles),
            first = others.isEmpty(),
            last = false,
            closeRequester = closeRequester,
            onClick = onSwitchProfile,
            modifier = if (others.isEmpty()) Modifier.focusRequester(firstRequester) else Modifier,
        )
        if (showSettings) {
            MenuEntry(
                title = localizedStringResource(StringsR.string.common_settings),
                first = false,
                last = false,
                closeRequester = closeRequester,
                onClick = onSettings,
            )
        }
        MenuEntry(
            title = localizedStringResource(StringsR.string.topbar_exit_app),
            first = false,
            last = true,
            closeRequester = closeRequester,
            onClick = onExitApp,
        )
    }
}

/** Una opción del desplegable. Con el cursor: velo suave y texto e icono en verde (sin la raya verde de antes). */
@Composable
private fun MenuEntry(
    title: String,
    first: Boolean,
    last: Boolean,
    closeRequester: FocusRequester,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    locked: Boolean = false,
    /** Solo los perfiles llevan algo delante (su avatar); Perfiles, Ajustes y Salir van solo con texto. */
    leading: (@Composable (tint: Color) -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = FocusStyle.Content
    Row(
        modifier
            .padding(horizontal = 6.dp)
            // El globo, solo del ancho de lo que pone (antes todo el desplegable), como en los demás menús.
            .width(IntrinsicSize.Max)
            .background(if (focused) FocusStyle.Fill else Color.Transparent, AppShapes.Pill)
            .focusProperties {
                left = FocusRequester.Cancel
                right = closeRequester
                if (first) up = FocusRequester.Cancel
                if (last) down = FocusRequester.Cancel
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading(if (focused) accent else FocusStyle.Idle)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                text = title,
                color = if (focused) accent else Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = if (focused) accent else AppColors.TextTertiary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (locked) {
            Spacer(Modifier.width(8.dp))
            Icon(AppIcons.Lock, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(14.dp))
        }
    }
}

private val ProfileButtonSize = 42.dp // avatar de 36 dp + 3 dp de margen a cada lado
private val MenuGap = 10.dp
private val MenuWidth = 250.dp
private val MenuIconSize = 30.dp
/** Color del oscurecido del desplegable: el fondo de la app. */
private val MenuVeil = AppColors.Background

/** Pestañas en el orden del menú: la lupa, la última. */
private val TopBarTabs = listOf(TopTab.HOME, TopTab.TV, TopTab.MOVIES, TopTab.MY_LIST, TopTab.SEARCH)

/** Letra de las pestañas (antes 18 sp, la de titleMedium): el menú queda más ligero. */
private val TabFontSize = 16.sp

@Composable
private fun TopBarItem(
    icon: ImageVector?,
    label: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    menuFocused: Boolean = false,
    holdFocus: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    // Como en Pepino IPTV: el globo (velo tenue) solo va donde está el cursor, con el texto en verde. La pestaña abierta,
    // si el cursor está en otro sitio, solo lleva el texto en verde. Con el cursor en el menú, solo la del cursor va en
    // verde: la que dejas vuelve a gris al momento. Sin negrita ni aumento de tamaño.
    val activeSelected = selected && !menuFocused
    val foreground = if (focused || activeSelected || holdFocus) FocusStyle.Content else FocusStyle.Idle
    Box(
        modifier = modifier
            .background(if (focused || holdFocus) FocusStyle.Fill else Color.Transparent, AppShapes.Pill)
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = if (label != null) 16.dp else 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = foreground, modifier = Modifier.size(22.dp))
        } else if (label != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    color = foreground,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = TabFontSize, fontWeight = FontWeight.Medium),
                )
                // Hay novedades: un punto rojo, sin número (como en Netflix).
                if (badgeCount > 0) {
                    Spacer(Modifier.width(5.dp))
                    Box(
                        Modifier
                            .align(Alignment.Top)
                            .padding(top = 2.dp)
                            .size(8.dp)
                            .background(AppColors.Alert, CircleShape),
                    )
                }
            }
        }
    }
}

/** Hora (HH:mm) en gris, que se actualiza al cambiar el minuto. */
@Composable
private fun TopBarClock() {
    val format = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
    var now by remember { mutableStateOf(format.format(java.util.Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            val ms = System.currentTimeMillis()
            kotlinx.coroutines.delay(60_000 - ms % 60_000 + 200)
            now = format.format(java.util.Date())
        }
    }
    // Pequeña y en gris, junto al logo: a mano sin cargar el menú.
    Text(
        now,
        color = AppColors.TextTertiary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}

package com.shieldstream.tv.ui.component

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.ui.theme.LocalLightweightUi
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
    /** Perfiles de la app, para el desplegable del perfil. */
    profiles: List<Profile> = emptyList(),
    activeProfileId: String? = null,
    /** Cambiar directamente a otro perfil desde el desplegable (quien llama pide el PIN si lo tiene). */
    onPickProfile: (Profile) -> Unit = {},
    /** Con él, el perfil abre un desplegable como el de Netflix (perfiles, Ajustes y Salir); sin él, OK abre el selector. */
    onExitApp: (() -> Unit)? = null,
) {
    Box(
        modifier
            // Por encima de lo de debajo: el desplegable del perfil cae sobre la portada.
            .zIndex(1f)
            .fillMaxWidth()
            .height(64.dp),
    ) {
        // Arriba a la izquierda, el perfil que se está usando. Al ponerte encima (sin OK) se abre el desplegable.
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
                onExitApp = onExitApp,
                closeRequester = selectedRequester,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 32.dp),
            )
        }
        // Con el cursor en el menú, solo la pestaña con el cursor va en verde (como en Pepino IPTV); si estás abajo,
        // la pestaña abierta.
        var menuFocused by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.align(Alignment.Center).onFocusChanged {
                menuFocused = it.hasFocus
                if (!it.hasFocus) onFocusTab(null)
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pepino+: sin la pestaña «Episodios» (los nuevos episodios siguen en su fila del Inicio), y la lupa al
            // final: así, al ir hacia el perfil no se pasa por Buscar (se abría sola, con su teclado, al pasar).
            TopBarTabs.forEach { tab ->
                TopBarItem(
                    icon = if (tab == TopTab.SEARCH) AppIcons.Search else null,
                    label = if (tab == TopTab.SEARCH) null else localizedStringResource(tab.labelResource),
                    selected = tab == selected,
                    menuFocused = menuFocused,
                    badgeCount = if (tab == TopTab.EPISODES) newEpisodeCount else 0,
                    onClick = { onSelect(tab) },
                    modifier = (if (tab == selected) Modifier.focusRequester(selectedRequester) else Modifier)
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
 * El perfil en uso y, al ponerte encima, su desplegable (como en Netflix): el cursor baja solo a la primera opción.
 * ▲ ▼ recorren la lista; ▶ o Atrás la cierran y devuelven el cursor a la pestaña abierta.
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
    onExitApp: (() -> Unit)?,
    closeRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    var avatarFocused by remember { mutableStateOf(false) }
    val firstEntry = remember { FocusRequester() }
    val menuEnabled = onExitApp != null
    val enterMenu: () -> Unit = { runCatching { firstEntry.requestFocus() } }
    LaunchedEffect(avatarFocused, menuEnabled) {
        if (avatarFocused && menuEnabled) {
            withFrameNanos { }
            runCatching { firstEntry.requestFocus() }
        }
    }
    Box(modifier.onFocusChanged { open = it.hasFocus }) {
        ProfileButton(
            initial = initial,
            avatar = avatar,
            image = image,
            highlighted = open,
            // Con desplegable, sin marco verde: ya se ve que estás ahí porque se abre el menú.
            frame = !menuEnabled,
            onFocusChange = { avatarFocused = it },
            onClick = if (menuEnabled) enterMenu else onProfile,
        )
        if (menuEnabled && open && onExitApp != null) {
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
    frame: Boolean,
    onFocusChange: (Boolean) -> Unit,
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
                color = if (active && frame) FocusStyle.Frame else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(3.dp)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChange(it.isFocused)
            }
            .tvClickable(onClick = onClick),
    ) {
        ProfileAvatar(initial = initial, avatar = avatar, size = 36.dp, shape = RoundedCornerShape(7.dp), image = image)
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
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val close: () -> Unit = { runCatching { closeRequester.requestFocus() } }
    Column(
        modifier
            .width(MenuWidth)
            .background(AppColors.BackgroundRaised.copy(alpha = 0.97f), MenuShape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), MenuShape)
            .padding(vertical = 6.dp)
            .onBackKey(enabled = true, onBack = close),
    ) {
        val switchLabel = localizedStringResource(StringsR.string.topbar_switch_profile)
        // El perfil en uso: abre «¿Quién está viendo?».
        MenuEntry(
            title = active?.name?.takeIf { it.isNotBlank() } ?: switchLabel,
            subtitle = if (active?.name.isNullOrBlank()) null else switchLabel,
            first = true,
            last = false,
            closeRequester = closeRequester,
            onClick = onSwitchProfile,
            modifier = Modifier.focusRequester(firstRequester),
        ) {
            ProfileAvatar(
                initial = active?.initial ?: activeInitial,
                avatar = active?.avatar ?: activeAvatar,
                size = MenuIconSize,
                shape = RoundedCornerShape(6.dp),
                image = active?.avatarImage ?: activeImage,
            )
        }
        // Los demás perfiles: se cambia directamente (con PIN si lo tienen).
        others.forEach { profile ->
            MenuEntry(
                title = profile.name,
                locked = profile.locked,
                first = false,
                last = false,
                closeRequester = closeRequester,
                onClick = { onPickProfile(profile) },
            ) {
                ProfileAvatar(
                    initial = profile.initial,
                    avatar = profile.avatar,
                    size = MenuIconSize,
                    shape = RoundedCornerShape(6.dp),
                    image = profile.avatarImage,
                )
            }
        }
        Box(
            Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f)),
        )
        MenuEntry(
            title = localizedStringResource(StringsR.string.common_settings),
            first = false,
            last = false,
            closeRequester = closeRequester,
            onClick = onSettings,
        ) { tint -> MenuIcon(LineIcons.Settings, tint) }
        MenuEntry(
            title = localizedStringResource(StringsR.string.topbar_exit_app),
            first = false,
            last = true,
            closeRequester = closeRequester,
            onClick = onExitApp,
        ) { tint -> MenuIcon(LineIcons.Exit, tint) }
    }
}

@Composable
private fun MenuIcon(icon: ImageVector, tint: Color) {
    Box(Modifier.size(MenuIconSize), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Una opción del desplegable. Con el cursor: velo suave, raya verde a la izquierda y texto e icono en verde. */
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
    leading: @Composable (tint: Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = FocusStyle.Content
    Row(
        modifier
            .padding(horizontal = 6.dp)
            .fillMaxWidth()
            .background(if (focused) FocusStyle.Fill else Color.Transparent, EntryShape)
            .drawBehind {
                if (focused) {
                    val bar = 3.dp.toPx()
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(0f, size.height * 0.2f),
                        size = Size(bar, size.height * 0.6f),
                        cornerRadius = CornerRadius(bar / 2),
                    )
                }
            }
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
        leading(if (focused) accent else FocusStyle.Idle)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                text = title,
                color = if (focused) accent else Color.White,
                fontSize = 16.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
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
private val MenuShape = RoundedCornerShape(10.dp)
private val EntryShape = RoundedCornerShape(8.dp)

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
) {
    var focused by remember { mutableStateOf(false) }
    val scale = if (LocalLightweightUi.current) {
        if (focused) FocusStyle.Scale else 1f
    } else {
        animateFloatAsState(if (focused) FocusStyle.Scale else 1f, label = "topBarScale").value
    }
    // Como en Pepino IPTV: sin pastilla ni recuadro. La pestaña con el cursor, en verde y en negrita; la abierta, en
    // verde solo si el cursor no está en el menú (si no, habría dos en verde).
    val activeSelected = selected && !menuFocused
    val foreground = when {
        focused -> AppColors.Accent
        activeSelected -> AppColors.Accent
        else -> FocusStyle.Idle
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = if (label != null) 16.dp else 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = foreground, modifier = Modifier.size(22.dp))
        } else if (label != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    // Texto invisible en negrita: reserva el ancho para que el menú no se mueva al cambiar el grosor.
                    Text(
                        text = label,
                        color = Color.Transparent,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = TabFontSize, fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                    Text(
                        text = label,
                        color = foreground,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = TabFontSize,
                            fontWeight = when {
                                focused -> FontWeight.ExtraBold
                                activeSelected -> FontWeight.SemiBold
                                else -> FontWeight.Medium
                            },
                        ),
                    )
                }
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

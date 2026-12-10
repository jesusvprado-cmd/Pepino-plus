package com.shieldstream.tv.home

import androidx.compose.ui.draw.drawBehind

import androidx.compose.animation.core.LinearEasing

import androidx.compose.foundation.layout.wrapContentWidth

import androidx.compose.ui.layout.positionInParent

import androidx.compose.ui.layout.onPlaced

import androidx.compose.foundation.focusable

import androidx.compose.animation.core.Animatable

import androidx.compose.animation.core.FastOutSlowInEasing

import androidx.compose.foundation.gestures.animateScrollBy

import kotlinx.coroutines.launch

import androidx.compose.runtime.rememberCoroutineScope

import com.shieldstream.tv.ui.component.clipToBoundsOnCanvas
import com.shieldstream.tv.ui.component.ProvideManualScroll

import androidx.compose.ui.graphics.drawscope.clipRect

import androidx.compose.ui.draw.drawWithContent

import androidx.compose.ui.layout.positionInRoot

import androidx.compose.ui.layout.boundsInRoot

import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.animation.core.animateDpAsState

import com.shieldstream.tv.ui.theme.Manrope

import com.shieldstream.tv.ui.component.ProvideCenterScroll

import com.shieldstream.tv.ui.theme.FocusStyle

import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.model.BackdropUrls
import com.shieldstream.tv.strings.localizedLabel
import com.shieldstream.tv.strings.localizedTitle
import com.shieldstream.tv.ui.theme.LocalHighResBackdrops
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.FeaturedBadge
import com.shieldstream.tv.model.FeaturedItem
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.component.ProvidePivotScroll
import com.shieldstream.tv.ui.component.loopingItems
import com.shieldstream.tv.ui.component.rememberLoopingRowState
import com.shieldstream.tv.ui.component.tvClickable
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.AppShapes
import com.shieldstream.tv.ui.theme.DisplayFont
import kotlinx.coroutines.delay
import java.util.Locale

private val UiLocale: Locale get() = Lang.locale
private val CardShape = RoundedCornerShape(18.dp)

/**
 * Portada grande del Inicio: los destacados de la semana. ◀ ▶ cambia de destacado (en bucle) y además
 * avanza solo cada 10 s. OK abre la ficha.
 */
@Composable
internal fun FeaturedCarousel(
    items: List<FeaturedItem>,
    onOpen: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    if (index >= items.size) index = 0
    var focused by remember { mutableStateOf(false) }
    // Cambiar de destacado a mano reinicia la cuenta (el efecto depende de index).
    // Interfaz ligera (Ajustes): sin avance automático para ahorrar trabajo en cajas lentas.
    val lightweightUi = LocalLightweightUi.current
    // Pepino+ (como Pepino IPTV): el indicador del destacado actual se va llenando y al completarse pasa al
    // siguiente. Con el foco en la portada se para (para leer con calma) y sigue al salir.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(index) { progress.snapTo(0f) }
    LaunchedEffect(index, items.size, lightweightUi, focused) {
        if (lightweightUi || items.size < 2 || focused) return@LaunchedEffect
        val remaining = ((1f - progress.value) * 10_000).toInt().coerceAtLeast(1)
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        index = (index + 1) % items.size
    }
    val current = items[index]
    Box(
        // Sin marco: la imagen se funde con el fondo de la pantalla (como en Pepino IPTV). El foco se marca en los
        // puntos de abajo: el de la película, entero en verde, con flechas verdes a los lados.
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || items.size < 2) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        index = (index - 1 + items.size) % items.size
                        true
                    }
                    Key.DirectionRight -> {
                        index = (index + 1) % items.size
                        true
                    }
                    else -> false
                }
            }
            .tvClickable { onOpen(current.item) },
    ) {
        // Cambio inmediato, sin fundido: con el fundido se veían a la vez los datos de dos diapositivas.
        key(current.item.key) {
            FeaturedSlide(current)
        }
        if (items.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                // Pegados al borde de abajo de la portada (antes, 12 dp más arriba): así no quedan apelmazados con la
                // línea de la edad y la nota, y siguen lejos de las categorías de debajo.
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                // Con el cursor en la portada: flechas verdes a los lados (se cambia de película con ◀ ▶). Sin cursor
                // ocupan su sitio pero no se ven, para que los puntos no se muevan.
                CarouselArrow("◀", visible = focused, modifier = Modifier.padding(end = 8.dp))
                items.indices.forEach { i ->
                    val active = i == index
                    Box(
                        Modifier
                            .size(width = if (active) 28.dp else 6.dp, height = 6.dp)
                            // Forma en el propio fondo (sin clip): en la Shield el recorte no se actualizaba al cambiar
                            // de tamaño. El llenado del activo se lee al dibujar (no recompone cada fotograma).
                            .background(Color.White.copy(alpha = if (active) 0.3f else 0.4f), CircleShape)
                            .then(
                                if (active) {
                                    Modifier.drawBehind {
                                        // Con el cursor el carrusel se para: el punto de la película va entero en verde
                                        // (a medio llenar parecía que algo iba mal). Sin cursor, se llena con el tiempo.
                                        val fill = if (focused || lightweightUi) 1f else progress.value
                                        val w = size.width * fill
                                        drawRoundRect(
                                            AppColors.Accent,
                                            size = androidx.compose.ui.geometry.Size(w.coerceAtLeast(size.height), size.height),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
                CarouselArrow("▶", visible = focused, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** Flecha pequeña en verde junto a los puntos del carrusel, solo con el cursor en la portada. */
@Composable
private fun CarouselArrow(symbol: String, visible: Boolean, modifier: Modifier = Modifier) {
    Text(
        symbol,
        color = if (visible) FocusStyle.Content else Color.Transparent,
        fontSize = 12.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier,
    )
}

@Composable
private fun FeaturedSlide(featured: FeaturedItem) {
    val item = featured.item
    val page = AppColors.Background
    // Recorte en el lienzo: si se perdiera el de capa, la imagen recortada taparía el menú y las categorías.
    Box(Modifier.fillMaxSize().clipToBoundsOnCanvas().background(page)) {
        AsyncImage(
            model = BackdropUrls.fullScreen(
                url = item.backdropUrl,
                lightweight = LocalLightweightUi.current,
                highRes = LocalHighResBackdrops.current,
            ),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    // Pepino+: más oscuro bajo el texto para que se lea sobre cualquier imagen.
                    // Se funde con el fondo de la pantalla por la izquierda (sin bordes duros).
                    0f to page,
                    0.3f to page.copy(alpha = 0.85f),
                    0.55f to page.copy(alpha = 0.4f),
                    0.8f to Color.Transparent,
                ),
            ),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to page.copy(alpha = 0.6f), 0.18f to Color.Transparent, 0.5f to Color.Transparent, 1f to page)))

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.6f)
                .padding(start = 56.dp, bottom = 28.dp),
        ) {
            if (featured.logoUrl != null) {
                AsyncImage(
                    model = featured.logoUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier.widthIn(max = 320.dp).heightIn(max = 120.dp),
                )
            } else {
                Text(
                    text = item.title,
                    fontFamily = DisplayFont,
                    fontSize = 44.sp, lineHeight = 52.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
            MetaLine(featured)
        }
        BadgeChip(
            badge = featured.badge,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 28.dp),
        )
    }
}

/** "Película • Drama • 2026 • 1 h 37 min  [16+]  ★ 8,6" */
@Composable
private fun MetaLine(featured: FeaturedItem) {
    val item = featured.item
    val text = listOfNotNull(
        if (item.type == MediaType.TV) localizedStringResource(StringsR.string.home_series) else localizedStringResource(StringsR.string.home_movie),
        featured.genre,
        item.year?.toString(),
        featured.durationText,
    ).joinToString("  •  ")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        featured.certification?.let { cert ->
            Spacer(Modifier.width(10.dp))
            val (certBackground, certText) = certificationColors(cert)
            Text(
                text = cert,
                color = certText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(certBackground, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        item.rating?.takeIf { it > 0f }?.let { rating ->
            Spacer(Modifier.width(12.dp))
            // La nota en verde, como en las filas y la ficha (antes, estrella amarilla y número en blanco).
            Icon(AppIcons.Star, contentDescription = null, tint = AppColors.Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = String.format(UiLocale, "%.1f", rating),
                color = AppColors.Accent,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Fondo y texto de la calificación por edades: verde TP, 7 y 12; rojo 18; amarillo el resto (13, 16...).
 * Sobre el amarillo, el número va en negro para que se lea.
 */
internal fun certificationColors(cert: String): Pair<Color, Color> {
    val age = cert.removeSuffix("+").toIntOrNull()
    return when {
        age == null || age <= 12 -> AppColors.RatingGreen to Color.White
        age >= 18 -> AppColors.RatingRed to Color.White
        else -> AppColors.RatingYellow to AppColors.OnRatingYellow
    }
}

@Composable
private fun BadgeChip(badge: FeaturedBadge, modifier: Modifier = Modifier) {
    val (icon, tint) = badgeIcon(badge)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = badge.localizedLabel(),
            color = Color.White,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
    }
}

private fun badgeIcon(badge: FeaturedBadge): Pair<ImageVector, Color> = when (badge) {
    FeaturedBadge.NEW -> AppIcons.Bolt to AppColors.Accent
    FeaturedBadge.POPULAR -> AppIcons.Trending to Color(0xFFFF8A00)
    FeaturedBadge.RISING -> AppIcons.Trending to Color(0xFFFF8A00)
    FeaturedBadge.SERIES_NOW -> AppIcons.Tv to Color(0xFF4FA3FF)
    FeaturedBadge.MOVIE_NOW -> AppIcons.Movie to Color(0xFF4FA3FF)
    FeaturedBadge.ACCLAIMED -> AppIcons.Star to Color(0xFFFFC94A)
}

/**
 * Ruleta bajo la portada, en bucle: en el Inicio sus apartados ([sections]: Seguir viendo, En cines, Novedades…) y en
 * Películas y Series los géneros ([categories]). No hay nada debajo: ▼ no hace nada.
 * [requester] va en la ruleta, para volver a ella al salir de un apartado o de una categoría.
 */
@Composable
internal fun CategoryChips(
    sections: List<HomeSection>,
    onOpenSection: (HomeSection) -> Unit,
    categories: List<Category>,
    onOpen: (Category) -> Unit,
    requester: FocusRequester,
    upRequester: FocusRequester,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sectionLabels = sections.map { localizedStringResource(it.label) }
    val entries = buildList {
        sections.forEachIndexed { index, section ->
            add(HomeChip("section_${section.name}", sectionLabels[index], null) { onOpenSection(section) })
        }
        categories.forEach { category ->
            add(HomeChip("category_${category.name}", category.localizedTitle(), null) { onOpen(category) })
        }
    }
    if (entries.isEmpty()) return
    // Si cambia la lista (Ajustes → Categorías, o aparece «Seguir viendo»), la ruleta empieza de cero con la nueva.
    // Al bajar por primera vez, el cursor cae en «Seguir viendo» si tienes algo a medias; si no, en «Novedades
    // películas» (Inicio) o «Estrenos 2026» (Películas); si no está, en la primera. Después se recuerda la última.
    val preferred = listOf(
        "section_${HomeSection.CONTINUE.name}",
        "section_${HomeSection.NEW_MOVIES.name}",
        "category_${Category.NEW_RELEASES.name}",
    )
    val start = preferred.firstNotNullOfOrNull { key -> entries.indexOfFirst { it.key == key }.takeIf { it >= 0 } } ?: 0
    key(entries.map { it.key }) {
        CategoryChipsRow(entries, start, requester, upRequester, onFocused, modifier)
    }
}

private data class HomeChip(
    val key: String,
    val label: String,
    val icon: ImageVector?,
    val onClick: () -> Unit,
)

/**
 * Fila de categorías del Inicio, estilo ruleta: un globo fijo en el centro y las categorías como palabras que se
 * deslizan por debajo. Como en Ajustes: la del centro va en verde; con el cursor en la fila, además, sobre el velo. La fila es un único elemento enfocable: ◀ ▶ cambian la categoría (la tira se anima hasta
 * dejarla bajo el recuadro), OK la abre. La tira se repite tres veces para dar la vuelta sin saltos.
 */
@Composable
private fun CategoryChipsRow(
    chips: List<HomeChip>,
    start: Int,
    requester: FocusRequester,
    upRequester: FocusRequester,
    onFocused: () -> Unit,
    modifier: Modifier,
) {
    val n = chips.size
    var selected by rememberSaveable { mutableIntStateOf(start) }
    // Posición en la tira triple (n..2n-1 = copia central).
    var virtual by remember { mutableIntStateOf(n + selected.coerceIn(0, n - 1)) }
    var rowFocused by remember { mutableStateOf(false) }
    var containerWidth by remember { mutableStateOf(0) }
    val itemX = remember(n) { IntArray(n * 3) }
    val itemW = remember(n) { IntArray(n * 3) }
    var measured by remember { mutableStateOf(false) }
    val offset = remember { Animatable(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    // Vale para cualquier posición, también fuera de la tira triple: al pulsar ◀ ▶ muy seguido, la animación
    // anterior se cancela antes de recolocar y la posición podía salirse (cierre en la 2.26).
    fun targetFor(v: Int): Float {
        val m = Math.floorMod(v, n)
        val period = itemX[n] - itemX[0]
        val x = itemX[m] + Math.floorDiv(v - m, n) * period
        return containerWidth / 2f - (x + itemW[m] / 2f)
    }

    // Recoloca o anima la tira cuando cambia la categoría; al salir de la copia central salta a la equivalente.
    LaunchedEffect(virtual, measured, containerWidth) {
        if (!measured || containerWidth == 0) return@LaunchedEffect
        val target = targetFor(virtual)
        if (offset.value == 0f) offset.snapTo(target) else offset.animateTo(target, tween(220, easing = FastOutSlowInEasing))
        if (virtual < n || virtual >= 2 * n) {
            val wrapped = n + Math.floorMod(virtual, n)
            offset.snapTo(targetFor(wrapped))
            virtual = wrapped
        }
    }

    val boxWidthPx = if (measured) itemW[Math.floorMod(virtual, n)] else 0
    val boxWidth by animateDpAsState(
        targetValue = with(density) { boxWidthPx.toDp() }.coerceAtLeast(120.dp),
        animationSpec = tween(180),
        label = "chipBoxWidth",
    )
    val boxAlpha by animateFloatAsState(if (rowFocused) 1f else 0f, tween(150), label = "chipBoxAlpha")

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .onSizeChanged { containerWidth = it.width }
            .focusRequester(requester)
            .focusProperties { up = upRequester }
            .onFocusChanged {
                rowFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { virtual -= 1; selected = Math.floorMod(virtual, n); true }
                    Key.DirectionRight -> { virtual += 1; selected = Math.floorMod(virtual, n); true }
                    // Debajo no hay nada: el cursor se queda en la ruleta.
                    Key.DirectionDown -> true
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { chips[Math.floorMod(virtual, n)].onClick(); true }
                    else -> false
                }
            }
            .focusable(),
    ) {
        // Globo fijo en el centro con el velo de las opciones de Ajustes (antes, relleno verde con el texto oscuro).
        Box(
            Modifier
                .align(Alignment.Center)
                .size(width = boxWidth, height = 48.dp)
                .graphicsLayer { alpha = boxAlpha }
                .background(FocusStyle.Fill, AppShapes.Pill),
        )
        // Tira en blanco.
        ChipStrip(chips, Color.White, offset, itemX, itemW) { measured = true }
        // La misma tira en verde, recortada a la zona del globo: la categoría del centro se ve en verde (con el cursor
        // y sin él, como el apartado abierto de Ajustes).
        Box(
            Modifier
                .matchParentSize()
                .drawWithContent {
                    val bw = boxWidth.toPx()
                    val left = (size.width - bw) / 2f
                    val top = (size.height - 48.dp.toPx()) / 2f
                    clipRect(left, top, left + bw, top + 48.dp.toPx()) { this@drawWithContent.drawContent() }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            ChipStrip(chips, FocusStyle.Content, offset, null, null) {}
        }
    }
}

/** Las categorías repetidas tres veces, en fila, desplazadas por [offset]. Si recibe los arrays, anota posición y ancho. */
@Composable
private fun ChipStrip(
    chips: List<HomeChip>,
    color: Color,
    offset: Animatable<Float, *>,
    itemX: IntArray?,
    itemW: IntArray?,
    onMeasured: () -> Unit,
) {
    val n = chips.size
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .wrapContentWidth(align = Alignment.Start, unbounded = true)
            .graphicsLayer { translationX = offset.value },
    ) {
        repeat(3 * n) { v ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 120.dp)
                    .then(
                        if (itemX != null && itemW != null) {
                            Modifier.onPlaced {
                                itemX[v] = it.positionInParent().x.toInt()
                                itemW[v] = it.size.width
                                if (v == 3 * n - 1) onMeasured()
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 22.dp),
            ) {
                val chip = chips[v % n]
                ChipLabel(chip.label, chip.icon, color)
            }
        }
    }
}

@Composable
private fun ChipLabel(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        if (icon != null) {
            androidx.compose.material3.Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            fontFamily = Manrope,
            // Como las pestañas de arriba: 16 sp y sin negrita (antes 18 sp en negrita).
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp, lineHeight = 20.sp,
            color = color,
            maxLines = 1,
        )
    }
}

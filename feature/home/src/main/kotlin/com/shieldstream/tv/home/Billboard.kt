package com.shieldstream.tv.home


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shieldstream.tv.model.BackdropUrls
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.Category
import com.shieldstream.tv.model.FeaturedItem
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.strings.localizedTitle
import com.shieldstream.tv.ui.component.clipToBoundsOnCanvas
import com.shieldstream.tv.ui.component.tvClickable
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.AppShapes
import com.shieldstream.tv.ui.theme.DisplayFont
import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.ui.theme.LocalHighResBackdrops
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import com.shieldstream.tv.ui.theme.Manrope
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
    onOpen: (FeaturedItem) -> Unit,
    modifier: Modifier = Modifier,
    /** Alto de lo que va encima por abajo (la fila de categorías): la imagen sigue por detrás; el texto y los puntos, no. */
    bottomInset: Dp = 0.dp,
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    // Con algo a medias, su portada es la primera y el carrusel empieza por ella: al entrar en el Inicio y al volver de ver algo.
    val visit = LocalTabVisit.current
    val resumeStart = items.first().takeIf { it.resume != null }?.let { "$visit ${it.item.key}" }
    var startedAt by rememberSaveable { mutableStateOf<String?>(null) }
    if (startedAt != resumeStart) {
        if (resumeStart != null) index = 0
        startedAt = resumeStart
    }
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
            .tvClickable { onOpen(current) },
    ) {
        // Cambio inmediato, sin fundido: con el fundido se veían a la vez los datos de dos diapositivas.
        key(current.item.key) {
            FeaturedSlide(current, bottomInset)
        }
        if (items.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                // Pegados al borde de abajo de la portada (antes, 12 dp más arriba): así no quedan apelmazados con la
                // línea de la edad y la nota, y siguen lejos de las categorías de debajo.
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset),
            ) {
                // Con el cursor en la portada: flechas verdes a los lados (se cambia de película con ◀ ▶). Sin cursor
                // ocupan su sitio pero no se ven, para que los puntos no se muevan.
                CarouselArrow("◀", visible = focused, modifier = Modifier.padding(end = 8.dp))
                items.indices.forEach { i ->
                    val active = i == index
                    // Solo puntos, como Pepino IPTV (a petición del dueño): el de la película que se ve en verde y
                    // los demás en blanco tenue. Sin barrita que se llena (el tiempo sigue contando por debajo).
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(if (active) AppColors.Accent else Color.White.copy(alpha = 0.4f), CircleShape),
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
private fun FeaturedSlide(featured: FeaturedItem, bottomInset: Dp) {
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
            // Pegada arriba: lo que sobra se recorta por abajo, que se funde con las categorías (centrada se cortaban
            // las cabezas).
            alignment = Alignment.TopCenter,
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
        // Fundido a negro arriba (la imagen empieza bajo el menú, sin cabezas detrás de las pestañas) y abajo (por detrás
        // de las categorías, que van encima del final de la imagen).
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to page,
                    0.05f to page.copy(alpha = 0.7f),
                    0.16f to Color.Transparent,
                    0.5f to Color.Transparent,
                    0.84f to page,
                    1f to page,
                ),
            ),
        )

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.6f)
                .padding(start = 56.dp, bottom = 28.dp + bottomInset),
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
            // El sitio de la barra se guarda siempre, la lleve o no: el logo y los textos están a la misma altura en todas
            // las portadas y nada salta al pasar de una a otra (a petición del dueño).
            Spacer(Modifier.height(8.dp))
            Box(Modifier.height(18.dp), contentAlignment = Alignment.CenterStart) {
                featured.resume?.let { ResumeLine(it) }
            }
        }
    }
}

/** Lo último a medias: barra de lo visto y «Quedan 1 h 17 min» (en una serie, con el episodio delante). */
@Composable
private fun ResumeLine(info: com.shieldstream.tv.model.ContinueInfo) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(150.dp).height(3.dp).background(Color.White.copy(alpha = 0.35f), CircleShape)) {
            Box(Modifier.fillMaxWidth(info.fraction.coerceIn(0f, 1f)).height(3.dp).background(Color.White, CircleShape))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            info.label,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * "Película • Drama • 2026  [16+]". Sin nota ni duración/temporadas (a petición del dueño): la portada es un escaparate;
 * esos datos están en la ficha y en la cabecera de las filas.
 */
@Composable
private fun MetaLine(featured: FeaturedItem) {
    val item = featured.item
    val text = listOfNotNull(
        // Con el logo en coreano, japonés…, el título va aquí, como un dato más (a petición del dueño).
        com.shieldstream.tv.model.TitleLogos.titleBeside(featured.logoUrl, item.title),
        if (item.type == MediaType.TV) localizedStringResource(StringsR.string.home_series) else localizedStringResource(StringsR.string.home_movie),
        featured.genre,
        item.year?.toString(),
    ).joinToString("  •  ")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = Color.White,
            // Sin negrita (a petición del dueño), a juego con la ficha; solo la edad la lleva, por ir sobre color.
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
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
    // Cada vez que se entra en la pestaña (a petición del dueño), el cursor cae en «Seguir viendo» si tienes algo a
    // medias; si no, en «Novedades películas» (Inicio) o «Estrenos 2026» (Películas); si no está, en la primera. Solo
    // al volver de una categoría o un apartado con Atrás sigue en la que dejaste ([LocalTabVisit] no cambia).
    val preferred = listOf(
        "section_${HomeSection.CONTINUE.name}",
        "section_${HomeSection.NEW_MOVIES.name}",
        "category_${Category.NEW_RELEASES.name}",
    )
    val start = preferred.firstNotNullOfOrNull { key -> entries.indexOfFirst { it.key == key }.takeIf { it >= 0 } } ?: 0
    key(entries.map { it.key }, LocalTabVisit.current) {
        CategoryChipsRow(entries, start, requester, upRequester, onFocused, modifier)
    }
}

/** Cuenta las veces que se ha entrado en una pestaña: al cambiar, la ruleta vuelve a su categoría de inicio. */
internal val LocalTabVisit = androidx.compose.runtime.staticCompositionLocalOf { 0 }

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
    val offset = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    // Cada categoría se mide una sola vez y se dibuja a mano, solo las que se ven. Antes la tira triple eran Text de verdad
    // y había dos (blanca y verde): seis textos por categoría, unos 120 en Películas, que atascaban el cambio de pestaña.
    val labelStyle = androidx.compose.material3.LocalTextStyle.current.merge(ChipTextStyle)
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val labels = chips.map { it.label }
    val strip = remember(labels, labelStyle, density, measurer) {
        val layouts = labels.map { measurer.measure(it, labelStyle, maxLines = 1) }
        with(density) { ChipStripLayout(layouts, minWidth = 120.dp.roundToPx(), padding = 44.dp.roundToPx()) }
    }

    // Vale para cualquier posición, también fuera de la tira triple: al pulsar ◀ ▶ muy seguido, la animación
    // anterior se cancela antes de recolocar y la posición podía salirse (cierre en la 2.26).
    fun targetFor(v: Int): Float {
        return containerWidth / 2f - strip.centerOf(v)
    }

    // Recoloca o anima la tira cuando cambia la categoría; al salir de la copia central salta a la equivalente.
    LaunchedEffect(virtual, containerWidth) {
        if (containerWidth == 0) return@LaunchedEffect
        val target = targetFor(virtual)
        if (!placed) {
            offset.snapTo(target)
            placed = true
        } else {
            offset.animateTo(target, tween(220, easing = FastOutSlowInEasing))
        }
        if (virtual < n || virtual >= 2 * n) {
            val wrapped = n + Math.floorMod(virtual, n)
            offset.snapTo(targetFor(wrapped))
            virtual = wrapped
        }
    }

    val boxWidthPx = strip.widths[Math.floorMod(virtual, n)]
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
            .semantics { contentDescription = chips[Math.floorMod(virtual, n)].label }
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
        // La tira en blanco y encima la misma en verde, recortada a la zona del globo: la categoría del centro se ve en
        // verde solo con el cursor en la ruleta. Al salir vuelve a blanco con el globo (a petición del dueño: arriba
        // parecía un segundo cursor; la elegida ya se reconoce por estar en el centro).
        Canvas(Modifier.matchParentSize()) {
            if (containerWidth == 0) return@Canvas
            val x = if (placed) offset.value else targetFor(virtual)
            drawChips(strip, x, Color.White)
            if (boxAlpha > 0f) {
                val bw = boxWidth.toPx()
                val left = (size.width - bw) / 2f
                val top = (size.height - 48.dp.toPx()) / 2f
                clipRect(left, top, left + bw, top + 48.dp.toPx()) {
                    drawChips(strip, x, FocusStyle.Content.copy(alpha = FocusStyle.Content.alpha * boxAlpha))
                }
            }
        }
    }
}

/** Como las pestañas de arriba: 16 sp y sin negrita (antes 18 sp en negrita). */
private val ChipTextStyle = androidx.compose.ui.text.TextStyle(
    fontFamily = Manrope,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 20.sp,
)

/** Las categorías ya medidas y su sitio en la tira, que se repite sin fin hacia los dos lados. */
private class ChipStripLayout(val layouts: List<TextLayoutResult>, minWidth: Int, padding: Int) {
    val widths = IntArray(layouts.size) { maxOf(minWidth, layouts[it].size.width + padding) }
    private val starts = IntArray(layouts.size).also { for (i in 1 until it.size) it[i] = it[i - 1] + widths[i - 1] }
    val period = widths.sum()

    fun startOf(v: Int): Int = starts[Math.floorMod(v, widths.size)] + Math.floorDiv(v, widths.size) * period

    fun centerOf(v: Int): Float = startOf(v) + widths[Math.floorMod(v, widths.size)] / 2f
}

/** Dibuja las categorías que caben en pantalla con la tira desplazada [x]. */
private fun DrawScope.drawChips(strip: ChipStripLayout, x: Float, color: Color) {
    val n = strip.widths.size
    var v = Math.floorDiv((-x).toInt(), strip.period) * n
    while (true) {
        val left = x + strip.startOf(v)
        if (left >= size.width) return
        val index = Math.floorMod(v, n)
        val width = strip.widths[index]
        if (left + width > 0f) {
            val text = strip.layouts[index]
            drawText(text, color, Offset(left + (width - text.size.width) / 2f, (size.height - text.size.height) / 2f))
        }
        v++
    }
}

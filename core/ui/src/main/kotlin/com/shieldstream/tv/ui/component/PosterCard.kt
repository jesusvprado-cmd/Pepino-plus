package com.shieldstream.tv.ui.component

import com.shieldstream.tv.ui.theme.FocusStyle

import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.theme.LocalLightweightUi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.strings.R
import com.shieldstream.tv.strings.localizedPluralResource
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.strings.tmdbGenreResource

val PosterWidth: Dp = 124.dp
// Esquinas de 8 dp, como las carátulas de Pepino IPTV.
private val CardShape = RoundedCornerShape(8.dp)

/**
 * Cuánto crece la carátula con el cursor (nunca lleva marco). Por defecto, [FocusStyle.PosterScale]; las categorías
 * la hacen crecer aún más, centrada en la fila.
 */
data class PosterFocus(
    val scale: Float = FocusStyle.PosterScale,
    /**
     * Texto bajo la carátula (título y «año · género»). Las filas de Inicio y de las categorías lo quitan: el título,
     * el año y el género de la enfocada ya salen en grande arriba, como en Netflix.
     */
    val captions: Boolean = true,
)

val LocalPosterFocus = staticCompositionLocalOf { PosterFocus() }

/**
 * Si las películas ya se pueden ver en casa ([windows] por id de TMDB) y cómo pedir el dato de una ([request]). Lo da
 * la actividad; sin él, las carátulas se ven siempre normales.
 */
class ReleaseWindowLookup(
    val windows: androidx.compose.runtime.State<Map<String, com.shieldstream.tv.model.ReleaseWindow>>,
    val request: (String) -> Unit,
)

val LocalReleaseWindows = staticCompositionLocalOf<ReleaseWindowLookup?> { null }

/** Películas aún sin fuentes (solo en cines o sin estrenar): carátula en blanco y negro y algo más oscura. */
private val NoSourcesFilter = run {
    val k = 0.55f
    androidx.compose.ui.graphics.ColorFilter.colorMatrix(
        androidx.compose.ui.graphics.ColorMatrix(
            floatArrayOf(
                0.2126f * k, 0.7152f * k, 0.0722f * k, 0f, 0f,
                0.2126f * k, 0.7152f * k, 0.0722f * k, 0f, 0f,
                0.2126f * k, 0.7152f * k, 0.0722f * k, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

/**
 * En qué punto está esta película o serie (null si aún no se sabe); pide el dato la primera vez. Las series sin ningún
 * capítulo emitido salen «Próximamente», en gris como las películas sin estrenar (a petición del dueño).
 */
@Composable
fun releaseWindowOf(item: CatalogItem): com.shieldstream.tv.model.ReleaseWindow? {
    val lookup = LocalReleaseWindows.current ?: return null
    val key = if (item.type == com.shieldstream.tv.model.MediaType.TV) "tv_${item.id}" else item.id
    androidx.compose.runtime.LaunchedEffect(key) { lookup.request(key) }
    val window by remember(key, lookup) { androidx.compose.runtime.derivedStateOf { lookup.windows.value[key] } }
    return window
}

/** Escala al enfocar como en Bambi (animada, salvo con la interfaz ligera). */
@Composable
private fun focusScale(focused: Boolean, target: Float): Float =
    if (LocalLightweightUi.current) {
        if (focused) target else 1f
    } else {
        animateFloatAsState(if (focused) target else 1f, label = "posterScale").value
    }

/**
 * Póster 2:3 con el cursor de Pepino IPTV: crece bastante, sin marco. Sin ripple.
 * [onFocused] se usa para actualizar el fondo/hero de la pantalla. [newEpisodeCount] > 0 pinta la etiqueta de
 * capítulos nuevos. Con [showCaption], debajo van el título (verde con el cursor) y «año · género».
 */
@Composable
fun PosterCard(
    item: CatalogItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    width: Dp = PosterWidth,
    onLongClick: (() -> Unit)? = null,
    newEpisodeCount: Int = 0,
    showCaption: Boolean = false,
    captionNewEpisodes: Int = 0,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val style = LocalPosterFocus.current
    val scale = focusScale(focused, style.scale)
    val window = releaseWindowOf(item)
    val noSources = window != null && window != com.shieldstream.tv.model.ReleaseWindow.AVAILABLE

    val poster = @Composable { outer: Modifier ->
        Box(
            modifier = outer
                .zIndex(if (focused) 1f else 0f)
                .width(width)
                .aspectRatio(2f / 3f)
                // Bambi 1.0.6: el foco (clickable) va ANTES que la escala. Si la escala va delante, el rectángulo que
                // la tarjeta pide "traer a la vista" crece con la animación y la lista de filas da un "saltito".
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) onFocused()
                }
                .tvClickable(onLongClick = onLongClick, onClick = onClick)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CardShape)
                .background(AppColors.Placeholder),
        ) {
            if (item.posterUrl != null) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    // Sin fuentes todavía: en gris; con el cursor encima recupera el color.
                    colorFilter = if (noSources && !focused) NoSourcesFilter else null,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = item.title,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                )
            }
            overlay()
            if (newEpisodeCount > 0) {
                StatusPill(
                    text = localizedPluralResource(R.plurals.poster_new_episodes, newEpisodeCount, newEpisodeCount),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
        }
    }

    if (!showCaption || !style.captions) {
        poster(modifier)
    } else {
        Column(Modifier.zIndex(if (focused) 1f else 0f).width(width)) {
            poster(modifier)
            PosterCaption(item, focused, scale, width, window, captionNewEpisodes)
        }
    }
}

/**
 * Título y «año · género» bajo la carátula, como en Pepino IPTV. Con el cursor, el título se pone en verde y el texto
 * baja lo que crece la carátula, para que esta no lo tape.
 */
@Composable
internal fun PosterCaption(
    item: CatalogItem,
    focused: Boolean,
    scale: Float,
    width: Dp,
    window: com.shieldstream.tv.model.ReleaseWindow? = null,
    newEpisodes: Int = 0,
) {
    // Las listas de TMDB solo traen el número del género: se traduce aquí, al idioma de la app.
    val genreRes = remember(item.genres, item.genreIds) {
        if (item.genres.isEmpty()) item.genreIds.firstNotNullOfOrNull(::tmdbGenreResource) else null
    }
    val genre = item.genres.firstOrNull() ?: genreRes?.let { localizedStringResource(it) }
    val note = when (window) {
        com.shieldstream.tv.model.ReleaseWindow.IN_CINEMAS -> localizedStringResource(R.string.poster_in_cinemas_only)
        com.shieldstream.tv.model.ReleaseWindow.UPCOMING -> localizedStringResource(R.string.poster_coming_soon)
        com.shieldstream.tv.model.ReleaseWindow.NO_SOURCES -> localizedStringResource(R.string.poster_no_sources)
        else -> null
    }
    // Mi lista: los episodios nuevos de la serie van en lugar de «año · género», en blanco para que se vean.
    val newText = if (newEpisodes > 0) localizedPluralResource(R.plurals.home_new_episodes_count, newEpisodes, newEpisodes) else null
    // Sin fuentes todavía se dice por qué en lugar del género.
    val details = remember(item.year, genre, note, newText) {
        newText ?: note ?: listOfNotNull(item.year?.toString(), genre).joinToString(" · ")
    }
    Column(
        Modifier
            .width(width)
            // Con el cursor, el texto acompaña a la carátula que crece: baja lo que crece por abajo y se alinea con su
            // nuevo borde izquierdo.
            .graphicsLayer {
                translationY = (scale - 1f) * width.toPx() * 1.5f / 2f
                translationX = -(scale - 1f) * width.toPx() / 2f
            }
            .padding(top = 8.dp),
    ) {
        Text(
            text = item.title,
            color = if (focused) FocusStyle.Content else Color.White,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = details,
            color = if (newText != null) Color.White else AppColors.TextTertiary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Póster de catálogo (filas de Inicio, Mi lista…), con el título y «año · género» debajo. */
@Composable
fun CatalogPosterCard(
    item: CatalogItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    width: Dp = PosterWidth,
    onLongClick: (() -> Unit)? = null,
    newEpisodeCount: Int = 0,
) {
    PosterCard(
        item = item,
        onClick = onClick,
        modifier = modifier,
        onFocused = onFocused,
        width = width,
        onLongClick = onLongClick,
        newEpisodeCount = newEpisodeCount,
        showCaption = true,
    )
}

/** Degradado inferior con una o dos líneas de texto (y barra de progreso opcional), como "Seguir viendo". */
@Composable
private fun BoxScope.BottomLabel(label: String, fraction: Float?) {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(84.dp)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to Color.Black.copy(alpha = 0.75f),
                    1f to Color.Black.copy(alpha = 0.95f),
                ),
            ),
    )
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (fraction != null) {
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    // Fina, a petición del dueño: se lee igual y no pesa sobre la carátula.
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color.White.copy(alpha = 0.3f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        // Lo visto en blanco, como en el reproductor (a petición del dueño): el verde, solo para el cursor.
                        .background(Color.White),
                )
            }
        }
    }
}

/**
 * Tarjeta de "Seguir viendo": póster con la etiqueta (T1:E6 · 14 min) y la barra roja de progreso.
 * Mantener OK → [onLongClick] (opciones). [newEpisodeCount]: capítulos nuevos de la serie.
 */
@Composable
fun ContinueCard(
    item: CatalogItem,
    fraction: Float,
    label: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    newEpisodeCount: Int = 0,
) {
    PosterCard(
        item = item,
        onClick = onClick,
        modifier = modifier,
        onFocused = onFocused,
        onLongClick = onLongClick,
        newEpisodeCount = newEpisodeCount,
        showCaption = true,
    ) {
        BottomLabel(label, fraction)
    }
}

/** Episodio recién emitido o por llegar: póster con la etiqueta roja arriba y el capítulo abajo. */
@Composable
fun NewEpisodeCard(
    item: CatalogItem,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    count: Int = 1,
    onLongClick: (() -> Unit)? = null,
) {
    PosterCard(
        item = item,
        onClick = onClick,
        modifier = modifier,
        onFocused = onFocused,
        onLongClick = onLongClick,
        showCaption = true,
    ) {
        StatusPill(
            text = if (count == 0) {
                localizedStringResource(R.string.coming_soon)
            } else {
                localizedPluralResource(R.plurals.new_episode_count, count, count)
            },
            dot = count > 0,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp),
        )
        if (label.isNotEmpty()) BottomLabel(label, fraction = null)
    }
}

/** Póster con una etiqueta arriba (p. ej. "A continuación") y un texto abajo (capítulo / fecha). */
@Composable
fun LabeledPosterCard(
    item: CatalogItem,
    badge: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    badgeDot: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    PosterCard(
        item = item,
        onClick = onClick,
        modifier = modifier,
        onFocused = onFocused,
        onLongClick = onLongClick,
        showCaption = true,
    ) {
        if (badge.isNotEmpty()) {
            StatusPill(
                text = badge,
                dot = badgeDot,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
        if (label.isNotEmpty()) BottomLabel(label, fraction = null)
    }
}

/**
 * Tarjeta "Top 10": número gigante con contorno gris + póster, como en Netflix.
 */
@Composable
fun Top10Card(
    rank: Int,
    item: CatalogItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    newEpisodeCount: Int = 0,
) {
    val numberWidth = if (rank >= 10) 104.dp else 70.dp
    val posterHeight = PosterWidth * 1.5f
    var focused by remember { mutableStateOf(false) }
    val scale = focusScale(focused, LocalPosterFocus.current.scale)
    // El título y «año · género» van debajo de la carátula, no del número (como en el resto de filas).
    Column(Modifier.zIndex(if (focused) 1f else 0f)) {
    Box(modifier = Modifier.width(numberWidth + PosterWidth).height(posterHeight)) {
        val numberStyle = TextStyle(
            fontSize = 150.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-12).sp,
        )
        // Relleno oscuro + contorno gris superpuestos.
        Text(
            text = rank.toString(),
            style = numberStyle.copy(color = AppColors.Background),
            modifier = Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = 36.dp),
        )
        Text(
            text = rank.toString(),
            style = numberStyle.copy(color = Color(0xFF8C8C90), drawStyle = Stroke(width = 5f)),
            modifier = Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = 36.dp),
        )
        PosterCard(
            item = item,
            onClick = onClick,
            onFocused = onFocused,
            newEpisodeCount = newEpisodeCount,
            modifier = modifier.align(Alignment.BottomEnd).onFocusChanged { focused = it.isFocused },
        )
    }
    Box(Modifier.padding(start = numberWidth)) { PosterCaption(item, focused, scale, PosterWidth) }
    }
}

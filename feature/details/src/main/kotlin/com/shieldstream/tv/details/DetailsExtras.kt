package com.shieldstream.tv.details

import androidx.compose.foundation.layout.fillMaxWidth
import com.shieldstream.tv.ui.component.keepHorizontalFocus
import com.shieldstream.tv.ui.theme.FocusStyle
import com.shieldstream.tv.ui.theme.AppColors

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.Person
import com.shieldstream.tv.ui.component.PosterCard
import com.shieldstream.tv.ui.component.ProvidePivotScroll
import com.shieldstream.tv.ui.component.tvClickable

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Color.White,
        // Sin negrita (a petición del dueño): en la ficha destacan el logo y los botones.
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
        modifier = modifier.padding(start = 56.dp, bottom = 4.dp),
    )
}

/**
 * Reparto y equipo: tarjetas verticales con la foto a sangre, el nombre sobre un degradado y el personaje debajo.
 * Dirección/creación lleva una etiqueta para distinguirla del reparto.
 */
@Composable
internal fun PeopleRow(
    people: List<Person>,
    enabled: Boolean,
    onPerson: (Person) -> Unit,
    crewIds: Set<Int> = emptySet(),
    crewLabel: String = "",
    returnKey: String? = null,
    returnRequester: FocusRequester? = null,
) {
    ProvidePivotScroll(leading = 56.dp) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 56.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.keepHorizontalFocus(),
        ) {
            items(people, key = { it.id }) { person ->
                PersonCard(
                    person = person,
                    enabled = enabled,
                    badge = crewLabel.takeIf { person.id in crewIds },
                    onClick = { onPerson(person) },
                    modifier = Modifier.returnTarget(personKey(person) == returnKey, returnRequester),
                )
            }
        }
    }
}

@Composable
internal fun PersonCard(person: Person, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, badge: String? = null) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .width(PersonCardWidth)
            .zIndex(if (focused) 1f else 0f)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                val s = if (focused) FocusStyle.PosterScale else 1f
                scaleX = s
                scaleY = s
            }
            .tvClickable(enabled = enabled, onClick = onClick),
    ) {
        // Foto redonda y limpia (a petición del dueño, como el reparto de Apple TV): sin nombre encima, sin oscurecido ni
        // marco, sin etiqueta blanca. Debajo, el nombre (verde con el cursor) y el personaje, o «Dirección».
        Box(
            modifier = Modifier
                .size(PersonCardWidth)
                .clip(CircleShape)
                .background(PersonPlaceholder),
        ) {
            if (person.photoUrl != null) {
                AsyncImage(
                    model = person.photoUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            } else {
                Text(
                    text = initials(person.name),
                    color = AppColors.TextSecondary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = person.name,
            color = if (focused) FocusStyle.Content else Color.White,
            // Del mismo tamaño que el personaje (antes 15 sp); se distingue por el blanco y el peso.
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            // Una sola línea (antes dos: «Paweł / Pawlikowski»): el texto puede pasar un poco del ancho de la foto,
            // hasta casi el hueco entre tarjetas, y si aun así no cabe acaba en «…».
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.requiredWidth(PersonCardWidth + PersonTextOverflow),
        )
        Text(
            text = badge ?: person.role.orEmpty(),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 13.sp,
            lineHeight = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.requiredWidth(PersonCardWidth + PersonTextOverflow),
        )
    }
}

/** Fila de carátulas (saga, filmografía). */
@Composable
internal fun PosterStrip(
    items: List<CatalogItem>,
    onItem: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
    returnKey: String? = null,
    returnRequester: FocusRequester? = null,
) {
    ProvidePivotScroll(leading = 56.dp) {
        LazyRow(
            modifier = modifier.keepHorizontalFocus(),
            contentPadding = PaddingValues(horizontal = 56.dp, vertical = 14.dp),
            // Aire para que la carátula enfocada, al crecer, no toque a sus vecinas.
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            items(items, key = { it.key }) { item ->
                PosterCard(
                    item = item,
                    onClick = { onItem(item) },
                    showCaption = true,
                    modifier = Modifier.returnTarget(item.key == returnKey, returnRequester),
                )
            }
        }
    }
}

/** Clave de una persona en la ficha, distinta de las de los títulos (`CatalogItem.key`). */
internal fun personKey(person: Person): String = "person:${person.id}"

/** La tarjeta a la que vuelve el cursor al cerrar la pantalla que abrió. */
private fun Modifier.returnTarget(isTarget: Boolean, requester: FocusRequester?): Modifier =
    if (isTarget && requester != null) focusRequester(requester) else this

internal fun initials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

private val PersonCardWidth = 118.dp
private val PersonPlaceholder = AppColors.SurfaceFocused

/** Lo que el nombre y el personaje pueden pasar del ancho de la foto (las tarjetas se separan 24 dp). */
private val PersonTextOverflow = 20.dp

package com.shieldstream.tv.ui.component

import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shieldstream.tv.ui.theme.AppColors

/**
 * Valor que se cambia con ◀ ▶ del mando: «‹ valor ›», como «Elementos por fila» (antes solo «›», que parecía abrir
 * una lista y en realidad cambiaba el valor al pulsar OK). Sin flechas si solo hay una opción.
 *
 * [valueWidth]: ancho fijo para el valor, para que el texto de al lado no se recoloque cada vez que cambia.
 */
@Composable
fun ValueSelector(
    value: String,
    modifier: Modifier = Modifier,
    showArrows: Boolean = true,
    color: Color = AppColors.Accent,
    valueWidth: Dp? = null,
) {
    val arrow = Color.White.copy(alpha = 0.45f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        if (showArrows) Icon(AppIcons.ChevronLeft, contentDescription = null, tint = arrow, modifier = Modifier.size(24.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = (if (valueWidth != null) Modifier.width(valueWidth) else Modifier.widthIn(max = 300.dp))
                .padding(horizontal = 6.dp),
        )
        if (showArrows) Icon(AppIcons.ChevronRight, contentDescription = null, tint = arrow, modifier = Modifier.size(24.dp))
    }
}

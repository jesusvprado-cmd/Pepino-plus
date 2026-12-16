package com.shieldstream.tv.home

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.component.onBackKey
import com.shieldstream.tv.ui.component.requestFocusWithRetry
import com.shieldstream.tv.ui.component.tvClickable
import com.shieldstream.tv.ui.theme.AppShapes
import com.shieldstream.tv.ui.theme.FocusStyle

/**
 * Atrás en el menú de arriba (en Inicio): ¿salir de la app? Sin caja ni iconos (a petición del dueño: el menú de lista
 * quedaba cutre): la pregunta en el centro sobre el Inicio oscurecido y dos botones de texto en fila, «Volver» y
 * «Salir», con el globo de las pestañas. El cursor empieza en «Volver»: un Atrás sin querer se deshace con OK.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ExitConfirmationDialog(
    onDismiss: () -> Unit,
    onExit: () -> Unit,
) {
    val backRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { backRequester.requestFocusWithRetry() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .onBackKey(enabled = true, onBack = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = localizedStringResource(StringsR.string.home_exit_title),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                // El cursor no sale de los dos botones (detrás está el Inicio).
                modifier = Modifier
                    .focusProperties { exit = { FocusRequester.Cancel } }
                    .focusGroup(),
            ) {
                ExitButton(
                    text = localizedStringResource(StringsR.string.home_exit_back),
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(backRequester),
                )
                ExitButton(text = localizedStringResource(StringsR.string.home_exit_confirm), onClick = onExit)
            }
        }
    }
}

/** Botón de texto con el globo de las pestañas: gris sin cursor; con él, verde sobre el velo. Sin negrita. */
@Composable
private fun ExitButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(min = 132.dp)
            .background(if (focused) FocusStyle.Fill else Color.Transparent, AppShapes.Pill)
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            color = if (focused) FocusStyle.Content else FocusStyle.Idle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
        )
    }
}

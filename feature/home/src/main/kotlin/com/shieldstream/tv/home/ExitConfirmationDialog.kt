package com.shieldstream.tv.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.component.ActionMenuDialog
import com.shieldstream.tv.ui.component.ActionMenuItem
import com.shieldstream.tv.ui.component.LineIcons

/** Atrás en el menú de arriba (en Inicio): salir de la app o cancelar. Ajustes está en el desplegable del perfil. */
@Composable
fun ExitConfirmationDialog(
    onDismiss: () -> Unit,
    onExit: () -> Unit,
) = ActionMenuDialog(
    title = localizedStringResource(StringsR.string.home_exit_title),
    onDismiss = onDismiss,
    scrimAlpha = 0.94f,
    // Solo dos opciones cortas: panel estrecho, casi cuadrado (con el ancho normal sobraba mucho a la derecha).
    width = 320.dp,
    actions = listOf(
        ActionMenuItem(localizedStringResource(StringsR.string.home_cancel), LineIcons.Close, onDismiss),
        ActionMenuItem(localizedStringResource(StringsR.string.home_exit_confirm), LineIcons.Exit, onExit),
    ),
)
